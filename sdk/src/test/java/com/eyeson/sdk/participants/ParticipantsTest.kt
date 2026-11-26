package com.eyeson.sdk.participants

import com.eyeson.sdk.events.EyesonEvent
import com.eyeson.sdk.events.UserJoined
import com.eyeson.sdk.events.UserLeft
import com.eyeson.sdk.events.UserListUpdated
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.utils.TestLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Pins how [Participants] reports participants: the order and content of [UserJoined], [UserLeft]
 * and [UserListUpdated], what [Participants.resolve] returns, the time limit on lookups made while
 * handling a message, the backoff after a failed lookup and the background retry of members still
 * unknown. All on virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ParticipantsTest {

    @BeforeTest
    fun setUp() {
        TestLogger.install()
    }

    // --- Member list ------------------------------------------------------------------------

    @Test
    fun `member list with all lookups found emits UserJoined in added order then UserListUpdated`() =
        runParticipantsTest {
            lookup.found("a")
            lookup.found("b")
            lookup.found("c")

            participants.onMemberListUpdate(added = listOf("c", "a", "b"), deleted = emptyList())

            assertEquals(
                listOf(
                    UserJoined(listOf(user("c"), user("a"), user("b"))),
                    UserListUpdated(listOf(user("c"), user("a"), user("b"))),
                ),
                events,
            )

            // Nobody is left unknown, so there is nothing to retry.
            advanceTimeBy(5.minutes)
            assertEquals(mapOf("a" to 1, "b" to 1, "c" to 1), lookup.calls)
            assertEquals(2, events.size)
        }

    @Test
    fun `member list with a failed lookup emits UserJoined with only the found users`() =
        runParticipantsTest {
            lookup.found("a")
            lookup.notFound("b")
            lookup.found("c")

            participants.onMemberListUpdate(added = listOf("a", "b", "c"), deleted = emptyList())

            assertEquals(
                listOf(
                    UserJoined(listOf(user("a"), user("c"))),
                    UserListUpdated(listOf(user("a"), user("c"))),
                ),
                events,
            )
        }

    @Test
    fun `member list where no lookup succeeds emits nothing`() = runParticipantsTest {
        lookup.notFound("a")
        lookup.notFound("b")

        participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())

        assertEquals(emptyList(), events)
    }

    @Test
    fun `a lookup that throws counts as not found`() = runParticipantsTest {
        lookup.throws("a")
        lookup.found("b")

        participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())

        assertEquals(
            listOf(UserJoined(listOf(user("b"))), UserListUpdated(listOf(user("b")))),
            events,
        )
    }

    @Test
    fun `media only member list emits nothing`() = runParticipantsTest {
        lookup.found("a")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
        events.clear()

        participants.onMemberListUpdate(added = emptyList(), deleted = emptyList())

        assertEquals(emptyList(), events)
    }

    @Test
    fun `a member added again is not looked up again`() = runParticipantsTest {
        lookup.found("a")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

        assertEquals(1, lookup.calls["a"])
    }

    @Test
    fun `deleting a member who was never found emits nothing`() = runParticipantsTest {
        lookup.found("a")
        lookup.notFound("b")
        participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())
        events.clear()

        participants.onMemberListUpdate(added = emptyList(), deleted = listOf("b"))

        assertEquals(emptyList(), events)
    }

    @Test
    fun `deleting a found member emits UserLeft then UserListUpdated without them`() =
        runParticipantsTest {
            lookup.found("a")
            lookup.found("b")
            participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())
            events.clear()

            participants.onMemberListUpdate(added = emptyList(), deleted = listOf("a"))

            assertEquals(
                listOf(UserLeft(listOf(user("a"))), UserListUpdated(listOf(user("b")))),
                events,
            )
        }

    // --- Time limit, backoff and background retry --------------------------------------------

    @Test
    fun `a failed member is retried in the background after one second and reported late`() =
        runParticipantsTest {
            lookup.notFound("late")
            lookup.found("b")
            participants.onMemberListUpdate(added = listOf("late", "b"), deleted = emptyList())
            assertEquals(
                listOf(UserJoined(listOf(user("b"))), UserListUpdated(listOf(user("b")))),
                events,
            )
            events.clear()

            lookup.found("late")
            advanceTimeBy(999.milliseconds)
            runCurrent()
            assertEquals(1, lookup.calls["late"])
            assertEquals(emptyList(), events)

            advanceTimeBy(1.milliseconds)
            runCurrent()

            assertEquals(2, lookup.calls["late"])
            assertEquals(listOf(1000L), lookup.callTimes["late"]!!.drop(1))
            assertEquals(
                listOf(
                    UserJoined(listOf(user("late"))),
                    UserListUpdated(listOf(user("b"), user("late"))),
                ),
                events,
            )

            // Found, so the retry stops.
            advanceTimeBy(5.minutes)
            assertEquals(2, lookup.calls["late"])
        }

    @Test
    fun `background retry of a member backs off doubling up to sixty seconds`() =
        runParticipantsTest {
            lookup.notFound("a")
            participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

            advanceTimeBy(200.seconds)
            runCurrent()

            assertEquals<List<Long>?>(
                listOf(0, 1_000, 3_000, 7_000, 15_000, 31_000, 63_000, 123_000, 183_000),
                lookup.callTimes["a"],
            )
            assertEquals(emptyList(), events)
        }

    @Test
    fun `a lookup slower than the inline limit fails the event and is found by the unlimited retry`() =
        runParticipantsTest {
            lookup.found("slow", delay = 5.seconds)

            participants.onMemberListUpdate(added = listOf("slow"), deleted = emptyList())

            // The handler gave up after the inline limit.
            assertEquals(Participants.INLINE_LOOKUP_LIMIT.inWholeMilliseconds, currentTime)
            assertEquals(emptyList(), events)
            assertEquals(1, lookup.calls["slow"])

            // Backoff until 3 s, then a lookup without a limit, which takes until 8 s.
            advanceTimeBy(1.seconds)
            runCurrent()
            assertEquals(2, lookup.calls["slow"])
            advanceTimeBy(4_999.milliseconds)
            runCurrent()
            assertEquals(emptyList(), events)

            advanceTimeBy(1.milliseconds)
            runCurrent()

            assertEquals(8_000L, currentTime)
            assertEquals(
                listOf(
                    UserJoined(listOf(user("slow"))),
                    UserListUpdated(listOf(user("slow"))),
                ),
                events,
            )
            assertEquals(2, lookup.calls["slow"])
        }

    @Test
    fun `a member who leaves before the retry succeeds gets no late join and is not looked up again`() =
        runParticipantsTest {
            lookup.notFound("a")
            participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
            advanceTimeBy(1.seconds)
            runCurrent()
            assertEquals(2, lookup.calls["a"])

            participants.onMemberListUpdate(added = emptyList(), deleted = listOf("a"))
            lookup.found("a")
            advanceTimeBy(5.minutes)
            runCurrent()

            assertEquals(2, lookup.calls["a"])
            assertEquals(emptyList(), events)
        }

    @Test
    fun `a member who leaves while their background lookup is in flight is not reported`() =
        runParticipantsTest {
            lookup.notFound("a")
            participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

            lookup.found("a", delay = 3.seconds)
            advanceTimeBy(1.seconds)
            runCurrent()
            assertEquals(2, lookup.calls["a"]) // In flight until 4 s.

            participants.onMemberListUpdate(added = emptyList(), deleted = listOf("a"))
            advanceTimeBy(5.minutes)
            runCurrent()

            assertEquals(emptyList(), events)
            assertEquals(2, lookup.calls["a"])
            assertNull(participants.signalingIdOf(user("a")))
        }

    // --- resolve ------------------------------------------------------------------------------

    @Test
    fun `resolve finds users by signaling id and user id and leaves out unknown ids`() =
        runParticipantsTest {
            lookup.found("a")
            lookup.found("b")
            lookup.notFound("zzz")
            participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
            events.clear()

            val resolved = participants.resolve(listOf("a", "u-a", "b", "zzz"))

            assertEquals(
                mapOf("a" to user("a"), "u-a" to user("a"), "b" to user("b")),
                resolved,
            )
            assertEquals(1, lookup.calls["a"])
            assertEquals(0, lookup.calls["u-a"] ?: 0)
            assertEquals(1, lookup.calls["b"])
            assertEquals(1, lookup.calls["zzz"])
            // "b" is not a member, so it is not reported as joined.
            assertEquals(emptyList(), events)

            // "zzz" is backing off now.
            assertEquals(emptyMap(), participants.resolve(listOf("zzz")))
            assertEquals(1, lookup.calls["zzz"])
        }

    @Test
    fun `resolve of an unknown non-member backs off and is never retried in the background`() =
        runParticipantsTest {
            lookup.notFound("x")

            assertNull(participants.resolve("x"))
            assertEquals(1, lookup.calls["x"])

            advanceTimeBy(500.milliseconds)
            participants.resolve("x")
            advanceTimeBy(499.milliseconds)
            participants.resolve("x")
            assertEquals(1, lookup.calls["x"])

            // The first backoff (1 s) has passed: exactly one more lookup.
            advanceTimeBy(1.milliseconds)
            participants.resolve("x")
            participants.resolve("x")
            assertEquals(2, lookup.calls["x"])

            // The second failure backs off for 2 s.
            advanceTimeBy(1_999.milliseconds)
            participants.resolve("x")
            assertEquals(2, lookup.calls["x"])
            advanceTimeBy(1.milliseconds)
            participants.resolve("x")
            assertEquals(3, lookup.calls["x"])

            // Not a member: nothing looks them up in the background.
            advanceTimeBy(5.minutes)
            runCurrent()
            assertEquals(3, lookup.calls["x"])

            // Found after the backoff, but not reported, as they are not a member.
            lookup.found("x")
            assertEquals(user("x"), participants.resolve("x"))
            assertEquals(emptyList(), events)
        }

    @Test
    fun `resolve of a member backing off does not look them up`() = runParticipantsTest {
        lookup.notFound("a")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

        assertNull(participants.resolve("a"))

        assertEquals(1, lookup.calls["a"])
        assertEquals(emptyList(), events)
    }

    @Test
    fun `resolve reports a member it finds late before it returns`() = runParticipantsTest {
        lookup.notFound("a")
        lookup.found("b")
        participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())
        events.clear()

        // Stop just at the end of the backoff, before the background retry runs, so that resolve
        // is the one that finds them.
        lookup.found("a")
        advanceTimeBy(1.seconds)
        val resolved = participants.resolve(listOf("b", "a"))

        assertEquals(listOf("b" to user("b"), "a" to user("a")), resolved.toList())
        assertEquals(
            listOf(UserJoined(listOf(user("a"))), UserListUpdated(listOf(user("b"), user("a")))),
            events,
        )

        // The background retry finds nothing left to do.
        advanceTimeBy(5.minutes)
        runCurrent()
        assertEquals(2, lookup.calls["a"])
        assertEquals(2, events.size)
    }

    @Test
    fun `resolve with ignoreBackoff looks up an id that is backing off`() = runParticipantsTest {
        lookup.notFound("x")
        participants.resolve("x")
        assertEquals(1, lookup.calls["x"])

        lookup.found("x")
        assertEquals(user("x"), participants.resolve("x", ignoreBackoff = true))

        assertEquals(2, lookup.calls["x"])
        // Not a member, so no join.
        assertEquals(emptyList(), events)
    }

    @Test
    fun `resolve with ignoreBackoff reports a member it finds late`() = runParticipantsTest {
        lookup.notFound("a")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())

        lookup.found("a")
        assertEquals(user("a"), participants.resolve("a", ignoreBackoff = true))

        assertEquals(
            listOf(UserJoined(listOf(user("a"))), UserListUpdated(listOf(user("a")))),
            events,
        )
    }

    @Test
    fun `UserListUpdated includes non-members found via resolve`() = runParticipantsTest {
        lookup.found("a")
        lookup.found("x")
        lookup.found("b")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
        participants.resolve("x")
        events.clear()

        participants.onMemberListUpdate(added = listOf("b"), deleted = emptyList())

        assertEquals(
            listOf(
                UserJoined(listOf(user("b"))),
                UserListUpdated(listOf(user("a"), user("x"), user("b"))),
            ),
            events,
        )
    }

    // --- reset, signalingIdOf -----------------------------------------------------------------

    @Test
    fun `reset forgets everything and a pending retry emits nothing`() = runParticipantsTest {
        lookup.found("a")
        lookup.notFound("b")
        participants.onMemberListUpdate(added = listOf("a", "b"), deleted = emptyList())
        events.clear()

        participants.reset()
        lookup.found("b")
        advanceTimeBy(5.minutes)
        runCurrent()

        assertEquals(emptyList(), events)
        assertEquals(1, lookup.calls["b"])
        assertNull(participants.signalingIdOf(user("a")))

        // "a" is unknown again, so it is looked up again.
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
        assertEquals(2, lookup.calls["a"])
        assertEquals(
            listOf(UserJoined(listOf(user("a"))), UserListUpdated(listOf(user("a")))),
            events,
        )
    }

    @Test
    fun `a retry in flight during reset emits nothing`() = runParticipantsTest {
        lookup.notFound("a")
        participants.onMemberListUpdate(added = listOf("a"), deleted = emptyList())
        lookup.found("a", delay = 3.seconds)
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(2, lookup.calls["a"])

        participants.reset()
        advanceTimeBy(5.minutes)
        runCurrent()

        assertEquals(emptyList(), events)
        assertNull(participants.signalingIdOf(user("a")))
    }

    @Test
    fun `signalingIdOf returns the id the user was looked up with`() = runParticipantsTest {
        lookup.found("sig-1", user = user("a"))
        participants.onMemberListUpdate(added = listOf("sig-1"), deleted = emptyList())

        assertEquals("sig-1", participants.signalingIdOf(user("a")))
        assertNull(participants.signalingIdOf(user("unknown")))
    }

    // --- Fixtures -----------------------------------------------------------------------------

    private val events = mutableListOf<EyesonEvent>()
    private lateinit var lookup: FakeLookup
    private lateinit var participants: Participants

    // Retries run in backgroundScope, so a pending one never keeps the test alive.
    private fun runParticipantsTest(body: suspend TestScope.() -> Unit) = runTest {
        lookup = FakeLookup { testScheduler.currentTime }
        participants = Participants(
            scope = backgroundScope,
            lookup = lookup::invoke,
            emit = { events += it },
            timeSource = testScheduler.timeSource,
        )
        body()
    }

    /** A lookup whose outcome is set per ID; unknown IDs are not found. Counts the calls. */
    private class FakeLookup(private val now: () -> Long) {
        private class Behaviour(val user: UserInfo?, val delay: Duration, val fails: Boolean)

        private val behaviours = mutableMapOf<String, Behaviour>()
        val calls = mutableMapOf<String, Int>()
        val callTimes = mutableMapOf<String, MutableList<Long>>()

        fun found(id: String, delay: Duration = Duration.ZERO, user: UserInfo = user(id)) {
            behaviours[id] = Behaviour(user, delay, fails = false)
        }

        fun notFound(id: String, delay: Duration = Duration.ZERO) {
            behaviours[id] = Behaviour(null, delay, fails = false)
        }

        fun throws(id: String) {
            behaviours[id] = Behaviour(null, Duration.ZERO, fails = true)
        }

        suspend fun invoke(id: String): UserInfo? {
            calls[id] = (calls[id] ?: 0) + 1
            callTimes.getOrPut(id) { mutableListOf() } += now()
            val behaviour = behaviours[id] ?: return null
            delay(behaviour.delay)
            if (behaviour.fails) {
                error("lookup of $id failed")
            }
            return behaviour.user
        }
    }

    private companion object {
        val Int.minutes: Duration get() = (this * 60).seconds

        fun user(id: String) = UserInfo(
            id = "u-$id",
            name = "User $id",
            avatar = null,
            guest = false,
            joinedAt = Date(0),
        )
    }
}
