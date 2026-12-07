package com.eyeson.sdk.model.local.api

/**
 * An image shown in the meeting's video as a spot of its own, added with
 * `EyesonMeeting.setImageSource` or `EyesonMeeting.uploadImageSource` by any participant, or
 * through the eyeson API.
 *
 * @property imageSourceId The ID that updates or removes the image source and puts it into a spot
 *                         of [Layout.users]; `null` if eyeson reported none.
 * @property name The name drawn into its spot; `null` for none.
 * @property url The URL eyeson loads the image from; `null` if eyeson reported none.
 * @property contentType The image's MIME type, e.g. `image/png`; `null` if eyeson reported none.
 * @property objectFit How the image is fitted into its spot when the layout doesn't set a fitting
 *                     for that spot; `null` if eyeson reported none or one this SDK doesn't know.
 * @property refreshIntervalSeconds How often eyeson reloads the image from [url], in seconds; `0`
 *                                  if it doesn't.
 */
public data class ImageSource(
    val imageSourceId: String?,
    val name: String?,
    val url: String?,
    val contentType: String?,
    val objectFit: LayoutFitting?,
    val refreshIntervalSeconds: Int,
)
