package com.eyeson.sdk

import android.Manifest
import android.app.Application
import android.app.Notification
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import androidx.annotation.FloatRange
import androidx.annotation.IntRange
import com.eyeson.sdk.callLogic.CallLogic
import com.eyeson.sdk.events.AudioMutedBy
import com.eyeson.sdk.events.BroadcastUpdated
import com.eyeson.sdk.events.CallRejectionReason
import com.eyeson.sdk.events.CallTerminationReason
import com.eyeson.sdk.events.CameraClosed
import com.eyeson.sdk.events.CameraDisconnected
import com.eyeson.sdk.events.CameraError
import com.eyeson.sdk.events.CameraFirstFrameAvailable
import com.eyeson.sdk.events.CameraFrozen
import com.eyeson.sdk.events.CameraOpened
import com.eyeson.sdk.events.CameraSwitchDone
import com.eyeson.sdk.events.CameraSwitchError
import com.eyeson.sdk.events.ChatMessageReceived
import com.eyeson.sdk.events.ConnectionStatisticUpdated
import com.eyeson.sdk.events.CustomMessageReceived
import com.eyeson.sdk.events.EyesonEvent
import com.eyeson.sdk.events.ImageSourcesUpdated
import com.eyeson.sdk.events.LayoutUpdated
import com.eyeson.sdk.events.MediaPlayback
import com.eyeson.sdk.events.MediaPlaybackResponse
import com.eyeson.sdk.events.MeetingJoinFailed
import com.eyeson.sdk.events.MeetingJoined
import com.eyeson.sdk.events.MeetingJoining
import com.eyeson.sdk.events.MeetingLocked
import com.eyeson.sdk.events.MeetingTerminated
import com.eyeson.sdk.events.NeededPermissions
import com.eyeson.sdk.events.OptionsUpdated
import com.eyeson.sdk.events.PresentationResponse
import com.eyeson.sdk.events.PresentationUpdated
import com.eyeson.sdk.events.RecordingUpdated
import com.eyeson.sdk.events.SnapshotUpdated
import com.eyeson.sdk.events.StreamingModeChanged
import com.eyeson.sdk.events.VoiceActivityChanged
import com.eyeson.sdk.exceptions.internal.FaultyInfoException
import com.eyeson.sdk.model.api.MeetingDto
import com.eyeson.sdk.model.local.api.ImageSourceFormat
import com.eyeson.sdk.model.local.api.ImageSourceResponse
import com.eyeson.sdk.model.local.api.Layout
import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.LayoutResponse
import com.eyeson.sdk.model.local.api.LayoutUpdate
import com.eyeson.sdk.model.local.api.MeetingInfo
import com.eyeson.sdk.model.local.api.MeetingInfoInitial
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.model.local.api.PermalinkMeetingInfo
import com.eyeson.sdk.model.local.api.Playback
import com.eyeson.sdk.model.local.api.PlaybackInitial
import com.eyeson.sdk.model.local.api.Recording
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.model.local.api.toLayoutUpdate
import com.eyeson.sdk.model.local.base.LocalBaseCommand
import com.eyeson.sdk.model.local.call.CameraClosedLocal
import com.eyeson.sdk.model.local.call.CameraDisconnectedLocal
import com.eyeson.sdk.model.local.call.CameraErrorLocal
import com.eyeson.sdk.model.local.call.CameraFirstFrameAvailableLocal
import com.eyeson.sdk.model.local.call.CameraFrozenLocal
import com.eyeson.sdk.model.local.call.CameraOpenLocal
import com.eyeson.sdk.model.local.call.CameraSwitchDoneLocal
import com.eyeson.sdk.model.local.call.CameraSwitchErrorLocal
import com.eyeson.sdk.model.local.call.ConnectionStatisticLocal
import com.eyeson.sdk.model.local.call.MeetingJoinedLocal
import com.eyeson.sdk.model.local.call.ResumeCallLocal
import com.eyeson.sdk.model.local.call.StartCallLocal
import com.eyeson.sdk.model.local.call.toLocal
import com.eyeson.sdk.model.local.datachannel.VoiceActivity
import com.eyeson.sdk.model.local.meeting.BroadcastUpdateLocal
import com.eyeson.sdk.model.local.meeting.CustomMessageLocal
import com.eyeson.sdk.model.local.meeting.ImageSourceUpdateLocal
import com.eyeson.sdk.model.local.meeting.MeetingLockedLocal
import com.eyeson.sdk.model.local.meeting.MuteLocalAudioLocal
import com.eyeson.sdk.model.local.meeting.OptionsUpdateLocal
import com.eyeson.sdk.model.local.meeting.PlaybackUpdateLocal
import com.eyeson.sdk.model.local.meeting.PresentationUpdateLocal
import com.eyeson.sdk.model.local.meeting.RecordingLocal
import com.eyeson.sdk.model.local.meeting.SnapshotUpdateLocal
import com.eyeson.sdk.model.local.meeting.toLocal
import com.eyeson.sdk.model.local.sepp.CallAccepted
import com.eyeson.sdk.model.local.sepp.CallRejected
import com.eyeson.sdk.model.local.sepp.CallResume
import com.eyeson.sdk.model.local.sepp.CallResumed
import com.eyeson.sdk.model.local.sepp.CallStart
import com.eyeson.sdk.model.local.sepp.CallTerminated
import com.eyeson.sdk.model.local.sepp.ChatIncoming
import com.eyeson.sdk.model.local.sepp.MemberListUpdate
import com.eyeson.sdk.model.local.sepp.RecordingStatusUpdate
import com.eyeson.sdk.model.local.sepp.SdpUpdate
import com.eyeson.sdk.model.local.sepp.SourceUpdate
import com.eyeson.sdk.model.local.ws.ReconnectSignaling
import com.eyeson.sdk.model.local.ws.WsClosed
import com.eyeson.sdk.model.local.ws.WsFailure
import com.eyeson.sdk.model.meeting.incoming.BroadcastUpdateDto
import com.eyeson.sdk.model.meeting.incoming.SnapshotUpdateDto
import com.eyeson.sdk.network.RestCommunicator
import com.eyeson.sdk.network.WebSocketCommunicator
import com.eyeson.sdk.options.AudioOptions
import com.eyeson.sdk.options.MediaOptions
import com.eyeson.sdk.options.ScreenShareOptions
import com.eyeson.sdk.options.SdkOptions
import com.eyeson.sdk.options.VideoOptions
import com.eyeson.sdk.options.VideoResolution
import com.eyeson.sdk.participants.Participants
import com.eyeson.sdk.utils.Logger
import com.eyeson.sdk.utils.collectIn
import com.eyeson.sdk.webrtc.EyesonEglBase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.SessionDescription
import org.webrtc.VideoSink
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The main class for interacting with the eyeson.com meeting service.
 *
 * This class provides methods to join, manage, and leave eyeson meetings, as well as
 * interact with meeting participants and the meeting environment.
 *
 * An instance can be reused: after [leave] the same instance can [join] another meeting. [leave]
 * releases everything a meeting holds, so an instance that is no longer needed just has to be
 * dereferenced.
 *
 * One instance holds at most one meeting at a time. Joining while a meeting is running or being
 * joined does nothing and returns [JoinResult.AlreadyJoined]; the running meeting is never
 * disturbed by it.
 *
 * @param application The Android Application instance. Used for context and resource access.
 * @param audioOptions Audio parameters used for every meeting joined with this instance.
 * @param videoOptions Video parameters for the local stream. Can be changed while in a meeting
 *                     with [updateVideoOptions] and persists across joins.
 * @param screenShareOptions Video parameters for screen sharing. Can be changed while in a
 *                           meeting with [updateScreenShareOptions] and persists across joins.
 * @param sdkOptions Setup of the SDK itself, such as the API endpoint or an EGL context to
 *                   own the share group. See [SdkOptions].
 */
