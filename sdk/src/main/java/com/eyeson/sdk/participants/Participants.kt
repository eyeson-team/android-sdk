package com.eyeson.sdk.participants

import com.eyeson.sdk.events.EyesonEvent
import com.eyeson.sdk.events.UserJoined
import com.eyeson.sdk.events.UserLeft
import com.eyeson.sdk.events.UserListUpdated
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Tracks the meeting's members, looks up their [UserInfo] by signaling ID and reports who joins
 * and leaves with [UserJoined], [UserLeft] and [UserListUpdated]. Other events that name a
 * participant get the user from [resolve] and are emitted by the caller.
 *
 * A lookup made while handling a message gives up after [INLINE_LOOKUP_LIMIT], as the message
 * collectors handle one message at a time. A failed lookup backs off, from [FIRST_RETRY_DELAY]
 * doubling up to [MAX_RETRY_DELAY]; during it only [resolve] with `ignoreBackoff` looks the user
 * up. Members still unknown are retried in the background and reported with a late [UserJoined]
 * once found.
 *
 * @param scope Runs the background retries.
 * @param lookup The user for a signaling ID, `null` if the lookup failed.
 * @param emit Delivers [UserJoined], [UserLeft] and [UserListUpdated] to the app.
 * @param timeSource Times the backoff.
 */
