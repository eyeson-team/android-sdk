package com.eyeson.android.ui.meeting

import androidx.annotation.FloatRange
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.eyeson.android.R
import com.eyeson.android.ui.components.OverlayMenu
import com.eyeson.android.ui.components.OverlayMenuPaneGap
import com.eyeson.android.ui.components.SettingsToggle
import com.eyeson.android.ui.components.drawOverlayMenuPaneDivider
import com.eyeson.android.ui.components.rememberOverlayMenuPaneDivider
import com.eyeson.android.ui.theme.DisabledContentAlpha
import com.eyeson.android.ui.theme.EyesonDemoTheme
import com.eyeson.android.ui.theme.Gray500
import com.eyeson.android.ui.theme.MutedContentAlpha
import com.eyeson.sdk.model.local.api.LayoutName
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.model.local.api.UserInfo
import java.util.Date

/**
 * Picks a layout and puts participants, playbacks and image sources into its spots: tap one of
 * them and then a spot, or a spot and then another one to move or swap. Nothing is sent before
 * [apply].
 *
 * The arrangement follows the space the sheet gets, not the device: one column in a tall sheet,
 * the spots next to the options in a wide one.
 */
@Composable
fun LayoutSettings(
    visible: Boolean,
    onClose: () -> Unit,
    state: LayoutSettingsState,
    participants: List<UserInfo>,
    onSpotClick: (Int) -> Unit,
    onParticipantClick: (String) -> Unit,
    onClearSpot: () -> Unit,
    onFillAutomaticallyChange: (Boolean) -> Unit,
    onShowNamesChange: (Boolean) -> Unit,
    onVoiceActivationChange: (Boolean) -> Unit,
    apply: () -> Unit,
    modifier: Modifier = Modifier,
    @FloatRange(from = 0.0, to = 1.0) horizontalContentRatio: Float = 1.0f,
    @FloatRange(from = 0.0, to = 1.0) verticalContentRatio: Float = 1.0f,
    contentShape: Shape = MaterialTheme.shapes.large,
) {
    OverlayMenu(
        visible = visible,
        title = stringResource(id = R.string.layout).uppercase(),
        onClose = onClose,
        showDivider = true,
        horizontalContentRatio = horizontalContentRatio,
        contentShape = contentShape,
        insertEdgeToEdgePadding = true,
        modifier = modifier
    ) {
        BoxWithConstraints {
            val availableWidth = maxWidth
            // The share of the window every settings sheet gets. The map and the choice between
            // one column and two panes go by it, so neither changes with the participants.
            val baseHeight = maxHeight * verticalContentRatio
            val twoPanes = availableWidth >= TwoPanesMinWidth && availableWidth > baseHeight
            val editorWidth = if (twoPanes) {
                (availableWidth - 48.dp) * 0.55f
            } else {
                availableWidth - 32.dp
            }
            // Half a row more than fits, as the sign that there is more to scroll to.
            val trayMaxRows = if (baseHeight < CompactHeight) 1.5f else 3.5f
            // Counted from everyone in the meeting, not from who is left without a spot, so the
            // sheet keeps its height while participants are placed.
            val trayRows = minOf(
                trayRowCount(
                    participants.size + state.playbacks.size + state.imageSources.size,
                    editorWidth
                ).toFloat(),
                trayMaxRows
            )
            // The share has room for one row of participants. Every further row adds its height,
            // as far as the window has it, so more participants don't take the options' room.
            val availableHeight = minOf(
                baseHeight + TrayRowHeight * (trayRows - 1f).coerceAtLeast(0f),
                maxHeight
            )
            val aspectRatio = streamAspectRatio(state.widescreen)
            val mapWidth = { mapMaxWidth: Dp, mapMaxHeight: Dp ->
                minOf(mapMaxWidth, MapMaxWidth, maxOf(mapMaxHeight, MapMinHeight) * aspectRatio)
            }
            val twoPaneMapMaxHeight = baseHeight - EditorControlsHeight
            // Next to the options the editor is as high as the sheet, so the participants get every
            // row that fits below the map and the hint, not only as many as the cap allows.
            val editorTrayRows = if (twoPanes) {
                val belowMap = availableHeight - TwoPaneEditorPadding - HintRowHeight -
                        mapWidth(editorWidth, twoPaneMapMaxHeight) / aspectRatio
                maxOf((belowMap / TrayRowHeight).toInt(), trayMaxRows.toInt())
            } else {
                trayMaxRows.toInt()
            }

            val presetRow = @Composable {
                LayoutPresetRow(
                    presets = state.presets,
                    widescreen = state.widescreen,
                    contentPadding = PaddingValues(top = 12.dp, end = 16.dp, bottom = 12.dp)
                )
            }
            val toggles = @Composable {
                LayoutToggles(
                    state = state,
                    onFillAutomaticallyChange = onFillAutomaticallyChange,
                    onShowNamesChange = onShowNamesChange,
                    onVoiceActivationChange = onVoiceActivationChange
                )
            }
            val applyButton = @Composable {
                Button(
                    shape = RoundedCornerShape(size = 6.dp),
                    onClick = apply,
                    enabled = state.available,
                    contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 16.dp, end = 16.dp)
                ) {
                    Text(text = stringResource(id = R.string.apply).uppercase())
                }
            }
            val spotEditor = @Composable { mapMaxWidth: Dp, mapMaxHeight: Dp, trayRows: Int ->
                LayoutSpotEditor(
                    state = state,
                    participants = participants,
                    mapWidth = mapWidth(mapMaxWidth, mapMaxHeight),
                    trayMaxRows = trayRows,
                    onSpotClick = onSpotClick,
                    onParticipantClick = onParticipantClick,
                    onClearSpot = onClearSpot,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (twoPanes) {
                val paneDivider = rememberOverlayMenuPaneDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeightIn(max = availableHeight)
                        .padding(start = 16.dp)
                        .drawOverlayMenuPaneDivider(paneDivider)
                ) {
                    Column(
                        modifier = Modifier
                            .width(editorWidth)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 12.dp, bottom = 8.dp)
                    ) {
                        spotEditor(editorWidth, twoPaneMapMaxHeight, editorTrayRows)
                    }
                    OverlayMenuPaneGap(divider = paneDivider)
                    Column(modifier = Modifier.weight(1f)) {
                        // Like in VideoSettings, so the apply button always stays on screen.
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            LayoutNotAvailable(state.available)
                            presetRow()
                            HorizontalDivider()
                            toggles()
                        }
                        applyButton()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeightIn(max = availableHeight)
                        .padding(start = 16.dp)
                ) {
                    // The map and the participants are next to each other, so both are in view
                    // when the content is scrolled to the top.
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        LayoutNotAvailable(state.available)
                        presetRow()
                        Box(modifier = Modifier.padding(end = 16.dp)) {
                            spotEditor(editorWidth, baseHeight * 0.45f, editorTrayRows)
                        }
                        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                        toggles()
                    }
                    applyButton()
                }
            }
        }
    }
}

