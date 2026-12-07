package com.eyeson.sdk.network

import app.cash.turbine.test
import com.eyeson.sdk.di.NetworkModule
import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.LayoutMode
import com.eyeson.sdk.model.local.api.LayoutUpdate
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.model.local.api.UserInfo
import com.eyeson.sdk.model.local.api.toLayoutUpdate
import com.eyeson.sdk.model.local.base.LocalBaseCommand
import com.eyeson.sdk.model.local.meeting.BroadcastUpdateLocal
import com.eyeson.sdk.model.local.meeting.CustomMessageLocal
import com.eyeson.sdk.model.local.meeting.ImageSourceUpdateLocal
import com.eyeson.sdk.model.local.meeting.MeetingLockedLocal
import com.eyeson.sdk.model.local.meeting.MuteLocalAudioLocal
import com.eyeson.sdk.model.local.meeting.OptionsUpdateLocal
import com.eyeson.sdk.model.local.meeting.PlaybackUpdateLocal
import com.eyeson.sdk.model.local.meeting.PresentationUpdateLocal
import com.eyeson.sdk.model.local.meeting.RecordingLocal
import com.eyeson.sdk.model.local.meeting.RoomReady
import com.eyeson.sdk.model.local.meeting.RoomSetup
import com.eyeson.sdk.model.local.meeting.SnapshotUpdateLocal
import com.eyeson.sdk.model.local.sepp.ChatIncoming
import com.eyeson.sdk.model.local.ws.WsOpen
import com.eyeson.sdk.model.meeting.base.MeetingBaseCommandDto
import com.eyeson.sdk.model.meeting.base.UnknownMessageDto
import com.eyeson.sdk.model.meeting.incoming.MeetingMessagesIncomingTypes
import com.eyeson.sdk.utils.TestLogger
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import java.time.Instant
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertIsNot
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pins how each message type of the meeting socket reaches [MeetingConnection.events]. A message
 * whose fields don't match is dropped without an error, so a mismatch has to show up here.
 *
 * The fixtures in `resources/meeting/` are the examples of the Meeting Observer reference
 * (https://docs.eyeson.com/docs/rest/advanced/meeting_observer). `stfu`, `room_setup` and
 * `room_ready` aren't documented there and were captured from a live meeting. Identifiers, tokens
 * and personal data are replaced.
 */
class MeetingMessagesTest {

    private val server = MockWebServer()
    private val serverSocket = ServerSocket()
    private lateinit var connection: MeetingConnection

    @BeforeTest
    fun setUp() {
        TestLogger.install()
        server.start()
        connection = MeetingConnection(testMeeting(server))
    }

    @AfterTest
    fun tearDown() {
        connection.disconnect()
        server.close()
    }

    @Test
    fun everyMessageTypeHasAFixtureThatDecodes() {
        MeetingMessagesIncomingTypes.entries.forEach { type ->
            val message = NetworkModule.json.decodeFromString(
                MeetingBaseCommandDto.serializer(),
                envelope(meetingFixture(type.type))
            ).message

            assertNotNull(message, "${type.type} did not decode")
            assertIsNot<UnknownMessageDto>(message, "${type.type} has no serializer branch")
            assertEquals(type.type, message.type)
        }
    }

    @Test
    fun chatIsAttributedToTheSendersClientId() = runTest {
        assertEquals(
            ChatIncoming(
                userId = "signaling-2",
                content = "Hello world!",
                messageId = "",
                timestamp = date("2023-12-11T09:59:33.892Z")
            ),
            receive(meetingFixture("chat"))
        )
    }

    @Test
    fun customMessageMapsContentSenderAndTime() = runTest {
        assertEquals(
            CustomMessageLocal(
                content = "Your custom message",
                createdAt = date("2023-12-11T10:01:49.353Z"),
                userId = "signaling-2"
            ),
            receive(meetingFixture("custom"))
        )
    }

    @Test
    fun messagesSentThroughTheApiAreAttributedWithoutTheirLegacySipDomain() = runTest {
        val legacyId = "signaling-2@integrations.visocon.com"

        val received = receiveAll(
            meetingFixture("chat").replacing("signaling-2", legacyId),
            meetingFixture("custom").replacing("signaling-2", legacyId),
        )

        assertEquals("signaling-2", assertIs<ChatIncoming>(received[0]).userId)
        assertEquals("signaling-2", assertIs<CustomMessageLocal>(received[1]).userId)
    }

    @Test
    fun lockMapsBothStates() = runTest {
        val locked = meetingFixture("lock")

        assertEquals(
            listOf(MeetingLockedLocal(locked = true), MeetingLockedLocal(locked = false)),
            receiveAll(locked, locked.replacing("true", "false"))
        )
    }

    @Test
    fun snapshotUpdateMapsSnapshotsAndTheirCreator() = runTest {
        assertEquals(
            SnapshotUpdateLocal(
                listOf(
                    SnapshotUpdateLocal.Snapshot(
                        id = "snapshot-1",
                        name = "1702288734",
                        creator = JOHN_DOE,
                        createdAt = date("2023-12-11T09:58:54.498Z"),
                        downloadLink = "https://fs.example.test/meetings/meeting-1/snapshots/" +
                            "1702288734.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256"
                    )
                )
            ),
            receive(meetingFixture("snapshot_update"))
        )
    }

    @Test
    fun playbackUpdateMapsWhatIsPlayingAndNothingOnceItEnded() = runTest {
        assertEquals(
            listOf(
                PlaybackUpdateLocal(
                    listOf(
                        PlaybackUpdateLocal.PlaybackInternal(
                            url = "https://media.example.test/videos/demo-video.webm",
                            name = null,
                            playId = "demo-video",
                            replacementId = null,
                            audio = true,
                            loopCount = 0
                        )
                    )
                ),
                PlaybackUpdateLocal(emptyList())
            ),
            receiveAll(
                meetingFixture("playback_update"),
                """{"type":"playback_update","playing":[]}"""
            )
        )
    }

    @Test
    fun playbackWithoutOptionalFieldsGetsTheDefaultsOfStartPlayback() = runTest {
        val playback = assertIs<PlaybackUpdateLocal>(
            receive(
                """{"type":"playback_update","playing":[
                    {"url":"https://media.example.test/clip.mp4","loop_count":null}]}"""
            )
        ).playing.single()

        assertEquals(
            PlaybackUpdateLocal.PlaybackInternal(
                url = "https://media.example.test/clip.mp4",
                name = null,
                playId = null,
                replacementId = null,
                audio = false,
                loopCount = 0
            ),
            playback
        )
    }

    @Test
    fun imageSourceUpdateMapsEveryFieldAndNothingOnceTheLastWasRemoved() = runTest {
        assertEquals(
            listOf(
                ImageSourceUpdateLocal(
                    listOf(
                        ImageSource(
                            imageSourceId = "demo-image",
                            name = "Demo",
                            url = "https://media.example.test/images/demo-image.png",
                            contentType = "image/png",
                            // Sent uppercase.
                            objectFit = LayoutFitting.AUTO,
                            refreshIntervalSeconds = 0
                        )
                    )
                ),
                ImageSourceUpdateLocal(emptyList())
            ),
            receiveAll(
                meetingFixture("image_source_update"),
                """{"type":"image_source_update","image_sources":[]}"""
            )
        )
    }

    @Test
    fun imageSourceUpdateMapsTheObjectFitInEitherCaseAndTheRefreshInterval() = runTest {
        // The interval also as a decimal, which a JSON encoder may write for a whole number.
        val variants = listOf("COVER" to "30", "contain" to "30.0", "STRETCH" to "29.6")
            .map { (objectFit, refreshInterval) ->
                meetingFixture("image_source_update")
                    .replacing("\"object_fit\": \"AUTO\"", "\"object_fit\": \"$objectFit\"")
                    .replacing(
                        "\"refresh_interval\": null",
                        "\"refresh_interval\": $refreshInterval"
                    )
            }

        val imageSources = receiveAll(*variants.toTypedArray()).map {
            assertIs<ImageSourceUpdateLocal>(it).imageSources.single()
        }

        // An unknown fitting keeps the image source.
        assertEquals(
            listOf(LayoutFitting.COVER, LayoutFitting.CONTAIN, null),
            imageSources.map { it.objectFit }
        )
        assertEquals(listOf(30, 30, 30), imageSources.map { it.refreshIntervalSeconds })
    }

    @Test
    fun imageSourceWithoutOptionalFieldsGetsDefaults() = runTest {
        val imageSource = assertIs<ImageSourceUpdateLocal>(
            receive("""{"type":"image_source_update","image_sources":[{}]}""")
        ).imageSources.single()

        assertEquals(
            ImageSource(
                imageSourceId = null,
                name = null,
                url = null,
                contentType = null,
                objectFit = null,
                refreshIntervalSeconds = 0
            ),
            imageSource
        )
    }

    @Test
    fun recordingUpdateMapsTheFinishedRecording() = runTest {
        assertEquals(
            RecordingLocal(
                id = "recording-1",
                duration = 5,
                downloadLink = RECORDING_DOWNLOAD,
                // created_at is in seconds.
                createdAt = date("2023-12-11T09:50:18Z"),
                user = JOHN_DOE
            ),
            receive(meetingFixture("recording_update"))
        )
    }

    @Test
    fun recordingUpdateOfARunningRecordingHasNoDurationOrDownload() = runTest {
        val running = meetingFixture("recording_update")
            .replacing("\"duration\": 5", "\"duration\": null")
            .replacing("\"$RECORDING_DOWNLOAD\"", "null")

        val recording = assertIs<RecordingLocal>(receive(running))

        assertEquals(null, recording.duration)
        assertEquals(null, recording.downloadLink)
    }

    @Test
    fun broadcastsUpdateMapsTheBroadcastsAndNothingOnceTheyEnded() = runTest {
        assertEquals(
            listOf(
                BroadcastUpdateLocal(
                    listOf(
                        BroadcastUpdateLocal.Broadcast(
                            id = "generic",
                            platform = "generic",
                            playerUrl = "",
                            user = JOHN_DOE
                        )
                    )
                ),
                BroadcastUpdateLocal(emptyList())
            ),
            receiveAll(
                meetingFixture("broadcasts_update"),
                """{"type":"broadcasts_update","broadcasts":[]}"""
            )
        )
    }

    @Test
    fun presentationUpdateMapsThePresenterAndNullOnceItStopped() = runTest {
        assertEquals(
            listOf(PresentationUpdateLocal(user = JOHN_DOE), PresentationUpdateLocal(user = null)),
            receiveAll(
                meetingFixture("presentation_update"),
                """{"type":"presentation_update","presentation":null}"""
            )
        )
    }

    @Test
    fun optionsUpdateMapsTheOptions() = runTest {
        assertEquals(
            OptionsUpdateLocal(
                MeetingOptions(
                    backgroundColor = "#121212",
                    broadcastAvailable = true,
                    customFields = emptyMap(),
                    exitUrl = null,
                    kickAvailable = true,
                    layout = "auto",
                    layoutAvailable = true,
                    layoutMap = emptyList(),
                    layoutName = "nine",
                    layoutUsers = List(9) { "" },
                    lockAvailable = true,
                    reactionAvailable = true,
                    recordingAvailable = true,
                    sfuMode = "ptp",
                    showLabel = true,
                    showNames = true,
                    suggestGuestNames = true,
                    voiceActivation = false,
                    widescreen = true
                )
            ),
            receive(meetingFixture("options_update"))
        )
    }

    @Test
    fun layoutMapKeepsOnlyCompleteRectangles() = runTest {
        val options = meetingFixture("options_update")
            .replacing("\"layout_map\": null", "\"layout_map\": [[0, 0, 640, 360], [640, 0, 640]]")

        assertEquals(
            listOf(MeetingOptions.LayoutMapEntry(x = 0, y = 0, width = 640, height = 360)),
            assertIs<OptionsUpdateLocal>(receive(options)).meetingOptions.layoutMap
        )
    }

    @Test
    fun layoutMapMapsTheFittingOfEachSpot() = runTest {
        val options = meetingFixture("options_update").replacing(
            "\"layout_map\": null",
            """"layout_map": [[0, 0, 640, 360, "contain"], [640, 0, 640, 360, "auto"],
                [0, 360, 640, 360, "cover"], [640, 360, 320, 360, "stretch"],
                [960, 360, 320, 180], [960, 540, 320, 180, 1]]"""
        )

        assertEquals(
            listOf(
                MeetingOptions.LayoutMapEntry(0, 0, 640, 360, LayoutFitting.CONTAIN),
                MeetingOptions.LayoutMapEntry(640, 0, 640, 360, LayoutFitting.AUTO),
                MeetingOptions.LayoutMapEntry(0, 360, 640, 360, LayoutFitting.COVER),
                // An unknown or missing fitting keeps the spot.
                MeetingOptions.LayoutMapEntry(640, 360, 320, 360, fitting = null),
                MeetingOptions.LayoutMapEntry(960, 360, 320, 180, fitting = null),
                MeetingOptions.LayoutMapEntry(960, 540, 320, 180, fitting = null),
            ),
            assertIs<OptionsUpdateLocal>(receive(options)).meetingOptions.layoutMap
        )
    }

    @Test
    fun layoutMapOfAnotherShapeDecodesLikeNoMap() = runTest {
        val noMap = meetingFixture("options_update")
        val otherShapes = listOf(
            "\"[[0, 0, 640, 360]]\"",
            """{"0": [0, 0, 640, 360]}""",
            "[0, 0, 640, 360]",
            "[[[0, 0, 640, 360]]]",
        ).map { noMap.replacing("\"layout_map\": null", "\"layout_map\": $it") }

        val received = receiveAll(noMap, *otherShapes.toTypedArray())

        val reference = assertIs<OptionsUpdateLocal>(received.first())
        assertEquals(emptyList(), reference.meetingOptions.layoutMap)
        // None is dropped, and the fields after layout_map, like background_color, are still read.
        assertEquals(List(otherShapes.size) { reference }, received.drop(1))
    }

    @Test
    fun optionsUpdateOfACustomMapMapsToItsLayoutUpdate() = runTest {
        // The layout part as a live meeting sent it after setting a custom map.
        val options = meetingFixture("options_update")
            .replacing(NINE_EMPTY_LAYOUT_USERS, "\"layout_users\": [\"user-1\", \"user-2\"]")
            .replacing("\"layout_name\": \"nine\"", "\"layout_name\": \"custom-map\"")
            .replacing(
                "\"layout_map\": null",
                "\"layout_map\": [[320,0,640,360,\"auto\"],[320,360,640,360,\"auto\"]]"
            )

        assertEquals(
            LayoutUpdate(
                mode = LayoutMode.AUTO,
                name = "custom-map",
                map = listOf(
                    MeetingOptions.LayoutMapEntry(320, 0, 640, 360, LayoutFitting.AUTO),
                    MeetingOptions.LayoutMapEntry(320, 360, 640, 360, LayoutFitting.AUTO),
                ),
                users = listOf("user-1", "user-2"),
                showNames = true,
                voiceActivation = false,
                available = true,
            ),
            assertIs<OptionsUpdateLocal>(receive(options)).meetingOptions.toLayoutUpdate()
        )
    }

    @Test
    fun optionsUpdateWithoutALayoutMapsToAnEmptyLayoutUpdate() = runTest {
        // What a live meeting sent after going back to the automatic layout.
        val options = meetingFixture("options_update")
            .replacing(NINE_EMPTY_LAYOUT_USERS, "\"layout_users\": null")
            .replacing("\"layout_name\": \"nine\"", "\"layout_name\": null")

        assertEquals(
            LayoutUpdate(
                mode = LayoutMode.AUTO,
                name = null,
                map = emptyList(),
                users = emptyList(),
                showNames = true,
                voiceActivation = false,
                available = true,
            ),
            assertIs<OptionsUpdateLocal>(receive(options)).meetingOptions.toLayoutUpdate()
        )
    }

    @Test
    fun layoutUpdateHasNoModeForAnUnknownOne() = runTest {
        val options = listOf("custom", "stacked").map {
            meetingFixture("options_update").replacing("\"layout\": \"auto\"", "\"layout\": \"$it\"")
        }

        assertEquals(
            listOf(LayoutMode.CUSTOM, null),
            receiveAll(*options.toTypedArray()).map {
                assertIs<OptionsUpdateLocal>(it).meetingOptions.toLayoutUpdate().mode
            }
        )
    }

    @Test
    fun muteAllMapsTheUserWhoRequestedIt() = runTest {
        assertEquals(
            MuteLocalAudioLocal(
                UserInfo(
                    id = "user-2",
                    name = "Jane Doe",
                    avatar = "https://media.example.test/avatars/user-2?ts=1793710516",
                    guest = false,
                    joinedAt = date("2026-11-03T12:55:49.298Z")
                )
            ),
            receive(meetingFixture("stfu"))
        )
    }

    @Test
    fun roomSetupCarriesTheMeetingBeforeItIsReady() = runTest {
        val meeting = assertIs<RoomSetup>(receive(meetingFixture("room_setup"))).meeting

        assertFalse(meeting.ready)
        assertFalse(meeting.room.ready)
        assertFalse(meeting.user.ready)
        // Account users are identified by their email.
        assertEquals("john.doe@example.test", meeting.user.id)
        assertEquals("test-setup-token", meeting.signaling.options.authToken)
        assertEquals(7, meeting.options.customFields?.size)
        assertEquals("en", meeting.options.customFields?.get("locale"))
    }

    @Test
    fun roomReadyCarriesTheReadyMeetingWithANewSignalingToken() = runTest {
        val meeting = assertIs<RoomReady>(receive(meetingFixture("room_ready"))).meeting

        assertTrue(meeting.ready)
        assertTrue(meeting.room.ready)
        assertTrue(meeting.user.ready)
        // Not the one of room_setup, so signaling has to connect with this meeting.
        assertEquals("test-ready-token", meeting.signaling.options.authToken)
        assertEquals("wss://sig.example.test/call", meeting.signaling.options.endpoint)
        assertEquals("https://api.example.test/rt?access_key=test-access-key", meeting.links.websocket)
    }

    /**
     * Opens the meeting socket, lets the server send each of [messages] in the RoomChannel
     * envelope and returns what the connection emits for them.
     */
    private suspend fun receiveAll(vararg messages: String): List<LocalBaseCommand> {
        server.enqueue(serverSocket.upgrade())
        var received = emptyList<LocalBaseCommand>()
        connection.events.test {
            connection.connect()
            assertEquals(WsOpen, awaitItem())

            messages.forEach { serverSocket.send(envelope(it)) }

            received = List(messages.size) { awaitItem() }
            expectNoEvents()
        }
        return received
    }

    private suspend fun receive(message: String): LocalBaseCommand = receiveAll(message).single()

    private fun meetingFixture(type: String): String = fixture("$type.json", dir = "meeting")

    private companion object {
        const val RECORDING_DOWNLOAD = "https://fs.example.test/meetings/meeting-1/" +
            "recording-1.webm?X-Amz-Algorithm=AWS4-HMAC-SHA256"

        const val NINE_EMPTY_LAYOUT_USERS =
            "\"layout_users\": [\"\", \"\", \"\", \"\", \"\", \"\", \"\", \"\", \"\"]"

        val JOHN_DOE = UserInfo(
            id = "user-1",
            name = "John Doe",
            avatar = null,
            guest = false,
            joinedAt = date("2023-12-11T09:48:34.433Z")
        )

        fun date(text: String): Date = Date.from(Instant.parse(text))
    }
}
