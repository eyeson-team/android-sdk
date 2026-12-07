package com.eyeson.sdk.model.local.api

/**
 * The format of an image uploaded with `EyesonMeeting.uploadImageSource`. These are the formats
 * eyeson supports, except for JPEGs in the CMYK color space and animated WEBPs. PNG, JPEG and
 * WEBP images must be 2 to 6144 pixels wide and high. eyeson rejects other images with an error.
 *
 * @property mimeType The format's MIME type, sent as the content type of the upload.
 */
public enum class ImageSourceFormat(public val mimeType: String, internal val fileExtension: String) {
    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    WEBP("image/webp", "webp"),
    SVG("image/svg+xml", "svg");

    public companion object {
        /**
         * The format of a MIME type, e.g. the one `ContentResolver.getType` reports for a picked
         * file. Also accepts the non-standard `image/jpg`.
         *
         * @return The format, or `null` if [mimeType] is `null` or not one eyeson supports.
         */
        public fun fromMimeType(mimeType: String?): ImageSourceFormat? {
            val type = mimeType?.substringBefore(';')?.trim()?.lowercase() ?: return null
            if (type == "image/jpg") {
                return JPEG
            }
            return entries.firstOrNull { it.mimeType == type }
        }
    }
}
