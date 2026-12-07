package com.eyeson.sdk.model.local.api

/**
 * A layout of the meeting's video stream, set with `EyesonMeeting.setLayout`.
 *
 * Properties left at `null` are not sent, so the API applies its own default. The layout that is
 * active afterwards arrives as `LayoutUpdated`.
 *
 * @property mode [LayoutMode.AUTO] switches between layouts as participants join and leave;
 *                [LayoutMode.CUSTOM] keeps the spots as assigned in [users] and needs both
 *                [users] and a [name] or [map].
 * @property name A predefined layout's [LayoutName.apiName]. With a [map] any name, which is then
 *                reported back as [MeetingOptions.layoutName].
 * @property map Spots of a custom layout, at most 10, in pixels of the 1280x720 (widescreen) or
 *               1280x960 stream. An empty list is not sent.
 * @property users One entry per spot, in order: a participant's [UserInfo.id], a playback's
 *                 [Playback.playId], an image source's [ImageSource.imageSourceId], a custom
 *                 position identifier, or `""` for an empty spot. An empty list is not sent.
 * @property showNames Whether display names are drawn into the video; the API's default is
 *                     `true`. Names in spots narrower than 250 pixels are shortened to initials.
 * @property voiceActivation Whether participants outside the layout are moved into it when they
 *                           speak, replacing an inactive one if no spot is free; the API's default
 *                           is `false`.
 * @property audioInsert Where the audio activity of participants is shown; the API's default is
 *                       [AudioInsert.AUDIO_ONLY].
 * @property audioInsertPosition Where the audio insert is drawn, in pixels of the stream.
 */
public data class Layout(
    val mode: LayoutMode = LayoutMode.AUTO,
    val name: String? = null,
    val map: List<MeetingOptions.LayoutMapEntry>? = null,
    val users: List<String>? = null,
    val showNames: Boolean? = null,
    val voiceActivation: Boolean? = null,
    val audioInsert: AudioInsert? = null,
    val audioInsertPosition: AudioInsertPosition? = null,
)

public enum class LayoutMode(internal val apiValue: String) {
    AUTO("auto"),
    CUSTOM("custom");

    internal companion object {
        fun fromApiValue(value: String?): LayoutMode? = entries.firstOrNull { it.apiValue == value }
    }
}

/**
 * How a video or an image is fitted into its spot.
 *
 * Used for a spot of a [Layout.map], where the API's default is [COVER], and for an image
 * source, see [ImageSource.objectFit] and `EyesonMeeting.setImageSource`/`uploadImageSource`,
 * where it is [AUTO]. A fitting set for a spot of the layout wins over the image source's own.
 */
public enum class LayoutFitting(internal val apiValue: String) {
    /** Fills the spot and crops what doesn't fit. */
    COVER("cover"),

    /** Shows the whole video or image and leaves the rest of the spot empty. */
    CONTAIN("contain"),

    /**
     * [COVER] or [CONTAIN], depending on the aspect ratio of the video or image. Suits portrait
     * videos.
     */
    AUTO("auto");

    internal companion object {
        fun fromApiValue(value: String?): LayoutFitting? = entries.firstOrNull { it.apiValue == value }
    }
}

public enum class AudioInsert(internal val apiValue: String) {
    /** For every participant. */
    ENABLED("enabled"),

    /** For no participant. */
    DISABLED("disabled"),

    /** Only for participants who are not in the video. */
    AUDIO_ONLY("audio_only"),
}

public data class AudioInsertPosition(val x: Int, val y: Int)
