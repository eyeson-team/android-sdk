package com.eyeson.android.ui.meeting

import android.app.Application
import android.app.Notification
import android.content.ClipData
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraCharacteristics.LENS_FACING
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity.CAMERA_SERVICE
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_BUFFERING
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Player.STATE_READY
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.eyeson.android.EyesonDemoDestination.Meeting.JoinMode
import com.eyeson.android.R
import com.eyeson.android.data.SettingsRepository
import com.eyeson.android.ui.meeting.ChatMessage.IncomingMessage
import com.eyeson.android.ui.meeting.ChatMessage.OutgoingMessage
import com.eyeson.sdk.EyesonAudioManager
import com.eyeson.sdk.EyesonMeeting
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
import com.eyeson.sdk.events.OptionsUpdated
import com.eyeson.sdk.events.PresentationUpdated
import com.eyeson.sdk.events.RecordingUpdated
import com.eyeson.sdk.events.SnapshotUpdated
import com.eyeson.sdk.events.StreamingModeChanged
import com.eyeson.sdk.events.UserJoined
import com.eyeson.sdk.events.UserLeft
import com.eyeson.sdk.events.UserListUpdated
import com.eyeson.sdk.events.VideoSourceUpdated
import com.eyeson.sdk.events.VoiceActivityChanged
import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.ImageSourceFormat
import com.eyeson.sdk.model.local.api.Layout
import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.LayoutMode
import com.eyeson.sdk.model.local.api.LayoutName
import com.eyeson.sdk.model.local.api.LayoutUpdate
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.model.local.api.PermalinkMeetingInfo
import com.eyeson.sdk.model.local.api.Playback
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.options.MediaOptions
import com.eyeson.sdk.options.Resolution16by9
import com.eyeson.sdk.options.Resolution4by3
import com.eyeson.sdk.options.ScreenShareMaxResolution
import com.eyeson.sdk.options.ScreenShareOptions
import com.eyeson.sdk.options.VideoOptions
import com.eyeson.sdk.options.VideoResolution
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.webrtc.VideoSink
import timber.log.Timber
import java.util.Date
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

