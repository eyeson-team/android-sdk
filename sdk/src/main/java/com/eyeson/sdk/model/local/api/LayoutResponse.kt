package com.eyeson.sdk.model.local.api

/**
 * The API's answer to `EyesonMeeting.setLayout`.
 */
public enum class LayoutResponse(public val responseCode: Int) {
    /**
     * There was no meeting, the request got no response, e.g. because of a network failure, or
     * the response had a status code not listed here.
     */
    UNSPECIFIED(-7),
    OK(200),
    BAD_REQUEST(400),
    NOT_FOUND(404),
    METHOD_NOT_ALLOWED(405),
    GONE(410),
    ERROR(500);

    public companion object {
        private val mapping = entries.associateBy(LayoutResponse::responseCode)
        public fun fromResponseCode(code: Int): LayoutResponse = mapping[code] ?: UNSPECIFIED
        public fun isSuccessful(code: Int): Boolean {
            return code == OK.responseCode
        }
    }

    public fun isSuccessful(): Boolean {
        return LayoutResponse.isSuccessful(responseCode)
    }
}