public class EyesonMeeting(
    private val application: Application,
    private var audioOptions: AudioOptions = AudioOptions(),
    private var videoOptions: VideoOptions = VideoOptions(),
    private var screenShareOptions: ScreenShareOptions = ScreenShareOptions(),
    private var sdkOptions: SdkOptions = SdkOptions(),
) {
    private val _events = MutableSharedFlow<EyesonEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * Hot flow of all meeting events.
     *
     * Nothing is replayed: a collector only receives what is emitted while it is subscribed.
     * Subscribe before [join] is called, otherwise the events of the joining phase
     * ([MeetingJoining], [MeetingJoinFailed]) are missed. A collector that re-subscribes, e.g. one
     * driven by `repeatOnLifecycle`, therefore never sees an event a second time.
     *
     * A join that never began is not an event either: whether [join], [joinAsGuest] and
     * [connectPermalink] began one is their [JoinResult] return value.
     *
     * No event is delivered between [leave] and the next [join].
     */
    public val events: SharedFlow<EyesonEvent> = _events.asSharedFlow()

    private val eyesonMeetingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Guards setting up and tearing down a meeting's connections, see leave().
    private val sessionLock = Any()

    @Volatile
    private var webSocketCommunicator: WebSocketCommunicator? = null
    private val restCommunicator by lazy { RestCommunicator(sdkOptions.apiUrl) }

    @Volatile
    private var callLogic: CallLogic? = null

    @Volatile
    private var meeting: MeetingDto? = null
    private val joined = AtomicBoolean(false)
    private val eventsEnabled = AtomicBoolean(true)
    private var audioOnStart = true
    private var videoOnStart = true
    private var mediaOptions: MediaOptions? = null

    // Reads meeting on each lookup, as ReconnectSignaling replaces it.
    private val participants = Participants(
        scope = eyesonMeetingScope,
        lookup = { signalingId ->
            meeting?.accessKey?.let { restCommunicator.getUserInfo(it, signalingId)?.user }
        },
        emit = ::emitEyesonEvent,
    )

    // The layout last announced with LayoutUpdated, so that options updates which leave it as it
    // is. Don't announce it again.
    private var layoutUpdate: LayoutUpdate? = null

    init {
        sdkOptions.eglBase?.let { EyesonEglBase.provide(it) }
    }

    /**
     * Changes the video parameters of the camera stream.
     *
     * Can be called at any time, in or out of a meeting, and the new values persist across
     * [leave] and [join]. In a running meeting the capture format is only reconfigured if a value
     * differs from the current one. Has no effect on a meeting that does not send video, see
     * [MediaOptions.sendVideo].
     *
     * @param videoResolution Capture resolution of the camera.
     * @param videoFps Capture frame rate of the camera.
     * @param videoMaxBitrate Upper limit of the encoded video in kbps. Only applies while the
     *                        camera is the active source, see [updateScreenShareOptions].
     * @param scaleResolutionDownBy Divides the encoded resolution on top of [videoResolution]:
     *                              640x360 scaled by `2.0` is encoded as 320x180. Only applies
     *                              while the camera is the active source.
     */
    public fun updateVideoOptions(
        videoResolution: VideoResolution = videoOptions.videoResolution,
        @IntRange(from = 0, to = 30) videoFps: Int = videoOptions.videoFps,
        @IntRange(from = 0, to = 2000) videoMaxBitrate: Int = videoOptions.videoMaxBitrate,
        @FloatRange(
            from = 1.0,
            to = 16.0
        ) scaleResolutionDownBy: Double = videoOptions.scaleResolutionDownBy,
    ) {
        videoOptions = videoOptions.copy(
            videoResolution = videoResolution,
            videoFps = videoFps,
            videoMaxBitrate = videoMaxBitrate,
            scaleResolutionDownBy = scaleResolutionDownBy
        )
        callLogic?.videoOptions = videoOptions
    }


    /**
     * Changes the video parameters of screen sharing.
     *
     * Works like [updateVideoOptions], for the screen instead of the camera. Camera and screen
     * share use one video sender, so only the bitrate and scale factor of the active source are
     * in effect. The new values persist across [leave] and [join]; a running screen share is only
     * reconfigured if a value differs from the current one.
     *
     * @param screenShareFps Capture frame rate of the screen.
     * @param screenShareResolution Capture resolution of the screen.
     * @param scaleResolutionDownBy Divides the encoded resolution on top of
     *                              [screenShareResolution].
     * @param videoMaxBitrate Upper limit of the encoded screen share in kbps.
     */
    public fun updateScreenShareOptions(
        @IntRange(from = 0, to = 30) screenShareFps: Int = screenShareOptions.screenShareFps,
        screenShareResolution: VideoResolution = screenShareOptions.screenShareResolution,
        @FloatRange(
            from = 1.0,
            to = 16.0
        ) scaleResolutionDownBy: Double = screenShareOptions.scaleResolutionDownBy,
        @IntRange(from = 0, to = 2000) videoMaxBitrate: Int = screenShareOptions.videoMaxBitrate,
    ) {
        screenShareOptions = screenShareOptions.copy(
            screenShareFps = screenShareFps,
            screenShareResolution = screenShareResolution,
            scaleResolutionDownBy = scaleResolutionDownBy,
            videoMaxBitrate = videoMaxBitrate
        )
        callLogic?.screenShareOptions = screenShareOptions
    }

    /**
     * What the SDK needs to capture the screen.
     *
     * Capturing runs in the SDK's `ScreenCapturerService`, a foreground service that shows
     * [notification] for as long as the screen is shared.
     *
     * @property mediaProjectionPermissionResultData The result `Intent` of the
     *           `MediaProjectionManager.createScreenCaptureIntent()` request the user accepted.
     * @property notificationId ID the foreground service posts [notification] under.
     * @property notification Shown while the screen is shared. Its channel has to exist already.
     */
    public data class ScreenShareInfo(
        val mediaProjectionPermissionResultData: Intent,
        val notificationId: Int,
        val notification: Notification,
    )

    /**
     * The outcome of a [join], [joinAsGuest] or [connectPermalink] call.
     *
     * It only says whether the meeting is being joined. Everything after that — [MeetingJoining],
     * [MeetingJoined], [MeetingJoinFailed] — is delivered on [events].
     */
    public sealed interface JoinResult {

        /**
         * The meeting is being joined. The outcome arrives on [events]: [MeetingJoining] followed
         * by [MeetingJoined], or [MeetingJoinFailed] or [MeetingTerminated] if the join ends
         * before that, see [MeetingJoining].
         */
        public data object Joining : JoinResult

        /**
         * Nothing happened because runtime permissions are missing. Request them
         * (`permissions.map { it.permissions }`) and call the join again.
         *
         * @property permissions The runtime permissions that are still missing. Never empty.
         */
        public data class MissingPermissions(
            val permissions: List<NeededPermissions>,
        ) : JoinResult

        /**
         * Nothing happened because this instance is already in a meeting or in the middle of
         * joining one. The running meeting is untouched and no event is emitted for this call.
         *
         * To join a different meeting, either call [leave] on this instance first or use a
         * separate [EyesonMeeting] — the limit is one meeting per instance, not one per app.
         * An instance whose meeting has ended needs neither: the SDK leaves on its own after
         * [MeetingJoinFailed] and [MeetingTerminated], so it can join again right away.
         */
        public data object AlreadyJoined : JoinResult
    }

    /** The outcome of a [startScreenShare] call. */
    public sealed interface ScreenShareResult {

        /**
         * The screen is captured instead of the camera; [isScreenShareActive] was `true` when this
         * was returned.
         *
         * @property presentationResponse The API's answer to presenting the screen, see
         *                                [setVideoAsPresentation]; `null` without
         *                                `asPresentation`.
         */
        public data class Started(
            val presentationResponse: PresentationResponse?,
        ) : ScreenShareResult

        /**
         * This call started nothing and requested no presentation: no call, no video (see
         * [MediaOptions.sendVideo]), another share running or starting, the screen capture
         * service failed, or the share ended before capturing (e.g. [stopScreenShare], [leave] or
         * the meeting ending). An earlier share may still run; see [isScreenShareActive].
         */
        public data object NotStarted : ScreenShareResult
    }

    /**
     * Joins the meeting identified by [accessKey].
     *
     * Checks the runtime permissions first: `RECORD_AUDIO` if [MediaOptions.sendAudio] is set,
     * `CAMERA` if [MediaOptions.sendVideo] is set. Then returns right away; the meeting is fetched
     * and joined in the background and its progress arrives on [events], so collect [events]
     * before calling this.
     *
     * @param accessKey The access key of the meeting, as returned by the eyeson API when the room
     *                  is created.
     * @param frontCamera `true` to start with the front camera, `false` with the back camera.
     *                    Ignored if [MediaOptions.sendVideo] is `false`.
     * @param local Receives the local camera or screen video. Can be changed later with
     *              [setLocalVideoTarget]; `null` to not render it.
     * @param remote Receives the meeting's video. Can be changed later with
     *               [setRemoteVideoTarget]; `null` to not render it.
     * @param microphoneEnabledOnStart `true` to join with the microphone on. Always `false` if
     *                                 [MediaOptions.sendAudio] is `false`.
     * @param videoEnabledOnStart `true` to join with the video on. Always `false` if
     *                            [MediaOptions.sendVideo] is `false`.
     * @param mediaOptions Which media is sent and received. Fixed for the whole meeting, see
     *                     [getMediaOptions]. A direction that is not sent needs no permission.
     * @param screenShareInfo Joins with the screen shared instead of the camera; `null` to start
     *                        with the camera. Ignored if [MediaOptions.sendVideo] is `false`.
     *
     * @return [JoinResult.Joining] if the meeting is being joined. [JoinResult.MissingPermissions]
     *         or [JoinResult.AlreadyJoined] if nothing happened: no meeting was touched and no
     *         event is emitted.
     */
    public fun join(
        accessKey: String,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        microphoneEnabledOnStart: Boolean = true,
        videoEnabledOnStart: Boolean = true,
        mediaOptions: MediaOptions = MediaOptions(),
        screenShareInfo: ScreenShareInfo? = null,
    ): JoinResult {
        return joinMeeting(
            { restCommunicator.getMeetingInfo(accessKey) },
            frontCamera,
            local,
            remote,
            microphoneEnabledOnStart,
            videoEnabledOnStart,
            mediaOptions,
            screenShareInfo
        )
    }

    /**
     * Joins a meeting as a guest, with a guest token instead of an access key.
     *
     * Behaves like [join] in every other respect.
     *
     * @param guestToken The guest token of the meeting: [MeetingInfo.guestToken] of a running
     *                   meeting, or [PermalinkMeetingInfo.guestToken] of a permalink.
     * @param name Display name of the guest, shown to the other participants.
     * @param id Your own identifier for the guest; `null` to let eyeson assign one.
     * @param avatar URL of an avatar image; `null` for none.
     * @param frontCamera `true` to start with the front camera, `false` with the back camera.
     *                    Ignored if [MediaOptions.sendVideo] is `false`.
     * @param local Receives the local camera or screen video. Can be changed later with
     *              [setLocalVideoTarget]; `null` to not render it.
     * @param remote Receives the meeting's video. Can be changed later with
     *               [setRemoteVideoTarget]; `null` to not render it.
     * @param microphoneEnabledOnStart `true` to join with the microphone on. Always `false` if
     *                                 [MediaOptions.sendAudio] is `false`.
     * @param videoEnabledOnStart `true` to join with the video on. Always `false` if
     *                            [MediaOptions.sendVideo] is `false`.
     * @param mediaOptions Which media is sent and received. Fixed for the whole meeting, see
     *                     [getMediaOptions]. A direction that is not sent needs no permission.
     * @param screenShareInfo Joins with the screen shared instead of the camera; `null` to start
     *                        with the camera. Ignored if [MediaOptions.sendVideo] is `false`.
     *
     * @return [JoinResult.Joining] if the meeting is being joined. [JoinResult.MissingPermissions]
     *         or [JoinResult.AlreadyJoined] if nothing happened: no meeting was touched and no
     *         event is emitted.
     */
    public fun joinAsGuest(
        guestToken: String,
        name: String,
        id: String?,
        avatar: String?,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        microphoneEnabledOnStart: Boolean = true,
        videoEnabledOnStart: Boolean = true,
        mediaOptions: MediaOptions = MediaOptions(),
        screenShareInfo: ScreenShareInfo? = null,
    ): JoinResult {
        return joinMeeting(
            {
                restCommunicator.getMeetingInfoAsGuest(
                    guestToken,
                    name,
                    id,
                    avatar
                )
            },
            frontCamera,
            local,
            remote,
            microphoneEnabledOnStart,
            videoEnabledOnStart,
            mediaOptions,
            screenShareInfo
        )
    }

    /**
     * Joins the meeting of a permalink, starting it if it isn't running yet.
     *
     * Behaves like [join] in every other respect.
     *
     * @param userToken The user token of a permalink user, as returned by the eyeson permalink API.
     * @param frontCamera `true` to start with the front camera, `false` with the back camera.
     *                    Ignored if [MediaOptions.sendVideo] is `false`.
     * @param local Receives the local camera or screen video. Can be changed later with
     *              [setLocalVideoTarget]; `null` to not render it.
     * @param remote Receives the meeting's video. Can be changed later with
     *               [setRemoteVideoTarget]; `null` to not render it.
     * @param microphoneEnabledOnStart `true` to join with the microphone on. Always `false` if
     *                                 [MediaOptions.sendAudio] is `false`.
     * @param videoEnabledOnStart `true` to join with the video on. Always `false` if
     *                            [MediaOptions.sendVideo] is `false`.
     * @param mediaOptions Which media is sent and received. Fixed for the whole meeting, see
     *                     [getMediaOptions]. A direction that is not sent needs no permission.
     * @param screenShareInfo Joins with the screen shared instead of the camera; `null` to start
     *                        with the camera. Ignored if [MediaOptions.sendVideo] is `false`.
     *
     * @return [JoinResult.Joining] if the meeting is being joined. [JoinResult.MissingPermissions]
     *         or [JoinResult.AlreadyJoined] if nothing happened: no meeting was touched and no
     *         event is emitted.
     */
    public fun connectPermalink(
        userToken: String,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        microphoneEnabledOnStart: Boolean = true,
        videoEnabledOnStart: Boolean = true,
        mediaOptions: MediaOptions = MediaOptions(),
        screenShareInfo: ScreenShareInfo? = null,
    ): JoinResult {
        return joinMeeting(
            { restCommunicator.startPermalinkMeeting(userToken) },
            frontCamera,
            local,
            remote,
            microphoneEnabledOnStart,
            videoEnabledOnStart,
            mediaOptions,
            screenShareInfo
        )
    }

    /**
     * Fetches the details of a permalink without joining it, e.g. to show the room name before
     * joining or to get its guest token for [joinAsGuest].
     *
     * Needs no meeting and doesn't affect one.
     *
     * @param token The permalink token.
     * @return The permalink's details, or `null` if the request failed or the token is unknown.
     */
    public suspend fun getPermalinkMeetingInfo(token: String): PermalinkMeetingInfo? {
        return restCommunicator.getPermalinkMeetingInfo(token)
    }

    private fun joinMeeting(
        meetingInfoRequest: suspend () -> MeetingDto,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        microphoneEnabledOnStart: Boolean = true,
        videoEnabledOnStart: Boolean = true,
        mediaOptions: MediaOptions,
        screenShareInfo: ScreenShareInfo?,
    ): JoinResult {
        if (!joined.compareAndSet(false, true)) {
            return JoinResult.AlreadyJoined
        }

        val neededPermissions = checkForNeededPermissions(mediaOptions)
        if (neededPermissions.isNotEmpty()) {
            joined.set(false)
            return JoinResult.MissingPermissions(neededPermissions)
        }

        eventsEnabled.set(true)

        this.mediaOptions = mediaOptions
        audioOnStart = microphoneEnabledOnStart && mediaOptions.sendAudio
        videoOnStart = videoEnabledOnStart && mediaOptions.sendVideo

        val effectiveScreenShareInfo = if (!mediaOptions.sendVideo) {
            if (screenShareInfo != null) {
                Logger.w("Screen share on start is ignored in a meeting that does not send video")
            }
            null
        } else {
            screenShareInfo
        }

        eyesonMeetingScope.launch {
            participants.reset()
            layoutUpdate = null

            val meetingInfo = try {
                meetingInfoRequest()
            } catch (e: Exception) {
                when (e) {
                    is CancellationException -> {
                        throw e
                    }

                    is FaultyInfoException -> {
                        leaveAndEmit(MeetingJoinFailed(CallRejectionReason.fromRejectCode(e.code)))
                        return@launch
                    }

                    else -> {
                        leaveAndEmit(MeetingJoinFailed(CallRejectionReason.ERROR))
                        return@launch
                    }
                }
            }
            val meetingInfoInitial = MeetingInfoInitial(
                accessKey = meetingInfo.accessKey,
                id = meetingInfo.room.id,
                name = meetingInfo.room.name,
                startedAt = meetingInfo.room.startedAt,
                user = meetingInfo.user.toLocal(Date()),
                locked = meetingInfo.locked,
                guestToken = meetingInfo.room.guestToken,
                guestLink = meetingInfo.links.guestJoin,
                activeRecording = meetingInfo.recording?.toLocal(),
                activeBroadcasts = BroadcastUpdateDto("", meetingInfo.broadcasts).toLocal()
                    .toLocal(),
                snapshots = SnapshotUpdateDto("", meetingInfo.snapshots).toLocal().toLocal(),
                meetingOptions = meetingInfo.options.toLocal(),
                playbacks = meetingInfo.playbacks.map {
                    PlaybackInitial(
                        url = it.url,
                        name = it.name,
                        playId = it.playId,
                        replacementId = it.replacementId,
                        audio = it.audio ?: false,
                        loopCount = it.loopCount ?: 0
                    )
                },
                imageSources = meetingInfo.imageSources.map { it.toLocal() }
            )

            // Nothing suspends between the request and here, so a leave() in the meantime has
            // cancelled this coroutine without stopping it. Checking under the lock leave() holds
            // keeps a meeting that was already left from being connected to after all.
            synchronized(sessionLock) {
                if (!isActive) {
                    return@launch
                }
                meeting = meetingInfo

                emitEyesonEvent(MeetingJoining(meetingInfoInitial))
                emitLayoutUpdatedIfChanged(meetingInfoInitial.meetingOptions)

                webSocketCommunicator = WebSocketCommunicator(meetingInfo).apply {
                    connect()

                    events.collectIn(eyesonMeetingScope) { command ->
                        handleWebSocketEvents(
                            command,
                            frontCamera,
                            local,
                            remote,
                            mediaOptions,
                            effectiveScreenShareInfo
                        )
                    }
                }
            }
        }

        return JoinResult.Joining
    }


    /**
     * Replaces the camera with the screen.
     *
     * Suspends until the screen feeds the local video; [isScreenShareActive] is then `true` and
     * [stopScreenShare] switches back. The service connects on the main thread, so don't block it
     * while waiting (e.g. `runBlocking`). One share at a time: while one runs or starts, this
     * returns [ScreenShareResult.NotStarted]. With [asPresentation], it also waits for the API's
     * answer to the presentation request.
     *
     * Cancelling the caller undoes nothing:
     * - before capturing starts, the share still starts but no presentation is requested;
     *   see [isScreenShareActive];
     * - during the presentation request, the screen is shared and the presentation may still
     *   start; see [PresentationUpdated].
     *
     * @param screenShareInfo Permission result and notification for the capture, see
     *                        [ScreenShareInfo].
     * @param asPresentation `true` to also present the screen once capturing has started, as
     *                       [setVideoAsPresentation] does; everyone, this app included, gets
     *                       [PresentationUpdated].
     * @return [ScreenShareResult.Started] once the screen is shared, with the presentation
     *         answer if [asPresentation]; otherwise [ScreenShareResult.NotStarted].
     */
    public suspend fun startScreenShare(
        screenShareInfo: ScreenShareInfo,
        asPresentation: Boolean,
    ): ScreenShareResult {
        val started = callLogic?.startScreenShare(
            mediaProjectionPermissionResultData = screenShareInfo.mediaProjectionPermissionResultData,
            notificationId = screenShareInfo.notificationId,
            notification = screenShareInfo.notification,
        ) ?: false
        if (!started) {
            return ScreenShareResult.NotStarted
        }

        val presentationResponse = if (asPresentation) setVideoAsPresentation() else null
        return ScreenShareResult.Started(presentationResponse)
    }

    /**
     * Ends screen sharing and switches back to the camera that was active before.
     *
     * Does not end a presentation started with the screen share; call [stopPresentation] for
     * that. Does nothing if no call is running or the meeting does not send video.
     *
     * @param resumeLocalVideo `true` to send the camera video right away, `false` to leave the
     *                         local video off until [setVideoEnabled] is called.
     */
    public fun stopScreenShare(resumeLocalVideo: Boolean) {
        callLogic?.stopScreenShare(resumeLocalVideo)
    }

    /**
     * Whether the screen is currently shared, see [startScreenShare].
     *
     * @return `true` while the screen is captured, `false` otherwise or if no call is running.
     */
    public fun isScreenShareActive(): Boolean {
        return callLogic?.isScreenShareActive() ?: false
    }

    /**
     * Makes the local video the meeting's presentation, shown to every participant in the
     * presentation layout.
     *
     * Suspends until the API has answered. Everyone, this app included, gets
     * [PresentationUpdated]. To present the screen, use [startScreenShare] with `asPresentation`.
     *
     * @return The API's answer, e.g. [PresentationResponse.CONFLICT] while another presentation
     *         runs; [PresentationResponse.UNSPECIFIED] without a meeting or response.
     */
    public suspend fun setVideoAsPresentation(): PresentationResponse {
        val accessKey = meeting?.accessKey ?: return PresentationResponse.UNSPECIFIED
        return restCommunicator.startPresentation(accessKey).toPresentationResponse()
    }

    /**
     * Ends the meeting's presentation, no matter which participant started it.
     *
     * Suspends until the API has answered. Everyone, this app included, gets
     * [PresentationUpdated].
     *
     * @return The API's answer; [PresentationResponse.UNSPECIFIED] without a meeting or response.
     */
    public suspend fun stopPresentation(): PresentationResponse {
        val accessKey = meeting?.accessKey ?: return PresentationResponse.UNSPECIFIED
        return restCommunicator.stopPresentation(accessKey).toPresentationResponse()
    }

    /**
     * Changes the layout of the meeting's video stream for all participants.
     *
     * Suspends until the API has answered. A layout that was set reaches every participant,
     * including this one, as [LayoutUpdated] and as part of [OptionsUpdated].
     * [com.eyeson.sdk.model.local.api.MeetingOptions.layoutAvailable] tells whether the meeting
     * allows layout changes.
     *
     * @param layout The layout to apply.
     * @return The API's answer. [LayoutResponse.UNSPECIFIED] if there is no meeting or the request
     *         got no response.
     */
    public suspend fun setLayout(layout: Layout): LayoutResponse {
        val accessKey = meeting?.accessKey ?: return LayoutResponse.UNSPECIFIED
        return restCommunicator.setLayout(accessKey, layout).toLayoutResponse()
    }

    /**
     * Shows the image at a URL in the meeting's video, in a spot of its own.
     *
     * @param url Publicly reachable URL of a PNG, JPEG, WEBP or SVG image.
     * @param imageSourceId Your own ID for the image source. If the meeting already has an image
     *                      source with this ID, that one is updated in place instead of adding
     *                      another. Needed for [removeImageSource], and puts the image into a spot
     *                      of a custom layout, see [Layout.users]. `null` adds a new image source
     *                      every time.
     * @param name Name drawn into the image's spot; `null` for none.
     * @param objectFit How the image is fitted into its spot, unless the layout sets a fitting for
     *                  that spot; `null` for the API's default, [LayoutFitting.AUTO].
     * @param refreshIntervalSeconds How often eyeson reloads the image from [url], in seconds, e.g.
     *                               for a dashboard or camera stills; `0` never reloads it.
     * @return The API's answer. [ImageSourceResponse.UNSPECIFIED] if there is no meeting or the
     *         request got no response.
     */
    public suspend fun setImageSource(
        url: String,
        imageSourceId: String?,
        name: String? = null,
        objectFit: LayoutFitting? = null,
        @IntRange(from = 0) refreshIntervalSeconds: Int = 0,
    ): ImageSourceResponse {
        val accessKey = meeting?.accessKey ?: return ImageSourceResponse.UNSPECIFIED
        return restCommunicator.setImageSource(
            accessKey,
            url,
            imageSourceId,
            name,
            objectFit,
            refreshIntervalSeconds
        ).toImageSourceResponse()
    }

    /**
     * Shows an image file in the meeting's video, in a spot of its own.
     *
     * Like [setImageSource], but uploads the image instead of having eyeson load it from a URL,
     * e.g. for a file the user picked.
     *
     * @param image The content of the image file.
     * @param format The format of [image]: PNG, JPEG, WEBP or SVG.
     *               [ImageSourceFormat.fromMimeType] finds it for a MIME type.
     * @param imageSourceId Your own ID for the image source. If the meeting already has an image
     *                      source with this ID, that one is updated in place instead of adding
     *                      another. Needed for [removeImageSource], and puts the image into a spot
     *                      of a custom layout, see [Layout.users]. `null` adds a new image source
     *                      every time.
     * @param name Name drawn into the image's spot; `null` for none.
     * @param objectFit How the image is fitted into its spot, unless the layout sets a fitting for
     *                  that spot; `null` for the API's default, [LayoutFitting.AUTO].
     * @return The API's answer. [ImageSourceResponse.UNSPECIFIED] if there is no meeting or the
     *         request got no response.
     */
    public suspend fun uploadImageSource(
        image: ByteArray,
        format: ImageSourceFormat,
        imageSourceId: String?,
        name: String? = null,
        objectFit: LayoutFitting? = null,
    ): ImageSourceResponse {
        val accessKey = meeting?.accessKey ?: return ImageSourceResponse.UNSPECIFIED
        return restCommunicator.uploadImageSource(
            accessKey,
            image,
            format,
            imageSourceId,
            name,
            objectFit
        ).toImageSourceResponse()
    }

    /**
     * Removes an image source from the meeting, no matter who added it.
     *
     * @param imageSourceId The [com.eyeson.sdk.model.local.api.ImageSource.imageSourceId] of the
     *                      image source.
     * @return The API's answer, e.g. [ImageSourceResponse.NOT_FOUND] if the meeting has no image
     *         source with this ID. [ImageSourceResponse.UNSPECIFIED] if there is no meeting or the
     *         request got no response.
     */
    public suspend fun removeImageSource(imageSourceId: String): ImageSourceResponse {
        val accessKey = meeting?.accessKey ?: return ImageSourceResponse.UNSPECIFIED
        return restCommunicator.removeImageSource(accessKey, imageSourceId).toImageSourceResponse()
    }

    private suspend fun handleWebSocketEvents(
        command: LocalBaseCommand,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        mediaOptions: MediaOptions,
        screenShareInfo: ScreenShareInfo?,
    ) {
        when (command) {
            is StartCallLocal -> {
                startCall(
                    command.meeting,
                    frontCamera,
                    local,
                    remote,
                    mediaOptions,
                    screenShareInfo,
                    currentCoroutineContext().job
                )
            }

            is ResumeCallLocal -> {
                resumeCall(command.callId)
            }

            is CallAccepted -> {
                callLogic?.setRemoteDescription(
                    command.sdp,
                    SessionDescription.Type.ANSWER
                )
                emitEyesonEvent(StreamingModeChanged(callLogic?.isSfuMode() ?: return))
            }

            is CallResumed -> {
                callLogic?.setRemoteDescription(
                    command.sdp,
                    SessionDescription.Type.OFFER
                )
                emitEyesonEvent(StreamingModeChanged(callLogic?.isSfuMode() ?: return))
            }

            is CallRejected -> {
                leaveAndEmit(MeetingJoinFailed(CallRejectionReason.fromRejectCode(command.rejectCode)))
            }

            is CallTerminated -> {
                leaveAndEmit(MeetingTerminated(CallTerminationReason.fromTerminationCode(command.terminateCode)))
            }

            is SdpUpdate -> {
                callLogic?.setRemoteDescription(
                    command.sdp,
                    SessionDescription.Type.OFFER
                )
                emitEyesonEvent(StreamingModeChanged(callLogic?.isSfuMode() ?: return))
            }

            is ChatIncoming -> {
                val user = messageSender(command.userId) ?: return
                emitEyesonEvent(
                    ChatMessageReceived(user = user, message = command.content, timestamp = command.timestamp)
                )
            }

            is CustomMessageLocal -> {
                val user = messageSender(command.userId) ?: return
                emitEyesonEvent(
                    CustomMessageReceived(user = user, message = command.content, timestamp = command.createdAt)
                )
            }

            is MuteLocalAudioLocal -> {
                // There is no microphone to mute, so there is nothing to report either.
                if (!mediaOptions.sendAudio) {
                    return
                }
                setMicrophoneEnabled(false)
                emitEyesonEvent(AudioMutedBy(command.byUser))
            }

            is MeetingLockedLocal -> {
                emitEyesonEvent(MeetingLocked(command.locked))
            }

            is PlaybackUpdateLocal -> {
                val replacedUsers = participants.resolve(command.playing.mapNotNull { it.replacementId })
                val event = command.playing.map {
                    Playback(
                        url = it.url,
                        name = it.name,
                        playId = it.playId,
                        replacedUser = it.replacementId?.let(replacedUsers::get),
                        audio = it.audio,
                        loopCount = it.loopCount
                    )
                }
                emitEyesonEvent(MediaPlayback(event))
            }

            is ImageSourceUpdateLocal -> {
                emitEyesonEvent(ImageSourcesUpdated(command.imageSources))
            }

            is BroadcastUpdateLocal -> {
                emitEyesonEvent((BroadcastUpdated(command.toLocal())))
            }

            is RecordingLocal -> {
                emitEyesonEvent(RecordingUpdated(command.toLocal()))
            }

            is SnapshotUpdateLocal -> {
                emitEyesonEvent(SnapshotUpdated(command.toLocal()))
            }

            is WsFailure -> {
                leaveAndEmit(MeetingTerminated(CallTerminationReason.ERROR))
            }

            is WsClosed -> {
                leaveAndEmit(MeetingTerminated(CallTerminationReason.OK))
            }

            is ReconnectSignaling -> {
                val accessKey = meeting?.accessKey
                if (accessKey == null) {
                    terminateCallWithError()
                    return
                }

                eyesonMeetingScope.launch {
                    val meetingInfo = try {
                        restCommunicator.getMeetingInfo(accessKey)
                    } catch (e: Exception) {
                        if (e is CancellationException) {
                            throw e
                        } else {
                            terminateCallWithError()
                            return@launch
                        }
                    }
                    meeting = meetingInfo
                    webSocketCommunicator?.reconnectToSignaling(meetingInfo)
                }
            }

            is MemberListUpdate -> {
                participants.onMemberListUpdate(command.added, command.deleted)
            }

            is SourceUpdate -> {
                val users = participants.resolve(command.participantIds)
                emitEyesonEvent(command.toVideoSourceUpdated(users))
            }

            is RecordingStatusUpdate -> {
                /**
                 * Not in use for now. Recording status is handled by
                 * @see [Recording]
                 */
                Logger.d("RecordingStatusUpdate: enabled ${command.enabled}; active ${command.active}")
            }

            is PresentationUpdateLocal -> {
                emitEyesonEvent(PresentationUpdated(command.toLocal()))
            }

            is OptionsUpdateLocal -> {
                emitEyesonEvent(OptionsUpdated(command.meetingOptions))
                emitLayoutUpdatedIfChanged(command.meetingOptions)
            }
        }
    }

    private suspend fun terminateCallWithError() {
        leaveAndEmit(MeetingTerminated(CallTerminationReason.ERROR))
    }

    /**
     * Leaves the current Eyeson meeting and releases everything it holds.
     *
     * The instance stays usable: [join], [joinAsGuest] and [connectPermalink] can be called
     * again afterwards. Nothing the SDK started is left running, so an instance that is done with
     * is simply dereferenced. Requests the app awaits (e.g. [setLayout], [startVideoPlayback])
     * run in its own coroutine and still finish; a [startScreenShare] not yet capturing returns
     * [ScreenShareResult.NotStarted]. No event is delivered on [events] between this call and the
     * next join.
     *
     * Renderers are not affected and can be used again for the next meeting. Their lifecycle is
     * independent of the meeting, see [com.eyeson.sdk.webrtc.VideoRenderer.release]. Options set
     * through [updateVideoOptions] and [updateScreenShareOptions] are kept for the next meeting.
     */
    public fun leave() {
        // The lock is shared with the two places a join sets up its connections, so a join that is
        // still in progress either finished such a step before this runs, and is torn down here,
        // or sees itself cancelled afterwards and stops.
        val waitingScreenShare = synchronized(sessionLock) {
            leaveLocked()
        }
        // Outside the lock: this can resume the app's startScreenShare() right here.
        waitingScreenShare?.complete(false)
    }

    // Runs under sessionLock. Returns the wait of a startScreenShare() not yet capturing, which the
    // caller completes with false after releasing the lock.
    private fun leaveLocked(): CompletableDeferred<Boolean>? {
        // Stops event delivery for everything that races with the teardown below. Terminal
        // events are emitted by leaveAndEmit() once this returns and bypass the gate, so none
        // of them is swallowed.
        eventsEnabled.set(false)

        // Only the children are canceled: the scope itself has to stay usable for a subsequent
        // join. User lookups are children of whoever started them and are canceled along with
        // them.
        eyesonMeetingScope.coroutineContext.cancelChildren()

        webSocketCommunicator?.terminateCall()
        webSocketCommunicator = null

        val waitingScreenShare = callLogic?.disconnectCall()
        callLogic = null

        meeting = null
        mediaOptions = null
        joined.set(false)

        return waitingScreenShare
    }

    /**
     * Fetches the current state of the meeting from the eyeson API.
     *
     * Unlike the snapshot in [MeetingJoining], this is up to date at the time of the call.
     *
     * @return The meeting's details, or `null` if there is no meeting or the request failed.
     */
    public suspend fun getMeetingInfo(): MeetingInfo? {

        val meetingInfo = try {
            restCommunicator.getMeetingInfo(meeting?.accessKey ?: return null)
        } catch (e: Exception) {
            if (e is CancellationException) {
                throw e
            } else {
                return null
            }
        }

        val replacedUsers = participants.resolve(meetingInfo.playbacks.mapNotNull { it.replacementId })
        val playbacks = meetingInfo.playbacks.map {
            Playback(
                url = it.url,
                name = it.name,
                playId = it.playId,
                replacedUser = it.replacementId?.let(replacedUsers::get),
                audio = it.audio ?: false,
                loopCount = it.loopCount ?: 0
            )
        }

        return MeetingInfo(
            accessKey = meetingInfo.accessKey,
            id = meetingInfo.room.id,
            name = meetingInfo.room.name,
            startedAt = meetingInfo.room.startedAt,
            user = meetingInfo.user.toLocal(Date()),
            locked = meetingInfo.locked,
            guestToken = meetingInfo.room.guestToken,
            guestLink = meetingInfo.links.guestJoin,
            activeRecording = meetingInfo.recording?.toLocal(),
            activeBroadcasts = BroadcastUpdateDto("", meetingInfo.broadcasts).toLocal().toLocal(),
            snapshots = SnapshotUpdateDto("", meetingInfo.snapshots).toLocal().toLocal(),
            meetingOptions = meetingInfo.options.toLocal(),
            playbacks = playbacks,
            imageSources = meetingInfo.imageSources.map { it.toLocal() }
        )
    }

    /**
     * Replaces the sink that receives the local video, the one passed to [join] as `local`.
     *
     * Does nothing if no call is running, so the sink for the start of a meeting has to be passed
     * to [join]. [leave] detaches it.
     *
     * @param target The new sink, or `null` to stop rendering the local video. It is sent either
     *               way.
     */
    public fun setLocalVideoTarget(target: VideoSink?) {
        callLogic?.setLocalVideoTarget(target)
    }

    /**
     * Replaces the sink that receives the meeting's video, the one passed to [join] as `remote`.
     *
     * Does nothing if no call is running, so the sink for the start of a meeting has to be passed
     * to [join]. [leave] detaches it.
     *
     * @param target The new sink, or `null` to stop rendering the meeting's video. It is still
     *               received either way.
     */
    public fun setRemoteVideoTarget(target: VideoSink?) {
        callLogic?.setRemoteVideoTarget(target)
    }

    /**
     * Turns the local video on or off.
     *
     * Off stops capturing, which releases the camera, and tells the other participants the video
     * is muted. While the screen is shared it pauses the screen instead. The change is applied
     * asynchronously.
     *
     * Does nothing if no call is running or the meeting does not send video, see
     * [MediaOptions.sendVideo].
     *
     * @param enable `true` to send video, `false` to stop.
     */
    public fun setVideoEnabled(enable: Boolean) {
        if (mediaOptions?.sendVideo == false) {
            return
        }

        webSocketCommunicator?.setLocalVideoEnabled(enable)
        callLogic?.setLocalVideoEnabled(enable)
    }

    /**
     * Whether the local video is on.
     *
     * @return `true` if video is sent. `false` if it is off, no call is running, or the meeting
     *         does not send video.
     */
    public fun isVideoEnabled(): Boolean {
        return callLogic?.isLocalVideoActive() ?: false
    }

    /**
     * Switches to the next camera of the device.
     *
     * The result arrives as [CameraSwitchDone] or [CameraSwitchError]. Does nothing, and emits
     * nothing, if no call is running, the meeting does not send video, the local video is off, or
     * the screen is shared.
     */
    public fun switchCamera() {
        callLogic?.switchCamera()
    }

    /**
     * Switches to a specific camera.
     *
     * The result arrives as [CameraSwitchDone] or [CameraSwitchError]. Does nothing, and emits
     * nothing, if no call is running, the meeting does not send video, the local video is off, or
     * the screen is shared.
     *
     * @param cameraId A camera ID from [CameraManager.getCameraIdList].
     */
    public fun switchCameraTo(cameraId: String) {
        callLogic?.switchCameraTo(cameraId)
    }

    /**
     * Whether the active camera faces the front.
     *
     * @return `true` for a front camera, `false` for any other, `null` if no call is running.
     */
    public fun isFrontCamera(): Boolean? {
        return callLogic?.isFrontCamera()
    }

    /**
     * Asks eyeson to mute the microphones of all other participants. The local microphone is not
     * affected.
     *
     * Participants using this SDK get [AudioMutedBy]. Does nothing if there is no meeting.
     */
    public fun sendMuteOthers() {
        webSocketCommunicator?.sendMuteAll()
    }

    /**
     * Mutes or unmutes the local microphone. The change is applied asynchronously.
     *
     * Does nothing if no call is running or the meeting does not send audio, see
     * [MediaOptions.sendAudio].
     *
     * @param enable `true` to send audio, `false` to mute.
     */
    public fun setMicrophoneEnabled(enable: Boolean) {
        callLogic?.setAudioEnabled(enable)
    }

    /**
     * Whether the local microphone is on.
     *
     * @return `true` if audio is sent. `false` if it is muted, no call is running, or the meeting
     *         does not send audio.
     */
    public fun isMicrophoneEnabled(): Boolean {
        return callLogic?.isAudioEnabled() ?: false
    }

    /**
     * Mutes or unmutes the meeting's audio on this device only; the other participants are not
     * affected.
     *
     * Does nothing if no call is running. The setting is not kept: every meeting starts with the
     * remote audio on.
     *
     * @param enable `true` to play the meeting's audio, `false` to mute it.
     */
    public fun setRemoteAudioEnabled(enable: Boolean) {
        callLogic?.setRemoteAudioEnabled(enable)
    }

    /**
     * Sends a chat message to all participants, who receive it as [ChatMessageReceived].
     *
     * Runs in the background; a failure is only logged. Does nothing if there is no meeting.
     *
     * @param message The text of the message.
     */
    public fun sendChatMessage(message: String) {
        eyesonMeetingScope.launch {
            restCommunicator.sendChatMessage(meeting?.accessKey ?: return@launch, message)
        }
    }

    /**
     * Sends an app-defined message to all participants, who receive it as
     * [CustomMessageReceived].
     *
     * Unlike [sendChatMessage] it is not shown in the meeting's chat, so apps can use it for their
     * own signalling. Runs in the background; a failure is only logged. Does nothing if there is
     * no meeting.
     *
     * @param content The payload, e.g. JSON.
     */
    public fun sendCustomMessage(content: String) {
        eyesonMeetingScope.launch {
            restCommunicator.sendCustomMessage(meeting?.accessKey ?: return@launch, content)
        }
    }

    /**
     * Plays a video into the meeting for all participants.
     *
     * Suspends until the API has answered. Everyone, this app included, sees the playback start
     * and end in [MediaPlayback].
     *
     * @param url Publicly reachable URL of the video file.
     * @param name Display name of the playback; `null` for none.
     * @param playId Your own ID for the playback, for [stopVideoPlayback]; reported as
     *               [Playback.playId].
     * @param replacedUser A participant whose video the playback replaces. `null`, or a user no
     *                     longer in the meeting, plays it as an additional video.
     * @param audio `true` to play the video's audio too.
     * @param loopCount How often the video repeats: `0` plays it once, `-1` loops forever. H.264
     *                  videos are always played once.
     * @return The API's answer; [MediaPlaybackResponse.UNSPECIFIED] without a meeting or response.
     */
    public suspend fun startVideoPlayback(
        url: String,
        name: String?,
        playId: String?,
        replacedUser: UserInfo?,
        audio: Boolean,
        loopCount: Int = 0,
    ): MediaPlaybackResponse {
        val accessKey = meeting?.accessKey ?: return MediaPlaybackResponse.UNSPECIFIED
        val replacementId = replacedUser?.let { participants.signalingIdOf(it) }

        return restCommunicator.videoPlayback(
            accessKey,
            url,
            name,
            playId,
            replacementId,
            audio,
            loopCount
        ).toMediaPlaybackResponse()
    }

    /**
     * Stops a playback started with [startVideoPlayback].
     *
     * Suspends until the API has answered. Everyone, this app included, sees the end in
     * [MediaPlayback].
     *
     * @param playId The `playId` the playback was started with.
     * @return The API's answer; [MediaPlaybackResponse.UNSPECIFIED] without a meeting or response.
     */
    public suspend fun stopVideoPlayback(playId: String): MediaPlaybackResponse {
        val accessKey = meeting?.accessKey ?: return MediaPlaybackResponse.UNSPECIFIED
        return restCommunicator.stopVideoPlayback(accessKey, playId).toMediaPlaybackResponse()
    }

    /**
     * Turns on the SDK's logcat output. Applies to the whole process, not just this instance.
     * Off by default in release builds of the SDK.
     */
    public fun enableLogging() {
        Logger.enabled = true
    }

    /**
     * Turns off the SDK's logcat output. Applies to the whole process, not just this instance.
     */
    public fun disableLogging() {
        Logger.enabled = false
    }

    /**
     * Whether the meeting uses the 16:9 layout.
     *
     * @return The value at join time; `false` if there is no meeting. Later changes arrive as
     *         [OptionsUpdated].
     */
    public fun isWidescreen(): Boolean {
        return meeting?.options?.widescreen ?: false
    }

    /**
     * The media the current meeting sends and receives.
     *
     * @return The [MediaOptions] passed to the join, `null` if there is no meeting. They are
     *         fixed for the whole meeting.
     */
    public fun getMediaOptions(): MediaOptions? {
        return mediaOptions
    }

    /**
     * The local participant as eyeson knows them.
     *
     * @return The local user, `null` if there is no meeting.
     */
    public fun getUserInfo(): UserInfo? {
        return meeting?.user?.toLocal(Date())
    }


    private fun startCall(
        meeting: MeetingDto,
        frontCamera: Boolean,
        local: VideoSink?,
        remote: VideoSink?,
        mediaOptions: MediaOptions,
        screenShareInfo: ScreenShareInfo?,
        session: Job,
    ) {
        val newCallLogic = CallLogic(
            meeting = meeting,
            context = application,
            audioOptions = audioOptions,
            videoOptions = videoOptions,
            screenShareOptions = screenShareOptions,
            videoCodecHardwareAcceleration = sdkOptions.videoCodecHardwareAcceleration,
            mediaOptions = mediaOptions
        ).apply {
            setLocalVideoTarget(local)
            setRemoteVideoTarget(remote)
            startCall(
                frontCamera,
                audioOnStart,
                videoOnStart,
                screenShareInfo?.mediaProjectionPermissionResultData,
                screenShareInfo?.notificationId,
                screenShareInfo?.notification
            )
        }

        // Setting up the call takes a while and does not suspend. A leave() during it found no
        // call to disconnect, so the call must not outlive it: [session] is the coroutine that
        // leave() cancelled.
        val adopted = synchronized(sessionLock) {
            val active = session.isActive
            if (active) {
                this.meeting = meeting
                callLogic = newCallLogic

                newCallLogic.events.collectIn(eyesonMeetingScope) { command ->
                    if (command !is ConnectionStatisticLocal) {
                        Logger.d("got Event: $command")
                    }
                    handleCallEvents(command)
                }
            }
            active
        }

        if (!adopted) {
            // Never adopted, so no screen share waits on it; completed anyway.
            newCallLogic.disconnectCall()?.complete(false)
        }
    }

    private fun resumeCall(callId: String) {
        val sdp = callLogic?.getSdpForCallResume() ?: ""
        if (sdp.isBlank()) {
            return
        }

        webSocketCommunicator?.resumeCall(CallResume(callId, sdp))
    }

    private suspend fun handleCallEvents(command: LocalBaseCommand) {
        when (command) {
            is CallStart -> {
                webSocketCommunicator?.startCall(command, videoOnStart, BuildConfig.SDK_VERSION)
            }

            is VoiceActivity -> {
                val user = participants.resolve(command.userId) ?: return
                emitEyesonEvent(VoiceActivityChanged(user, command.on))
            }

            is CallTerminated -> {
                leaveAndEmit(MeetingTerminated(CallTerminationReason.fromTerminationCode(command.terminateCode)))
            }

            is MeetingJoinedLocal -> {
                webSocketCommunicator?.setLocalVideoEnabled(videoOnStart)
                emitEyesonEvent(MeetingJoined)
            }

            is CameraSwitchDoneLocal -> {
                emitEyesonEvent(CameraSwitchDone(command.isFrontCamera))
            }

            is CameraSwitchErrorLocal -> {
                emitEyesonEvent(CameraSwitchError(command.error))
            }

            is ConnectionStatisticLocal -> {
                emitEyesonEvent(ConnectionStatisticUpdated(command.toLocal()))
            }

            is CameraOpenLocal -> {
                emitEyesonEvent(CameraOpened(command.cameraName ?: ""))
            }

            is CameraFirstFrameAvailableLocal -> {
                emitEyesonEvent(CameraFirstFrameAvailable)
            }

            is CameraClosedLocal -> {
                emitEyesonEvent(CameraClosed)
            }

            is CameraDisconnectedLocal -> {
                emitEyesonEvent(CameraDisconnected)
            }

            is CameraFrozenLocal -> {
                emitEyesonEvent(CameraFrozen(command.error ?: ""))
            }

            is CameraErrorLocal -> {
                emitEyesonEvent(CameraError(command.error ?: ""))
            }
        }
    }

    // Ignores the backoff, as the message is dropped if its sender can't be found.
    private suspend fun messageSender(signalingId: String): UserInfo? {
        val user = participants.resolve(signalingId, ignoreBackoff = true)
        if (user == null) {
            Logger.w("Message from $signalingId dropped: its sender could not be looked up")
        }
        return user
    }

    // A null status code means the request got no response, see RestCommunicator.
    private fun Int?.toPresentationResponse(): PresentationResponse =
        this?.let { PresentationResponse.fromResponseCode(it) } ?: PresentationResponse.UNSPECIFIED

    private fun Int?.toLayoutResponse(): LayoutResponse =
        this?.let { LayoutResponse.fromResponseCode(it) } ?: LayoutResponse.UNSPECIFIED

    private fun Int?.toImageSourceResponse(): ImageSourceResponse =
        this?.let { ImageSourceResponse.fromResponseCode(it) } ?: ImageSourceResponse.UNSPECIFIED

    private fun Int?.toMediaPlaybackResponse(): MediaPlaybackResponse =
        this?.let { MediaPlaybackResponse.fromResponseCode(it) }
            ?: MediaPlaybackResponse.UNSPECIFIED

    private fun checkForNeededPermissions(mediaOptions: MediaOptions): List<NeededPermissions> {
        return buildList {
            if (mediaOptions.sendAudio &&
                application.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_DENIED
            ) {
                add(NeededPermissions.RECORD_AUDIO)
            }

            if (mediaOptions.sendVideo &&
                application.checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_DENIED
            ) {
                add(NeededPermissions.CAMERA)
            }
        }
    }

    private fun emitEyesonEvent(event: EyesonEvent) {
        if (!eventsEnabled.get()) {
            return
        }
        // Never fails: _events is configured with BufferOverflow.DROP_OLDEST.
        _events.tryEmit(event)
    }

    private fun emitLayoutUpdatedIfChanged(meetingOptions: MeetingOptions) {
        val update = meetingOptions.toLayoutUpdate()
        if (update == layoutUpdate) {
            return
        }
        layoutUpdate = update
        emitEyesonEvent(LayoutUpdated(update))
    }

    /**
     * Ends the meeting, then announces that it ended.
     *
     * Emitting after the teardown is what lets an app join again straight from its
     * [MeetingTerminated] or [MeetingJoinFailed] handler: [joined] is already released by the time
     * the event is delivered, so the join cannot come back as [JoinResult.AlreadyJoined].
     *
     * The event bypasses the gate [leave] just closed — it belongs to the meeting that ended, not
     * to the silence after it. Emitting does not suspend, so it also survives the coroutine
     * [leave] has just cancelled to get here.
     *
     * Does nothing if the calling coroutine was cancelled, i.e. its meeting was already left: the
     * app's own [leave] may have run between the decision to terminate and here, and a join may
     * even have followed it, which a stale teardown would otherwise kill. Checked under the lock
     * [leave] holds, so it can't run in between; the teardown is [leave]'s.
     */
    private suspend fun leaveAndEmit(event: EyesonEvent) {
        val session = currentCoroutineContext()
        val waitingScreenShare = synchronized(sessionLock) {
            if (!session.isActive) {
                return
            }
            val waiting = leaveLocked()
            // Never fails: _events is configured with BufferOverflow.DROP_OLDEST.
            _events.tryEmit(event)
            waiting
        }
        // Outside the lock, see leave().
        waitingScreenShare?.complete(false)
    }

    public companion object {
        /**
         * Share group handle of the EGL context the SDK renders and encodes with.
         *
         * The SDK owns one EGL context per process. It is created on first use and never
         * released, so this is valid at any point in the life of the process: before the first
         * [com.eyeson.sdk.webrtc.VideoRenderer], without a meeting, and after the last one left.
         * Reading it from any thread is safe and never throws.
         *
         * An app that renders or encodes video of its own passes it to `EglBase.create` to put
         * its own [EglBase] into the same share group, which is what keeps zero copy rendering
         * between the app and the SDK:
         * ```
         * val appEglBase = EglBase.create(EyesonMeeting.eglBaseContext)
         * ```
         * The SDK is the root of that group unless an app takes the role with
         * [SdkOptions.eglBase], which most apps have no reason to do — this getter shares the
         * group without the call order that owning it requires.
         *
         * Reading is not free of consequence for that other route: it creates the context if
         * nothing has yet, so the first read makes [SdkOptions.eglBase] throw for the rest of the
         * process. An app that has to own the share group hands its [EglBase] in and never reads
         * this first.
         */
        @JvmStatic
        public val eglBaseContext: EglBase.Context
            get() = EyesonEglBase.context
    }
}
