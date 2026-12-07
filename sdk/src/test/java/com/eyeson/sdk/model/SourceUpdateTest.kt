package com.eyeson.sdk.model

import com.eyeson.sdk.events.VideoSourceUpdated
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.model.local.sepp.SourceUpdate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Pins how a [SourceUpdate] becomes [VideoSourceUpdated], given the users that were looked up. */
class SourceUpdateTest {

    @Test
    fun `participantIds leaves out playbacks, image sources and duplicates`() {
        val update = sourceUpdate(
            sources = listOf("a", "media-1", "b", "image-1", "a", "media-2"),
            videSources = emptyList(),
        )

        assertEquals(listOf("a", "b"), update.participantIds)
    }

    @Test
    fun `visible image sources are neither users nor playbacks`() {
        val update = sourceUpdate(
            sources = listOf("a", "image-1", "media-1"),
            videSources = listOf(1, 0, 2),
            desktopStreamingId = 1,
        )

        assertEquals(
            VideoSourceUpdated(
                visibleUsers = listOf(user("a")),
                visiblePlaybackIds = listOf("media-1"),
                presenter = null,
            ),
            update.toVideoSourceUpdated(mapOf("a" to user("a"))),
        )
    }

    @Test
    fun `visible users and playbacks follow the visible sources`() {
        val update = sourceUpdate(
            sources = listOf("a", "media-1", "b", "media-2", "c", "media-3"),
            // -1 is an empty source, 9 is out of range; "c" couldn't be looked up.
            videSources = listOf(2, -1, 3, 4, 0, 1, 2, 9, 3),
        )

        assertEquals(
            VideoSourceUpdated(
                visibleUsers = listOf(user("b"), user("a")),
                visiblePlaybackIds = listOf("media-2", "media-1"),
                presenter = null,
            ),
            update.toVideoSourceUpdated(mapOf("a" to user("a"), "b" to user("b"))),
        )
    }

    @Test
    fun `presenter is the user at desktopStreamingId`() {
        val users = mapOf("a" to user("a"), "b" to user("b"))

        fun presenterAt(index: Int?) = sourceUpdate(
            sources = listOf("a", "b", "media-1", "c"),
            videSources = listOf(1),
            desktopStreamingId = index,
        ).toVideoSourceUpdated(users).presenter

        assertEquals(user("b"), presenterAt(1))
        assertEquals(user("a"), presenterAt(0)) // Presenting without being visible.
        assertNull(presenterAt(null))
        assertNull(presenterAt(-1))
        assertNull(presenterAt(4))
        assertNull(presenterAt(2)) // A playback.
        assertNull(presenterAt(3)) // Couldn't be looked up.
    }

    private fun sourceUpdate(
        sources: List<String>,
        videSources: List<Int>,
        desktopStreamingId: Int? = null,
    ) = SourceUpdate(sources, videSources, desktopStreamingId, presenter = null)

    private fun user(id: String) = UserInfo(
        id = "u-$id",
        name = "User $id",
        avatar = null,
        guest = false,
        joinedAt = Date(0),
    )
}
