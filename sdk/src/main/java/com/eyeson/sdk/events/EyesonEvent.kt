package com.eyeson.sdk.events

import com.eyeson.sdk.model.local.api.BroadcastUpdate
import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.LayoutUpdate
import com.eyeson.sdk.model.local.api.MeetingInfoInitial
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.model.local.api.Playback
import com.eyeson.sdk.model.local.api.PresentationUpdate
import com.eyeson.sdk.model.local.api.Recording
import com.eyeson.sdk.model.local.api.SnapshotUpdate
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.model.local.statistic.ConnectionStatistic
import java.util.Date

/**
 * Something that happened in a meeting, delivered on [com.eyeson.sdk.EyesonMeeting.events].
 *
 * Every meeting runs through them in the same order:
 * 1. [MeetingJoining] once the meeting has been fetched, directly followed by [LayoutUpdated].
 * 2. All other events, from the moment the SDK is connected to eyeson until the meeting ends.
 *    [MeetingJoined] is one of them and only marks the media connection being up, so events
 *    such as [StreamingModeChanged], [UserJoined] and [VideoSourceUpdated] usually arrive
 *    before it.
 * 3. [MeetingJoinFailed] or [MeetingTerminated], unless the app calls
 *    [com.eyeson.sdk.EyesonMeeting.leave] first. When either is delivered the SDK has already
 *    left the meeting, so the same instance can join again right away.
 *
 * [com.eyeson.sdk.EyesonMeeting.leave] itself emits nothing, and nothing is delivered between it
 * and the next join.
 *
 * Participants are reported as [UserInfo], which the SDK looks up from eyeson. A participant
 * whose lookup fails or takes too long is left out until a later lookup succeeds: lists omit
 * them, a property that would name them is `null`, e.g. [Playback.replacedUser], and an event
 * about only them is not emitted. The SDK keeps looking up participants it could not find while
 * they are in the meeting, and reports each with a late [UserJoined] once it succeeds.
 */
public sealed interface EyesonEvent

/**
 * The meeting was found and is being joined. The first event of every join that got past
 * fetching the meeting. [MeetingJoined] follows once the media connection is up, unless the join
 * ends before that: with [MeetingJoinFailed] if eyeson rejects the call, otherwise with
 * [MeetingTerminated], e.g. because a connection failed.
 *
 * @property meetingInfo The meeting as it was when the join began: room, local user, lock state,
 *                       running recording, broadcasts, snapshots, playbacks, image sources and
 *                       options. It is not kept up to date; changes arrive as their own events,
 *                       and [com.eyeson.sdk.EyesonMeeting.getMeetingInfo] fetches the current
 *                       state.
 */
public data class MeetingJoining(val meetingInfo: MeetingInfoInitial) : EyesonEvent

/**
 * The media connection to the meeting is up: audio and video flow from here on. Emitted once
 * per meeting, when the WebRTC connection is established.
 */
public data object MeetingJoined : EyesonEvent

/**
 * The meeting could not be joined. Terminal: the SDK has already left, so the instance can join
 * again right away. An app that started [com.eyeson.sdk.EyesonAudioManager] stops it here, as it
 * would after [com.eyeson.sdk.EyesonMeeting.leave].
 *
 * If fetching the meeting fails, e.g. because the access key is invalid or the network is down,
 * this is the only event of the join. If eyeson rejects the call, it follows [MeetingJoining].
 *
 * @property callRejectionReason Why the join failed. [CallRejectionReason.ERROR] for a network
 *                               failure and for a code the SDK doesn't know.
 */
public data class MeetingJoinFailed(val callRejectionReason: CallRejectionReason) : EyesonEvent

/**
 * The meeting ended for this participant. Terminal: the SDK has already left, so the instance can
 * join again right away. An app that started [com.eyeson.sdk.EyesonAudioManager] stops it here,
 * as it would after [com.eyeson.sdk.EyesonMeeting.leave].
 *
 * Emitted when eyeson ends the call, e.g. because the meeting was shut down or the participant
 * was removed from it; when the connection to eyeson is lost and can't be restored; when the
 * media connection drops or fails; and when WebRTC reports an error, e.g. because audio playback
 * fails. Can arrive before [MeetingJoined]. Not emitted for
 * [com.eyeson.sdk.EyesonMeeting.leave].
 *
 * @property callTerminationReason Why the meeting ended: the code eyeson sent along, or one the
 *                                 SDK chose. [CallTerminationReason.OK] when eyeson closes the
 *                                 connection or the media connection drops,
 *                                 [CallTerminationReason.ERROR] when a connection fails, for a
 *                                 WebRTC error and for a code the SDK doesn't know.
 */
