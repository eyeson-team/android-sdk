package com.eyeson.android.ui.meeting

import androidx.activity.compose.BackHandler
import androidx.annotation.FloatRange
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.eyeson.android.R
import com.eyeson.android.ui.components.EyesonDemoTextField
import com.eyeson.android.ui.components.OverlayMenu
import com.eyeson.android.ui.components.OverlayMenuPaneGap
import com.eyeson.android.ui.components.drawOverlayMenuPaneDivider
import com.eyeson.android.ui.components.rememberOverlayMenuPaneDivider
import com.eyeson.android.ui.theme.DisabledContentAlpha
import com.eyeson.android.ui.theme.EyesonDemoTheme
import com.eyeson.android.ui.theme.MutedContentAlpha
import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.LayoutFitting
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * Lists the image sources in the meeting and adds or updates one, either from a URL or from a
 * file the user picks. The list follows `ImageSourcesUpdated`, whoever changed the image sources.
 *
 * Like [LayoutSettings], the arrangement follows the space the sheet gets. A tall sheet shows the
 * list under buttons that add an image source from a URL or a file, and the form as a page of its
 * own, opened by those buttons or a tapped row. A wide one shows the list next to the form.
 *
 * @param busy Whether a request is waiting for the API's answer; no other one is offered
 *             meanwhile.
 * @param formOpen Whether a tall sheet shows the form instead of the list. A wide one shows both.
 * @param onFormOpenChange Opens the form, or goes back to the list.
 * @param onEdit Fills the form with an image source, so that [onSubmit] updates it.
 * @param onRemove Removes the image source with that ID.
 * @param onSubmit Sends the form: one with a URL right away, one with a file once it is picked.
 */
