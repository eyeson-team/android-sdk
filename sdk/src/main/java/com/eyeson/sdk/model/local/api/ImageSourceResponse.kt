package com.eyeson.sdk.model.local.api

/**
 * The API's answer to `EyesonMeeting.setImageSource`, `EyesonMeeting.uploadImageSource` and
 * `EyesonMeeting.removeImageSource`.
 */
public enum class ImageSourceResponse(public val responseCode: Int) {
    /**
     * There was no meeting, the request got no response, e.g. because of a network failure, or
     * the response had a status code not listed here.
     */
    UNSPECIFIED(-7),
    OK(200),
    CREATED(201),
    BAD_REQUEST(400),
    NOT_FOUND(404),
    GONE(410),

    /** The image is not in a format eyeson supports, see [ImageSourceFormat]. */
    UNSUPPORTED_MEDIA_TYPE(415),
    ERROR(500);

    public companion object {
        private val mapping = entries.associateBy(ImageSourceResponse::responseCode)
        public fun fromResponseCode(code: Int): ImageSourceResponse = mapping[code] ?: UNSPECIFIED
        public fun isSuccessful(code: Int): Boolean {
            return code == OK.responseCode || code == CREATED.responseCode
        }
    }

    public fun isSuccessful(): Boolean {
        return ImageSourceResponse.isSuccessful(responseCode)
    }
}