public data class MeetingTerminated(val callTerminationReason: CallTerminationReason) : EyesonEvent

/**
 * The meeting was locked or unlocked. While it is locked nobody new can join; participants
 * already in the meeting are not affected. The state at join time is [MeetingInfoInitial.locked].
 *
 * @property locked `true` if the meeting is now locked.
 */
public data class MeetingLocked(val locked: Boolean) : EyesonEvent

/**
 * How the meeting's media reaches this participant. Reported every time eyeson negotiates the
 * media connection: when the call is accepted, after it is resumed, and when eyeson switches
 * modes, typically as the number of participants changes to or from two (see
 * [MeetingOptions.sfuMode]). Can repeat the current value.
 *
 * @property p2p `true` while eyeson forwards the other participant's stream directly (SFU mode)
 *               instead of composing the meeting's video: the remote video is then their own
 *               stream, not the meeting's layout. `false` for the composed video.
 */
public data class StreamingModeChanged(val p2p: Boolean) : EyesonEvent

/**
 * Who and what is shown in the meeting's composed video changed, e.g. because someone joined or
 * left, started speaking while voice activation is on, started or stopped presenting, or a
 * playback started or ended. Image sources in the stream are in neither list.
 *
 * @property visibleUsers The participants whose video is part of the stream, in the order of their
 *                        positions in the layout.
 * @property visiblePlaybackIds The playbacks whose video is part of the stream, in the order of
 *                              their positions in the layout. Each is eyeson's internal ID for
 *                              the playback's media, e.g. `media-6afc6a6da191237b63744340`. It is
 *                              not the [Playback.playId], and nothing the SDK receives links the
 *                              two, so it can't be matched to a playback of [MediaPlayback] or
 *                              used in a [com.eyeson.sdk.model.local.api.Layout].
 * @property presenter The participant currently presenting, `null` if nobody is.
 */
public data class VideoSourceUpdated(
    val visibleUsers: List<UserInfo>,
    val visiblePlaybackIds: List<String>,
    val presenter: UserInfo?,
) : EyesonEvent

/**
 * A participant muted everyone else, see [com.eyeson.sdk.EyesonMeeting.sendMuteOthers]. The SDK
 * has already muted the local microphone with [com.eyeson.sdk.EyesonMeeting.setMicrophoneEnabled],
 * which applies the change asynchronously, so
 * [com.eyeson.sdk.EyesonMeeting.isMicrophoneEnabled] can briefly still return `true`. Show the
 * microphone as off; [com.eyeson.sdk.EyesonMeeting.setMicrophoneEnabled] turns it back on.
 *
 * Not emitted to the user who sent the request, whose microphone stays on: in all of their
 * sessions, e.g. on a second device, not only the one that sent it. Nor emitted in a meeting that
 * does not send audio, see [com.eyeson.sdk.options.MediaOptions.sendAudio].
 *
 * @property user The participant who muted the others.
 */
public data class AudioMutedBy(val user: UserInfo) : EyesonEvent

/**
 * The playbacks running in the meeting changed: one started, ended or was stopped, by any
 * participant or through the eyeson API.
 *
 * @property playing Every playback running now; empty once the last one has ended.
 */
public data class MediaPlayback(val playing: List<Playback>) : EyesonEvent

/**
 * The answer to this app's [com.eyeson.sdk.EyesonMeeting.startVideoPlayback] request. It only
 * says whether eyeson accepted the request; the running playback shows up in [MediaPlayback].
 *
 * @property playId The `playId` passed to the request.
 * @property mediaPlaybackResponse The API's answer, see [MediaPlaybackResponse.isSuccessful].
 */
public data class MediaPlaybackStarted(
    val playId: String?,
    val mediaPlaybackResponse: MediaPlaybackResponse,
) : EyesonEvent

/**
 * The answer to this app's [com.eyeson.sdk.EyesonMeeting.stopVideoPlayback] request. A playback
 * that ends on its own or is stopped by someone else is only reported by [MediaPlayback].
 *
 * @property playId The `playId` passed to the request.
 * @property mediaPlaybackResponse The API's answer, see [MediaPlaybackResponse.isSuccessful].
 */