@Composable
fun ImageSourceSettings(
    visible: Boolean,
    onClose: () -> Unit,
    imageSources: List<ImageSource>,
    busy: Boolean,
    form: ImageSourceForm,
    onFormChange: (ImageSourceForm) -> Unit,
    formOpen: Boolean,
    onFormOpenChange: (Boolean) -> Unit,
    onEdit: (ImageSource) -> Unit,
    onRemove: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    @FloatRange(from = 0.0, to = 1.0) horizontalContentRatio: Float = 1.0f,
    @FloatRange(from = 0.0, to = 1.0) verticalContentRatio: Float = 1.0f,
    contentShape: Shape = MaterialTheme.shapes.large,
) {
    OverlayMenu(
        visible = visible,
        title = stringResource(id = R.string.image_sources).uppercase(),
        onClose = onClose,
        showDivider = true,
        horizontalContentRatio = horizontalContentRatio,
        contentShape = contentShape,
        insertEdgeToEdgePadding = true,
        modifier = modifier
    ) {
        BoxWithConstraints {
            val availableHeight = maxHeight * verticalContentRatio
            val twoPanes = maxWidth >= TwoPanesMinWidth && maxWidth > availableHeight
            val updating = form.updates(imageSources)
            val formScrollState = rememberScrollState()
            val scope = rememberCoroutineScope()

            // System back leaves the form's page for the list before it closes the sheet.
            BackHandler(enabled = visible && formOpen && !twoPanes) { onFormOpenChange(false) }

            // Shows the form from its top: as a page of its own in one column, scrolled in two.
            val openForm = {
                onFormOpenChange(true)
                scope.launch {
                    if (twoPanes) formScrollState.animateScrollTo(0) else formScrollState.scrollTo(0)
                }
            }
            val sourceList = @Composable {
                ImageSourceList(
                    imageSources = imageSources,
                    busy = busy,
                    onEdit = { source ->
                        onEdit(source)
                        openForm()
                    },
                    onRemove = onRemove
                )
            }
            val submit = @Composable {
                ImageSourceSubmit(
                    form = form,
                    updating = updating,
                    busy = busy,
                    onSubmit = onSubmit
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
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp)
                    ) {
                        sourceList()
                    }
                    OverlayMenuPaneGap(divider = paneDivider)
                    Column(modifier = Modifier.weight(1f)) {
                        // Like in VideoSettings, so the button always stays on screen.
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(formScrollState)
                        ) {
                            SectionTitle(text = stringResource(id = R.string.image_source_form))
                            ImageSourceSourceToggle(form = form, onFormChange = onFormChange)
                            ImageSourceFormFields(form = form, onFormChange = onFormChange)
                        }
                        submit()
                    }
                }
            } else if (formOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeightIn(max = availableHeight)
                ) {
                    ImageSourceFormHeader(
                        title = stringResource(
                            id = when {
                                updating -> R.string.image_source_update_title
                                form.fromFile -> R.string.image_source_upload
                                else -> R.string.image_source_add_from_url
                            }
                        ),
                        onBack = { onFormOpenChange(false) }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(formScrollState)
                            .padding(start = 16.dp)
                    ) {
                        ImageSourceFormFields(form = form, onFormChange = onFormChange)
                    }
                    Box(modifier = Modifier.padding(start = 16.dp)) {
                        submit()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeightIn(max = availableHeight)
                        .padding(start = 16.dp)
                ) {
                    // The buttons stay on screen however long the list is.
                    ImageSourceAddButtons(
                        onAdd = { fromFile ->
                            onFormChange(form.adding(fromFile, imageSources))
                            openForm()
                        }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp)
                    ) {
                        sourceList()
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageSourceList(
    imageSources: List<ImageSource>,
    busy: Boolean,
    onEdit: (ImageSource) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionTitle(text = stringResource(id = R.string.image_sources_in_meeting))
        if (imageSources.isEmpty()) {
            Text(
                text = stringResource(id = R.string.image_sources_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
                modifier = Modifier.padding(top = 4.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        imageSources.forEach { source ->
            // So a thumbnail doesn't move to another row when one above is removed.
            key(source) {
                ImageSourceRow(
                    source = source,
                    busy = busy,
                    onEdit = { onEdit(source) },
                    onRemove = { source.imageSourceId?.let(onRemove) }
                )
            }
        }
    }
}

/**
 * One image source: a thumbnail, its name or ID, and a button that removes it. Tapping it fills
 * the form with it, so that the next submit updates it. Without an ID it can be neither updated
 * nor removed. The name and the details below it each scroll sideways when they don't fit.
 */
@Composable
private fun ImageSourceRow(
    source: ImageSource,
    busy: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val id = source.imageSourceId
    val name = source.name?.takeIf { it.isNotBlank() }
    val title = name ?: id ?: stringResource(id = R.string.image_source_no_id)
    val details = listOfNotNull(
        id?.takeIf { name != null },
        source.objectFit?.let { stringResource(id = it.label) },
        source.refreshIntervalSeconds.takeIf { it > 0 }
            ?.let { stringResource(id = R.string.image_source_refresh, it) }
    ).joinToString(separator = " · ")

    // The whole row edits, so that the name gets the room of a second button in a narrow pane.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                enabled = id != null,
                onClickLabel = stringResource(id = R.string.image_source_edit),
                role = Role.Button,
                onClick = onEdit
            )
            .padding(vertical = 4.dp)
    ) {
        ImageSourceThumbnail(url = source.url)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
                    maxLines = 1,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                )
            }
        }
        IconButton(
            onClick = onRemove,
            enabled = id != null && !busy,
            modifier = Modifier.padding(end = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(id = R.string.image_source_remove, title)
            )
        }
    }
}

/**
 * The image at [url], or an icon while it loads, if it doesn't load, or if there is no URL. SVGs
 * always get the icon, as the demo's Coil has no SVG decoder.
 */