@Composable
private fun LayoutNotAvailable(available: Boolean) {
    if (!available) {
        Text(
            text = stringResource(id = R.string.layout_not_available),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 12.dp, end = 16.dp)
        )
    }
}

@Composable
private fun LayoutToggles(
    state: LayoutSettingsState,
    onFillAutomaticallyChange: (Boolean) -> Unit,
    onShowNamesChange: (Boolean) -> Unit,
    onVoiceActivationChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // The automatic layout has no spots that could stay empty.
        val auto = state.presets.selected.isAuto
        SettingsToggle(
            value = state.fillAutomatically || auto,
            onValueChange = onFillAutomaticallyChange,
            title = stringResource(id = R.string.fill_empty_spots),
            description = stringResource(id = R.string.fill_empty_spots_description),
            enabled = !auto
        )
        SettingsToggle(
            value = state.voiceActivation,
            onValueChange = onVoiceActivationChange,
            title = stringResource(id = R.string.arrange_by_voice_activity)
        )
        SettingsToggle(
            value = state.showNames,
            onValueChange = onShowNamesChange,
            title = stringResource(id = R.string.show_names),
            showDivider = false
        )
    }
}

@Composable
private fun LayoutPresetRow(
    presets: SettingsRange<LayoutPreset>,
    widescreen: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val listState = rememberLazyListState()
    // The selection also changes when someone else sets the layout.
    LaunchedEffect(presets.selectedIndex) {
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == presets.selectedIndex }) {
            listState.animateScrollToItem(presets.selectedIndex)
        }
    }
    LazyRow(
        state = listState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.selectableGroup()
    ) {
        itemsIndexed(presets.values) { index, preset ->
            LayoutPresetItem(
                preset = preset,
                widescreen = widescreen,
                selected = index == presets.selectedIndex,
                onClick = { presets.onIndexChange(index) }
            )
        }
    }
}