public data class MediaPlaybackStopped(
    val playId: String,
    val mediaPlaybackResponse: MediaPlaybackResponse,
) : EyesonEvent

/**
 * A presentation started or ended in the meeting, no matter which participant started or ended
 * it.
 *
 * @property presentationUpdate Who is presenting; [PresentationUpdate.user] is `null` once the
 *                              presentation has ended.
 */
public data class PresentationUpdated(val presentationUpdate: PresentationUpdate) : EyesonEvent

/**
 * The answer to this app's [com.eyeson.sdk.EyesonMeeting.setVideoAsPresentation] request, also
 * made by [com.eyeson.sdk.EyesonMeeting.startScreenShare] with `asPresentation`. The presentation
 * itself is reported by [PresentationUpdated].
 *
 * @property presentationResponse The API's answer, see [PresentationResponse.isSuccessful].
 */
public data class PresentationStarted(val presentationResponse: PresentationResponse) : EyesonEvent

/**
 * The answer to this app's [com.eyeson.sdk.EyesonMeeting.stopPresentation] request. The end of
 * the presentation is reported by [PresentationUpdated].
 *
 * @property presentationResponse The API's answer, see [PresentationResponse.isSuccessful].
 */
public data class PresentationStopped(val presentationResponse: PresentationResponse) : EyesonEvent

/**
 * A live stream of the meeting to an external platform started or ended. The broadcasts running
 * at join time are [MeetingInfoInitial.activeBroadcasts].
 *
 * @property activeBroadcasts Every broadcast running now; empty once the last one has ended.
 */
public data class BroadcastUpdated(val activeBroadcasts: BroadcastUpdate) : EyesonEvent

/**
 * The image sources in the meeting changed: one was added, updated or removed, by any
 * participant, including with [com.eyeson.sdk.EyesonMeeting.setImageSource],
 * [com.eyeson.sdk.EyesonMeeting.uploadImageSource] and
 * [com.eyeson.sdk.EyesonMeeting.removeImageSource], or through the eyeson API. The image sources
 * present at join time are [MeetingInfoInitial.imageSources].
 *
 * @property imageSources Every image source in the meeting now; empty once the last one has been
 *                        removed.
 */
public data class ImageSourcesUpdated(val imageSources: List<ImageSource>) : EyesonEvent

/**
 * A recording of the meeting started or stopped. The SDK can't start one itself; recordings are
 * started through the eyeson API or by other clients. The recording running at join time is
 * [MeetingInfoInitial.activeRecording].
 *
 * @property recording The recording. [Recording.duration] is `null` while it is running.
 */
public data class RecordingUpdated(val recording: Recording) : EyesonEvent

/**
 * A snapshot of the meeting's video was taken, through the eyeson API or by another client. The
 * snapshots taken before the join are [MeetingInfoInitial.snapshots].
 *
 * @property snapshots The meeting's snapshots, including the new one.
 */
public data class SnapshotUpdated(val snapshots: SnapshotUpdate) : EyesonEvent

/**
 * Quality figures of the media connection, emitted every second from the start of the call
 * until the meeting ends, e.g. for a connection quality indicator.
 *
 * @property statistic The figures of the last interval. The `*Delta` values count since the
 *                     previous event.
 */
public data class ConnectionStatisticUpdated(val statistic: ConnectionStatistic) : EyesonEvent

/**
 * The meeting's options changed, e.g. the layout, the background color or which features are
 * available. Sent whenever they are changed, by a participant or through the eyeson API.
 * [LayoutUpdated] follows if the change affects the layout.
 *
 * @property meetingOptions All options as they are now. The options at join time are
 *                          [MeetingInfoInitial.meetingOptions].
 */
public data class OptionsUpdated(val meetingOptions: MeetingOptions) : EyesonEvent

/**
 * The layout of the meeting's video stream. Arrives once right after [MeetingJoining] with the
 * layout the meeting starts with, then after every [OptionsUpdated] that changes it, including
 * changes made with [com.eyeson.sdk.EyesonMeeting.setLayout].
 */
public data class LayoutUpdated(val layoutUpdate: LayoutUpdate) : EyesonEvent

/**
 * Participants joined the meeting. [UserListUpdated] with the full list follows.
 *
 * The first one after joining lists everyone already in the meeting, including the local
 * participant. A participant whose lookup failed at first is reported in a later one of their
 * own, see [EyesonEvent].
 *
 * @property users The participants who joined. Never empty.
 */