@Composable
private fun ImageSourceThumbnail(url: String?, modifier: Modifier = Modifier) {
    val placeholder = @Composable {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = ImageVector.vectorResource(id = R.drawable.baseline_image_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    val thumbnailModifier = modifier
        .size(width = 64.dp, height = 36.dp)
        .clip(MaterialTheme.shapes.extraSmall)
        .background(MaterialTheme.colorScheme.surfaceVariant)

    if (url.isNullOrEmpty()) {
        Box(modifier = thumbnailModifier) { placeholder() }
    } else {
        SubcomposeAsyncImage(
            model = url,
            loading = { placeholder() },
            error = { placeholder() },
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = thumbnailModifier
        )
    }
}

/**
 * The buttons above the list in a tall sheet, which open the form to add an image source from a
 * URL or from a file.
 */
@Composable
private fun ImageSourceAddButtons(onAdd: (fromFile: Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp, end = 16.dp)
    ) {
        val border = BorderStroke(width = 1.dp, color = outlineColor())
        OutlinedButton(
            onClick = { onAdd(false) },
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            shape = RoundedCornerShape(size = 6.dp),
            border = border,
            modifier = Modifier.weight(1f)
        ) {
            Text(text = stringResource(id = R.string.image_source_add_from_url).uppercase())
        }
        OutlinedButton(
            onClick = { onAdd(true) },
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            shape = RoundedCornerShape(size = 6.dp),
            border = border,
            modifier = Modifier.weight(1f)
        ) {
            Text(text = stringResource(id = R.string.image_source_upload).uppercase())
        }
    }
}

/** The top of the form's page in a tall sheet: back to the list, and what the form does. */
@Composable
private fun ImageSourceFormHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 4.dp, end = 16.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(id = R.string.label_go_back)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

/**
 * Whether the form loads the image from a URL or uploads a file. Only the wide sheet needs it; in
 * a tall one the button that opened the form already chose.
 */
@Composable
private fun ImageSourceSourceToggle(
    form: ImageSourceForm,
    onFormChange: (ImageSourceForm) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, end = 16.dp, bottom = 8.dp)
    ) {
        SegmentedButton(
            selected = !form.fromFile,
            onClick = { onFormChange(form.copy(fromFile = false)) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2, baseShape = SegmentedButtonShape),
            colors = segmentedButtonColors(),
            // The selected one's color is enough; no checkmark.
            icon = {}
        ) {
            Text(text = stringResource(id = R.string.image_source_from_url))
        }
        SegmentedButton(
            selected = form.fromFile,
            onClick = { onFormChange(form.copy(fromFile = true)) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2, baseShape = SegmentedButtonShape),
            colors = segmentedButtonColors(),
            icon = {}
        ) {
            Text(text = stringResource(id = R.string.image_source_from_file))
        }
    }
}

@Composable
private fun ImageSourceFormFields(
    form: ImageSourceForm,
    onFormChange: (ImageSourceForm) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(
                id = if (form.fromFile) {
                    R.string.image_source_file_description
                } else {
                    R.string.image_source_url_description
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
            modifier = Modifier.padding(end = 16.dp)
        )
        if (!form.fromFile) {
            EyesonDemoTextField(
                onValueChange = { onFormChange(form.copy(url = it)) },
                label = stringResource(id = R.string.image_source_url).uppercase(),
                value = form.url,
                clearable = true,
                keyboardType = KeyboardType.Uri,
                modifier = Modifier.padding(top = 16.dp, end = 16.dp)
            )
            EyesonDemoTextField(
                onValueChange = { value ->
                    onFormChange(
                        form.copy(
                            refreshIntervalSeconds = value
                                .filter { it.isDigit() }
                                .take(MAX_REFRESH_INTERVAL_DIGITS)
                        )
                    )
                },
                label = stringResource(id = R.string.image_source_refresh_interval).uppercase(),
                value = form.refreshIntervalSeconds,
                clearable = true,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.padding(top = 8.dp, end = 16.dp)
            )
        }
        EyesonDemoTextField(
            onValueChange = { onFormChange(form.copy(imageSourceId = it)) },
            label = stringResource(id = R.string.image_source_id).uppercase(),
            value = form.imageSourceId,
            clearable = true,
            modifier = Modifier.padding(top = if (form.fromFile) 16.dp else 8.dp, end = 16.dp)
        )
        EyesonDemoTextField(
            onValueChange = { onFormChange(form.copy(name = it)) },
            label = stringResource(id = R.string.image_source_name).uppercase(),
            value = form.name,
            clearable = true,
            modifier = Modifier.padding(top = 8.dp, end = 16.dp)
        )
        Text(
            text = stringResource(id = R.string.image_source_object_fit),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 16.dp)
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, end = 16.dp)
        ) {
            ObjectFits.forEachIndexed { index, fit ->
                SegmentedButton(
                    selected = form.objectFit == fit,
                    onClick = { onFormChange(form.copy(objectFit = fit)) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ObjectFits.size, baseShape = SegmentedButtonShape),
                    colors = segmentedButtonColors(),
                    icon = {}
                ) {
                    Text(text = stringResource(id = fit.label))
                }
            }
        }
    }
}

/**
 * The button that sends the form, with what it will do above it when that isn't obvious: update
 * an image source, or add one without an ID.
 */
