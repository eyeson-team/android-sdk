package com.eyeson.sdk.events

/**
 * The API's answer to `EyesonMeeting.setVideoAsPresentation` and `EyesonMeeting.stopPresentation`.
 */
public enum class PresentationResponse(public val responseCode: Int) {
    /** No meeting, no response (e.g. a network failure), or a status code not listed here. */
    UNSPECIFIED(-7),
    OK(200),
    CREATED(201),
    BAD_REQUEST(400),
    NOT_FOUND(404),
    CONFLICT(409),
    GONE(410),
    ERROR(500);

    public companion object {
        private val mapping = entries.associateBy(PresentationResponse::responseCode)
        public fun fromResponseCode(code: Int): PresentationResponse = mapping[code] ?: UNSPECIFIED
        public fun isSuccessful(code: Int): Boolean {
            return code == OK.responseCode || code == CREATED.responseCode
        }
    }

    public fun isSuccessful(): Boolean {
        return PresentationResponse.isSuccessful(responseCode)
    }
}
