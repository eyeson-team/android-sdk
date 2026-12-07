# Eyeson Android SDK

Documentation for the [Android SDK](https://docs.eyeson.com/docs/android/intro) 

## Prerequisites

A webservice to host and maintain Eyeson meetings is required.
The Eyeson Android SDK acts as communication client for a valid meeting room *accessKey* or *guestToken*.
The respective keys can be obtained in exchange for an API key.
See API documentation at [Eyeson developers](https://docs.eyeson.com/docs/rest/intro/).

# Installation
Add [JitPack](https://jitpack.io/) to your root `build.gradle` at the end of repositories:
```gradle
allprojects {
	repositories {
		...
		maven { url 'https://jitpack.io' }
	}
}
```

Add the dependency to your app-level `build.gradle`. Latest version: [![](https://jitpack.io/v/eyeson-team/android-sdk.svg)](https://jitpack.io/#eyeson-team/android-sdk)

```gradle
dependencies {
	implementation 'com.github.eyeson-team:android-sdk:VERSION'
}
```

# Usage
Check out the [documentation](https://docs.eyeson.com/docs/android/intro) for more detailed information about usage, events and references.


The following section shows the basic steps to join a meeting. Take a look at the sample app for the full implementation. [Compose sample](https://github.com/eyeson-team/android-sdk/tree/develop/app/src/main/java/com/eyeson/android) and [Basic View sample](https://github.com/eyeson-team/android-sdk/tree/develop/app/src/main/java/com/eyeson/android/ui/view)

### Permissions 

The Eyeson Android SDK uses the following permissions:
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
```
Add them to your manifest and make sure that you have requested the CAMERA and RECORD_AUDIO runtime
permission before joining a meeting. `join`, `joinAsGuest` and `connectPermalink` do not join if one
of them is missing; they return `JoinResult.MissingPermissions` with the missing ones instead. A
meeting that does not send video never opens the camera and one that does not send audio never
opens the microphone, so only the permission for what is actually sent is required (see
[Media directions](#media-directions)).

### Create meeting instance
```kotlin
val eyesonMeeting = EyesonMeeting(application)
```
### View
```xml
<com.eyeson.sdk.webrtc.VideoRenderer
    android:id="@+id/remoteVideo"
    android:layout_width="match_parent"
    android:layout_height="wrap_content" />

<com.eyeson.sdk.webrtc.VideoRenderer
    android:id="@+id/localVideo"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"/>
```
The SDK handles the EGL context internally, so `init()` takes no arguments.
```kotlin
localVideo.init()
localVideo.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)

remoteVideo.init()
remoteVideo.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
```

Renderers are independent of the meeting: the same views can be used again when an
`eyesonMeeting` instance joins another meeting. Release them with the view that holds them.
```kotlin
localVideo.release()
remoteVideo.release()
```

If your app renders or encodes video of its own, put its `EglBase` into the same share group as
the SDK's by creating it from `EyesonMeeting.eglBaseContext`. That is what keeps zero copy
rendering between your GL code and the SDK.
```kotlin
val appEglBase = EglBase.create(EyesonMeeting.eglBaseContext)
```
The SDK owns one EGL context per process. It is created on first use and never released, so
`eglBaseContext` is valid at any point: before the first `VideoRenderer`, without a meeting, and
after the last one left. There is no call order to get right.

If your app has to be the *root* of the share group rather than join the SDK's, hand your own
`EglBase` over instead. It stays yours to release and has to outlive every meeting and renderer.
Because the EGL context is process wide, it only arrives in time if nothing else of the SDK has
touched EGL yet — no `VideoRenderer.init()`, no earlier `EyesonMeeting`, and no earlier read of
`eglBaseContext`, which creates the context too. A later meeting carrying a different `EglBase`
throws an `IllegalStateException`. So the two are an either-or: own the share group this way, or
join the SDK's with `eglBaseContext`, never one after the other. Most apps do not need to own it;
joining has no such constraint.
```kotlin
val eyesonMeeting = EyesonMeeting(
    application = application,
    sdkOptions = SdkOptions(eglBase = myEglBase)
)
```

`SdkOptions` also carries the API endpoint (`apiUrl`), which defaults to the one of the build
flavor, and `videoCodecHardwareAcceleration`, which switches the video encoder and decoder to the
software codecs when set to `false`. Both are applied when the meeting is created.

### Events
All meeting events are delivered through the `events` flow. Nothing is replayed, so start collecting
before you join, otherwise the events of the joining phase are missed.
```kotlin
lifecycleScope.launch {
    eyesonMeeting.events.collect { event ->
        when (event) {
            is MeetingJoined -> Log.d(TAG, "joined")
            is MeetingTerminated -> Log.d(TAG, "terminated: ${event.callTerminationReason}")
            is ChatMessageReceived -> Log.d(TAG, "${event.user.name}: ${event.message}")
            else -> Unit
        }
    }
}
```

### Join meeting
The return value says whether the meeting is being joined. Only `JoinResult.Joining` means it is;
the outcome itself is reported through `events`.
```kotlin
when (val joinResult = eyesonMeeting.join(
    accessKey = accessKey,
    frontCamera = true,
    local = localVideo,
    remote = remoteVideo
)) {
    EyesonMeeting.JoinResult.Joining -> Unit // the outcome arrives on events

    is EyesonMeeting.JoinResult.MissingPermissions ->
        requestPermissions(
            joinResult.permissions.map { it.permissions }.toTypedArray(),
            RC_PERMISSIONS
        )

    EyesonMeeting.JoinResult.AlreadyJoined -> Unit // this instance is busy; see below
}
```
An instance holds one meeting at a time. Joining while one is running does nothing and returns
`AlreadyJoined` — the running meeting is untouched. To join a different meeting, either call
`leave()` on this instance first or use a separate `EyesonMeeting`: the limit is one meeting per
instance, not one per app. An instance whose meeting has ended needs neither — after
`MeetingJoinFailed` or `MeetingTerminated` the SDK has already left, so it can join again
immediately.

### Media directions
`mediaOptions` chooses whether audio and video are sent and received: `MediaOptions(sendAudio,
receiveAudio, sendVideo, receiveVideo)`, all `true` by default. They are fixed for the duration of
the meeting, and at least one of them has to be `true`. `getMediaOptions()` returns the ones of the
running meeting.

- Without `sendVideo` no camera is opened. It takes precedence over `videoEnabledOnStart` and a
  `screenShareInfo` passed for the start, and `setVideoEnabled`, `switchCamera`, `switchCameraTo`
  and `startScreenShare` do nothing.
- Without `sendAudio` no microphone is opened. It takes precedence over `microphoneEnabledOnStart`,
  and `setMicrophoneEnabled` does nothing.

Turning off both video directions joins a meeting without any video at all: no camera is opened, no
video is sent and none is received.
```kotlin
eyesonMeeting.join(
    accessKey = accessKey,
    frontCamera = true,
    local = null,
    remote = null,
    mediaOptions = MediaOptions(sendVideo = false, receiveVideo = false)
)
```
A listen-only participant sends nothing and needs neither CAMERA nor RECORD_AUDIO:
```kotlin
mediaOptions = MediaOptions(sendAudio = false, sendVideo = false)
```

### Layout
`setLayout` changes the layout of the meeting's video stream for everyone. It suspends until the API
has answered and returns that answer. `LayoutUpdate.available` tells whether the meeting allows
layout changes.
```kotlin
lifecycleScope.launch {
    val response = eyesonMeeting.setLayout(Layout(name = LayoutName.FOUR.apiName))
    if (!response.isSuccessful()) {
        Log.w(TAG, "layout not set: $response")
    }
}
```
`Layout()` goes back to the automatic layout, which switches between predefined layouts as
participants join and leave.
`LayoutMode.CUSTOM` keeps participants where they are put. It needs a `name` or a `map`, and one
`users` entry per spot: a participant's `UserInfo.id`, or `""` to leave the spot empty. A `map`
places the spots in pixels of the 1280x720 (widescreen) or 1280x960 stream; with a map, `name` can
be anything and is reported back as `LayoutUpdate.name`.
```kotlin
eyesonMeeting.setLayout(
    Layout(
        mode = LayoutMode.CUSTOM,
        name = "side-by-side",
        map = listOf(
            MeetingOptions.LayoutMapEntry(0, 0, 640, 720, LayoutFitting.COVER),
            MeetingOptions.LayoutMapEntry(640, 0, 640, 720, LayoutFitting.CONTAIN)
        ),
        users = listOf(presenter.id, "")
    )
)
```
Properties left at `null` are not sent, so the API's defaults apply. All options are described in
the [layout reference](https://docs.eyeson.com/docs/rest/references/layout).

`LayoutUpdated` reports the active layout: once right after `MeetingJoining`, then whenever it
changes, no matter who changed it. Its `LayoutUpdate` is the layout part of the meeting's options,
which `OptionsUpdated` still carries in full.
```kotlin
is LayoutUpdated -> Log.d(TAG, "layout ${event.layoutUpdate.name}: ${event.layoutUpdate.users}")
```
`LayoutUpdate.map` is empty for a predefined layout; `LayoutName` knows its spots, in the order of
`users`. A layout may exist only for widescreen or only for 4:3, in which case `map` returns `null`
for the other.
```kotlin
val update = event.layoutUpdate
val spots = LayoutName.fromApiName(update.name)?.map(eyesonMeeting.isWidescreen()) ?: update.map
```

### Image sources
An image source shows a PNG, JPEG, WEBP or SVG image in the meeting's video, in a spot of its own.
`setImageSource` has eyeson load it from a public URL, `uploadImageSource` uploads it. Like
`setLayout`, both suspend until the API has answered and return that answer. An `imageSourceId`
that is already in use updates that image source in place.
```kotlin
lifecycleScope.launch {
    val response = eyesonMeeting.setImageSource(
        url = "https://example.com/dashboard.png",
        imageSourceId = "dashboard",
        name = "Dashboard",
        objectFit = LayoutFitting.CONTAIN,
        refreshIntervalSeconds = 30 // reloads the image every 30 seconds; URLs only
    )
    if (!response.isSuccessful()) {
        Log.w(TAG, "image source not set: $response")
    }
}
```
An upload takes the image's bytes and their `ImageSourceFormat`, which
`ImageSourceFormat.fromMimeType` gets from a MIME type, e.g. the one of a picked file.
```kotlin
lifecycleScope.launch {
    val format = ImageSourceFormat.fromMimeType(contentResolver.getType(uri)) ?: return@launch
    val image = withContext(Dispatchers.IO) {
        contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } ?: return@launch
    eyesonMeeting.uploadImageSource(image, format, imageSourceId = "floor-plan")
}
```
`removeImageSource` removes an image source again, no matter who added it, e.g. later when the
user is done with it.
```kotlin
lifecycleScope.launch {
    eyesonMeeting.removeImageSource("floor-plan")
}
```
`ImageSourcesUpdated` lists every image source in the meeting whenever one is added, updated or
removed, no matter who changed it. The ones present at join time are
`MeetingInfoInitial.imageSources`.
```kotlin
is ImageSourcesUpdated -> Log.d(TAG, "images: ${event.imageSources.map { it.imageSourceId }}")
```
An `imageSourceId` in `Layout.users` puts the image into that spot of a custom layout, as a
participant's `UserInfo.id` does for them.
```kotlin
eyesonMeeting.setLayout(
    Layout(
        mode = LayoutMode.CUSTOM,
        name = LayoutName.TWO.apiName,
        users = listOf(presenter.id, "dashboard")
    )
)
```