@Composable
private fun LayoutPresetItem(
    preset: LayoutPreset,
    widescreen: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = shape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp)
            .width(64.dp)
    ) {
        LayoutThumbnail(
            spots = preset.spots(widescreen),
            widescreen = widescreen,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = preset.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * The spots of a layout, drawn to scale. A layout without spots, like the automatic one, gets a
 * dashed outline.
 */
@Composable
private fun LayoutThumbnail(
    spots: List<MeetingOptions.LayoutMapEntry>,
    widescreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val spotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledContentAlpha)
    Canvas(modifier = modifier.aspectRatio(streamAspectRatio(widescreen))) {
        val corner = CornerRadius(2.dp.toPx())
        if (spots.isEmpty()) {
            val stroke = 1.dp.toPx()
            drawRoundRect(
                color = spotColor,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = corner,
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(3.dp.toPx(), 3.dp.toPx())
                    )
                )
            )
        } else {
            drawRoundRect(color = Gray500, cornerRadius = corner)
            val scale = size.width / STREAM_WIDTH
            val gap = 1.dp.toPx()
            spots.forEach { spot ->
                drawRect(
                    color = spotColor,
                    topLeft = Offset(spot.x * scale + gap / 2, spot.y * scale + gap / 2),
                    size = Size(spot.width * scale - gap, spot.height * scale - gap)
                )
            }
        }
    }
}

/**
 * The stream with its spots to scale, the hint what to tap next, and the participants who are in
 * no spot.
 *
 * @param mapWidth The width of the stream; its height follows from the meeting's aspect ratio.
 * @param trayMaxRows How many rows of participants are in view; the others are scrolled to.
 */
