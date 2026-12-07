package com.eyeson.sdk.network

import com.eyeson.sdk.di.NetworkModule
import com.eyeson.sdk.exceptions.internal.FaultyInfoException
import com.eyeson.sdk.model.api.MeetingDto
import com.eyeson.sdk.model.api.toLocal
import com.eyeson.sdk.model.local.api.ImageSourceFormat
import com.eyeson.sdk.model.local.api.Layout
import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.PermalinkMeetingInfo
import com.eyeson.sdk.model.local.api.UserWithSignaling
import com.eyeson.sdk.utils.Logger
import kotlinx.coroutines.CancellationException

internal class RestCommunicator(
    private val apiUrl: String,
    restClientFactory: (apiUrl: String) -> EyesonRestClient = NetworkModule::restClient,
) {
    // Lazy, so that an invalid apiUrl throws inside the requests below.
    private val restClient by lazy { restClientFactory(apiUrl) }

    suspend fun getMeetingInfo(accessKey: String): MeetingDto =
        restClient.getMeetingInfo(accessKey).bodyOrThrow()

    suspend fun getMeetingInfoAsGuest(
        guestToken: String,
        name: String,
        id: String?,
        avatar: String?,
    ): MeetingDto =
        restClient.joinMeetingAsGuest(guestToken, name, id, avatar).bodyOrThrow()

    suspend fun startPermalinkMeeting(userToken: String): MeetingDto =
        restClient.startPermalinkMeeting(userToken).bodyOrThrow()

    suspend fun getPermalinkMeetingInfo(token: String): PermalinkMeetingInfo? =
        responseOrNull("Permalink meeting info") {
            restClient.getPermalinkMeetingInfo(token)
        }?.body?.toLocal()

    suspend fun getUserInfo(accessKey: String, userId: String): UserWithSignaling? {
        val user = responseOrNull("User info lookup for $userId") {
            restClient.getUserInfo(accessKey, userId)
        }?.body?.toLocal() ?: return null
        return UserWithSignaling(user, userId)
    }

    suspend fun sendChatMessage(accessKey: String, message: String): Int? =
        responseOrNull("Chat message") {
            restClient.sendChatMessage(accessKey, message)
        }?.code

    suspend fun sendCustomMessage(accessKey: String, content: String): Int? =
        responseOrNull("Custom message") {
            restClient.sendCustomMessage(accessKey, content)
        }?.code

    suspend fun videoPlayback(
        accessKey: String,
        url: String,
        name: String?,
        playId: String?,
        replacementId: String?,
        audio: Boolean,
        loopCount: Int,
    ): Int? =
        responseOrNull("Video playback start") {
            restClient.videoPlayback(accessKey, url, name, playId, replacementId, audio, loopCount)
        }?.code

    suspend fun stopVideoPlayback(accessKey: String, playId: String): Int? =
        responseOrNull("Video playback stop") {
            restClient.stopVideoPlayback(accessKey, playId)
        }?.code

    suspend fun startPresentation(accessKey: String): Int? =
        responseOrNull("Presentation start") {
            restClient.startPresentation(accessKey)
        }?.code

    suspend fun stopPresentation(accessKey: String): Int? =
        responseOrNull("Presentation stop") {
            restClient.stopPresentation(accessKey)
        }?.code

    suspend fun setLayout(accessKey: String, layout: Layout): Int? =
        responseOrNull("Layout") {
            restClient.setLayout(accessKey, layout)
        }?.code

    suspend fun setImageSource(
        accessKey: String,
        url: String,
        imageSourceId: String?,
        name: String?,
        objectFit: LayoutFitting?,
        refreshIntervalSeconds: Int,
    ): Int? =
        responseOrNull("Image source") {
            restClient.setImageSource(accessKey, url, imageSourceId, name, objectFit, refreshIntervalSeconds)
        }?.code

    suspend fun uploadImageSource(
        accessKey: String,
        image: ByteArray,
        format: ImageSourceFormat,
        imageSourceId: String?,
        name: String?,
        objectFit: LayoutFitting?,
    ): Int? =
        responseOrNull("Image source upload") {
            restClient.uploadImageSource(accessKey, image, format, imageSourceId, name, objectFit)
        }?.code

    suspend fun removeImageSource(accessKey: String, imageSourceId: String): Int? =
        responseOrNull("Image source removal") {
            restClient.removeImageSource(accessKey, imageSourceId)
        }?.code

    private fun <T> RestResponse<T>.bodyOrThrow(): T = body ?: throw FaultyInfoException(code)

    // Most callers launch without an exception handler, where a throw would crash the host app.
    // An error status is a response and is returned as is.
    private inline fun <T> responseOrNull(
        description: String,
        request: () -> RestResponse<T>,
    ): RestResponse<T>? {
        return try {
            request()
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            }
            Logger.w("$description failed: $e")
            null
        }
    }
}

