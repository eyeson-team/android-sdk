package com.eyeson.sdk.model.local.api

/**
 * The layout of the meeting's video stream as eyeson reports it. The same values are part of
 * [MeetingOptions].
 *
 * @property mode How the spots are filled, see [LayoutMode]; `null` for a mode this SDK doesn't
 *                know.
 * @property name The predefined layout's [LayoutName.apiName], or the name set along with a custom
 *                [map]; `null` if none is set.
 * @property map Spots of a custom layout; empty for a predefined one, whose spots
 *               [LayoutName.fromApiName] and [LayoutName.map] give.
 * @property users Who is in which spot, in the order of the spots: a participant's [UserInfo.id],
 *                 a playback's [Playback.playId], an image source's
 *                 [ImageSource.imageSourceId], a custom position identifier, or `""` for an empty
 *                 spot. Empty if no spots were assigned.
 * @property showNames Whether display names are drawn into the video.
 * @property voiceActivation Whether participants outside the layout are moved into it when they
 *                           speak.
 * @property available Whether the meeting allows changing the layout with
 *                     `EyesonMeeting.setLayout`.
 */
public data class LayoutUpdate(
    val mode: LayoutMode?,
    val name: String?,
    val map: List<MeetingOptions.LayoutMapEntry>,
    val users: List<String>,
    val showNames: Boolean,
    val voiceActivation: Boolean,
    val available: Boolean,
)

internal fun MeetingOptions.toLayoutUpdate(): LayoutUpdate = LayoutUpdate(
    mode = LayoutMode.fromApiValue(layout),
    name = layoutName,
    map = layoutMap,
    users = layoutUsers,
    showNames = showNames,
    voiceActivation = voiceActivation,
    available = layoutAvailable,
)