@Composable
private fun LayoutSpotEditor(
    state: LayoutSettingsState,
    participants: List<UserInfo>,
    mapWidth: Dp,
    trayMaxRows: Int,
    onSpotClick: (Int) -> Unit,
    onParticipantClick: (String) -> Unit,
    onClearSpot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spots = state.spots
    // Playbacks and image sources go into spots like participants do.
    val sources = remember(participants, state.playbacks, state.imageSources) {
        participants.map(LayoutSource::of) +
                state.playbacks.map(LayoutSource::of) +
                state.imageSources.map(LayoutSource::of)
    }
    val sourcesById = remember(sources) { sources.associateBy { it.id } }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .width(mapWidth)
                .aspectRatio(streamAspectRatio(state.widescreen))
                .clip(MaterialTheme.shapes.small)
                .background(Gray500)
        ) {
            if (spots.isEmpty()) {
                Text(
                    text = stringResource(
                        id = if (state.presets.selected.isAuto) {
                            R.string.layout_auto_description
                        } else {
                            R.string.layout_spots_unknown
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            } else {
                // Spots are in pixels of the stream. Later ones are drawn on top, as in the video.
                val dpPerPixel = mapWidth / STREAM_WIDTH
                spots.forEachIndexed { index, spot ->
                    val userId = state.assignment.getOrElse(index) { "" }
                    LayoutSpot(
                        number = index + 1,
                        userId = userId,
                        source = sourcesById[userId],
                        selected = state.selection == LayoutSelection.Spot(index),
                        width = dpPerPixel * spot.width,
                        height = dpPerPixel * spot.height,
                        onClick = { onSpotClick(index) },
                        modifier = Modifier.offset(dpPerPixel * spot.x, dpPerPixel * spot.y)
                    )
                }
            }
        }

        if (spots.isNotEmpty()) {
            val selection = state.selection
            val selectedSpotOccupied = selection is LayoutSelection.Spot &&
                    state.assignment.getOrElse(selection.index) { "" }.isNotEmpty()
            val hint = when (selection) {
                null -> stringResource(id = R.string.layout_hint_idle)

                is LayoutSelection.Participant -> stringResource(
                    id = R.string.layout_hint_participant,
                    sourcesById[selection.userId]?.name ?: selection.userId
                )

                is LayoutSelection.Spot -> if (selectedSpotOccupied) {
                    stringResource(id = R.string.layout_hint_spot_occupied)
                } else {
                    stringResource(id = R.string.layout_hint_spot_empty, selection.index + 1)
                }
            }
            // A fixed height, so the button coming and going doesn't move what is below.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HintRowHeight)
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selectedSpotOccupied) {
                    TextButton(
                        onClick = onClearSpot,
                        shape = RoundedCornerShape(size = 6.dp),
                    ) {
                        Text(text = stringResource(id = R.string.layout_clear_spot))
                    }
                }
            }

            val unplaced = sources.filter { it.id !in state.assignment }
            if (unplaced.isEmpty()) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.layout_everyone_placed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = MutedContentAlpha
                        )
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = trayColumns(maxWidth)
                    val rows = trayRowCount(unplaced.size, maxWidth)
                        .coerceIn(1, maxOf(trayMaxRows, 1))
                    // Scrolls sideways on its own, so the map stays in view however many
                    // participants there are. It is only as high as its rows if those are fewer.
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(rows),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(TrayRowHeight * rows)
                    ) {
                        items(unplaced, key = { it.id }) { source ->
                            ParticipantChip(
                                source = source,
                                selected = selection == LayoutSelection.Participant(source.id),
                                onClick = { onParticipantClick(source.id) },
                                // The grid stretches its items to the row's height. This keeps
                                // the chip at its own height, centred in its touch target.
                                modifier = Modifier
                                    .width((maxWidth - 8.dp * (columns - 1)) / columns)
                                    .wrapContentHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One spot of the stream. What it shows depends on the size it ends up with: the avatar and name
 * of who is in it, only the avatar, or only its number.
 *
 * @param userId Who is in the spot, `""` if nobody is.
 * @param source The participant, playback or image source with that id; `null` if the id
 *               belongs to none of them, e.g. to a custom position identifier.
 */
@Composable
private fun LayoutSpot(
    number: Int,
    userId: String,
    source: LayoutSource?,
    selected: Boolean,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val occupied = userId.isNotEmpty()
    val name = source?.name ?: userId
    val description = if (occupied) {
        stringResource(id = R.string.layout_spot_occupied, number, name)
    } else {
        stringResource(id = R.string.layout_spot_empty, number)
    }
    val showName = width >= SpotWithNameMinWidth && height >= SpotWithNameMinHeight
    val showAvatar = width >= SpotWithAvatarMinWidth && height >= SpotWithAvatarMinHeight
    val shape = MaterialTheme.shapes.extraSmall
    val surface = MaterialTheme.colorScheme.surface

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width, height)
            .padding(1.dp)
            .clip(shape)
            .background(
                if (occupied) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f).compositeOver(surface)
                } else {
                    surface
                }
            )
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                }
            )
            .selectable(selected = selected, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        if (occupied && showAvatar) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ParticipantAvatar(
                    source = source,
                    name = name,
                    size = if (showName) 24.dp else 20.dp
                )
                if (showName) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp, end = 4.dp)
                    )
                }
            }
            if (showName) {
                Text(
                    text = "$number",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 4.dp, top = 2.dp)
                )
            }
        } else {
            Text(
                text = "$number",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (occupied) 1f else MutedContentAlpha
                )
            )
        }
    }
}

@Composable
private fun ParticipantChip(
    source: LayoutSource,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(size = 6.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledContentAlpha)
            }
        ),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, end = 12.dp, bottom = 4.dp)
        ) {
            ParticipantAvatar(source = source, name = source.name, size = 24.dp)
            Text(
                text = source.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .weight(1f)
            )
        }
    }
}

/**
 * The participant's avatar, or the initials of [name] if there is none or it doesn't load. A
 * playback, an image source and an id that belongs to none of them get an icon.
 */
