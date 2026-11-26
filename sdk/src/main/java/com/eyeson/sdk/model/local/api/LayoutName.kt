package com.eyeson.sdk.model.local.api

import com.eyeson.sdk.model.local.api.MeetingOptions.LayoutMapEntry

/**
 * The predefined layouts and their spots, see
 * https://docs.eyeson.com/docs/rest/references/layout#list-of-predefined-layouts
 *
 * Set one by passing its [apiName] as [Layout.name]; [fromApiName] finds the one a
 * [LayoutUpdate.name] refers to. [map] gives its spots, e.g. to tell where a participant is shown.
 *
 * Spots are numbered in the order of [Layout.users]. Unless noted otherwise, a layout exists for
 * both the 1280x960 (4:3) and the 1280x720 (widescreen) stream.
 *
 * - `*_ASPECT_FIT` variants fit the video of their presentation spots into the spot without
 *   cropping; [ASPECT_FIT] is [ONE] with that fitting.
 * - `*_BG` layouts leave parts of the stream uncovered, so a background layer shows through.
 * - In `*_BG_STREAM` layouts spot 1 covers the whole stream, behind the other spots.
 *
 * The list isn't exhaustive; [Layout.name] takes any name the API knows. Entries may be added, so
 * give a `when` over them an `else` branch.
 *
 * @property apiName The name the API knows the layout by, for [Layout.name].
 * @property standardMap The spots in pixels of the 1280x960 (4:3) stream, in the order of
 *                       [Layout.users]; `null` if the layout is widescreen only.
 * @property widescreenMap The spots in pixels of the 1280x720 (widescreen) stream, in the order of
 *                         [Layout.users]; `null` if the layout is 4:3 only.
 */