@OptIn(UnstableApi::class)
@HiltViewModel(assistedFactory = MeetingViewModel.Factory::class)
class MeetingViewModel @AssistedInject constructor(
    @Assisted private val joinMode: JoinMode,
    private val application: Application,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(joinMode: JoinMode): MeetingViewModel
    }

    var meetingState = mutableStateOf<MeetingState>(MeetingState.Initial)
        private set

    val meetingSettings = runBlocking { settingsRepository.meetingSettings.first() }

    private val _events = MutableStateFlow<List<EventEntry>>(emptyList())
    val events: StateFlow<List<EventEntry>> = _events.asStateFlow()

    private val _p2p = MutableStateFlow(false)
    val p2p: StateFlow<Boolean> = _p2p.asStateFlow()

    private val _userInMeeting = MutableStateFlow(emptyList<UserInfo>())
    val userInMeeting: StateFlow<List<UserInfo>> = _userInMeeting.asStateFlow()

    private val eyesonMeeting: EyesonMeeting by lazy {
        EyesonMeeting(application = application)
    }

    private var permalinkJoinJob: Job? = null

    init {
        viewModelScope.launch {
            eyesonMeeting.events.collectLatest {
                handleEvent(it)
            }
        }
    }

    private fun handleEvent(event: EyesonEvent) {
        when (event) {
            is MeetingJoining -> {
                with(event.meetingInfo) {
                    addEvent(
                        "MeetingJoining: accessKey: $accessKey;  name $name; startedAt $startedAt; user $user; " +
                                "locked $locked; guestToke $guestToken; guestLink $guestLink; activeRecording " +
                                "$activeRecording; activeBroadcasts $activeBroadcasts; snapshots $snapshots;" +
                                " meetingOptions $meetingOptions, playbacks $playbacks, " +
                                "imageSources $imageSources"
                    )
                }
                meetingState.value = MeetingState.Connecting
                _recordingActive.value = event.meetingInfo.activeRecording != null
                // LayoutUpdated follows directly, before isWidescreen() knows the answer.
                setLayoutWidescreen(event.meetingInfo.meetingOptions.widescreen)
                val playbacks = event.meetingInfo.playbacks.mapNotNull { playback ->
                    // One that replaces a participant's video is shown in their spot.
                    LayoutPlayback.of(playback.playId, playback.name)
                        .takeIf { playback.replacementId == null }
                }
                _layoutSettings.update { it.withPlaybacks(playbacks) }
                showImageSources(event.meetingInfo.imageSources)
            }

            is MeetingJoined -> {
                addEvent("MeetingJoined")
                meetingState.value = MeetingState.Connected
                lastCameraState = isVideoEnabled()
                _cameraActive.value = isVideoEnabled()
                // The aspect ratio of the meeting is only known now.
                _videoSettings.value = videoSettingsState(eyesonMeeting.isWidescreen())
                // Screen share on start is handled inside join(), so ask the SDK instead of
                // assuming the share is off.
                _screenShareActive.value = eyesonMeeting.isScreenShareActive()
            }

            is MeetingJoinFailed -> {
                addEvent(
                    "MeetingJoinFailed: callRejectionReason ${event.callRejectionReason}",
                    true
                )
                audioManager.stop()
                meetingState.value = MeetingState.ConnectionFailed(event.callRejectionReason)
            }

            is MeetingTerminated -> {
                addEvent("MeetingTerminated: callTerminationReason ${event.callTerminationReason}")
                audioManager.stop()
                meetingState.value = MeetingState.ConnectionTerminated(event.callTerminationReason)
            }

            is MeetingLocked -> {
                addEvent("MeetingLocked: locked ${event.locked}", true)
            }

            is StreamingModeChanged -> {
                addEvent("StreamingModeChanged: p2p ${event.p2p}")
                _p2p.value = event.p2p
                if (event.p2p) {
                    pauseExoPlayers()
                }
            }

            is VideoSourceUpdated -> {
                addEvent(
                    "VideoSourceUpdated: ${event.visibleUsers}; " +
                        "playbacks ${event.visiblePlaybackIds}; presenter ${event.presenter}"
                )
                if (!_presentationActive.value && event.presenter?.id != null && event.presenter?.id != eyesonMeeting.getUserInfo()?.id) {
                    lastCameraState = isVideoEnabled()
                    _cameraActive.value = false
                    eyesonMeeting.setVideoEnabled(false)
                }
                if (_presentationActive.value && event.presenter == null) {
                    eyesonMeeting.setVideoEnabled(lastCameraState)
                    _cameraActive.value = lastCameraState
                }
            }

            is AudioMutedBy -> {
                addEvent("AudioMutedBy: user ${event.user}")
                setLocalAudioEnabled(enabled = false)
            }

            is MediaPlayback -> {
                addEvent("MediaPlayback: playing ${event.playing}")
                val playbacks = event.playing.mapNotNull { playback ->
                    // One that replaces a participant's video is shown in their spot.
                    LayoutPlayback.of(playback.playId, playback.name)
                        .takeIf { playback.replacedUser == null }
                }
                _layoutSettings.update { it.withPlaybacks(playbacks) }

                // Ours runs, and can be stopped, only while eyeson lists it; this also clears it
                // when it ends on its own or someone else stops it.
                _localVideoPlaybackPlayId.value = requestedPlayId?.takeIf { playId ->
                    event.playing.any { it.playId == playId }
                }

                val playMedia = { exoPlayer: ExoPlayer, playback: Playback ->
                    viewModelScope.launch(Dispatchers.Main) {
                        exoPlayer.volume = if (playback.audio) 1F else 0F
                        exoPlayer.setMediaItem(MediaItem.fromUri(playback.url))
                    }
                }
                if (_p2p.value) {
                    for (playback in event.playing) {
                        if (!_localVideoPlaybackActive.value &&
                            playback.replacedUser?.id == (eyesonMeeting.getUserInfo()?.id
                                ?: continue)
                        ) {
                            _localVideoPlaybackActive.value = true
                            playMedia(localExoPlayer, playback)
                        }

                        if (!_remoteVideoPlaybackActive.value &&
                            _userInMeeting.value.find {
                                it.id == playback.replacedUser?.id &&
                                        it.id != eyesonMeeting.getUserInfo()?.id
                            } != null
                        ) {
                            _remoteVideoPlaybackActive.value = true
                            playMedia(remoteExoPlayer, playback)
                        }
                    }
                }

            }

            is PresentationUpdated -> {
                addEvent("PresentationUpdated: presentationUpdate ${event.presentationUpdate}")
                _presentationActive.value = event.presentationUpdate.user != null
            }

            is BroadcastUpdated -> {
                addEvent("BroadcastUpdated: activeBroadcasts ${event.activeBroadcasts}")
            }

            is RecordingUpdated -> {
                addEvent("RecordingUpdated: recording ${event.recording}")
                _recordingActive.value = event.recording.duration == null
            }

            is SnapshotUpdated -> {
                addEvent("SnapshotUpdated: snapshots ${event.snapshots}")
            }

            is ImageSourcesUpdated -> {
                addEvent("ImageSourcesUpdated: imageSources ${event.imageSources}")
                showImageSources(event.imageSources)
            }

            is ConnectionStatisticUpdated -> {
                // NOTE: omitted to reduce clutter
//                addEvent("ConnectionStatisticUpdated: statistic ${event.statistic}")
            }

            is OptionsUpdated -> {
                addEvent("OptionsUpdated: meetingOptions ${event.meetingOptions}")
                setLayoutWidescreen(event.meetingOptions.widescreen)
            }

            is LayoutUpdated -> {
                addEvent("LayoutUpdated: layoutUpdate ${event.layoutUpdate}")
                showActiveLayout(event.layoutUpdate)
            }

            is UserJoined -> {
                addEvent("UserJoined: users ${event.users}")
            }

            is UserLeft -> {
                addEvent("UserLeft: users ${event.users}")
                val left = event.users.map { it.id }
                _layoutSettings.update { it.withoutSources(left) }
            }

            is UserListUpdated -> {
                addEvent("UserListUpdated: users ${event.users}")
                _userInMeeting.value = event.users
            }

            is VoiceActivityChanged -> {
                // NOTE: omitted to reduce clutter
//                addEvent("VoiceActivityChanged: users ${event.user}; active ${event.active}")
            }

            is ChatMessageReceived -> {
                addEvent("ChatMessageReceived: user ${event.user}; message ${event.message}; timestamp ${event.timestamp}")
                emitChatMessage(event.user, event.message, event.timestamp)
            }

            is CustomMessageReceived -> {
                addEvent("CustomMessageReceived: user ${event.user}; message ${event.message}; timestamp ${event.timestamp}")
            }

            is CameraOpened -> {
                // NOTE: omitted to reduce clutter
//                addEvent("CameraOpened: cameraName ${event.cameraName}")
                cameraDisconnected.value = false
            }

            is CameraFirstFrameAvailable -> {
                // NOTE: omitted to reduce clutter
//                addEvent("CameraFirstFrameAvailable")
            }

            is CameraClosed -> {
                // NOTE: omitted to reduce clutter
//                addEvent("CameraClosed")
            }

            is CameraDisconnected -> {
                // NOTE: omitted to reduce clutter
//                addEvent("CameraDisconnected")
                cameraDisconnected.value = true
            }

            is CameraFrozen -> {
                addEvent("CameraFrozen: error ${event.error}", true)
            }

            is CameraError -> {
                addEvent("CameraError: error ${event.error}", true)
                cameraDisconnected.value = true
            }

            is CameraSwitchDone -> {
                addEvent("CameraSwitchDone: isFrontCamera ${event.isFrontCamera}")
            }

            is CameraSwitchError -> {
                addEvent("CameraSwitchError: error ${event.error}", true)
            }
        }
    }


    private val audioManager by lazy {
        EyesonAudioManager(application) {
            when (it) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    setRemoteAudioEnabled(_remoteAudioActive.value)
                }

                AudioManager.AUDIOFOCUS_LOSS -> {
                    // Permanently lost audio focus. No further callbacks will be received.
                    // Call [EyesonAudioManage.requestAudioFocus] to request focus again
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    eyesonMeeting.setRemoteAudioEnabled(false)
                }
            }
        }
    }

    private var lastCameraState = isVideoEnabled()

    var cameraDisconnected = mutableStateOf<Boolean>(false)
        private set

    private val _presentationActive = MutableStateFlow(false)
    val presentationActive: StateFlow<Boolean> = _presentationActive.asStateFlow()

    private val _screenShareActive = MutableStateFlow(false)
    val screenShareActive: StateFlow<Boolean> = _screenShareActive.asStateFlow()

    // While startScreenShare() waits for the SDK, so no second share starts.
    private val _screenShareStarting = MutableStateFlow(false)
    val screenShareStarting: StateFlow<Boolean> = _screenShareStarting.asStateFlow()

    private val _cameraActive = MutableStateFlow(isVideoEnabled())
    val cameraActive: StateFlow<Boolean> = _cameraActive.asStateFlow()

    private val _microphoneActive = MutableStateFlow(meetingSettings.micOnStart)
    val microphoneActive: StateFlow<Boolean> = _microphoneActive.asStateFlow()

    private val _remoteAudioActive = MutableStateFlow(true)
    val remoteAudioActive: StateFlow<Boolean> = _remoteAudioActive.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _audioDevices = MutableStateFlow<List<AudioDevice>>(emptyList())
    val audioDevices: StateFlow<List<AudioDevice>> = _audioDevices.asStateFlow()

    private val _remoteVideoPlaybackActive = MutableStateFlow(false)
    val remoteVideoPlaybackActive: StateFlow<Boolean> = _remoteVideoPlaybackActive.asStateFlow()

    private val _localVideoPlaybackActive = MutableStateFlow(false)
    val localVideoPlaybackActive: StateFlow<Boolean> = _localVideoPlaybackActive.asStateFlow()

    // The playId of the last playback this app asked for; it may never have started.
    private var requestedPlayId: String? = null

    // The playId of this app's playback while eyeson lists it.
    private val _localVideoPlaybackPlayId = MutableStateFlow<String?>(null)
    val localVideoPlaybackPlayId: StateFlow<String?> = _localVideoPlaybackPlayId.asStateFlow()

    private val _recordingActive = MutableStateFlow(false)
    val recordingActive: StateFlow<Boolean> = _recordingActive.asStateFlow()

    private val _imageSources = MutableStateFlow<List<ImageSource>>(emptyList())
    val imageSources: StateFlow<List<ImageSource>> = _imageSources.asStateFlow()

    // Whether an image source request is waiting for the API's answer. Only one runs at a time.
    private val _imageSourceBusy = MutableStateFlow(false)
    val imageSourceBusy: StateFlow<Boolean> = _imageSourceBusy.asStateFlow()

    // Only the resolutions matching the aspect ratio of the meeting are offered. The SDK bounds
    // the two modes differently, so a 4:3 resolution in a widescreen meeting would silently be
    // scaled back to the widescreen maximum.
    private val widescreenResolutions = listOf(
        Resolution16by9.LOWEST,
        Resolution16by9.LOWER,
        Resolution16by9.DEFAULT,
        Resolution16by9.HIGH,
        Resolution16by9.HIGHEST,
    ).map { Resolution(it, "${it.width}x${it.height}") }

    private val standardResolutions = listOf(
        Resolution4by3.LOWEST,
        Resolution4by3.LOWER,
        Resolution4by3.DEFAULT,
        Resolution4by3.HIGH,
        Resolution4by3.HIGHEST,
    ).map { Resolution(it, "${it.width}x${it.height}") }

    // Screen share is bound to one maximum regardless of the meeting aspect ratio, so unlike the
    // camera it only needs a single list.
    private val screenShareResolutions = listOf(
        Resolution16by9.LOWEST,
        Resolution16by9.LOWER,
        Resolution16by9.DEFAULT,
        Resolution16by9.HIGH,
        Resolution16by9.HIGHEST,
        ScreenShareMaxResolution,
    ).map { Resolution(it, "${it.width}x${it.height}") }

    private val scaleDownByValues = listOf(1.0, 1.5, 2.0, 3.0, 4.0, 8.0, 16.0)

    private val fpsValues = listOf(0, 5, 10, 15, 20, 25, 30)

    private val maxBitrateValues = listOf(100, 250, 500, 1000, 1500, 2000)

    // isWidescreen() only knows the answer once the meeting is joined, so this is seeded again
    // on MeetingJoined. The lists above have to stay declared before this.
    private val _videoSettings = MutableStateFlow(videoSettingsState(widescreen = false))
    val videoSettings: StateFlow<VideoSettingsState> = _videoSettings.asStateFlow()

    // Unlike the camera settings this never depends on isWidescreen(), so seeding it once is enough.
    private val _screenShareSettings = MutableStateFlow(screenShareSettingsState())
    val screenShareSettings: StateFlow<ScreenShareSettingsState> =
        _screenShareSettings.asStateFlow()

    private val layoutPresets = listOf(
        LayoutPreset(application.getString(R.string.layout_auto), name = null),
        LayoutPreset(LayoutName.ONE),
        LayoutPreset(LayoutName.TWO),
        LayoutPreset(LayoutName.FOUR),
        LayoutPreset(LayoutName.SIX),
        LayoutPreset(LayoutName.NINE),
        LayoutPreset(LayoutName.PRESENT_LOWER_3),
        LayoutPreset.customMap(
            application.getString(R.string.custom_map),
            name = "demo-map",
            // In pixels of the stream; fits both 1280x720 and 1280x960.
            map = listOf(
                MeetingOptions.LayoutMapEntry(20, 80, 400, 400, LayoutFitting.AUTO),
                MeetingOptions.LayoutMapEntry(440, 160, 400, 400, LayoutFitting.CONTAIN),
                MeetingOptions.LayoutMapEntry(860, 240, 400, 400, LayoutFitting.COVER),
            )
        ),
    )

    private val _layoutSettings = MutableStateFlow(
        LayoutSettingsState(
            presets = SettingsRange(
                values = layoutPresets,
                selectedIndex = 0,
                onIndexChange = ::setLayoutPresetIndex
            )
        )
    )
    val layoutSettings: StateFlow<LayoutSettingsState> = _layoutSettings.asStateFlow()

    /**
     * Every control starts on the value the SDK uses when nothing was changed, which is what
     * [resetVideoOptions] goes back to.
     */
    private fun videoSettingsState(widescreen: Boolean): VideoSettingsState {
        val resolutions = if (widescreen) widescreenResolutions else standardResolutions
        val defaultResolution = if (widescreen) {
            Resolution16by9.DEFAULT
        } else {
            Resolution4by3.DEFAULT
        }
        val defaults = VideoOptions()

        return VideoSettingsState(
            resolutions = SettingsRange(
                values = resolutions,
                selectedIndex = resolutions
                    .indexOfFirst { it.resolution == defaultResolution }
                    .coerceAtLeast(0),
                onIndexChange = ::setResolutionIndex
            ),
            scaleDownBy = SettingsRange(
                values = scaleDownByValues,
                selectedIndex = scaleDownByValues
                    .indexOf(defaults.scaleResolutionDownBy)
                    .coerceAtLeast(0),
                onIndexChange = ::setScaleDownByIndex
            ),
            fps = SettingsRange(
                values = fpsValues,
                selectedIndex = fpsValues.indexOf(defaults.videoFps).coerceAtLeast(0),
                onIndexChange = ::setFpsIndex
            ),
            maxBitrate = SettingsRange(
                values = maxBitrateValues,
                selectedIndex = maxBitrateValues
                    .indexOf(defaults.videoMaxBitrate)
                    .coerceAtLeast(0),
                onIndexChange = ::setMaxBitrateIndex
            )
        )
    }

    /**
     * Every control starts on the value the SDK uses when nothing was changed, which is what
     * [resetScreenShareOptions] goes back to.
     */
    private fun screenShareSettingsState(): ScreenShareSettingsState {
        val defaults = ScreenShareOptions()

        return ScreenShareSettingsState(
            resolutions = SettingsRange(
                values = screenShareResolutions,
                selectedIndex = screenShareResolutions
                    .indexOfFirst { it.resolution == defaults.screenShareResolution }
                    .coerceAtLeast(0),
                onIndexChange = ::setScreenShareResolutionIndex
            ),
            scaleDownBy = SettingsRange(
                values = scaleDownByValues,
                selectedIndex = scaleDownByValues
                    .indexOf(defaults.scaleResolutionDownBy)
                    .coerceAtLeast(0),
                onIndexChange = ::setScreenShareScaleDownByIndex
            ),
            fps = SettingsRange(
                values = fpsValues,
                selectedIndex = fpsValues.indexOf(defaults.screenShareFps).coerceAtLeast(0),
                onIndexChange = ::setScreenShareFpsIndex
            ),
            maxBitrate = SettingsRange(
                values = maxBitrateValues,
                selectedIndex = maxBitrateValues
                    .indexOf(defaults.videoMaxBitrate)
                    .coerceAtLeast(0),
                onIndexChange = ::setScreenShareMaxBitrateIndex
            )
        )
    }

    private fun setResolutionIndex(index: Int) {
        _videoSettings.update { it.copy(resolutions = it.resolutions.copy(selectedIndex = index)) }
    }

    private fun setScaleDownByIndex(index: Int) {
        _videoSettings.update { it.copy(scaleDownBy = it.scaleDownBy.copy(selectedIndex = index)) }
    }

    private fun setFpsIndex(index: Int) {
        _videoSettings.update { it.copy(fps = it.fps.copy(selectedIndex = index)) }
    }

    private fun setMaxBitrateIndex(index: Int) {
        _videoSettings.update { it.copy(maxBitrate = it.maxBitrate.copy(selectedIndex = index)) }
    }

    private fun setScreenShareResolutionIndex(index: Int) {
        _screenShareSettings.update {
            it.copy(resolutions = it.resolutions.copy(selectedIndex = index))
        }
    }

    private fun setScreenShareScaleDownByIndex(index: Int) {
        _screenShareSettings.update {
            it.copy(scaleDownBy = it.scaleDownBy.copy(selectedIndex = index))
        }
    }

    private fun setScreenShareFpsIndex(index: Int) {
        _screenShareSettings.update { it.copy(fps = it.fps.copy(selectedIndex = index)) }
    }

    private fun setScreenShareMaxBitrateIndex(index: Int) {
        _screenShareSettings.update {
            it.copy(maxBitrate = it.maxBitrate.copy(selectedIndex = index))
        }
    }

    private fun setLayoutPresetIndex(index: Int) {
        _layoutSettings.update { it.withPreset(index) }
    }

    private fun setLayoutWidescreen(widescreen: Boolean) {
        _layoutSettings.update { it.copy(widescreen = widescreen) }
    }

    fun onLayoutSpotClick(index: Int) {
        _layoutSettings.update { it.withSpotClicked(index) }
    }

    fun onLayoutParticipantClick(userId: String) {
        _layoutSettings.update { it.withParticipantClicked(userId) }
    }

    fun clearSelectedLayoutSpot() {
        _layoutSettings.update { it.withSelectedSpotCleared() }
    }

    fun setLayoutFillAutomatically(fillAutomatically: Boolean) {
        _layoutSettings.update { it.copy(fillAutomatically = fillAutomatically) }
    }

    /**
     * Shows the layout the meeting uses, whoever set it, so that the editor starts from what is
     * in the video. Edits that were not applied yet are replaced by it.
     */
    private fun showActiveLayout(update: LayoutUpdate) {
        _layoutSettings.update { state ->
            val known = layoutPresets.indexOfFirst { it.shows(update) }
            // A layout the demo doesn't offer is listed as an additional preset while it is active.
            val presets = if (known >= 0) layoutPresets else layoutPresets + presetOf(update)
            val index = if (known >= 0) known else presets.lastIndex
            val spotCount = presets[index].spots(state.widescreen).size
            state.copy(
                presets = state.presets.copy(values = presets, selectedIndex = index),
                available = update.available,
                // Without known spots the users are kept as they are, to send them back unchanged.
                assignment = if (spotCount > 0) update.users.fitTo(spotCount) else update.users,
                selection = null,
                fillAutomatically = update.mode != LayoutMode.CUSTOM,
                showNames = update.showNames,
                voiceActivation = update.voiceActivation
            )
        }
    }

    private fun presetOf(update: LayoutUpdate): LayoutPreset {
        val label = update.name ?: application.getString(R.string.custom_map)
        val predefined = LayoutName.fromApiName(update.name)
        return when {
            update.map.isNotEmpty() -> LayoutPreset.customMap(label, update.name, update.map)
            predefined != null -> LayoutPreset(predefined)
            // A name the SDK has no spots for.
            else -> LayoutPreset(label, update.name)
        }
    }

    fun setLayoutShowNames(showNames: Boolean) {
        _layoutSettings.update { it.copy(showNames = showNames) }
    }

    fun setLayoutVoiceActivation(voiceActivation: Boolean) {
        _layoutSettings.update { it.copy(voiceActivation = voiceActivation) }
    }

    private fun addEvent(text: String, error: Boolean = false) {
        Timber.d("addEvent: $text")
        _events.value = emptyList<EventEntry>() + EventEntry(text, Date(), error) + _events.value
    }

    var screenCaptureAsPresentation = false

    val remoteExoPlayer = getExoPlayer {
        _remoteVideoPlaybackActive.value = false
    }
    val localExoPlayer = getExoPlayer {
        _localVideoPlaybackActive.value = false
        _localVideoPlaybackPlayId.value = null
    }

    init {
        listAvailableCameras()
    }

    private fun getExoPlayer(onPlaybackEnd: () -> Unit): ExoPlayer {
        return ExoPlayer.Builder(application).build().apply {
            playWhenReady = true
            repeatMode = Player.REPEAT_MODE_OFF
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            addListener(
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (!isPlaying && (playbackState == STATE_IDLE || playbackState == STATE_ENDED)) {
                            onPlaybackEnd()
                        }
                    }
                }
            )
            prepare()
        }
    }

    override fun onCleared() {
        disconnect()
    }

    fun connect(
        local: VideoSink?,
        remote: VideoSink?,
        mediaProjectionPermissionResultData: Intent? = null,
        notificationId: Int? = null,
        notification: Notification? = null,
    ) {

        val screenShareInfo = if (mediaProjectionPermissionResultData != null &&
            notificationId != null && notification != null
        ) {
            EyesonMeeting.ScreenShareInfo(
                mediaProjectionPermissionResultData,
                notificationId,
                notification
            )
        } else {
            null
        }

        val mediaOptions = MediaOptions(
            sendVideo = !meetingSettings.audioOnly,
            receiveVideo = !meetingSettings.audioOnly
        )

        val joinResult = when (joinMode) {
            is JoinMode.AccessKey -> {
                eyesonMeeting.join(
                    accessKey = joinMode.accessKey,
                    frontCamera = !meetingSettings.rearCamOnStart,
                    local = local,
                    remote = remote,
                    microphoneEnabledOnStart = meetingSettings.micOnStart,
                    videoEnabledOnStart = meetingSettings.videoOnStart,
                    mediaOptions = mediaOptions,
                    screenShareInfo = screenShareInfo
                )
            }

            is JoinMode.Guest -> {
                eyesonMeeting.joinAsGuest(
                    guestToken = joinMode.guestToken,
                    name = joinMode.guestName,
                    id = null,
                    avatar = null,
                    frontCamera = !meetingSettings.rearCamOnStart,
                    local = local,
                    remote = remote,
                    microphoneEnabledOnStart = meetingSettings.micOnStart,
                    videoEnabledOnStart = meetingSettings.videoOnStart,
                    mediaOptions = mediaOptions,
                    screenShareInfo = screenShareInfo
                )
            }

            is JoinMode.UserTokenPermalink -> {
                eyesonMeeting.connectPermalink(
                    userToken = joinMode.userToken,
                    frontCamera = !meetingSettings.rearCamOnStart,
                    local = local,
                    remote = remote,
                    microphoneEnabledOnStart = meetingSettings.micOnStart,
                    videoEnabledOnStart = meetingSettings.videoOnStart,
                    mediaOptions = mediaOptions,
                    screenShareInfo = screenShareInfo
                )
            }

            is JoinMode.GuestPermalink -> {
                permalinkJoinJob = viewModelScope.launch {

                    var permalinkMeetingInfo: PermalinkMeetingInfo?
                    while (true) {
                        permalinkMeetingInfo =
                            eyesonMeeting.getPermalinkMeetingInfo(joinMode.guestToken)
                        when {
                            permalinkMeetingInfo == null -> {
                                meetingState.value =
                                    MeetingState.ConnectionFailed(CallRejectionReason.NOT_FOUND)
                                audioManager.stop()
                                return@launch
                            }

                            permalinkMeetingInfo.room.startedAt != null -> {
                                break
                            }
                        }
                        delay(PERMALINK_GUEST_POLLING_INTERVAL_MILLIS.milliseconds)
                    }

                    if (reportJoinNotStarted(
                            eyesonMeeting.joinAsGuest(
                                guestToken = joinMode.guestToken,
                                name = joinMode.guestName,
                                id = null,
                                avatar = null,
                                frontCamera = !meetingSettings.rearCamOnStart,
                                local = local,
                                remote = remote,
                                microphoneEnabledOnStart = meetingSettings.micOnStart,
                                videoEnabledOnStart = meetingSettings.videoOnStart,
                                mediaOptions = mediaOptions,
                                screenShareInfo = screenShareInfo
                            )
                        )
                    ) {
                        // The audio manager is already running: this join only happens once the
                        // permalink meeting has started.
                        audioManager.stop()
                    }
                }
                // Placeholder, not a real result: the join above only happens once the permalink
                // meeting has started, and reports itself from inside the coroutine.
                EyesonMeeting.JoinResult.Joining
            }
        }

        if (reportJoinNotStarted(joinResult)) {
            return
        }

        startAudioManager()
    }

    /**
     * Returns `true` if the join was not started.
     */
    private fun reportJoinNotStarted(joinResult: EyesonMeeting.JoinResult): Boolean {
        return when (joinResult) {
            EyesonMeeting.JoinResult.Joining -> false

            is EyesonMeeting.JoinResult.MissingPermissions -> {
                addEvent("Join not started; missing permissions: ${joinResult.permissions}", true)
                true
            }

            EyesonMeeting.JoinResult.AlreadyJoined -> {
                addEvent("Join not started; already in a meeting", true)
                true
            }
        }
    }

    fun disconnect() {
        permalinkJoinJob?.cancel()
        permalinkJoinJob = null

        audioManager.stop()

        remoteExoPlayer.release()
        localExoPlayer.release()

        eyesonMeeting.leave()
        meetingState.value = MeetingState.Disconnected
    }

    fun setLocalVideoTarget(target: VideoSink?) {
        Timber.d("setLocalVideoTarget $target")
        eyesonMeeting.setLocalVideoTarget(target)
    }

    fun setRemoteVideoTarget(target: VideoSink?) {
        eyesonMeeting.setRemoteVideoTarget(target)
    }

    private fun emitChatMessage(user: UserInfo, message: String, timestamp: Date) {
        val chatMessage = if (user.id == eyesonMeeting.getUserInfo()?.id) {
            OutgoingMessage(message, timestamp)
        } else {
            IncomingMessage(message, user.name, timestamp, user.avatar)
        }

        _chatMessages.value = emptyList<ChatMessage>() + chatMessage + _chatMessages.value
    }

    private fun isVideoEnabled(): Boolean {
        return eyesonMeeting.isVideoEnabled()
    }

    private fun isMicrophoneEnabled(): Boolean {
        return eyesonMeeting.isMicrophoneEnabled()
    }

    fun isWideScreen(): Boolean {
        return eyesonMeeting.isWidescreen()
    }

    fun toggleLocalVideo() {
        setLocalVideoEnabled(!isVideoEnabled())
    }

    fun setLocalVideoEnabled(enabled: Boolean) {
        lastCameraState = enabled
        _cameraActive.value = enabled
        eyesonMeeting.setVideoEnabled(enabled)
    }

    private fun setLocalAudioEnabled(enabled: Boolean) {
        _microphoneActive.value = enabled
        eyesonMeeting.setMicrophoneEnabled(enabled)
    }

    fun toggleLocalMicrophone() {
        setLocalAudioEnabled(!isMicrophoneEnabled())
    }

    fun setRemoteAudioEnabled(enabled: Boolean) {
        _remoteAudioActive.value = enabled
        eyesonMeeting.setRemoteAudioEnabled(enabled)
    }

    fun toggleRemoteAudio() {
        setRemoteAudioEnabled(!_remoteAudioActive.value)
    }

    fun muteAll() {
        eyesonMeeting.sendMuteOthers()
    }

    fun switchCamera() {
        eyesonMeeting.switchCamera()
    }

    /**
     * `videoCodecHardwareAcceleration` is not forwarded because it is an `SdkOptions` value and
     * can only be set when the meeting is created.
     */
    fun applyVideoOptions() {
        val settings = _videoSettings.value
        Timber.d(
            "%snull", "applyVideoOptions: resolution ${settings.resolutions.selected.resolution}; " +
                    "fps ${settings.fps.selected}; maxBitrate ${settings.maxBitrate.selected}; "
        )
        eyesonMeeting.updateVideoOptions(
            videoResolution = settings.resolutions.selected.resolution,
            videoFps = settings.fps.selected,
            videoMaxBitrate = settings.maxBitrate.selected,
            scaleResolutionDownBy = settings.scaleDownBy.selected
        )
    }

    fun resetVideoOptions() {
        _videoSettings.value = videoSettingsState(eyesonMeeting.isWidescreen())
        applyVideoOptions()
    }

    fun applyScreenShareOptions() {
        val settings = _screenShareSettings.value
        Timber.d(
            "%snull", "applyScreenShareOptions: resolution ${settings.resolutions.selected.resolution}; " +
                    "fps ${settings.fps.selected}; maxBitrate ${settings.maxBitrate.selected}; "
        )
        eyesonMeeting.updateScreenShareOptions(
            screenShareFps = settings.fps.selected,
            screenShareResolution = settings.resolutions.selected.resolution,
            scaleResolutionDownBy = settings.scaleDownBy.selected,
            videoMaxBitrate = settings.maxBitrate.selected
        )
    }

    fun resetScreenShareOptions() {
        _screenShareSettings.value = screenShareSettingsState()
        applyScreenShareOptions()
    }

    /**
     * Logs the API's answer; the layout that is then active arrives as [LayoutUpdated].
     */
    fun applyLayout() {
        val settings = _layoutSettings.value
        val preset = settings.presets.selected
        val custom = !settings.fillAutomatically && !preset.isAuto
        val layout = Layout(
            // AUTO fills the spots left empty with the other participants, CUSTOM keeps them empty.
            mode = if (custom) LayoutMode.CUSTOM else LayoutMode.AUTO,
            name = preset.name,
            map = preset.map,
            // One entry per spot, in the order of the spots: a participant's id, or "" for an
            // empty spot.
            users = settings.assignment.takeUnless { preset.isAuto },
            showNames = settings.showNames,
            voiceActivation = settings.voiceActivation
        )
        Timber.d("applyLayout: $layout")
        viewModelScope.launch {
            val layoutResponse = eyesonMeeting.setLayout(layout)
            addEvent(
                "setLayout: layoutResponse $layoutResponse",
                error = !layoutResponse.isSuccessful()
            )
        }
    }

    /** Lists the image sources in the meeting now, and offers them for the layout's spots. */
    private fun showImageSources(imageSources: List<ImageSource>) {
        _imageSources.value = imageSources
        val placeable = imageSources.mapNotNull { LayoutImageSource.of(it.imageSourceId, it.name) }
        _layoutSettings.update { it.withImageSources(placeable) }
    }

    /**
     * Shows the image at [url] in the meeting, or updates the image source with [imageSourceId].
     * Logs the API's answer; the image sources then in the meeting arrive as
     * [ImageSourcesUpdated].
     *
     * @param onSuccess Called on the main thread once the API has accepted the request; not if it
     *                  wasn't sent or failed.
     */
    fun setImageSource(
        url: String,
        imageSourceId: String?,
        name: String?,
        objectFit: LayoutFitting,
        refreshIntervalSeconds: Int,
        onSuccess: () -> Unit,
    ) {
        requestImageSource("setImageSource") {
            val response = eyesonMeeting.setImageSource(
                url = url,
                imageSourceId = imageSourceId,
                name = name,
                objectFit = objectFit,
                refreshIntervalSeconds = refreshIntervalSeconds
            )
            addEvent(
                "setImageSource: $imageSourceId; url $url; imageSourceResponse $response",
                error = !response.isSuccessful()
            )
            if (response.isSuccessful()) {
                onSuccess()
            }
        }
    }

    /**
     * Uploads the image file at [uri], e.g. one the user picked, like [setImageSource] does with
     * a URL. A file in a format eyeson doesn't take or one that can't be read is logged as an error
     * instead. Whether a file is too large is up to eyeson, whose answer is logged.
     *
     * @param onSuccess Called on the main thread once the API has accepted the upload; not if it
     *                  wasn't sent or failed.
     */
    fun uploadImageSource(
        uri: Uri,
        imageSourceId: String?,
        name: String?,
        objectFit: LayoutFitting,
        onSuccess: () -> Unit,
    ) {
        requestImageSource("uploadImageSource") {
            val image = when (val picked = readImage(uri)) {
                is PickedImage.Read -> picked

                is PickedImage.Unsupported -> {
                    addEvent(
                        "uploadImageSource: $imageSourceId; not a supported image: " +
                                picked.mimeType,
                        error = true
                    )
                    return@requestImageSource
                }

                is PickedImage.Unreadable -> {
                    addEvent(
                        "uploadImageSource: $imageSourceId; the file can't be read: " +
                                picked.reason,
                        error = true
                    )
                    return@requestImageSource
                }
            }
            val response = eyesonMeeting.uploadImageSource(
                image = image.bytes,
                format = image.format,
                imageSourceId = imageSourceId,
                name = name,
                objectFit = objectFit
            )
            addEvent(
                "uploadImageSource: $imageSourceId; ${image.format}, ${image.bytes.size} bytes; " +
                        "imageSourceResponse $response",
                error = !response.isSuccessful()
            )
            if (response.isSuccessful()) {
                onSuccess()
            }
        }
    }

    /** Reads the image file at [uri]. */
    private suspend fun readImage(uri: Uri): PickedImage = withContext(Dispatchers.IO) {
        val contentResolver = application.contentResolver
        try {
            val mimeType = contentResolver.getType(uri)
            val format = ImageSourceFormat.fromMimeType(mimeType)
                ?: return@withContext PickedImage.Unsupported(mimeType)

            val input = contentResolver.openInputStream(uri)
                ?: return@withContext PickedImage.Unreadable("no content")
            PickedImage.Read(input.use { it.readBytes() }, format)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "readImage: reading the picked file failed")
            // Only the type: the message may contain the file's path.
            PickedImage.Unreadable(e::class.simpleName ?: "error")
        }
    }

    /**
     * Removes the image source with [imageSourceId] and logs the API's answer; the removal arrives
     * as [ImageSourcesUpdated].
     */
    fun removeImageSource(imageSourceId: String) {
        requestImageSource("removeImageSource") {
            val response = eyesonMeeting.removeImageSource(imageSourceId)
            addEvent(
                "removeImageSource: $imageSourceId; imageSourceResponse $response",
                error = !response.isSuccessful()
            )
        }
    }

    /**
     * Runs [request] unless another image source request is still running. The UI doesn't offer
     * one meanwhile, see [imageSourceBusy], so that is only logged.
     */
    private fun requestImageSource(name: String, request: suspend () -> Unit) {
        if (!_imageSourceBusy.compareAndSet(expect = false, update = true)) {
            addEvent("$name: not sent, another image source request is still running", true)
            return
        }
        viewModelScope.launch {
            try {
                request()
            } finally {
                _imageSourceBusy.value = false
            }
        }
    }

    fun sendChatMessage(message: String) {
        eyesonMeeting.sendChatMessage(message)
    }

    fun getEventsClip(): ClipData {
        return ClipData.newPlainText(
            "Eyeson SDK event log", "${
                _events.value.map {
                    "$it\n"
                }
            }")
    }

    fun clearLog() {
        _events.value = emptyList()
    }

    private fun startAudioManager() {
        audioManager.start(object : EyesonAudioManager.AudioManagerEvents {
            override fun onAudioDeviceChanged(
                selectedAudioDevice: EyesonAudioManager.AudioDevice,
                availableAudioDevices: Set<EyesonAudioManager.AudioDevice>,
            ) {
                Timber.d("onAudioManagerDevicesChanged: $availableAudioDevices, selected: $selectedAudioDevice")

                _audioDevices.value = availableAudioDevices.map {
                    val title = when (it) {
                        EyesonAudioManager.AudioDevice.Bluetooth -> R.string.bluetooth_device
                        EyesonAudioManager.AudioDevice.Earpiece -> R.string.ear_piece
                        EyesonAudioManager.AudioDevice.None -> R.string.none
                        EyesonAudioManager.AudioDevice.SpeakerPhone -> R.string.speaker_phone
                        EyesonAudioManager.AudioDevice.WiredHeadset -> R.string.wired_headset
                    }

                    AudioDevice(
                        application.getString(title),
                        it == selectedAudioDevice,
                        { audioManager.selectAudioDevice(it) })
                }
            }
        })
    }

    /**
     * Logs the result, with the presentation answer; the presentation arrives as
     * [PresentationUpdated]. Ignored while a share is starting.
     */
    fun startScreenShare(
        mediaProjectionPermissionResultData: Intent,
        notificationId: Int,
        notification: Notification,
    ) {
        if (_screenShareStarting.value) {
            return
        }
        _screenShareStarting.value = true
        viewModelScope.launch {
            val screenShareResult = try {
                eyesonMeeting.startScreenShare(
                    EyesonMeeting.ScreenShareInfo(
                        mediaProjectionPermissionResultData,
                        notificationId,
                        notification
                    ),
                    asPresentation = screenCaptureAsPresentation
                )
            } finally {
                _screenShareStarting.value = false
            }

            // NotStarted only means this call started nothing; an earlier share may still run.
            _screenShareActive.value = eyesonMeeting.isScreenShareActive()
            addEvent(
                "startScreenShare: screenShareResult $screenShareResult",
                error = when (screenShareResult) {
                    is EyesonMeeting.ScreenShareResult.Started ->
                        screenShareResult.presentationResponse?.isSuccessful() == false

                    EyesonMeeting.ScreenShareResult.NotStarted -> true
                }
            )
        }
    }

    /**
     * Logs the API's answer; the presentation that is then running arrives as
     * [PresentationUpdated].
     */
    fun setVideoAsPresentation() {
        if (eyesonMeeting.isScreenShareActive() && screenCaptureAsPresentation) {
            viewModelScope.launch {
                val presentationResponse = eyesonMeeting.setVideoAsPresentation()
                addEvent(
                    "setVideoAsPresentation: presentationResponse $presentationResponse",
                    error = !presentationResponse.isSuccessful()
                )
            }
        }
    }

    fun stopScreenShare() {
        _screenShareActive.value = false
        eyesonMeeting.stopScreenShare(true)
    }

    /**
     * Logs the API's answer; the end of the presentation arrives as [PresentationUpdated].
     */
    fun stopFullScreenPresentation() {
        viewModelScope.launch {
            val presentationResponse = eyesonMeeting.stopPresentation()
            addEvent(
                "stopPresentation: presentationResponse $presentationResponse",
                error = !presentationResponse.isSuccessful()
            )
        }
    }

    /**
     * Logs the API's answer; the playbacks that are then running arrive as [MediaPlayback].
     */
    fun startVideoPlayback(
        url: String,
        replaceOwnVideo: Boolean,
        playAudio: Boolean,
        name: String? = null,
        playerId: String = UUID.randomUUID().toString(),
    ): String {
        requestedPlayId = playerId
        viewModelScope.launch {
            val mediaPlaybackResponse = eyesonMeeting.startVideoPlayback(
                url = url,
                name = name,
                playId = playerId,
                replacedUser = if (replaceOwnVideo) {
                    eyesonMeeting.getUserInfo()
                } else {
                    null
                },
                audio = playAudio
            )
            addEvent(
                "startVideoPlayback: playId $playerId mediaPlaybackResponse $mediaPlaybackResponse",
                error = !mediaPlaybackResponse.isSuccessful()
            )
        }

        return playerId
    }

    /**
     * Logs the API's answer; the playbacks that are then running arrive as [MediaPlayback].
     */
    fun stopVideoPlayback() {
        viewModelScope.launch(Dispatchers.Main) {
            localExoPlayer.pause()
            localExoPlayer.clearMediaItems()
        }
        // Mirrors the local player, stopped whatever eyeson answers.
        _localVideoPlaybackActive.value = false
        val playId = _localVideoPlaybackPlayId.value ?: return
        viewModelScope.launch {
            val mediaPlaybackResponse = eyesonMeeting.stopVideoPlayback(playId)
            addEvent(
                "stopVideoPlayback: playId $playId mediaPlaybackResponse $mediaPlaybackResponse",
                error = !mediaPlaybackResponse.isSuccessful()
            )
            // NOT_FOUND: the playback is gone, e.g. ended on its own. On other failures the playId
            // is kept so stopping can be retried.
            if (mediaPlaybackResponse.isSuccessful() ||
                mediaPlaybackResponse == MediaPlaybackResponse.NOT_FOUND
            ) {
                _localVideoPlaybackPlayId.value = null
            }
        }
    }

    fun pauseExoPlayers() {
        val pausePayer = { exoPlayer: ExoPlayer ->
            viewModelScope.launch(Dispatchers.Main) {
                when (exoPlayer.playbackState) {
                    STATE_BUFFERING, STATE_READY -> {
                        exoPlayer.pause()
                        exoPlayer.clearMediaItems()
                    }

                    else -> Unit
                }
            }
        }

        pausePayer(localExoPlayer)
        _localVideoPlaybackActive.value = false

        pausePayer(remoteExoPlayer)
        _remoteVideoPlaybackActive.value = false
    }


    private fun listAvailableCameras() {
        val cameraManager = application.getSystemService(CAMERA_SERVICE) as CameraManager
        val availableCameras = cameraManager.cameraIdList.map {
            val lensFacing = cameraManager.getCameraCharacteristics(it).get(LENS_FACING).run {
                when (this) {
                    CameraCharacteristics.LENS_FACING_BACK -> "back"
                    CameraCharacteristics.LENS_FACING_FRONT -> "front"
                    else -> "external"
                }
            }

            mapOf(it to lensFacing)
        }
        Timber.d("Available cameras: $availableCameras")
    }


    /** What reading a picked image file gave. */
    private sealed interface PickedImage {
        class Read(val bytes: ByteArray, val format: ImageSourceFormat) : PickedImage
        class Unsupported(val mimeType: String?) : PickedImage
        class Unreadable(val reason: String) : PickedImage
    }

    companion object {
        const val PERMALINK_GUEST_POLLING_INTERVAL_MILLIS = 5_000L
    }
}