@Composable
private fun ParticipantAvatar(
    source: LayoutSource?,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val icon = when (source?.kind) {
        null -> Icons.Filled.Person
        LayoutSourceKind.PARTICIPANT -> null
        LayoutSourceKind.PLAYBACK -> Icons.Filled.PlayArrow
        LayoutSourceKind.IMAGE -> ImageVector.vectorResource(id = R.drawable.baseline_image_24)
    }
    val placeholder = @Composable {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primary)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(2.dp)
                )
            } else {
                Text(
                    text = initialsOf(name),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1
                )
            }
        }
    }
    val avatarModifier = modifier
        .size(size)
        .clip(CircleShape)

    val avatar = source?.avatar
    if (avatar.isNullOrEmpty()) {
        Box(modifier = avatarModifier) { placeholder() }
    } else {
        SubcomposeAsyncImage(
            model = avatar,
            loading = { placeholder() },
            error = { placeholder() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = avatarModifier
        )
    }
}

/**
 * Someone or something that can be put into a spot: a participant, a playback, which a layout
 * refers to by its `playId`, or an image source, which it refers to by its `imageSourceId`.
 */
private data class LayoutSource(
    val id: String,
    val name: String,
    val avatar: String?,
    val kind: LayoutSourceKind,
) {
    companion object {
        fun of(user: UserInfo) =
            LayoutSource(user.id, user.name, user.avatar, LayoutSourceKind.PARTICIPANT)

        // A playback or an image source without a name, or with a blank one, is named by its id.
        fun of(playback: LayoutPlayback) = LayoutSource(
            id = playback.playId,
            name = playback.name?.takeIf { it.isNotBlank() } ?: playback.playId,
            avatar = null,
            kind = LayoutSourceKind.PLAYBACK
        )

        fun of(imageSource: LayoutImageSource) = LayoutSource(
            id = imageSource.imageSourceId,
            name = imageSource.name?.takeIf { it.isNotBlank() } ?: imageSource.imageSourceId,
            avatar = null,
            kind = LayoutSourceKind.IMAGE
        )
    }
}

private enum class LayoutSourceKind { PARTICIPANT, PLAYBACK, IMAGE }

/** The first letter or digit of the first two words: "[Guest] 79" gives "G7". */
private fun initialsOf(name: String): String =
    name.split(' ')
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
        .take(2)
        .joinToString("")
        .uppercase()
        .ifEmpty { "?" }

/** The participants are in a grid of 2 to 4 columns, as many as fit into [width]. */
private fun trayColumns(width: Dp): Int = (width / TrayCellMinWidth).toInt().coerceIn(2, 4)

/** The rows that grid needs for [participantCount] participants. */
private fun trayRowCount(participantCount: Int, width: Dp): Int {
    val columns = trayColumns(width)
    return (participantCount + columns - 1) / columns
}

private fun streamAspectRatio(widescreen: Boolean): Float =
    STREAM_WIDTH.toFloat() / if (widescreen) WIDESCREEN_HEIGHT else STANDARD_HEIGHT

// The stream a layout's spots are given in: 1280x720 for a widescreen meeting, else 1280x960.
private const val STREAM_WIDTH = 1280
private const val WIDESCREEN_HEIGHT = 720
private const val STANDARD_HEIGHT = 960

// A sheet at least this wide, and wider than high, shows the spots next to the options.
private val TwoPanesMinWidth = 480.dp

// Below this height fewer rows of participants are in view, to leave room for the map.
private val CompactHeight = 480.dp

// What the editor needs below the map in a wide sheet: the hint and the rows of participants a
// short sheet shows.
private val EditorControlsHeight = 140.dp

// The editor's padding above and below in a wide sheet, and the height of the hint below the map.
private val TwoPaneEditorPadding = 12.dp + 8.dp
private val HintRowHeight = 48.dp

// The narrowest a column of the participants' grid gets, and the height of its rows: the touch
// target of a participant.
private val TrayCellMinWidth = 150.dp
private val TrayRowHeight = 48.dp

// The map never gets wider than this, so the spots stay in proportion to the participants on a
// tablet, and never lower, so the spots of the offered layouts stay large enough to tap.
private val MapMaxWidth = 560.dp
private val MapMinHeight = 150.dp