public enum class LayoutName(
    public val apiName: String,
    public val standardMap: List<LayoutMapEntry>?,
    public val widescreenMap: List<LayoutMapEntry>?,
) {
    /** 1 spot covering the whole stream. */
    ONE(
        "one",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 960),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 720, LayoutFitting.AUTO),
        ),
    ),

    /** 2 spots side by side. */
    TWO(
        "two",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 960),
            LayoutMapEntry(640, 0, 640, 960),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 720, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 640, 720, LayoutFitting.AUTO),
        ),
    ),

    /** 4 spots in a 2x2 grid. */
    FOUR(
        "four",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 480),
            LayoutMapEntry(640, 0, 640, 480),
            LayoutMapEntry(0, 480, 640, 480),
            LayoutMapEntry(640, 480, 640, 480),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(0, 360, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(640, 360, 640, 360, LayoutFitting.AUTO),
        ),
    ),

    /** 6 spots in a 3x2 grid. */
    SIX(
        "six",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 427, 480),
            LayoutMapEntry(427, 0, 427, 480),
            LayoutMapEntry(854, 0, 426, 480),
            LayoutMapEntry(0, 480, 427, 480),
            LayoutMapEntry(427, 480, 427, 480),
            LayoutMapEntry(854, 480, 426, 480),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 427, 360, LayoutFitting.AUTO),
            LayoutMapEntry(427, 0, 427, 360, LayoutFitting.AUTO),
            LayoutMapEntry(854, 0, 426, 360, LayoutFitting.AUTO),
            LayoutMapEntry(0, 360, 427, 360, LayoutFitting.AUTO),
            LayoutMapEntry(427, 360, 427, 360, LayoutFitting.AUTO),
            LayoutMapEntry(854, 360, 426, 360, LayoutFitting.AUTO),
        ),
    ),

    /** 9 spots in a 3x3 grid. */
    NINE(
        "nine",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 427, 320),
            LayoutMapEntry(427, 0, 427, 320),
            LayoutMapEntry(854, 0, 426, 320),
            LayoutMapEntry(0, 320, 427, 320),
            LayoutMapEntry(427, 320, 427, 320),
            LayoutMapEntry(854, 320, 426, 320),
            LayoutMapEntry(0, 640, 427, 320),
            LayoutMapEntry(427, 640, 427, 320),
            LayoutMapEntry(854, 640, 426, 320),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(427, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(854, 0, 426, 240, LayoutFitting.AUTO),
            LayoutMapEntry(0, 240, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(427, 240, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(854, 240, 426, 240, LayoutFitting.AUTO),
            LayoutMapEntry(0, 480, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(427, 480, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(854, 480, 426, 240, LayoutFitting.AUTO),
        ),
    ),

    /** 12 spots in a 4x3 grid. */
    TWELVE(
        "twelve",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 320, 320),
            LayoutMapEntry(320, 0, 320, 320),
            LayoutMapEntry(640, 0, 320, 320),
            LayoutMapEntry(960, 0, 320, 320),
            LayoutMapEntry(0, 320, 320, 320),
            LayoutMapEntry(320, 320, 320, 320),
            LayoutMapEntry(640, 320, 320, 320),
            LayoutMapEntry(960, 320, 320, 320),
            LayoutMapEntry(0, 640, 320, 320),
            LayoutMapEntry(320, 640, 320, 320),
            LayoutMapEntry(640, 640, 320, 320),
            LayoutMapEntry(960, 640, 320, 320),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(320, 0, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(960, 0, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(0, 240, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(320, 240, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(640, 240, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(960, 240, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(0, 480, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(320, 480, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(640, 480, 320, 240, LayoutFitting.AUTO),
            LayoutMapEntry(960, 480, 320, 240, LayoutFitting.AUTO),
        ),
    ),

    /** 13 spots: spot 1 takes the upper-left quarter, 12 small ones fill the rest. */
    THIRTEEN(
        "thirteen",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 480),
            LayoutMapEntry(640, 0, 320, 240),
            LayoutMapEntry(960, 0, 320, 240),
            LayoutMapEntry(640, 240, 320, 240),
            LayoutMapEntry(960, 240, 320, 240),
            LayoutMapEntry(0, 480, 320, 240),
            LayoutMapEntry(320, 480, 320, 240),
            LayoutMapEntry(640, 480, 320, 240),
            LayoutMapEntry(960, 480, 320, 240),
            LayoutMapEntry(0, 720, 320, 240),
            LayoutMapEntry(320, 720, 320, 240),
            LayoutMapEntry(640, 720, 320, 240),
            LayoutMapEntry(960, 720, 320, 240),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 0, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(640, 180, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 180, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(0, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(320, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(640, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(0, 540, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(320, 540, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(640, 540, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 540, 320, 180, LayoutFitting.AUTO),
        ),
    ),

    /** 34 spots: 2 large ones on top, 32 small ones below in 4 rows. */
    THIRTY_FOUR(
        "thirtyfour",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 480),
            LayoutMapEntry(640, 0, 640, 480),
            LayoutMapEntry(0, 480, 160, 120),
            LayoutMapEntry(160, 480, 160, 120),
            LayoutMapEntry(320, 480, 160, 120),
            LayoutMapEntry(480, 480, 160, 120),
            LayoutMapEntry(640, 480, 160, 120),
            LayoutMapEntry(800, 480, 160, 120),
            LayoutMapEntry(960, 480, 160, 120),
            LayoutMapEntry(1120, 480, 160, 120),
            LayoutMapEntry(0, 600, 160, 120),
            LayoutMapEntry(160, 600, 160, 120),
            LayoutMapEntry(320, 600, 160, 120),
            LayoutMapEntry(480, 600, 160, 120),
            LayoutMapEntry(640, 600, 160, 120),
            LayoutMapEntry(800, 600, 160, 120),
            LayoutMapEntry(960, 600, 160, 120),
            LayoutMapEntry(1120, 600, 160, 120),
            LayoutMapEntry(0, 720, 160, 120),
            LayoutMapEntry(160, 720, 160, 120),
            LayoutMapEntry(320, 720, 160, 120),
            LayoutMapEntry(480, 720, 160, 120),
            LayoutMapEntry(640, 720, 160, 120),
            LayoutMapEntry(800, 720, 160, 120),
            LayoutMapEntry(960, 720, 160, 120),
            LayoutMapEntry(1120, 720, 160, 120),
            LayoutMapEntry(0, 840, 160, 120),
            LayoutMapEntry(160, 840, 160, 120),
            LayoutMapEntry(320, 840, 160, 120),
            LayoutMapEntry(480, 840, 160, 120),
            LayoutMapEntry(640, 840, 160, 120),
            LayoutMapEntry(800, 840, 160, 120),
            LayoutMapEntry(960, 840, 160, 120),
            LayoutMapEntry(1120, 840, 160, 120),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 640, 360, LayoutFitting.AUTO),
            LayoutMapEntry(0, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(160, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(320, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(480, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(640, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(800, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(960, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(0, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(160, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(320, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(480, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(640, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(800, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(960, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(0, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(160, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(320, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(480, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(640, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(800, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(960, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(0, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(160, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(320, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(480, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(640, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(800, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(960, 630, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 630, 160, 90, LayoutFitting.AUTO),
        ),
    ),

    /** 11 spots: spot 1 covers the stream, 5 small ones run down each side. */
    TEN_BG_STREAM(
        "ten-bg-stream",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 960),
            LayoutMapEntry(10, 770, 240, 180),
            LayoutMapEntry(10, 580, 240, 180),
            LayoutMapEntry(10, 390, 240, 180),
            LayoutMapEntry(10, 200, 240, 180),
            LayoutMapEntry(10, 10, 240, 180),
            LayoutMapEntry(1030, 770, 240, 180),
            LayoutMapEntry(1030, 580, 240, 180),
            LayoutMapEntry(1030, 390, 240, 180),
            LayoutMapEntry(1030, 200, 240, 180),
            LayoutMapEntry(1030, 10, 240, 180),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 720),
            LayoutMapEntry(10, 578, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(10, 436, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(10, 294, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(10, 152, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(10, 10, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(1035, 578, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(1035, 436, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(1035, 294, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(1035, 152, 235, 132, LayoutFitting.AUTO),
            LayoutMapEntry(1035, 10, 235, 132, LayoutFitting.AUTO),
        ),
    ),

    /** 4 spots: a large presentation spot at the bottom, 3 small ones above it. */
    PRESENT_LOWER_3(
        "present-lower-3",
        standardMap = listOf(
            LayoutMapEntry(0, 320, 1280, 640),
            LayoutMapEntry(0, 0, 427, 320),
            LayoutMapEntry(427, 0, 427, 320),
            LayoutMapEntry(854, 0, 426, 320),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 240, 1280, 480, LayoutFitting.AUTO),
            LayoutMapEntry(0, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(427, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(854, 0, 426, 240, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_LOWER_3] with spot 1 aspect-fit. */
    PRESENT_LOWER_3_ASPECT_FIT(
        "present-lower-3-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 320, 1280, 640, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 0, 427, 320),
            LayoutMapEntry(427, 0, 427, 320),
            LayoutMapEntry(854, 0, 426, 320),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 240, 1280, 480, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(427, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(854, 0, 426, 240, LayoutFitting.AUTO),
        ),
    ),

    /** 5 spots with gaps: a large presentation spot at the bottom, 4 small ones above. 4:3 only. */
    PRESENT_LOWER_4_SPACED(
        "present-lower-4-spaced",
        standardMap = listOf(
            LayoutMapEntry(10, 240, 1260, 710),
            LayoutMapEntry(10, 10, 308, 220),
            LayoutMapEntry(328, 10, 307, 220),
            LayoutMapEntry(645, 10, 307, 220),
            LayoutMapEntry(962, 10, 308, 220),
        ),
        widescreenMap = null,
    ),

    /** [PRESENT_LOWER_4_SPACED] with spot 1 aspect-fit. 4:3 only. */
    PRESENT_LOWER_4_SPACED_ASPECT_FIT(
        "present-lower-4-spaced-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(10, 240, 1260, 710, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 10, 308, 220),
            LayoutMapEntry(328, 10, 307, 220),
            LayoutMapEntry(645, 10, 307, 220),
            LayoutMapEntry(962, 10, 308, 220),
        ),
        widescreenMap = null,
    ),

    /** 5 spots with gaps: a large presentation spot on top, 4 small ones below. */
    PRESENT_UPPER_4_SPACED(
        "present-upper-4-spaced",
        standardMap = listOf(
            LayoutMapEntry(10, 10, 1260, 710),
            LayoutMapEntry(10, 730, 308, 220),
            LayoutMapEntry(328, 730, 307, 220),
            LayoutMapEntry(645, 730, 307, 220),
            LayoutMapEntry(962, 730, 308, 220),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(10, 10, 1260, 546, LayoutFitting.AUTO),
            LayoutMapEntry(10, 565, 308, 145, LayoutFitting.AUTO),
            LayoutMapEntry(328, 565, 307, 145, LayoutFitting.AUTO),
            LayoutMapEntry(645, 565, 307, 145, LayoutFitting.AUTO),
            LayoutMapEntry(962, 565, 308, 145, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_UPPER_4_SPACED] with spot 1 aspect-fit. */
    PRESENT_UPPER_4_SPACED_ASPECT_FIT(
        "present-upper-4-spaced-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(10, 10, 1260, 710, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 730, 308, 220),
            LayoutMapEntry(328, 730, 307, 220),
            LayoutMapEntry(645, 730, 307, 220),
            LayoutMapEntry(962, 730, 308, 220),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(10, 10, 1260, 546, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 565, 308, 145, LayoutFitting.AUTO),
            LayoutMapEntry(328, 565, 307, 145, LayoutFitting.AUTO),
            LayoutMapEntry(645, 565, 307, 145, LayoutFitting.AUTO),
            LayoutMapEntry(962, 565, 308, 145, LayoutFitting.AUTO),
        ),
    ),

    /** 7 spots: a large presentation spot on top, 6 small ones below. */
    PRESENT_UPPER_6(
        "present-upper-6",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 800),
            LayoutMapEntry(0, 800, 214, 160),
            LayoutMapEntry(214, 800, 213, 160),
            LayoutMapEntry(427, 800, 213, 160),
            LayoutMapEntry(640, 800, 213, 160),
            LayoutMapEntry(853, 800, 213, 160),
            LayoutMapEntry(1066, 800, 214, 160),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 600, LayoutFitting.AUTO),
            LayoutMapEntry(0, 600, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(214, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(427, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(640, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(853, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_UPPER_6] with spot 1 aspect-fit. */
    PRESENT_UPPER_6_ASPECT_FIT(
        "present-upper-6-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 800, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 800, 214, 160),
            LayoutMapEntry(214, 800, 213, 160),
            LayoutMapEntry(427, 800, 213, 160),
            LayoutMapEntry(640, 800, 213, 160),
            LayoutMapEntry(853, 800, 213, 160),
            LayoutMapEntry(1066, 800, 214, 160),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 600, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 600, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(214, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(427, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(640, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(853, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 4 spots: a large presentation spot on the left, 3 small ones stacked on the right.
     * Widescreen only.
     */
    PRESENT_ONE_3(
        "present-one-3",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 853, 720, LayoutFitting.AUTO),
            LayoutMapEntry(853, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(853, 240, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(853, 480, 427, 240, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_ONE_3] with spot 1 aspect-fit. Widescreen only. */
    PRESENT_ONE_3_ASPECT_FIT(
        "present-one-3-aspect-fit",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 853, 720, LayoutFitting.CONTAIN),
            LayoutMapEntry(853, 0, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(853, 240, 427, 240, LayoutFitting.AUTO),
            LayoutMapEntry(853, 480, 427, 240, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 5 spots with gaps: a large presentation spot on the right, 4 small ones stacked on the left.
     * Widescreen only.
     */
    PRESENT_ONE_4_SPACED(
        "present-one-4-spaced",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(317, 10, 953, 700, LayoutFitting.AUTO),
            LayoutMapEntry(10, 10, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 188, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 365, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 543, 297, 167, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_ONE_4_SPACED] with spot 1 aspect-fit. Widescreen only. */
    PRESENT_ONE_4_SPACED_ASPECT_FIT(
        "present-one-4-spaced-aspect-fit",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(317, 10, 953, 700, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 10, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 188, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 365, 297, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 543, 297, 167, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 7 spots: a large presentation spot on the left, 6 small ones stacked on the right.
     * Widescreen only.
     */
    PRESENT_ONE_6(
        "present-one-6",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1066, 720, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 0, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 120, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 240, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 360, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 480, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_ONE_6] with spot 1 aspect-fit. Widescreen only. */
    PRESENT_ONE_6_ASPECT_FIT(
        "present-one-6-aspect-fit",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1066, 720, LayoutFitting.CONTAIN),
            LayoutMapEntry(1066, 0, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 120, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 240, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 360, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 480, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /** 17 spots: a presentation spot in the center, framed by 16 small ones. Widescreen only. */
    PRESENT_ONE_16(
        "present-one-16",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(256, 144, 768, 432, LayoutFitting.AUTO),
            LayoutMapEntry(0, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 576, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_ONE_16] with spot 1 aspect-fit. Widescreen only. */
    PRESENT_ONE_16_ASPECT_FIT(
        "present-one-16-aspect-fit",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(256, 144, 768, 432, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 576, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 10 spots: a large presentation spot in the upper right, 9 small ones along the left and
     * bottom edges.
     */
    PRESENT_UPPER_RIGHT_9(
        "present-upper-right-9",
        standardMap = listOf(
            LayoutMapEntry(256, 0, 1024, 768),
            LayoutMapEntry(0, 0, 256, 192),
            LayoutMapEntry(0, 192, 256, 192),
            LayoutMapEntry(0, 384, 256, 192),
            LayoutMapEntry(0, 576, 256, 192),
            LayoutMapEntry(0, 768, 256, 192),
            LayoutMapEntry(256, 768, 256, 192),
            LayoutMapEntry(512, 768, 256, 192),
            LayoutMapEntry(768, 768, 256, 192),
            LayoutMapEntry(1024, 768, 256, 192),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(256, 0, 1024, 576, LayoutFitting.AUTO),
            LayoutMapEntry(0, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 576, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_UPPER_RIGHT_9] with spot 1 aspect-fit. */
    PRESENT_UPPER_RIGHT_9_ASPECT_FIT(
        "present-upper-right-9-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(256, 0, 1024, 768, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 0, 256, 192),
            LayoutMapEntry(0, 192, 256, 192),
            LayoutMapEntry(0, 384, 256, 192),
            LayoutMapEntry(0, 576, 256, 192),
            LayoutMapEntry(0, 768, 256, 192),
            LayoutMapEntry(256, 768, 256, 192),
            LayoutMapEntry(512, 768, 256, 192),
            LayoutMapEntry(768, 768, 256, 192),
            LayoutMapEntry(1024, 768, 256, 192),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(256, 0, 1024, 576, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 0, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 144, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 288, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 432, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(0, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(256, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(768, 576, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(1024, 576, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /** 8 spots: 2 large presentation spots on top, 6 small ones below. */
    PRESENT_TWO_UPPER_6(
        "present-two-upper-6",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 800),
            LayoutMapEntry(640, 0, 640, 800),
            LayoutMapEntry(0, 800, 214, 160),
            LayoutMapEntry(214, 800, 213, 160),
            LayoutMapEntry(427, 800, 213, 160),
            LayoutMapEntry(640, 800, 213, 160),
            LayoutMapEntry(853, 800, 213, 160),
            LayoutMapEntry(1066, 800, 214, 160),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 600, LayoutFitting.AUTO),
            LayoutMapEntry(640, 0, 640, 600, LayoutFitting.AUTO),
            LayoutMapEntry(0, 600, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(214, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(427, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(640, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(853, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_TWO_UPPER_6] with spots 1 and 2 aspect-fit. */
    PRESENT_TWO_UPPER_6_ASPECT_FIT(
        "present-two-upper-6-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 800, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 0, 640, 800, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 800, 214, 160),
            LayoutMapEntry(214, 800, 213, 160),
            LayoutMapEntry(427, 800, 213, 160),
            LayoutMapEntry(640, 800, 213, 160),
            LayoutMapEntry(853, 800, 213, 160),
            LayoutMapEntry(1066, 800, 214, 160),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 640, 600, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 0, 640, 600, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 600, 214, 120, LayoutFitting.AUTO),
            LayoutMapEntry(214, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(427, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(640, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(853, 600, 213, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1066, 600, 214, 120, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 10 spots: 4 aspect-fit presentation spots in a 2x2 grid on top, 6 small ones below. 4:3 only.
     */
    PRESENT_FOUR_UPPER_6_ASPECT_FIT(
        "present-four-upper-6-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 640, 400, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 0, 640, 400, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 400, 640, 400, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 400, 640, 400, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 800, 214, 160),
            LayoutMapEntry(214, 800, 213, 160),
            LayoutMapEntry(427, 800, 213, 160),
            LayoutMapEntry(640, 800, 213, 160),
            LayoutMapEntry(853, 800, 213, 160),
            LayoutMapEntry(1066, 800, 214, 160),
        ),
        widescreenMap = null,
    ),

    /**
     * 10 spots: 4 aspect-fit presentation spots in a 2x2 grid, 6 small ones stacked on the right.
     * Widescreen only.
     */
    PRESENT_FOUR_RIGHT_6_ASPECT_FIT(
        "present-four-right-6-aspect-fit",
        standardMap = null,
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 576, 360, LayoutFitting.CONTAIN),
            LayoutMapEntry(576, 0, 576, 360, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 360, 576, 360, LayoutFitting.CONTAIN),
            LayoutMapEntry(576, 360, 576, 360, LayoutFitting.CONTAIN),
            LayoutMapEntry(1152, 0, 128, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1152, 120, 128, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1152, 240, 128, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1152, 360, 128, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1152, 480, 128, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1152, 600, 128, 120, LayoutFitting.AUTO),
        ),
    ),

    /** 2 spots: a centered presentation spot and a small square one over its lower-left corner. */
    PRESENT_ONE_BG(
        "present-one-bg",
        standardMap = listOf(
            LayoutMapEntry(240, 180, 800, 600),
            LayoutMapEntry(130, 670, 215, 215),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(192, 108, 896, 504, LayoutFitting.AUTO),
            LayoutMapEntry(80, 505, 215, 215, LayoutFitting.AUTO),
        ),
    ),

    /** 3 spots: [PRESENT_ONE_BG] in front of spot 1, which covers the stream. */
    PRESENT_ONE_BG_STREAM(
        "present-one-bg-stream",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 960),
            LayoutMapEntry(240, 180, 800, 600),
            LayoutMapEntry(130, 670, 215, 215),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 720),
            LayoutMapEntry(192, 108, 896, 504, LayoutFitting.AUTO),
            LayoutMapEntry(80, 505, 215, 215, LayoutFitting.AUTO),
        ),
    ),

    /** 4 spots: a centered presentation spot on top, 3 small ones below. */
    PRESENT_UPPER_3_BG(
        "present-upper-3-bg",
        standardMap = listOf(
            LayoutMapEntry(280, 65, 720, 540),
            LayoutMapEntry(110, 655, 320, 240),
            LayoutMapEntry(850, 655, 320, 240),
            LayoutMapEntry(480, 655, 320, 240),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(232, 40, 816, 459, LayoutFitting.AUTO),
            LayoutMapEntry(197, 536, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 536, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(827, 536, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /** 5 spots: [PRESENT_UPPER_3_BG] in front of spot 1, which covers the stream. */
    PRESENT_UPPER_3_BG_STREAM(
        "present-upper-3-bg-stream",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 960),
            LayoutMapEntry(280, 65, 720, 540),
            LayoutMapEntry(110, 655, 320, 240),
            LayoutMapEntry(850, 655, 320, 240),
            LayoutMapEntry(480, 655, 320, 240),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 720),
            LayoutMapEntry(232, 40, 816, 459, LayoutFitting.AUTO),
            LayoutMapEntry(197, 536, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(512, 536, 256, 144, LayoutFitting.AUTO),
            LayoutMapEntry(827, 536, 256, 144, LayoutFitting.AUTO),
        ),
    ),

    /** 4 portrait spots in a row across the middle. */
    PRESENT_CENTER_FOUR_BG(
        "present-center-four-bg",
        standardMap = listOf(
            LayoutMapEntry(20, 246, 295, 468),
            LayoutMapEntry(335, 246, 295, 468),
            LayoutMapEntry(650, 246, 295, 468),
            LayoutMapEntry(965, 246, 295, 468),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(20, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(335, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(650, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(965, 160, 295, 400, LayoutFitting.AUTO),
        ),
    ),

    /** 5 spots: [PRESENT_CENTER_FOUR_BG] plus a full-width banner strip at the bottom as spot 5. */
    PRESENT_CENTER_FOUR_BANNER(
        "present-center-four-banner",
        standardMap = listOf(
            LayoutMapEntry(20, 246, 295, 468),
            LayoutMapEntry(335, 246, 295, 468),
            LayoutMapEntry(650, 246, 295, 468),
            LayoutMapEntry(965, 246, 295, 468),
            LayoutMapEntry(0, 870, 1280, 80),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(20, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(335, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(650, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(965, 160, 295, 400, LayoutFitting.AUTO),
            LayoutMapEntry(0, 640, 1280, 80),
        ),
    ),

    /** 9 spots: a large presentation spot on the left, 8 small ones stacked on the right. */
    PRESENT_VERTICAL_9(
        "present-vertical-9",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1120, 960),
            LayoutMapEntry(1120, 0, 160, 120),
            LayoutMapEntry(1120, 120, 160, 120),
            LayoutMapEntry(1120, 240, 160, 120),
            LayoutMapEntry(1120, 360, 160, 120),
            LayoutMapEntry(1120, 480, 160, 120),
            LayoutMapEntry(1120, 600, 160, 120),
            LayoutMapEntry(1120, 720, 160, 120),
            LayoutMapEntry(1120, 840, 160, 120),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1120, 720, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 0, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 90, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 180, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 270, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 630, 160, 90, LayoutFitting.AUTO),
        ),
    ),

    /** [PRESENT_VERTICAL_9] with spot 1 aspect-fit. */
    PRESENT_VERTICAL_9_ASPECT_FIT(
        "present-vertical-9-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1120, 960, LayoutFitting.CONTAIN),
            LayoutMapEntry(1120, 0, 160, 120),
            LayoutMapEntry(1120, 120, 160, 120),
            LayoutMapEntry(1120, 240, 160, 120),
            LayoutMapEntry(1120, 360, 160, 120),
            LayoutMapEntry(1120, 480, 160, 120),
            LayoutMapEntry(1120, 600, 160, 120),
            LayoutMapEntry(1120, 720, 160, 120),
            LayoutMapEntry(1120, 840, 160, 120),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1120, 720, LayoutFitting.CONTAIN),
            LayoutMapEntry(1120, 0, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 90, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 180, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 270, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 360, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 450, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 540, 160, 90, LayoutFitting.AUTO),
            LayoutMapEntry(1120, 630, 160, 90, LayoutFitting.AUTO),
        ),
    ),

    /** 9 spots: a portrait spot in the center, 4 small ones on each side. */
    MOBILE_CENTER_8(
        "mobile-center-8",
        standardMap = listOf(
            LayoutMapEntry(320, 0, 640, 960),
            LayoutMapEntry(0, 0, 320, 240),
            LayoutMapEntry(960, 0, 320, 240),
            LayoutMapEntry(0, 240, 320, 240),
            LayoutMapEntry(960, 240, 320, 240),
            LayoutMapEntry(0, 480, 320, 240),
            LayoutMapEntry(960, 480, 320, 240),
            LayoutMapEntry(0, 720, 320, 240),
            LayoutMapEntry(960, 720, 320, 240),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(320, 0, 640, 720, LayoutFitting.AUTO),
            LayoutMapEntry(0, 0, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 0, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(0, 180, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 180, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(0, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 360, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(0, 540, 320, 180, LayoutFitting.AUTO),
            LayoutMapEntry(960, 540, 320, 180, LayoutFitting.AUTO),
        ),
    ),

    /** 9 spots with gaps: a portrait spot in the center, 4 small ones on each side. */
    PORTRAIT_CENTER_8_SPACED(
        "portrait-center-8-spaced",
        standardMap = listOf(
            LayoutMapEntry(300, 10, 680, 940),
            LayoutMapEntry(10, 10, 280, 228),
            LayoutMapEntry(990, 10, 280, 228),
            LayoutMapEntry(10, 248, 280, 227),
            LayoutMapEntry(990, 248, 280, 227),
            LayoutMapEntry(10, 485, 280, 227),
            LayoutMapEntry(990, 485, 280, 227),
            LayoutMapEntry(10, 722, 280, 228),
            LayoutMapEntry(990, 722, 280, 228),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(300, 10, 680, 700, LayoutFitting.AUTO),
            LayoutMapEntry(10, 10, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 10, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 188, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 188, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 365, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 365, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 543, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 543, 280, 167, LayoutFitting.AUTO),
        ),
    ),

    /** [PORTRAIT_CENTER_8_SPACED] with spot 1 aspect-fit. */
    PORTRAIT_CENTER_8_SPACED_ASPECT_FIT(
        "portrait-center-8-spaced-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(300, 10, 680, 940, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 10, 280, 228),
            LayoutMapEntry(990, 10, 280, 228),
            LayoutMapEntry(10, 248, 280, 227),
            LayoutMapEntry(990, 248, 280, 227),
            LayoutMapEntry(10, 485, 280, 227),
            LayoutMapEntry(990, 485, 280, 227),
            LayoutMapEntry(10, 722, 280, 228),
            LayoutMapEntry(990, 722, 280, 228),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(300, 10, 680, 700, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 10, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 10, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 188, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 188, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 365, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 365, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(10, 543, 280, 167, LayoutFitting.AUTO),
            LayoutMapEntry(990, 543, 280, 167, LayoutFitting.AUTO),
        ),
    ),

    /** 7 spots: a full-width aspect-fit presentation spot, 3 small ones over each side. */
    PRESENT_1_BG_6_ASPECT_FIT(
        "present-1-bg-6-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 184, 1280, 592, LayoutFitting.CONTAIN),
            LayoutMapEntry(20, 760, 240, 180),
            LayoutMapEntry(1020, 760, 240, 180),
            LayoutMapEntry(20, 20, 240, 180),
            LayoutMapEntry(1020, 20, 240, 180),
            LayoutMapEntry(20, 390, 240, 180),
            LayoutMapEntry(1020, 390, 240, 180),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 60, 1280, 600, LayoutFitting.CONTAIN),
            LayoutMapEntry(20, 520, 240, 180, LayoutFitting.AUTO),
            LayoutMapEntry(1020, 520, 240, 180, LayoutFitting.AUTO),
            LayoutMapEntry(20, 20, 240, 180, LayoutFitting.AUTO),
            LayoutMapEntry(1020, 20, 240, 180, LayoutFitting.AUTO),
            LayoutMapEntry(20, 270, 240, 180, LayoutFitting.AUTO),
            LayoutMapEntry(1020, 270, 240, 180, LayoutFitting.AUTO),
        ),
    ),

    /**
     * 12 spots: 4 aspect-fit presentation spots in a 2x2 grid, then 8 small ones, 2 at the lower
     * corners of each presentation spot.
     */
    PRESENT_4_BG_8_ASPECT_FIT(
        "present-4-bg-8-aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 160, 640, 296, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 160, 640, 296, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 560, 640, 296, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 560, 640, 296, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 430, 160, 120),
            LayoutMapEntry(650, 430, 160, 120),
            LayoutMapEntry(10, 830, 160, 120),
            LayoutMapEntry(650, 830, 160, 120),
            LayoutMapEntry(470, 430, 160, 120),
            LayoutMapEntry(1110, 430, 160, 120),
            LayoutMapEntry(470, 830, 160, 120),
            LayoutMapEntry(1110, 830, 160, 120),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 60, 640, 300, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 60, 640, 300, LayoutFitting.CONTAIN),
            LayoutMapEntry(0, 390, 640, 300, LayoutFitting.CONTAIN),
            LayoutMapEntry(640, 390, 640, 300, LayoutFitting.CONTAIN),
            LayoutMapEntry(10, 260, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(650, 260, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(10, 590, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(650, 590, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(470, 260, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1110, 260, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(470, 590, 160, 120, LayoutFitting.AUTO),
            LayoutMapEntry(1110, 590, 160, 120, LayoutFitting.AUTO),
        ),
    ),

    /** [ONE] with spot 1 aspect-fit. */
    ASPECT_FIT(
        "aspect-fit",
        standardMap = listOf(
            LayoutMapEntry(0, 0, 1280, 960, LayoutFitting.CONTAIN),
        ),
        widescreenMap = listOf(
            LayoutMapEntry(0, 0, 1280, 720, LayoutFitting.CONTAIN),
        ),
    );

    /**
     * [widescreenMap] or [standardMap], matching `EyesonMeeting.isWidescreen` or
     * [MeetingOptions.widescreen].
     */
    public fun map(widescreen: Boolean): List<LayoutMapEntry>? =
        if (widescreen) widescreenMap else standardMap

    public companion object {
        /** The layout named [apiName], e.g. a [LayoutUpdate.name]; `null` if there is none. */
        public fun fromApiName(apiName: String?): LayoutName? =
            entries.firstOrNull { it.apiName == apiName }
    }
}