sealed interface MeetingState {
    data object Initial : MeetingState
    data object Connecting : MeetingState
    data object Connected : MeetingState
    data object Disconnected : MeetingState
    data class ConnectionFailed(val reason: CallRejectionReason) : MeetingState
    data class ConnectionTerminated(val reason: CallTerminationReason) : MeetingState
}

sealed class ChatMessage {
    data class OutgoingMessage(val text: String, val time: Date) : ChatMessage()
    data class IncomingMessage(
        val text: String,
        val from: String,
        val time: Date,
        val avatarUrl: String? = null,
    ) : ChatMessage()
}

data class EventEntry(val event: String, val time: Date, val error: Boolean = false)

data class AudioDevice(
    val title: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

data class Resolution(
    val resolution: VideoResolution,
    val label: String,
)

/**
 * One "pick one of N values" control. [onIndexChange] belongs to the control itself, the same way
 * [AudioDevice.onClick] does.
 */
data class SettingsRange<T>(
    val values: List<T>,
    val selectedIndex: Int,
    val onIndexChange: (Int) -> Unit,
) {
    val selected: T get() = values[selectedIndex]
}

data class VideoSettingsState(
    val resolutions: SettingsRange<Resolution>,
    val scaleDownBy: SettingsRange<Double>,
    val fps: SettingsRange<Int>,
    val maxBitrate: SettingsRange<Int>,
)

/**
 * Same controls as [VideoSettingsState], applied while screen sharing is the active source.
 */
data class ScreenShareSettingsState(
    val resolutions: SettingsRange<Resolution>,
    val scaleDownBy: SettingsRange<Double>,
    val fps: SettingsRange<Int>,
    val maxBitrate: SettingsRange<Int>,
)

/**
 * A layout the demo offers. [name] and [map] are both `null` for the automatic layout.
 *
 * @property standardSpots The spots in pixels of the 1280x960 stream, to draw them; `null` if the
 *                         layout has none there or they are not known.
 * @property widescreenSpots The same for the 1280x720 stream.
 * @property map The spots to send along. `null` for a predefined layout, which the API knows by
 *               its [name].
 */
data class LayoutPreset(
    val label: String,
    val name: String?,
    val standardSpots: List<MeetingOptions.LayoutMapEntry>? = null,
    val widescreenSpots: List<MeetingOptions.LayoutMapEntry>? = null,
    val map: List<MeetingOptions.LayoutMapEntry>? = null,
) {
    /**
     * A predefined layout, labelled with its API name: an identifier, not translatable text.
     */
    constructor(layout: LayoutName) : this(
        label = layout.apiName,
        name = layout.apiName,
        standardSpots = layout.standardMap,
        widescreenSpots = layout.widescreenMap,
    )

    val isAuto: Boolean get() = name == null && map == null

    /** The spots in the order of `Layout.users`; empty for the automatic layout. */
    fun spots(widescreen: Boolean): List<MeetingOptions.LayoutMapEntry> =
        (if (widescreen) widescreenSpots else standardSpots).orEmpty()

    /** Whether this is the layout [update] reports. */
    fun shows(update: LayoutUpdate): Boolean =
        name == update.name && (map != null) == update.map.isNotEmpty()

    companion object {
        /** A layout with its own spots, which are the same for both stream formats. */
        fun customMap(
            label: String,
            name: String?,
            map: List<MeetingOptions.LayoutMapEntry>,
        ): LayoutPreset = LayoutPreset(label, name, map, map, map)
    }
}

/** What was tapped first in the layout editor: the second tap says where it goes. */
sealed interface LayoutSelection {
    data class Participant(val userId: String) : LayoutSelection
    data class Spot(val index: Int) : LayoutSelection
}

/**
 * What the layout editor shows: a layout and who is in which of its spots, which
 * [MeetingViewModel.applyLayout] sends to the meeting. Every [LayoutUpdated] replaces it with the
 * layout the meeting uses.
 *
 * @property presets The layouts to pick from. A layout the demo doesn't offer is added at the end
 *                   while the meeting uses it.
 * @property widescreen Which of a preset's maps the meeting uses.
 * @property available Whether the meeting allows layout changes.
 * @property playbacks The playbacks running in the meeting that can be put into a spot.
 * @property imageSources The image sources in the meeting that can be put into a spot.
 * @property assignment Who is in which spot of the selected preset, as `Layout.users` takes it:
 *                      a participant's id, a playback's `playId`, an image source's
 *                      `imageSourceId`, or `""` for an empty spot.
 * @property selection What was tapped first in the editor; `null` if nothing is waiting for a
 *                     second tap.
 * @property fillAutomatically Whether eyeson puts the remaining participants, videos and images
 *                             into the spots left empty.
 * @property showNames Whether the video shows the participants' names.
 * @property voiceActivation Whether the spots follow who is speaking.
 */
data class LayoutSettingsState(
    val presets: SettingsRange<LayoutPreset>,
    val widescreen: Boolean = false,
    val available: Boolean = true,
    val playbacks: List<LayoutPlayback> = emptyList(),
    val imageSources: List<LayoutImageSource> = emptyList(),
    val assignment: List<String> = emptyList(),
    val selection: LayoutSelection? = null,
    val fillAutomatically: Boolean = true,
    val showNames: Boolean = true,
    val voiceActivation: Boolean = false,
) {
    val spots: List<MeetingOptions.LayoutMapEntry> get() = presets.selected.spots(widescreen)

    /** Keeps the participants in their spots as far as the new layout has them. */
    fun withPreset(index: Int): LayoutSettingsState = copy(
        presets = presets.copy(selectedIndex = index),
        assignment = assignment.fitTo(presets.values[index].spots(widescreen).size),
        selection = null
    )

    /**
     * Places the selected participant into the spot, or swaps it with the selected spot. Without
     * a selection the spot becomes the selection.
     */
    fun withSpotClicked(index: Int): LayoutSettingsState = when (val selected = selection) {
        is LayoutSelection.Participant ->
            copy(assignment = assignment.placing(selected.userId, index), selection = null)

        is LayoutSelection.Spot ->
            copy(assignment = assignment.swapping(selected.index, index), selection = null)

        null -> copy(selection = LayoutSelection.Spot(index))
    }

    /**
     * Places the participant into the selected spot. Without a selected spot the participant
     * becomes the selection, or stops being it when tapped again.
     */
    fun withParticipantClicked(userId: String): LayoutSettingsState =
        when (val selected = selection) {
            is LayoutSelection.Spot ->
                copy(assignment = assignment.placing(userId, selected.index), selection = null)

            else -> copy(
                selection = LayoutSelection.Participant(userId).takeUnless { it == selected }
            )
        }

    fun withSelectedSpotCleared(): LayoutSettingsState = when (val selected = selection) {
        is LayoutSelection.Spot ->
            copy(assignment = assignment.placing("", selected.index), selection = null)

        else -> this
    }

    /**
     * Empties the spots of participants who left the meeting, of playbacks that ended, or of
     * image sources that were removed.
     */
    fun withoutSources(ids: Collection<String>): LayoutSettingsState = copy(
        assignment = assignment.map { if (it in ids) "" else it },
        selection = selection.takeUnless {
            it is LayoutSelection.Participant && it.userId in ids
        }
    )

    /** Offers [running] for the spots and empties the spots of the playbacks that ended. */
    fun withPlaybacks(running: List<LayoutPlayback>): LayoutSettingsState =
        withoutGone(
            before = playbacks.map { it.playId },
            now = running.map { it.playId }
        ).copy(playbacks = running)

    /** Offers [present] for the spots and empties the spots of the image sources removed. */
    fun withImageSources(present: List<LayoutImageSource>): LayoutSettingsState =
        withoutGone(
            before = imageSources.map { it.imageSourceId },
            now = present.map { it.imageSourceId }
        ).copy(imageSources = present)

    /** Empties the spots of the ids in [before] that are not in [now] any more. */
    private fun withoutGone(before: List<String>, now: List<String>): LayoutSettingsState {
        val nowIds = now.toSet()
        return withoutSources(before.filterNot { it in nowIds })
    }
}

/**
 * A playback that can be put into a spot of a layout like a participant.
 *
 * @property playId The `playId` it was started with, which `Layout.users` takes for its spot.
 * @property name Its name, `null` if it was started without one.
 */
data class LayoutPlayback(val playId: String, val name: String?) {
    companion object {
        /** `null` for a playback without a `playId`, which a layout can't refer to. */
        fun of(playId: String?, name: String?): LayoutPlayback? =
            playId?.takeIf { it.isNotEmpty() }?.let { LayoutPlayback(it, name) }
    }
}

/**
 * An image source that can be put into a spot of a layout like a participant.
 *
 * @property imageSourceId Its `imageSourceId`, which `Layout.users` takes for its spot.
 * @property name Its name, `null` if it has none.
 */
data class LayoutImageSource(val imageSourceId: String, val name: String?) {
    companion object {
        /**
         * `null` for an image source without an ID, which a layout can't refer to. A blank name
         * counts as none.
         */
        fun of(imageSourceId: String?, name: String?): LayoutImageSource? =
            imageSourceId?.takeIf { it.isNotEmpty() }?.let { id ->
                LayoutImageSource(id, name?.takeIf { it.isNotBlank() })
            }
    }
}

private fun List<String>.fitTo(count: Int): List<String> = List(count) { getOrElse(it) { "" } }

/** Puts [userId] into the spot at [index], taking it out of the spot it was in. */
private fun List<String>.placing(userId: String, index: Int): List<String> =
    mapIndexed { i, current ->
        when {
            i == index -> userId
            current == userId -> ""
            else -> current
        }
    }

private fun List<String>.swapping(first: Int, second: Int): List<String> {
    if (first !in indices || second !in indices) {
        return this
    }
    return toMutableList().also {
        it[first] = this[second]
        it[second] = this[first]
    }
}

