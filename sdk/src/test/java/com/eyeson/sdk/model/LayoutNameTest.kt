package com.eyeson.sdk.model

import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.LayoutName
import com.eyeson.sdk.model.local.api.MeetingOptions.LayoutMapEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks the spots copied from the backend's layout_maps.yml for consistency with each other and
 * with what [LayoutName]'s KDoc promises.
 */
class LayoutNameTest {

    @Test
    fun `every layout has a map for at least one format`() {
        LayoutName.entries.forEach {
            assertTrue(it.standardMap != null || it.widescreenMap != null, "$it has no map")
        }
    }

    @Test
    fun `fromApiName finds every layout by its api name only`() {
        assertEquals(LayoutName.entries.size, LayoutName.entries.map { it.apiName }.toSet().size)
        LayoutName.entries.forEach { assertEquals(it, LayoutName.fromApiName(it.apiName)) }
        assertEquals(LayoutName.THIRTY_FOUR, LayoutName.fromApiName("thirtyfour"))
        assertNull(LayoutName.fromApiName(null))
        assertNull(LayoutName.fromApiName("custom-map"))
        assertNull(LayoutName.fromApiName("FOUR"))
    }

    @Test
    fun `map picks the map of the stream format`() {
        LayoutName.entries.forEach {
            assertEquals(it.widescreenMap, it.map(widescreen = true))
            assertEquals(it.standardMap, it.map(widescreen = false))
        }
    }

    @Test
    fun `spots lie within their stream`() {
        LayoutName.entries.forEach { layout ->
            layout.standardMap?.forEach { assertInside(layout, it, height = 960) }
            layout.widescreenMap?.forEach { assertInside(layout, it, height = 720) }
        }
    }

    @Test
    fun `format-only layouts match the KDoc`() {
        assertEquals(
            setOf(
                LayoutName.PRESENT_LOWER_4_SPACED,
                LayoutName.PRESENT_LOWER_4_SPACED_ASPECT_FIT,
                LayoutName.PRESENT_FOUR_UPPER_6_ASPECT_FIT,
            ),
            LayoutName.entries.filter { it.widescreenMap == null }.toSet()
        )
        assertEquals(
            setOf(
                LayoutName.PRESENT_ONE_3,
                LayoutName.PRESENT_ONE_3_ASPECT_FIT,
                LayoutName.PRESENT_ONE_4_SPACED,
                LayoutName.PRESENT_ONE_4_SPACED_ASPECT_FIT,
                LayoutName.PRESENT_ONE_6,
                LayoutName.PRESENT_ONE_6_ASPECT_FIT,
                LayoutName.PRESENT_ONE_16,
                LayoutName.PRESENT_ONE_16_ASPECT_FIT,
                LayoutName.PRESENT_FOUR_RIGHT_6_ASPECT_FIT,
            ),
            LayoutName.entries.filter { it.standardMap == null }.toSet()
        )
    }

    @Test
    fun `a layout has the same number of spots in both formats`() {
        LayoutName.entries.forEach {
            val standard = it.standardMap ?: return@forEach
            val widescreen = it.widescreenMap ?: return@forEach
            assertEquals(standard.size, widescreen.size, "$it")
        }
    }

    @Test
    fun `spot counts match the KDoc`() {
        val expected = mapOf(
            LayoutName.ONE to 1,
            LayoutName.ASPECT_FIT to 1,
            LayoutName.TWELVE to 12,
            LayoutName.THIRTEEN to 13,
            LayoutName.THIRTY_FOUR to 34,
            LayoutName.TEN_BG_STREAM to 11,
            LayoutName.PRESENT_ONE_16 to 17,
            LayoutName.PRESENT_ONE_BG to 2,
            LayoutName.PRESENT_CENTER_FOUR_BANNER to 5,
            LayoutName.PRESENT_4_BG_8_ASPECT_FIT to 12,
        )
        expected.forEach { (layout, count) ->
            layout.standardMap?.let { assertEquals(count, it.size, "$layout 4:3") }
            layout.widescreenMap?.let { assertEquals(count, it.size, "$layout widescreen") }
        }
    }

    @Test
    fun `aspect-fit layouts contain the video of their first spot`() {
        LayoutName.entries.filter { it.apiName.endsWith("aspect-fit") }.forEach { layout ->
            listOfNotNull(layout.standardMap, layout.widescreenMap).forEach {
                assertEquals(LayoutFitting.CONTAIN, it.first().fitting, "$layout")
            }
        }
    }

    @Test
    fun `spots are copied as the yml states them`() {
        assertEquals(
            listOf(
                LayoutMapEntry(0, 0, 640, 480),
                LayoutMapEntry(640, 0, 640, 480),
                LayoutMapEntry(0, 480, 640, 480),
                LayoutMapEntry(640, 480, 640, 480),
            ),
            LayoutName.FOUR.standardMap
        )
        assertEquals(
            listOf(
                LayoutMapEntry(0, 240, 1280, 480, LayoutFitting.CONTAIN),
                LayoutMapEntry(0, 0, 427, 240, LayoutFitting.AUTO),
                LayoutMapEntry(427, 0, 427, 240, LayoutFitting.AUTO),
                LayoutMapEntry(854, 0, 426, 240, LayoutFitting.AUTO),
            ),
            LayoutName.PRESENT_LOWER_3_ASPECT_FIT.widescreenMap
        )
        // The widescreen background spot states no fitting, unlike the spots in front of it.
        assertNull(LayoutName.TEN_BG_STREAM.widescreenMap?.first()?.fitting)
    }

    private fun assertInside(layout: LayoutName, spot: LayoutMapEntry, height: Int) {
        assertTrue(
            spot.x >= 0 && spot.y >= 0 && spot.width > 0 && spot.height > 0 &&
                spot.x + spot.width <= 1280 && spot.y + spot.height <= height,
            "$layout: $spot outside 1280x$height"
        )
    }
}