internal class Participants(
    private val scope: CoroutineScope,
    private val lookup: suspend (signalingId: String) -> UserInfo?,
    private val emit: (EyesonEvent) -> Unit,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {
    // Guards all state below. Held across lookups, so membership events stay in order and no user
    // is looked up twice. Not reentrant: the private functions expect the caller to hold it.
    private val mutex = Mutex()

    // Signaling IDs from the member list updates.
    private val members = LinkedHashSet<String>()

    // Users found so far, by the ID they were looked up with, including non-members such as the
    // senders of API messages. A member missing here has not been reported yet.
    private val users = LinkedHashMap<String, UserInfo>()

    private val backoff = HashMap<String, Backoff>()

    private var retryJob: Job? = null
    private val retryWakeUp = Channel<Unit>(Channel.CONFLATED)

    // Bumped by reset(), so that a retry started before it discards its results.
    private var generation = 0

    /** Forgets the previous meeting's participants. */
    suspend fun reset() {
        mutex.withLock {
            generation++
            retryJob?.cancel()
            retryJob = null
            members.clear()
            users.clear()
            backoff.clear()
        }
    }

    /**
     * Emits [UserJoined] with the added members that could be looked up, [UserLeft] with the
     * removed ones that had been reported, and then [UserListUpdated] if either was emitted.
     */
    suspend fun onMemberListUpdate(added: List<String>, deleted: List<String>) {
        mutex.withLock {
            val addedIds = added.distinct()
            lookUp(addedIds.filter { it !in users && !isBackingOff(it) }, INLINE_LOOKUP_LIMIT)
            // Added after the lookups, so that they count as this join rather than late ones.
            members += addedIds

            val joined = addedIds.mapNotNull { users[it] }.distinct()
            val left = deleted.distinct().mapNotNull { users[it] }.distinct()
            deleted.forEach {
                members -= it
                users -= it
                backoff -= it
            }

            if (joined.isNotEmpty()) {
                emit(UserJoined(joined))
            }
            if (left.isNotEmpty()) {
                emit(UserLeft(left))
            }
            if (joined.isNotEmpty() || left.isNotEmpty()) {
                emit(UserListUpdated(userList()))
            }
            startRetryIfNeeded()
        }
    }

    /**
     * Resolves signaling IDs or [UserInfo.id]s to users, in the order of [ids], looking up unknown
     * ones. IDs that can't be resolved are left out. A member found by these lookups is reported
     * with a late [UserJoined] before this returns, so it precedes the caller's event.
     *
     * @param ignoreBackoff Looks up IDs that are backing off too, for a caller that would drop
     *                      something otherwise, such as a message.
     */
    suspend fun resolve(ids: List<String>, ignoreBackoff: Boolean = false): Map<String, UserInfo> {
        mutex.withLock {
            lookUpAndReport(ids.filter { find(it) == null }, ignoreBackoff)
            return ids.mapNotNull { id -> find(id)?.let { id to it } }.toMap()
        }
    }

    /** Resolves a single ID, `null` if it can't be resolved; see the list overload. */
    suspend fun resolve(id: String, ignoreBackoff: Boolean = false): UserInfo? =
        resolve(listOf(id), ignoreBackoff)[id]

    /** The signaling ID [user] was looked up with, `null` if they are not known. */
    suspend fun signalingIdOf(user: UserInfo): String? {
        mutex.withLock {
            return users.entries.firstOrNull { it.value.id == user.id }?.key
        }
    }

    private fun find(id: String): UserInfo? =
        users[id] ?: users.values.firstOrNull { it.id == id }

    private fun userList(): List<UserInfo> = users.values.distinct()

    private fun isBackingOff(id: String): Boolean =
        backoff[id]?.let { it.retryAt > timeSource.markNow() } == true

    // Looks up the unknown ids and reports members found late.
    private suspend fun lookUpAndReport(ids: List<String>, ignoreBackoff: Boolean) {
        val needed = ids.distinct().filter { it !in users && (ignoreBackoff || !isBackingOff(it)) }
        reportLateJoins(lookUp(needed, INLINE_LOOKUP_LIMIT))
    }

    // Returns the ids that became known.
    private suspend fun lookUp(ids: List<String>, limit: Duration): List<String> {
        if (ids.isEmpty()) {
            return emptyList()
        }
        return fetch(ids, limit).mapNotNull { (id, user) -> record(id, user) }
    }

    // Touches no state, so it can run without the lock. A null limit leaves timing out to the
    // HTTP client.
    private suspend fun fetch(ids: List<String>, limit: Duration?): List<Pair<String, UserInfo?>> =
        coroutineScope {
            ids.map { id ->
                async {
                    val user = if (limit == null) {
                        lookUpOrNull(id)
                    } else {
                        withTimeoutOrNull(limit) { lookUpOrNull(id) }
                    }
                    id to user
                }
            }.awaitAll()
        }

    private suspend fun lookUpOrNull(id: String): UserInfo? {
        return try {
            lookup(id)
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            }
            Logger.w("Lookup of $id failed: $e")
            null
        }
    }

    // Returns id if it became known.
    private fun record(id: String, user: UserInfo?): String? {
        if (user == null) {
            recordFailure(id)
            return null
        }
        backoff -= id
        if (id in users) {
            return null
        }
        users[id] = user
        return id
    }

    private fun recordFailure(id: String) {
        val failures = (backoff[id]?.failures ?: 0) + 1
        val delay = (FIRST_RETRY_DELAY * (1 shl (failures - 1).coerceAtMost(6)))
            .coerceAtMost(MAX_RETRY_DELAY)
        backoff[id] = Backoff(failures, timeSource.markNow() + delay)
        Logger.w("Lookup of $id failed $failures time(s); not looked up again for $delay")
    }

    // For members found after their member list update.
    private fun reportLateJoins(ids: List<String>) {
        val late = ids.filter { it in members }.mapNotNull { users[it] }.distinct()
        if (late.isEmpty()) {
            return
        }
        emit(UserJoined(late))
        emit(UserListUpdated(userList()))
    }

    private fun startRetryIfNeeded() {
        if (members.all { it in users }) {
            return
        }
        if (retryJob?.isActive == true) {
            // A new member may be due before the one the retry waits for.
            retryWakeUp.trySend(Unit)
            return
        }
        // Captured now, in case reset() runs before the retry starts.
        val startedIn = generation
        retryJob = scope.launch { retryUnreported(startedIn) }
    }

    // Retries unknown members once their backoff has passed, until none is left. The requests run
    // without the lock, so a slow one holds up no event.
    private suspend fun retryUnreported(startedIn: Int) {
        while (true) {
            val (due, wait) = mutex.withLock {
                if (startedIn != generation) {
                    return
                }
                val unreported = members.filter { it !in users }
                if (unreported.isEmpty()) {
                    // Cleared under the lock, so that startRetryIfNeeded() starts a new retry.
                    retryJob = null
                    return
                }
                val now = timeSource.markNow()
                val due = unreported.filter { id -> backoff[id]?.let { it.retryAt <= now } ?: true }
                val wait = if (due.isEmpty()) {
                    unreported.minOf { backoff.getValue(it).retryAt } - now
                } else {
                    Duration.ZERO
                }
                due to wait
            }

            if (due.isEmpty()) {
                withTimeoutOrNull(wait) { retryWakeUp.receive() }
                continue
            }

            val results = fetch(due, limit = null)
            mutex.withLock {
                if (startedIn != generation) {
                    return
                }
                val found = results.mapNotNull { (id, user) ->
                    // Left in the meantime, or found by an event's lookup.
                    if (id !in members || id in users) null else record(id, user)
                }
                reportLateJoins(found)
            }
        }
    }

    private class Backoff(val failures: Int, val retryAt: ComparableTimeMark)

    companion object {
        /** The longest a lookup made while handling a message may take. */
        val INLINE_LOOKUP_LIMIT = 2.seconds

        /** Backoff after a user's first failed lookup. */
        val FIRST_RETRY_DELAY = 1.seconds

        /** The longest backoff; each further failure doubles it up to this. */
        val MAX_RETRY_DELAY = 60.seconds
    }
}