private val SpotWithNameMinWidth = 96.dp
private val SpotWithNameMinHeight = 50.dp
private val SpotWithAvatarMinWidth = 40.dp
private val SpotWithAvatarMinHeight = 36.dp

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun LayoutSettingsPreview() {
    LayoutSettingsPreviewContent(wide = false)
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
fun LayoutSettingsSmallPhonePreview() {
    LayoutSettingsPreviewContent(wide = false)
}

@Preview(widthDp = 760, heightDp = 360)
@Composable
fun LayoutSettingsLandscapePreview() {
    LayoutSettingsPreviewContent(wide = true)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun LayoutSettingsTabletPreview() {
    LayoutSettingsPreviewContent(wide = true)
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun LayoutSettingsStandardPreview() {
    LayoutSettingsPreviewContent(wide = false, widescreen = false)
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun LayoutSettingsManyParticipantsPreview() {
    LayoutSettingsPreviewContent(wide = false, participantCount = 30)
}

@Preview(widthDp = 760, heightDp = 360)
@Composable
fun LayoutSettingsManyParticipantsLandscapePreview() {
    LayoutSettingsPreviewContent(wide = true, participantCount = 30)
}

/**
 * @param wide Whether the sheet is sized like MeetingScreen sizes it in a window that is wider
 *             than high.
 */
@Composable
private fun LayoutSettingsPreviewContent(
    wide: Boolean,
    widescreen: Boolean = true,
    participantCount: Int = 5,
) {
    val autoLabel = stringResource(id = R.string.layout_auto)
    val state = remember { previewLayoutState(autoLabel, widescreen) }
    val participants = remember {
        val names = listOf("Coati", "[Guest] 7", "Mia Schmidt", "Racoon", "A very long participant")
        List(participantCount) { index ->
            val name = names.getOrElse(index) { "Participant ${index + 1}" }
            UserInfo("$index", name, null, false, Date())
        }
    }
    var current by state

    EyesonDemoTheme {
        LayoutSettings(
            visible = true,
            onClose = {/*NOOP*/ },
            state = current,
            participants = participants,
            onSpotClick = { current = current.withSpotClicked(it) },
            onParticipantClick = { current = current.withParticipantClicked(it) },
            onClearSpot = { current = current.withSelectedSpotCleared() },
            onFillAutomaticallyChange = { current = current.copy(fillAutomatically = it) },
            onShowNamesChange = { current = current.copy(showNames = it) },
            onVoiceActivationChange = { current = current.copy(voiceActivation = it) },
            apply = {/*NOOP*/ },
            horizontalContentRatio = if (wide) 0.7f else 1f,
            verticalContentRatio = if (wide) 1f else 0.7f
        )
    }
}

private fun previewLayoutState(
    autoLabel: String,
    widescreen: Boolean,
): MutableState<LayoutSettingsState> {
    lateinit var state: MutableState<LayoutSettingsState>
    val presets = SettingsRange(
        values = listOf(
            LayoutPreset(autoLabel, name = null),
            LayoutPreset(LayoutName.ONE),
            LayoutPreset(LayoutName.TWO),
            LayoutPreset(LayoutName.FOUR),
            LayoutPreset(LayoutName.SIX),
            LayoutPreset(LayoutName.NINE),
            LayoutPreset(LayoutName.PRESENT_LOWER_3),
        ),
        selectedIndex = 0,
        onIndexChange = { state.value = state.value.withPreset(it) }
    )
    state = mutableStateOf(
        LayoutSettingsState(presets = presets, widescreen = widescreen)
            .withPlaybacks(
                listOf(LayoutPlayback("intro", "Intro video"), LayoutPlayback("clip", null))
            )
            .withImageSources(
                listOf(LayoutImageSource("logo", "Logo"), LayoutImageSource("floor-plan", null))
            )
            .withPreset(5)
            .withParticipantClicked("0")
            .withSpotClicked(0)
            .withParticipantClicked("1")
            .withSpotClicked(4)
            .withParticipantClicked("logo")
            .withSpotClicked(2)
    )
    return state
}
