package com.bookorbit.feature.bookdetail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.BookAnnotation
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFiles
import com.bookorbit.feature.reader.highlightColor
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.components.BookCover
import com.bookorbit.ui.components.DiscButton
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.components.ReadListenBar
import com.bookorbit.ui.components.RecommendationScroller
import com.bookorbit.ui.components.SectionTitle
import com.bookorbit.ui.components.StarRating
import com.bookorbit.ui.components.htmlToAnnotatedString
import com.bookorbit.ui.formatSize
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
    vm: BookDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    var statusSheet by remember { mutableStateOf(false) }
    var collectionSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { vm.startDownload() }
    val startDownload = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.startDownload()
        }
    }

    val scroll = rememberScrollState()
    // Once the cover and buttons have scrolled away, the bar takes over with a small cover and one button.
    val threshold = with(LocalDensity.current) { 430.dp.toPx() }
    val compact by remember { derivedStateOf { scroll.value > threshold } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DetailBar(
                book = ui.book.takeIf { compact },
                onBack = onBack,
                onRead = onRead,
                onReadPdf = onReadPdf,
                onReadComic = onReadComic,
                onListen = onListen,
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                ui.error || ui.book == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.failed_to_load_book_details), color = MaterialTheme.colorScheme.error)
                        Button(onClick = vm::load, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.retry)) }
                    }
                }
                else -> BookDetailContent(
                    book = ui.book!!,
                    vm = vm,
                    ui = ui,
                    scroll = scroll,
                    onRead = onRead,
                    onReadPdf = onReadPdf,
                    onReadComic = onReadComic,
                    onListen = onListen,
                    onBookClick = onBookClick,
                    onAuthorClick = onAuthorClick,
                    onSeriesClick = onSeriesClick,
                    onStartDownload = startDownload,
                    onOpenStatusSheet = { statusSheet = true },
                    onOpenCollectionSheet = { collectionSheet = true },
                )
            }
        }
    }

    val book = ui.book
    if (book != null && statusSheet) {
        ReadStatusSheet(
            current = book.readStatus?.status,
            onSelect = {
                vm.setStatus(it)
                statusSheet = false
            },
            onDismiss = { statusSheet = false },
        )
    }
    if (book != null && collectionSheet) {
        CollectionPickerSheet(
            state = collections,
            onLoad = vm::loadCollections,
            onToggle = vm::toggleCollection,
            onDismiss = { collectionSheet = false },
        )
    }
}

/** Opens the book in whichever reader suits it; null when there is nothing to read. */
private fun readAction(book: BookDetail, onRead: (Int) -> Unit, onReadPdf: (Int) -> Unit, onReadComic: (Int) -> Unit): (() -> Unit)? =
    when (BookFiles.readingTarget(book)) {
        is BookFiles.ReadingTarget.Foliate -> ({ onRead(book.id) })
        is BookFiles.ReadingTarget.Pdf -> ({ onReadPdf(book.id) })
        is BookFiles.ReadingTarget.Comic -> ({ onReadComic(book.id) })
        BookFiles.ReadingTarget.None -> null
    }

@Composable
private fun DetailBar(
    book: BookDetail?,
    onBack: () -> Unit,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiscButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
        if (book != null) {
            BookCover(LocalImageUrls.current.cover(book.id), null, Modifier.padding(start = 12.dp).width(30.dp), corner = 4.dp, alignment = Alignment.Center)
            Text(
                book.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            val action = readAction(book, onRead, onReadPdf, onReadComic)
                ?: if (BookFiles.isAudiobook(book)) ({ onListen(book.id) }) else null
            if (action != null) Button(onClick = action) { Text(stringResource(R.string.detail_continue)) }
        }
    }
}

