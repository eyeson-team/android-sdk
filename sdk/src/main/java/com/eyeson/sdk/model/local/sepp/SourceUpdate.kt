package com.eyeson.sdk.model.local.sepp

import com.eyeson.sdk.events.VideoSourceUpdated
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.model.local.base.LocalBaseCommand

internal data class SourceUpdate(
    val sources: List<String>,
    val videSources: List<Int>,
    val desktopStreamingId: Int?,
    val presenter: Int?
) : LocalBaseCommand {

    /**
     * The sources that are participants, not playbacks or image sources: the IDs to look up for
     * the event.
     */
    val participantIds: List<String>
        get() = sources.filterNot { isPlayback(it) || isImageSource(it) }.distinct()

    /**
     * The event for this update. [users] holds the participants of [participantIds] that could be
     * looked up; the others are left out.
     */
    fun toVideoSourceUpdated(users: Map<String, UserInfo>): VideoSourceUpdated {
        // getOrNull also skips the -1 that marks an empty source.
        val visibleIds = videSources.mapNotNull { sources.getOrNull(it) }
        return VideoSourceUpdated(
            visibleUsers = visibleIds.mapNotNull { users[it] }.distinct(),
            visiblePlaybackIds = visibleIds.filter(::isPlayback).distinct(),
            presenter = desktopStreamingId?.let { sources.getOrNull(it) }?.let { users[it] },
        )
    }

    private companion object {
        /** Marks the sources that are playbacks, not participants. */
        const val VIDEO_PLAYBACK_PREFIX = "media-"

        /** Marks the sources that are image sources, not participants. */
        const val IMAGE_SOURCE_PREFIX = "image-"

        fun isPlayback(sourceId: String): Boolean = sourceId.startsWith(VIDEO_PLAYBACK_PREFIX)

        fun isImageSource(sourceId: String): Boolean = sourceId.startsWith(IMAGE_SOURCE_PREFIX)
    }
}