@Composable
private fun ImageSourceSubmit(
    form: ImageSourceForm,
    updating: Boolean,
    busy: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        val hint = when {
            updating -> R.string.image_source_updates
            form.imageSourceIdOrNull == null -> R.string.image_source_without_id
            else -> null
        }
        if (hint != null) {
            Text(
                text = stringResource(id = hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = MutedContentAlpha),
                modifier = Modifier.padding(top = 12.dp, end = 16.dp)
            )
        }
        Button(
            onClick = onSubmit,
            enabled = !busy && (form.fromFile || form.url.isNotBlank()),
            shape = RoundedCornerShape(size = 6.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (hint != null) 8.dp else 16.dp, bottom = 16.dp, end = 16.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                val label = when {
                    form.fromFile -> R.string.image_source_choose
                    updating -> R.string.image_source_update
                    else -> R.string.image_source_add
                }
                Text(text = stringResource(id = label).uppercase())
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.padding(top = 16.dp, end = 16.dp, bottom = 4.dp)
    )
}

// The API's default first.
private val ObjectFits = listOf(LayoutFitting.AUTO, LayoutFitting.COVER, LayoutFitting.CONTAIN)

@get:StringRes
private val LayoutFitting.label: Int
    get() = when (this) {
        LayoutFitting.AUTO -> R.string.image_source_fit_auto
        LayoutFitting.COVER -> R.string.image_source_fit_cover
        LayoutFitting.CONTAIN -> R.string.image_source_fit_contain
    }

/**
 * What the image source form holds. [MeetingScreen] keeps it with [Saver], so it survives the
 * sheet closing and configuration changes.
 *
 * @property fromFile Whether the image is uploaded from a file instead of loaded from [url].
 * @property imageSourceId The ID to send; blank sends none, so eyeson adds another image source.
 * @property name The name to send; blank sends none.
 * @property refreshIntervalSeconds As typed: only digits, blank for `0`.
 */
@Immutable
data class ImageSourceForm(
    val fromFile: Boolean = false,
    val imageSourceId: String = newImageSourceId(),
    val name: String = "",
    val objectFit: LayoutFitting = LayoutFitting.AUTO,
    val url: String = "",
    val refreshIntervalSeconds: String = "",
) {
    val imageSourceIdOrNull: String? get() = imageSourceId.trim().ifEmpty { null }
    val nameOrNull: String? get() = name.trim().ifEmpty { null }
    val refreshIntervalSecondsOrZero: Int get() = refreshIntervalSeconds.toIntOrNull() ?: 0

    /**
     * Whether the submit updates one of [imageSources] in place, as its ID is already taken,
     * instead of adding another one.
     */
    fun updates(imageSources: List<ImageSource>): Boolean =
        imageSourceIdOrNull?.let { id -> imageSources.any { it.imageSourceId == id } } == true

    /**
     * Ready to add an image source from a URL or from a file. An ID that one of [imageSources]
     * already has, as after [editing], gets replaced together with the name, so that the submit
     * adds one instead of updating that one.
     */
    fun adding(fromFile: Boolean, imageSources: List<ImageSource>): ImageSourceForm =
        if (updates(imageSources)) {
            copy(fromFile = fromFile, imageSourceId = newImageSourceId(), name = "")
        } else {
            copy(fromFile = fromFile)
        }

    /**
     * Fills in [source], so that the next submit updates it. One with a URL switches to a URL,
     * which is filled in too, so that a submit only changes what was edited; one without switches
     * to a file.
     */
    fun editing(source: ImageSource): ImageSourceForm = copy(
        fromFile = source.url == null,
        imageSourceId = source.imageSourceId.orEmpty(),
        name = source.name.orEmpty(),
        objectFit = source.objectFit ?: LayoutFitting.AUTO,
        url = source.url ?: url,
        refreshIntervalSeconds = if (source.url != null) {
            source.refreshIntervalSeconds.takeIf { it > 0 }?.toString().orEmpty()
        } else {
            refreshIntervalSeconds
        }
    )

    /**
     * Ready for the next image source once [sent] was accepted: a new ID and no name. The rest is
     * kept, and so are an ID and a name that were changed since [sent].
     */
    fun nextAfter(sent: ImageSourceForm): ImageSourceForm = copy(
        imageSourceId = if (imageSourceId == sent.imageSourceId) {
            newImageSourceId()
        } else {
            imageSourceId
        },
        name = if (name == sent.name) "" else name
    )

    companion object {
        val Saver: Saver<ImageSourceForm, Any> = listSaver(
            save = {
                listOf(
                    it.fromFile,
                    it.imageSourceId,
                    it.name,
                    it.objectFit.name,
                    it.url,
                    it.refreshIntervalSeconds
                )
            },
            restore = {
                ImageSourceForm(
                    fromFile = it[0] as Boolean,
                    imageSourceId = it[1] as String,
                    name = it[2] as String,
                    objectFit = LayoutFitting.valueOf(it[3] as String),
                    url = it[4] as String,
                    refreshIntervalSeconds = it[5] as String
                )
            }
        )
    }
}

/** An ID of its own for every new image source, so that it can be updated, removed and placed. */
private fun newImageSourceId(): String = "img-${UUID.randomUUID().toString().take(8)}"

// A sheet at least this wide, and wider than high, shows the list next to the form.
private val TwoPanesMinWidth = 480.dp

private val SegmentedButtonShape = RoundedCornerShape(6.dp)

@Composable
private fun segmentedButtonColors(): SegmentedButtonColors {
    val border = outlineColor()
    return SegmentedButtonDefaults.colors(activeBorderColor = border, inactiveBorderColor = border)
}

// The outline the app's other bordered controls use, not Material's default.
@Composable
private fun outlineColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledContentAlpha)

