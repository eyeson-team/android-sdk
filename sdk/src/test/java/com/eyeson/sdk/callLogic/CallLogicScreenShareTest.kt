package com.eyeson.sdk.callLogic

import android.app.Application
import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.os.Binder
import com.eyeson.sdk.di.NetworkModule
import com.eyeson.sdk.model.api.MeetingDto
import com.eyeson.sdk.network.fixture
import com.eyeson.sdk.options.AudioOptions
import com.eyeson.sdk.options.MediaOptions
import com.eyeson.sdk.options.ScreenShareOptions
import com.eyeson.sdk.options.VideoOptions
import com.eyeson.sdk.service.ScreenCapturerService
import com.eyeson.sdk.utils.TestLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/**
 * Pins that [CallLogic.startScreenShare] never waits forever: every way a share ends before it
 * captures returns `false`, also for a share started from the previous one's continuation, and a
 * late callback of an ended share leaves the next one alone. Paths into WebRTC (a connected
 * service, [CallLogic.stopScreenShare], [CallLogic.disconnectCall]) need native code and are left
 * to the demo app; they use the same endScreenShare().
 *
 * The service never really connects: Robolectric posts that to the main looper, which isn't run.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CallLogicScreenShareTest {

    private lateinit var application: Application
    private lateinit var service: ComponentName
    private lateinit var notification: Notification

    @BeforeTest
    fun setUp() {
        TestLogger.install()
        application = RuntimeEnvironment.getApplication()
        service = ComponentName(application, ScreenCapturerService::class.java)
        notification = Notification.Builder(application, "screen_share").build()
    }

    @Test
    fun startWithoutSendingVideoReturnsFalse() = runTest {
        val callLogic = callLogic(MediaOptions(sendVideo = false))

        assertFalse(callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification))
        assertTrue(shadowOf(application).boundServiceConnections.isEmpty())
    }

    @Test
    fun serviceThatCannotBeBoundEndsTheWaitAndReleasesTheConnection() = runTest {
        shadowOf(application).declareComponentUnbindable(service)
        val callLogic = callLogic()

        assertFalse(callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification))
        // A failed bindService() still requires releasing the connection.
        assertEquals(1, shadowOf(application).unboundServiceConnections.size)
    }

    @Test
    fun shareThatEndsBeforeItCapturesEndsTheWait() = runTest {
        val callLogic = callLogic()

        val started = async { callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification) }
        runCurrent()
        val connection = shadowOf(application).boundServiceConnections.single()

        // A second share is refused while the first is starting.
        assertFalse(callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification))
        assertFalse(started.isCompleted)

        connection.onBindingDied(service)

        assertFalse(started.await())
        assertEquals(listOf(connection), shadowOf(application).unboundServiceConnections)
    }

    @Test
    fun serviceWithoutBinderEndsTheWait() = runTest {
        val callLogic = callLogic()

        val started = async { callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification) }
        runCurrent()
        shadowOf(application).boundServiceConnections.single().onNullBinding(service)

        assertFalse(started.await())
    }

    // Unconfined: ending the first share resumes its caller inside that call, like
    // Dispatchers.Main.immediate.
    @Test
    fun shareStartedRightAfterTheLastOneEndedEndsTheWaitToo() = runTest(UnconfinedTestDispatcher()) {
        val callLogic = callLogic()
        var retried: Boolean? = null

        launch {
            assertFalse(callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification))
            retried = callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification)
        }
        val first = shadowOf(application).boundServiceConnections.single()

        first.onBindingDied(service)
        val retry = shadowOf(application).boundServiceConnections.last()
        assertNotSame(first, retry)
        retry.onBindingDied(service)

        assertEquals(false, retried)
    }

    @Test
    fun serviceThatConnectsAfterItsShareEndedIsIgnored() = runTest {
        val callLogic = callLogic()

        val first = async { callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification) }
        runCurrent()
        val connection = shadowOf(application).boundServiceConnections.single()
        connection.onBindingDied(service)
        assertFalse(first.await())

        // A plain Binder: casting it to the service's binder would throw.
        connection.onServiceConnected(service, Binder())

        // Nothing was left behind, so the next share isn't refused.
        val next = async { callLogic.startScreenShare(Intent(), NOTIFICATION_ID, notification) }
        runCurrent()
        assertFalse(next.isCompleted)
        shadowOf(application).boundServiceConnections.last().onBindingDied(service)
        assertFalse(next.await())
    }

    private fun callLogic(mediaOptions: MediaOptions = MediaOptions()) = CallLogic(
        meeting = NetworkModule.json.decodeFromString(MeetingDto.serializer(), fixture("meeting.json")),
        context = application,
        audioOptions = AudioOptions(),
        videoOptions = VideoOptions(),
        screenShareOptions = ScreenShareOptions(),
        videoCodecHardwareAcceleration = true,
        mediaOptions = mediaOptions,
    )

    private companion object {
        const val NOTIFICATION_ID = 1
    }
}
