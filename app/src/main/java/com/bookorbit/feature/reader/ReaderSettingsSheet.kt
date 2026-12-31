package com.bookorbit.feature.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.TextRotationNone
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.settings.VolumeKeyMode
import kotlin.math.roundToInt

private enum class PanelTab(@StringRes val label: Int, val icon: ImageVector) {
    TEXT(R.string.rs_tab_text, Icons.Outlined.FormatSize),
    THEME(R.string.rs_tab_theme, Icons.Filled.Contrast),
    SPACING(R.string.rs_tab_spacing, Icons.Outlined.FormatLineSpacing),
    LAYOUT(R.string.rs_tab_layout, Icons.AutoMirrored.Outlined.FormatAlignLeft),
    PAGE(R.string.rs_tab_page, Icons.Outlined.CropPortrait),
    CONTROLS(R.string.rs_tab_controls, Icons.Outlined.TouchApp),
}

/** Everything about how the book looks and turns, over the page so each change can be seen as it's made. */
@Composable
internal fun BoxScope.ReaderSettingsPanel(
    settings: ReaderSettings,
    ownLook: Boolean,
    volumeKeys: VolumeKeyMode,
    onChange: (ReaderSettings) -> Unit,
    onOwnLook: (Boolean) -> Unit,
    onVolumeKeys: (VolumeKeyMode) -> Unit,
    onDone: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    ReaderPanelSurface {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth()) {
                PanelTab.entries.forEachIndexed { i, t -> TabButton(t, i == tab) { tab = i } }
            }
            Column(
                Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (PanelTab.entries[tab]) {
                    PanelTab.TEXT -> TextTab(settings, onChange)
                    PanelTab.THEME -> ThemeTab(settings, onChange)
                    PanelTab.SPACING -> SpacingTab(settings, onChange)
                    PanelTab.LAYOUT -> LayoutTab(settings, onChange)
                    PanelTab.PAGE -> PageTab(settings, onChange)
                    PanelTab.CONTROLS -> ControlsTab(settings, volumeKeys, onChange, onVolumeKeys)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (PanelTab.entries[tab] != PanelTab.CONTROLS) {
                    Text(stringResource(R.string.rs_applies_to), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Choices(
                        listOf(stringResource(R.string.rs_this_book), stringResource(R.string.rs_all_books)),
                        if (ownLook) 0 else 1,
                        Modifier.weight(1f).padding(horizontal = 12.dp),
                    ) { onOwnLook(it == 0) }
                } else {
                    Box(Modifier.weight(1f))
                }
                Surface(onClick = onDone, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.rs_done)) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabButton(tab: PanelTab, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, contentDescription = null, tint = tint)
        Text(
            stringResource(tab.label),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onSurface else tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}

@Composable
private fun TextTab(s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val smaller = stringResource(R.string.decrease)
            val larger = stringResource(R.string.increase)
            IconButton(onClick = { onChange(s.copy(fontSize = clampFontSize(s.fontSize - 1))) }, modifier = Modifier.weight(1f).semantics { contentDescription = smaller }) {
                Text("A", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1.4f).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${s.fontSize}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.rs_text_size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onChange(s.copy(fontSize = clampFontSize(s.fontSize + 1))) }, modifier = Modifier.weight(1f).semantics { contentDescription = larger }) {
                Text("A", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
    Text(stringResource(R.string.rs_label_font), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FONT_FAMILIES.forEach { font ->
            val sample = when (font.label) {
                R.string.font_sans -> FontFamily.SansSerif
                R.string.font_monospace -> FontFamily.Monospace
                else -> FontFamily.Serif
            }
            PickTile(s.fontFamily == font.value, { onChange(s.copy(fontFamily = font.value)) }, Modifier.width(92.dp)) {
                Text("Aa", fontFamily = sample, style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(font.label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeTab(s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    val modes = listOf("auto", "light", "dark")
    Choices(
        listOf(stringResource(R.string.rs_auto), stringResource(R.string.light), stringResource(R.string.dark)),
        modes.indexOf(s.mode).coerceAtLeast(0),
    ) { onChange(s.copy(mode = modes[it])) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        READER_THEMES.forEach { theme ->
            val selected = s.themeName == theme.name
            val name = stringResource(theme.label)
            Box(
                Modifier
                    .size(48.dp)
                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                    .padding(if (selected) 5.dp else 1.dp)
                    .clip(CircleShape)
                    .background(Color(if (s.isDark) theme.darkBg else theme.lightBg))
                    .selectable(selected, role = Role.RadioButton) { onChange(s.copy(themeName = theme.name)) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Text("Aa", color = Color(if (s.isDark) theme.darkFg else theme.lightFg), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    READER_THEMES.firstOrNull { it.name == s.themeName }?.let { Text(stringResource(it.label), style = MaterialTheme.typography.titleSmall) }
}

@Composable
private fun SpacingTab(s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    Column {
        SpacingRow(R.string.rs_margins, (s.gap * 100).toFloat(), 0f..15f, 1f, { "${it.roundToInt()}%" }) { onChange(s.copy(gap = it.roundToInt() / 100.0)) }
        SpacingRow(R.string.line_height, s.lineHeight.toFloat(), 1f..2.6f, 0.1f, { "%.1f".format(it) }) { onChange(s.copy(lineHeight = clampLineHeight(it.toDouble()))) }
        BookSpacing(R.string.rs_paragraph, s.paragraphSpacing, 2.0, 0.1) { onChange(s.copy(paragraphSpacing = it)) }
        BookSpacing(R.string.rs_letter, s.letterSpacing, 0.2, 0.01) { onChange(s.copy(letterSpacing = it)) }
        BookSpacing(R.string.rs_word, s.wordSpacing, 0.5, 0.05) { onChange(s.copy(wordSpacing = it)) }
        BookSpacing(R.string.rs_indent, s.indent, 4.0, 0.5) { onChange(s.copy(indent = it)) }
    }
}

/** A spacing whose far-left stop means "leave it to the book". */
@Composable
private fun BookSpacing(@StringRes label: Int, value: Double?, max: Double, step: Double, onChange: (Double?) -> Unit) {
    val fromBook = stringResource(R.string.rs_from_book)
    // One extra stop to the left of zero stands for the book's own value.
    SpacingRow(label, (value ?: -step).toFloat(), (-step).toFloat()..max.toFloat(), step.toFloat(), { if (it < -step / 2) fromBook else "%.2f".format(it).trimEnd('0').trimEnd('.', ',') }) {
        onChange(if (it < -step / 2) null else (it / step).roundToInt().coerceAtLeast(0) * step)
    }
}

/** The page is restyled when the thumb is let go, not on every step: on e-ink each restyle is a redraw. */
@Composable
private fun SpacingRow(@StringRes label: Int, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, show: (Float) -> String, onChange: (Float) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val name = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(92.dp))
        Slider(
            value = dragging ?: value.coerceIn(range),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let(onChange)
                dragging = null
            },
            valueRange = range,
            steps = (((range.endInclusive - range.start) / step).roundToInt() - 1).coerceAtLeast(0).takeIf { it <= 25 } ?: 0,
            modifier = Modifier.weight(1f).semantics { contentDescription = name },
        )
        Text(show(dragging ?: value), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
    }
}

@Composable
private fun LayoutTab(s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    Choices(
        listOf(stringResource(R.string.paginated), stringResource(R.string.scrolled)),
        if (s.flow == "scrolled") 1 else 0,
    ) { onChange(s.copy(flow = if (it == 1) "scrolled" else "paginated")) }
    TilePair(
        { SwitchTile(Icons.AutoMirrored.Outlined.FormatAlignLeft, R.string.rs_justify, s.justify) { onChange(s.copy(justify = it)) } },
        { SwitchTile(Icons.Outlined.TextRotationNone, R.string.rs_hyphenation, s.hyphenate) { onChange(s.copy(hyphenate = it)) } },
    )
}

@Composable
private fun PageTab(s: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    Text(stringResource(R.string.rs_page_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TilePair(
        { SwitchTile(Icons.Outlined.Title, R.string.rs_show_chapter, s.showChapter) { onChange(s.copy(showChapter = it)) } },
        { SwitchTile(Icons.Outlined.Numbers, R.string.rs_show_position, s.showPosition) { onChange(s.copy(showPosition = it)) } },
    )
    TilePair(
        { SwitchTile(Icons.Outlined.LinearScale, R.string.rs_progress_bar, s.showProgressBar) { onChange(s.copy(showProgressBar = it)) } },
        {},
    )
}

@Composable
private fun ControlsTab(s: ReaderSettings, volumeKeys: VolumeKeyMode, onChange: (ReaderSettings) -> Unit, onVolumeKeys: (VolumeKeyMode) -> Unit) {
    // Volume buttons first: it's the setting people come here for.
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null)
                Text(stringResource(R.string.rs_volume), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
            }
            val modes = listOf(VolumeKeyMode.OFF, VolumeKeyMode.ON, VolumeKeyMode.REVERSED)
            Choices(
                listOf(stringResource(R.string.rs_off), stringResource(R.string.rs_volume_on), stringResource(R.string.rs_volume_reversed)),
                modes.indexOf(volumeKeys),
                Modifier.padding(top = 10.dp),
            ) { onVolumeKeys(modes[it]) }
        }
    }
    Choices(
        listOf(stringResource(R.string.rs_turn_none), stringResource(R.string.rs_turn_slide)),
        if (s.pageTurn == "slide") 1 else 0,
    ) { onChange(s.copy(pageTurn = if (it == 1) "slide" else "none")) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("sides" to R.string.rs_tap_sides, "right" to R.string.rs_tap_right, "left" to R.string.rs_tap_left, "swipe" to R.string.rs_tap_swipe).forEach { (zones, label) ->
            PickTile(s.tapZones == zones, { onChange(s.copy(tapZones = zones)) }, Modifier.weight(1f)) {
                ZonePicture(zones)
                Text(stringResource(label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    TilePair(
        { SwitchTile(Icons.Outlined.LightMode, R.string.rs_keep_awake, s.keepAwake) { onChange(s.copy(keepAwake = it)) } },
        { SwitchTile(Icons.Outlined.Visibility, R.string.rs_controls_open, s.controlsOnOpen, R.string.rs_shown, R.string.rs_hidden) { onChange(s.copy(controlsOnOpen = it)) } },
    )
}

/** A tiny page showing where a tap goes forward (solid), back (grey) or opens the controls (blank). */
@Composable
private fun ZonePicture(zones: String) {
    Row(Modifier.size(width = 28.dp, height = 40.dp).clip(RoundedCornerShape(5.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(5.dp))) {
        (0 until 10).forEach { i ->
            val color = when (tapAction(i / 10.0 + 0.05, zones)) {
                TapAction.NEXT -> MaterialTheme.colorScheme.primary
                TapAction.PREVIOUS -> MaterialTheme.colorScheme.outline
                TapAction.MENU -> Color.Transparent
            }
            Box(Modifier.weight(1f).heightIn(min = 40.dp).background(color))
        }
    }
}

/** One of several, side by side in a pill. */
@Composable
private fun Choices(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (i == selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(i == selected, role = Role.RadioButton) { onSelect(i) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun PickTile(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun TilePair(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { first() }
        Box(Modifier.weight(1f)) { second() }
    }
}

@Composable
private fun SwitchTile(icon: ImageVector, @StringRes label: Int, on: Boolean, @StringRes onText: Int = R.string.rs_on, @StringRes offText: Int = R.string.rs_off, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
            Text(stringResource(if (on) onText else offText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
