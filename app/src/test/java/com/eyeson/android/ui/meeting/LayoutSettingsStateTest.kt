package com.eyeson.android.ui.meeting

import com.eyeson.sdk.model.local.api.LayoutMode
import com.eyeson.sdk.model.local.api.LayoutName
import com.eyeson.sdk.model.local.api.LayoutUpdate
import com.eyeson.sdk.model.local.api.MeetingOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSettingsStateTest {

    private val customMap = listOf(MeetingOptions.LayoutMapEntry(0, 0, 640, 720))
    private val presets = listOf(
        LayoutPreset("Auto", name = null),
        LayoutPreset(LayoutName.TWO),
        LayoutPreset(LayoutName.FOUR),
        LayoutPreset.customMap("Custom map", "demo-map", customMap),
    )

    private fun state(presetIndex: Int = FOUR) =
        LayoutSettingsState(SettingsRange(presets, 0) {}, widescreen = true)
            .withPreset(presetIndex)

    @Test
    fun `a preset gives every spot an empty entry`() {
        assertEquals(listOf("", "", "", ""), state(FOUR).assignment)
        assertEquals(emptyList<String>(), state(AUTO).assignment)
    }

    @Test
    fun `participant then spot places the participant`() {
        val state = state().withParticipantClicked("a").withSpotClicked(2)

        assertEquals(listOf("", "", "a", ""), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `spot then participant places the participant`() {
        val state = state().withSpotClicked(1).withParticipantClicked("a")

        assertEquals(listOf("", "a", "", ""), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `a participant placed on an occupied spot replaces its occupant`() {
        val state = state()
            .withParticipantClicked("a").withSpotClicked(0)
            .withParticipantClicked("b").withSpotClicked(0)

        assertEquals(listOf("b", "", "", ""), state.assignment)
    }

    @Test
    fun `spot then spot swaps the two`() {
        val state = state()
            .withParticipantClicked("a").withSpotClicked(0)
            .withParticipantClicked("b").withSpotClicked(3)
            .withSpotClicked(0).withSpotClicked(3)

        assertEquals(listOf("b", "", "", "a"), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `spot then empty spot moves the participant`() {
        val state = state()
            .withParticipantClicked("a").withSpotClicked(0)
            .withSpotClicked(0).withSpotClicked(1)

        assertEquals(listOf("", "a", "", ""), state.assignment)
    }

    @Test
    fun `tapping the selection again drops it`() {
        assertNull(state().withParticipantClicked("a").withParticipantClicked("a").selection)
        assertNull(state().withSpotClicked(1).withSpotClicked(1).selection)
    }

    @Test
    fun `another participant takes over the selection`() {
        val state = state().withParticipantClicked("a").withParticipantClicked("b")

        assertEquals(LayoutSelection.Participant("b"), state.selection)
    }

    @Test
    fun `clearing empties only the selected spot`() {
        val placed = state()
            .withParticipantClicked("a").withSpotClicked(0)
            .withParticipantClicked("b").withSpotClicked(1)

        assertEquals(placed, placed.withSelectedSpotCleared())
        assertEquals(
            listOf("", "b", "", ""),
            placed.withSpotClicked(0).withSelectedSpotCleared().assignment
        )
    }

    @Test
    fun `a smaller layout keeps the participants it has spots for`() {
        val state = state(FOUR)
            .withParticipantClicked("a").withSpotClicked(0)
            .withParticipantClicked("b").withSpotClicked(3)
            .withSpotClicked(1)
            .withPreset(TWO)

        assertEquals(listOf("a", ""), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `participants who left free their spot and the selection`() {
        val state = state()
            .withParticipantClicked("a").withSpotClicked(0)
            .withParticipantClicked("b")
            .withoutSources(listOf("a", "b"))

        assertEquals(listOf("", "", "", ""), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `a playback is placed like a participant`() {
        val state = state()
            .withPlaybacks(listOf(LayoutPlayback("intro", "Intro video")))
            .withParticipantClicked("intro").withSpotClicked(1)

        assertEquals(listOf("", "intro", "", ""), state.assignment)
    }

    @Test
    fun `playbacks that ended free their spot and the selection`() {
        val state = state()
            .withPlaybacks(listOf(LayoutPlayback("intro", null), LayoutPlayback("clip", null)))
            .withParticipantClicked("intro").withSpotClicked(0)
            .withParticipantClicked("clip")
            .withPlaybacks(emptyList())

        assertEquals(listOf("", "", "", ""), state.assignment)
        assertNull(state.selection)
        assertEquals(emptyList<LayoutPlayback>(), state.playbacks)
    }

    @Test
    fun `running playbacks keep their spot`() {
        val state = state()
            .withPlaybacks(listOf(LayoutPlayback("intro", null)))
            .withParticipantClicked("intro").withSpotClicked(2)
            .withPlaybacks(listOf(LayoutPlayback("intro", null), LayoutPlayback("clip", null)))

        assertEquals(listOf("", "", "intro", ""), state.assignment)
    }

    @Test
    fun `a playback without a playId is not offered`() {
        assertNull(LayoutPlayback.of(null, "Intro video"))
        assertNull(LayoutPlayback.of("", "Intro video"))
        assertEquals(LayoutPlayback("intro", null), LayoutPlayback.of("intro", null))
    }

    @Test
    fun `an image source is placed like a participant`() {
        val state = state()
            .withImageSources(listOf(LayoutImageSource("logo", "Logo")))
            .withSpotClicked(3).withParticipantClicked("logo")

        assertEquals(listOf("", "", "", "logo"), state.assignment)
        assertNull(state.selection)
    }

    @Test
    fun `removed image sources free their spot and the selection`() {
        val logo = LayoutImageSource("logo", null)
        val map = LayoutImageSource("map", null)
        val state = state()
            .withImageSources(listOf(logo, map))
            .withParticipantClicked("logo").withSpotClicked(0)
            .withParticipantClicked("map")
            .withImageSources(emptyList())

        assertEquals(listOf("", "", "", ""), state.assignment)
        assertNull(state.selection)
        assertEquals(emptyList<LayoutImageSource>(), state.imageSources)
    }

    @Test
    fun `image sources that stay keep their spot`() {
        val renamed = LayoutImageSource("logo", "Logo")
        val added = LayoutImageSource("map", null)
        val state = state()
            .withImageSources(listOf(LayoutImageSource("logo", null)))
            .withParticipantClicked("logo").withSpotClicked(2)
            .withImageSources(listOf(renamed, added))

        assertEquals(listOf("", "", "logo", ""), state.assignment)
    }

    @Test
    fun `playbacks and image sources end independently`() {
        val state = state()
            .withPlaybacks(listOf(LayoutPlayback("intro", null)))
            .withImageSources(listOf(LayoutImageSource("logo", null)))
            .withParticipantClicked("intro").withSpotClicked(0)
            .withParticipantClicked("logo").withSpotClicked(1)

        assertEquals(listOf("", "logo", "", ""), state.withPlaybacks(emptyList()).assignment)
        assertEquals(listOf("intro", "", "", ""), state.withImageSources(emptyList()).assignment)
    }

    @Test
    fun `an image source without an id is not offered`() {
        assertNull(LayoutImageSource.of(null, "Logo"))
        assertNull(LayoutImageSource.of("", "Logo"))
        assertEquals(LayoutImageSource("logo", null), LayoutImageSource.of("logo", null))
    }

    @Test
    fun `a blank image source name counts as none`() {
        assertEquals(LayoutImageSource("logo", null), LayoutImageSource.of("logo", " "))
        assertEquals(LayoutImageSource("logo", "Logo"), LayoutImageSource.of("logo", "Logo"))
    }

    @Test
    fun `a preset shows the layout with its name`() {
        assertTrue(presets[AUTO].shows(update(name = null)))
        assertTrue(presets[FOUR].shows(update(name = "four")))
        assertFalse(presets[FOUR].shows(update(name = "two")))
        assertFalse(presets[AUTO].shows(update(name = "four")))
    }

    @Test
    fun `a preset with its own map shows only a layout with a map`() {
        assertTrue(presets[CUSTOM].shows(update(name = "demo-map", map = customMap)))
        assertFalse(presets[CUSTOM].shows(update(name = "demo-map")))
        assertFalse(presets[FOUR].shows(update(name = "four", map = customMap)))
    }

    private fun update(
        name: String?,
        map: List<MeetingOptions.LayoutMapEntry> = emptyList(),
    ) = LayoutUpdate(
        mode = LayoutMode.AUTO,
        name = name,
        map = map,
        users = emptyList(),
        showNames = true,
        voiceActivation = false,
        available = true,
    )

    private companion object {
        const val AUTO = 0
        const val TWO = 1
        const val FOUR = 2
        const val CUSTOM = 3
    }
}