// Up to 999999 seconds, a bit more than 11 days.
private const val MAX_REFRESH_INTERVAL_DIGITS = 6

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun ImageSourceSettingsPreview() {
    ImageSourceSettingsPreviewContent(wide = false)
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun ImageSourceSettingsFormPreview() {
    ImageSourceSettingsPreviewContent(wide = false, formOpen = true)
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
fun ImageSourceSettingsSmallPhonePreview() {
    ImageSourceSettingsPreviewContent(wide = false)
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
fun ImageSourceSettingsSmallPhoneFormPreview() {
    ImageSourceSettingsPreviewContent(wide = false, formOpen = true)
}

@Preview(widthDp = 760, heightDp = 360)
@Composable
fun ImageSourceSettingsLandscapePreview() {
    ImageSourceSettingsPreviewContent(wide = true)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun ImageSourceSettingsTabletPreview() {
    ImageSourceSettingsPreviewContent(wide = true)
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
fun ImageSourceSettingsFileUploadingPreview() {
    ImageSourceSettingsPreviewContent(
        wide = false,
        formOpen = true,
        fromFile = true,
        imageSources = emptyList(),
        busy = true
    )
}

/**
 * @param wide Whether the sheet is sized like MeetingScreen sizes it in a window that is wider
 *             than high.
 */
@Composable
private fun ImageSourceSettingsPreviewContent(
    wide: Boolean,
    formOpen: Boolean = false,
    fromFile: Boolean = false,
    imageSources: List<ImageSource> = previewImageSources,
    busy: Boolean = false,
) {
    var form by remember {
        mutableStateOf(
            ImageSourceForm(
                fromFile = fromFile,
                imageSourceId = "img-3f2a9c1e",
                url = "https://example.com/dashboard.png"
            )
        )
    }
    var open by remember { mutableStateOf(formOpen) }

    EyesonDemoTheme {
        ImageSourceSettings(
            visible = true,
            onClose = {/*NOOP*/ },
            imageSources = imageSources,
            busy = busy,
            form = form,
            onFormChange = { form = it },
            formOpen = open,
            onFormOpenChange = { open = it },
            onEdit = { form = form.editing(it) },
            onRemove = {/*NOOP*/ },
            onSubmit = {/*NOOP*/ },
            horizontalContentRatio = if (wide) 0.7f else 1f,
            verticalContentRatio = if (wide) 1f else 0.7f
        )
    }
}

private val previewImageSources = listOf(
    ImageSource(
        imageSourceId = "logo",
        name = "Logo",
        url = "https://example.com/logo.svg",
        contentType = "image/svg+xml",
        objectFit = LayoutFitting.CONTAIN,
        refreshIntervalSeconds = 0
    ),
    ImageSource(
        imageSourceId = "dashboard",
        name = "Live dashboard with a name too long for one line",
        url = "https://example.com/dashboard.png",
        contentType = "image/png",
        objectFit = LayoutFitting.COVER,
        refreshIntervalSeconds = 30
    ),
    ImageSource(
        imageSourceId = null,
        name = null,
        url = null,
        contentType = null,
        objectFit = null,
        refreshIntervalSeconds = 0
    ),
)