@Composable
private fun BookDetailContent(
    book: BookDetail,
    vm: BookDetailViewModel,
    ui: BookDetailViewModel.UiState,
    scroll: ScrollState,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
    onStartDownload: () -> Unit,
    onOpenStatusSheet: () -> Unit,
    onOpenCollectionSheet: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val download by vm.downloadState.collectAsStateWithLifecycle()
    val read = readAction(book, onRead, onReadPdf, onReadComic)
    val canListen = BookFiles.isAudiobook(book)

    Column(modifier = Modifier.verticalScroll(scroll)) {
        DetailHero(book, bothFormats = read != null && canListen, onAuthorClick = onAuthorClick, onSeriesClick = onSeriesClick)
        ReadListenBar(
            onRead = read,
            onListen = if (canListen) ({ onListen(book.id) }) else null,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 20.dp),
        )
        ActionTiles(book, ui, download, onOpenStatusSheet, onStartDownload, vm::removeDownload, onOpenCollectionSheet)
        FactsRow(book, vm, ui)
        ReadingCard(book, ui)

        book.description?.takeIf { it.isNotBlank() }?.let { AboutSection(it) }

        if (book.files.isNotEmpty()) {
            SectionTitle(stringResource(R.string.detail_tab_files))
            FilesCard(book, ui.fileProgress)
        }

        SectionTitle(stringResource(R.string.details))
        DetailsCard(book)

        SectionTitle(stringResource(R.string.lib_chip_collections))
        CollectionChips(book, onOpenCollectionSheet)

        if (ui.highlights.isNotEmpty()) {
            SectionTitle(stringResource(R.string.detail_highlights)) {
                Text("${ui.highlights.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HighlightsCard(ui.highlights)
        }
        if (book.genres.isNotEmpty()) {
            SectionTitle(stringResource(R.string.genres))
            Chips(book.genres)
        }
        if (book.tags.isNotEmpty()) {
            SectionTitle(stringResource(R.string.tags))
            Chips(book.tags)
        }
        book.providerIds["goodreads"]?.let { id ->
            TextButton(onClick = { uriHandler.openUri("https://www.goodreads.com/book/show/$id") }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                Text(stringResource(R.string.view_on_goodreads), modifier = Modifier.padding(start = 10.dp))
            }
        }
        if (ui.authorBooks.isNotEmpty()) {
            RecommendationScroller(stringResource(R.string.more_by_this_author), ui.authorBooks, onBookClick = onBookClick)
        }
        if (ui.recommendations.isNotEmpty()) {
            RecommendationScroller(stringResource(R.string.similar_books), ui.recommendations, onBookClick = onBookClick)
        }
        Box(Modifier.height(32.dp))
    }
}

/** The cover, with the audiobook peeking out behind it when there is one, then title, authors and series. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHero(
    book: BookDetail,
    bothFormats: Boolean,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
) {
    val imageUrls = LocalImageUrls.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (bothFormats) {
                Box(Modifier.offset(x = 74.dp, y = 14.dp).rotate(7f)) {
                    BookCover(imageUrls.cover(book.id), null, Modifier.width(120.dp))
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 6.dp).size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Headphones, contentDescription = stringResource(R.string.detail_audiobook), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
            BookCover(imageUrls.cover(book.id), book.title, Modifier.offset(x = if (bothFormats) (-24).dp else 0.dp).width(172.dp))
        }
        Text(
            book.title ?: stringResource(R.string.card_unknown_title),
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp),
        )
        book.subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
        // Each author is its own tap target; a long list wraps onto the next line.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            book.authors.forEach { author ->
                Row(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clickable(onClickLabel = stringResource(R.string.books_by, author.name)) { onAuthorClick(author.id, author.name) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(author.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        book.seriesName?.let { series ->
            val seriesId = book.seriesId
            Chip(
                series + (book.seriesIndex?.let { " #${it.toInt()}" } ?: ""),
                modifier = if (seriesId != null) Modifier.clickable(onClickLabel = stringResource(R.string.books_in, series)) { onSeriesClick(seriesId, series) } else Modifier,
            )
        }
    }
}

/** Reading status, download and collections: the three things you change about a book. */
@Composable
private fun ActionTiles(
    book: BookDetail,
    ui: BookDetailViewModel.UiState,
    download: com.bookorbit.core.db.DownloadEntity?,
    onStatus: () -> Unit,
    onDownload: () -> Unit,
    onRemove: () -> Unit,
    onCollection: () -> Unit,
) {
    var confirmRemove by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val status = book.readStatus?.let { readStatusMeta(it.status) }
        ActionTile(status?.icon ?: Icons.Filled.Book, stringResource(status?.label ?: R.string.detail_status), onStatus, busy = ui.statusUpdating)
        when (download?.status) {
            "COMPLETE", "COMPLETE_FALLBACK" -> ActionTile(Icons.Filled.CheckCircle, stringResource(R.string.downloaded), { confirmRemove = true })
            "DOWNLOADING" -> ActionTile(Icons.Outlined.DownloadForOffline, "${(download.progress * 100).toInt()}%", {}, busy = true)
            "FAILED" -> ActionTile(Icons.Outlined.DownloadForOffline, stringResource(R.string.retry_download), onDownload)
            else -> ActionTile(Icons.Outlined.DownloadForOffline, stringResource(R.string.download), onDownload)
        }
        ActionTile(Icons.Outlined.CreateNewFolder, stringResource(R.string.detail_collection), onCollection)
    }
    if (download?.status == "FAILED") {
        Text(
            download.lastError ?: stringResource(R.string.download_failed),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.detail_remove_download)) },
            text = { Text(stringResource(R.string.detail_remove_download_note)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    onRemove()
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun RowScope.ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, busy: Boolean = false) {
    OrbitCard(Modifier.weight(1f), onClick = onClick, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (busy) CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp) else Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Rating, length and language across one line. */
@Composable
private fun FactsRow(book: BookDetail, vm: BookDetailViewModel, ui: BookDetailViewModel.UiState) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 22.dp)) {
        Fact(stringResource(R.string.rating)) {
            FactValue(book.rating?.let { "%.1f".format(it).removeSuffix(".0") } ?: stringResource(if (vm.canRate) R.string.detail_rate else R.string.detail_not_rated))
            StarRating(value = book.rating, onChange = if (vm.canRate) vm::setRating else null, enabled = !ui.ratingUpdating, size = 20.dp)
        }
        val seconds = book.audioMetadata?.durationSeconds ?: BookFiles.audioFiles(book).sumOf { it.durationSeconds ?: 0.0 }
        val chapters = book.audioMetadata?.chapters?.size ?: 0
        if (seconds > 0 || book.pageCount != null) {
            Fact(stringResource(R.string.detail_length)) {
                if (seconds > 0) {
                    FactValue(duration(seconds.toLong()))
                    FactNote(if (chapters > 0) stringResource(R.string.detail_chapters, chapters) else book.pageCount?.let { stringResource(R.string.detail_pages_n, it) }.orEmpty())
                } else {
                    FactValue("${book.pageCount}")
                    FactNote(stringResource(R.string.detail_row_pages).lowercase())
                }
            }
        }
        book.language?.takeIf { it.isNotBlank() }?.let { code ->
            Fact(stringResource(R.string.language)) {
                val locale = java.util.Locale.forLanguageTag(code)
                FactValue(code.take(2).uppercase())
                FactNote(locale.getDisplayLanguage(LocalConfiguration.current.locales[0]))
            }
        }
    }
}

