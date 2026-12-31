package com.bookorbit.feature.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.ui.components.DiscButton

/** Close, the book and chapter (which opens the contents), and everything else behind one menu. */
@Composable
internal fun ReaderTopBar(
    title: String?,
    chapter: String?,
    onClose: () -> Unit,
    onContents: () -> Unit,
    onBookmark: () -> Unit,
    onSearch: () -> Unit,
    onNotes: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiscButton(Icons.Filled.Close, stringResource(R.string.back), onClose, size = 52.dp)
        Surface(
            onClick = onContents,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f).height(52.dp),
        ) {
            Row(Modifier.padding(start = 20.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title.orEmpty(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!chapter.isNullOrBlank() && chapter != title) {
                        Text(chapter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.contents))
            }
        }
        Box {
            DiscButton(Icons.Filled.MoreHoriz, stringResource(R.string.reader_more), { menu = true }, size = 52.dp)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                @Composable
                fun item(icon: ImageVector, label: Int, action: () -> Unit) = DropdownMenuItem(
                    text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
                    leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = {
                        menu = false
                        action()
                    },
                )
                item(Icons.Outlined.BookmarkAdd, R.string.reader_add_bookmark, onBookmark)
                item(Icons.Outlined.Search, R.string.search_in_book, onSearch)
                item(Icons.Outlined.BorderColor, R.string.reader_notes_highlights, onNotes)
                item(Icons.AutoMirrored.Outlined.List, R.string.contents, onContents)
            }
        }
    }
}

/** Where you are: a slider for the whole book, chapter skips, the page, the audiobook and text settings. */
@Composable
internal fun BoxScope.ReaderBottomBar(
    fraction: Double,
    pageText: String,
    percentText: String,
    onSeek: (Double) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onListen: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    ReaderPanelSurface {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevChapter) { Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.reader_prev_chapter)) }
                val label = stringResource(R.string.reader_position)
                Slider(
                    value = dragging ?: fraction.toFloat().coerceIn(0f, 1f),
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        dragging?.let { onSeek(it.toDouble()) }
                        dragging = null
                    },
                    modifier = Modifier.weight(1f).semantics { contentDescription = label },
                )
                IconButton(onClick = onNextChapter) { Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.reader_next_chapter)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp)) {
                    if (onListen != null) {
                        Surface(onClick = onListen, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Headphones, contentDescription = stringResource(R.string.reader_listen)) }
                        }
                    }
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(pageText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    val shown = dragging?.let { "${(it * 100).toInt()}%" } ?: percentText
                    if (shown != pageText) Text(shown, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val settingsLabel = stringResource(R.string.reader_text_settings)
                Surface(
                    onClick = onSettings,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp).semantics { contentDescription = settingsLabel },
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("Aa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** The rounded sheet both the bottom bar and the settings sit on. Taps on it never reach the page. */
@Composable
internal fun BoxScope.ReaderPanelSurface(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(8.dp).fillMaxWidth(),
        content = content,
    )
}

/** Chapter, page and progress at the page edges, in the space the text keeps clear, while the controls are away. */
@Composable
internal fun BoxScope.PageEdges(ui: ReaderViewModel.UiState, pageText: String, positionText: String, ink: Color) {
    val faint = ink.copy(alpha = 0.72f)
    val style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Default)
    if (ui.settings.showChapter && !ui.chapterTitle.isNullOrBlank()) {
        Text(
            ui.chapterTitle,
            style = style,
            color = faint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 48.dp, vertical = 10.dp),
        )
    }
    if (ui.settings.showPosition) {
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
            Text(pageText, style = style, color = faint, maxLines = 1, modifier = Modifier.weight(1f))
            Text(positionText, style = style, color = faint, maxLines = 1)
        }
    }
    if (ui.settings.showProgressBar) {
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(ink.copy(alpha = 0.2f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(ui.fraction.toFloat().coerceIn(0f, 1f)).background(faint))
        }
    }
}