public data class UserJoined(val users: List<UserInfo>) : EyesonEvent

/**
 * Participants left the meeting. [UserListUpdated] with the full list follows.
 *
 * @property users The participants who left. Never empty; a participant who was never reported
 *                 is not reported leaving either.
 */
public data class UserLeft(val users: List<UserInfo>) : EyesonEvent

/**
 * The participants of the meeting. Emitted on every change to them, after [UserJoined] and
 * [UserLeft]; an app that only needs the current list can use this event alone. The meeting's
 * playbacks are reported by [MediaPlayback], with their `playId`.
 *
 * @property users Everyone in the meeting now, including the local participant. Also anyone else
 *                 the SDK looked up during this meeting, e.g. the sender of a message sent through
 *                 the eyeson API, even if they are not in the meeting.
 */
public data class UserListUpdated(val users: List<UserInfo>) : EyesonEvent

/**
 * A participant started or stopped speaking, as eyeson detects it. Arrives often, e.g. for a
 * speaking indicator.
 *
 * @property user The participant.
 * @property active `true` when they started speaking, `false` when they stopped.
 */
public data class VoiceActivityChanged(val user: UserInfo, val active: Boolean) : EyesonEvent

/**
 * A chat message arrived, sent with [com.eyeson.sdk.EyesonMeeting.sendChatMessage] or by any
 * other eyeson client.
 *
 * @property user The sender.
 * @property message The text of the message.
 * @property timestamp When the message was sent.
 */
public data class ChatMessageReceived(val user: UserInfo, val message: String, val timestamp: Date) : EyesonEvent

/**
 * An app-defined message arrived, sent with [com.eyeson.sdk.EyesonMeeting.sendCustomMessage] or
 * through the eyeson API. It is not part of the chat; what it means is up to the app.
 *
 * @property user The sender.
 * @property message The payload as it was sent.
 * @property timestamp When the message was sent.
 */
public data class CustomMessageReceived(val user: UserInfo, val message: String, val timestamp: Date) : EyesonEvent

// The camera events report the local camera. A meeting that does not send video, see
// com.eyeson.sdk.options.MediaOptions.sendVideo, never opens it and so emits none of them.

/**
 * A camera is being opened, e.g. when the call starts, when the local video is turned back on,
 * or after a camera switch. [CameraFirstFrameAvailable] follows once it delivers video.
 *
 * @property cameraName The name WebRTC uses for the camera, its camera ID on Camera2 devices;
 *                      empty if unknown.
 */
public data class CameraOpened(val cameraName: String) : EyesonEvent

/**
 * The camera opened last delivered its first frame: the local video starts showing.
 */
public data object CameraFirstFrameAvailable : EyesonEvent

/**
 * The camera was closed, e.g. because the local video was turned off with
 * [com.eyeson.sdk.EyesonMeeting.setVideoEnabled] or screen sharing replaced it.
 */
public data object CameraClosed : EyesonEvent

/**
 * The system took the camera away from the SDK, e.g. because another app opened it. The local
 * video stops showing the camera.
 */
public data object CameraDisconnected : EyesonEvent

/**
 * The camera stopped delivering frames for several seconds while it was open.
 *
 * @property error WebRTC's description of the problem; empty if it gave none.
 */
public data class CameraFrozen(val error: String) : EyesonEvent

/**
 * Opening or running the camera failed, e.g. because another app uses it or the camera
 * permission was revoked.
 *
 * @property error WebRTC's description of the problem; empty if it gave none.
 */
public data class CameraError(val error: String) : EyesonEvent

/**
 * A switch requested with [com.eyeson.sdk.EyesonMeeting.switchCamera] or
 * [com.eyeson.sdk.EyesonMeeting.switchCameraTo] has finished. A request the SDK ignores, e.g.
 * while the local video is off, gets neither this nor [CameraSwitchError].
 *
 * @property isFrontCamera `true` if the camera now in use faces the front.
 */
public data class CameraSwitchDone(val isFrontCamera: Boolean) : EyesonEvent

/**
 * A switch requested with [com.eyeson.sdk.EyesonMeeting.switchCamera] or
 * [com.eyeson.sdk.EyesonMeeting.switchCameraTo] failed.
 *
 * @property error WebRTC's description of the problem.
 */
public data class CameraSwitchError(val error: String) : EyesonEvent