@Composable
private fun RowScope.Fact(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun FactValue(text: String) =
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))

@Composable
private fun FactNote(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)

@Composable
private fun duration(seconds: Long): String {
    val minutes = seconds / 60
    return if (minutes >= 60) stringResource(R.string.duration_h_m, minutes / 60, minutes % 60) else stringResource(R.string.duration_m, minutes)
}

/** Roughly how much longer at the pace so far, or null while there's too little to go on. */
internal fun secondsLeft(percent: Double, secondsSpent: Double): Long? =
    if (percent < 3 || percent >= 99.5 || secondsSpent < 300) null else (secondsSpent * (100 - percent) / percent).toLong()

/** How far along you are, how long it took and roughly how long is left. */
@Composable
private fun ReadingCard(book: BookDetail, ui: BookDetailViewModel.UiState) {
    val percent = ui.fileProgress.values.maxOrNull()
    val sessions = ui.sessions?.takeIf { it.totalSessions > 0 }
    if (percent == null && sessions == null) return
    SectionTitle(stringResource(R.string.detail_your_reading))
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val left = if (percent != null && sessions != null) secondsLeft(percent, sessions.totalSeconds) else null
                Text(
                    when {
                        left != null -> stringResource(R.string.detail_time_left, duration(left))
                        percent != null -> stringResource(R.string.detail_percent_read, percent.toInt())
                        else -> duration(sessions!!.totalSeconds.toLong())
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                (sessions?.lastReadAt ?: sessions?.lastSessionAt)?.let(::shortDate)?.let { FactNote(stringResource(R.string.detail_last_read, it)) }
            }
            if (percent != null) PageEdge((percent / 100).toFloat(), Modifier.fillMaxWidth().padding(top = 14.dp).height(34.dp))
            if (sessions != null) {
                sessions.firstSessionAt?.let(::shortDate)?.let {
                    Text(stringResource(R.string.detail_since, it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                }
                Text(
                    pluralStringResource(R.plurals.detail_sessions, sessions.totalSessions, duration(sessions.totalSeconds.toLong()), sessions.totalSessions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Progress drawn as the edge of a closed book: read pages dark, a ribbon where you are, the rest pale. */
@Composable
private fun PageEdge(fraction: Float, modifier: Modifier) {
    val read = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.outlineVariant
    val ribbon = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        val gap = 5.dp.toPx()
        val line = 2.5.dp.toPx()
        val at = (size.width * fraction.coerceIn(0f, 1f)).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
        val bottom = size.height - 8.dp.toPx()
        var x = line / 2
        while (x < size.width) {
            drawLine(if (x <= at) read else rest, Offset(x, 4.dp.toPx()), Offset(x, bottom), strokeWidth = line)
            x += gap
        }
        val half = 5.dp.toPx()
        drawPath(
            Path().apply {
                moveTo(at - half, 0f)
                lineTo(at + half, 0f)
                lineTo(at + half, size.height)
                lineTo(at, size.height - 5.dp.toPx())
                lineTo(at - half, size.height)
                close()
            },
            ribbon,
        )
    }
}

private fun shortDate(iso: String): String? = runCatching {
    val day = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
    val pattern = if (day.year == LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    day.format(DateTimeFormatter.ofPattern(pattern))
}.getOrNull()

@Composable
private fun AboutSection(description: String) {
    var open by rememberSaveable(description) { mutableStateOf(false) }
    var clipped by remember(description) { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.detail_about))
    Column(Modifier.padding(horizontal = 20.dp)) {
        val text = remember(description) { htmlToAnnotatedString(description) }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (open) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) clipped = it.hasVisualOverflow },
        )
        if (clipped || open) {
            TextButton(onClick = { open = !open }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(if (open) R.string.detail_show_less else R.string.detail_show_more), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FilesCard(book: BookDetail, fileProgress: Map<Int, Double>) {
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        book.files.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            val audio = f.format?.lowercase() in BookFiles.AUDIO_FORMATS
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (audio) Icons.Outlined.Headphones else Icons.Outlined.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (audio) stringResource(R.string.detail_audiobook) else stringResource(R.string.detail_ebook, (f.format ?: "?").uppercase()),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (f.role == "primary") Chip(stringResource(R.string.primary))
                    }
                    Text(
                        listOfNotNull(
                            if (audio) f.format?.uppercase() else null,
                            f.sizeBytes?.let(::formatSize),
                            f.durationSeconds?.takeIf { it > 0 }?.let { duration(it.toLong()) },
                            fileProgress[f.id]?.let { stringResource(R.string.detail_percent_read, it.toInt()) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    f.filename?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsCard(book: BookDetail) {
    val rows = buildList {
        book.publisher?.let { add(stringResource(R.string.detail_row_publisher) to it) }
        book.publishedYear?.let { add(stringResource(R.string.detail_row_published) to it.toString()) }
        book.audioMetadata?.narrators?.takeIf { it.isNotEmpty() }?.let { n -> add(stringResource(R.string.detail_narrators) to n.joinToString(", ") { it.name }) }
        book.pageCount?.let { add(stringResource(R.string.detail_row_pages) to it.toString()) }
        book.isbn13?.let { add(stringResource(R.string.detail_row_isbn13) to it) }
        book.isbn10?.let { add(stringResource(R.string.detail_row_isbn10) to it) }
        add(stringResource(R.string.detail_row_library) to book.libraryName)
        shortDate(book.addedAt)?.let { add(stringResource(R.string.detail_added) to it) }
    }
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.34f))
                Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(0.66f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionChips(book: BookDetail, onAdd: () -> Unit) {
    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        book.collections.forEach { Chip(it.name) }
        OutlinedButton(onClick = onAdd) { Text("+  " + stringResource(R.string.detail_add_to_collection)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(items: List<String>) {
    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { Chip(it) }
    }
}

@Composable
private fun HighlightsCard(highlights: List<BookAnnotation>) {
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        highlights.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(highlightColor(a.color)))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(a.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    a.note?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    }
                    a.chapterTitle?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}
