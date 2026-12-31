package com.bookorbit.feature.downloads

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.db.DownloadEntity
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookFiles
import com.bookorbit.core.storage.LocalRef
import com.bookorbit.core.storage.toUri
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.components.BookCover
import com.bookorbit.ui.components.BookProgress
import com.bookorbit.ui.components.DiscButton
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.components.ProgressLine
import com.bookorbit.ui.components.SectionTitle
import com.bookorbit.ui.formatSize

/** What's saved here and how much room it takes, plus the books in progress that could be. */
@Composable
fun DownloadsScreen(
    onBookClick: (Int) -> Unit,
    vm: DownloadsViewModel = hiltViewModel(),
) {
    val saved by vm.downloads.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val missing by vm.notOnDevice.collectAsStateWithLifecycle()
    val starting by vm.starting.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it.resolve(context), Toast.LENGTH_LONG).show()
            vm.consumeMessage()
        }
    }

    val downloads = saved ?: return
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { StorageCard(storage, downloads.size) }

        item { SectionTitle(stringResource(R.string.dl_ready)) }
        if (downloads.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_downloads_yet),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        } else {
            item {
                OrbitCard(Modifier.padding(horizontal = 16.dp)) {
                    downloads.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        SavedRow(item, onClick = { onBookClick(item.bookId) }, onDelete = { vm.delete(item.bookId) }, onRetry = { vm.retry(item.bookId) })
                    }
                }
            }
        }

        if (missing.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.dl_not_on_device)) }
            item {
                OrbitCard(Modifier.padding(horizontal = 16.dp)) {
                    missing.forEachIndexed { i, book ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MissingRow(book, busy = book.id in starting, onClick = { onBookClick(book.id) }, onDownload = { vm.download(book.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageCard(storage: DeviceStorage, count: Int) {
    OrbitCard(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) {
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Caption(stringResource(R.string.dl_on_device))
                    Text(formatSize(storage.used), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Small(pluralStringResource(R.plurals.lib_book_count, count, count))
                }
                if (storage.total > 0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Caption(stringResource(R.string.dl_available))
                        Text(formatSize(storage.free), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Small(stringResource(R.string.dl_of_total, formatSize(storage.total)))
                    }
                }
            }
            if (storage.used > 0) {
                val audio = MaterialTheme.colorScheme.tertiary
                val text = MaterialTheme.colorScheme.primary
                Row(Modifier.fillMaxWidth().padding(top = 16.dp).height(10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    // A sliver at least, so a small share is still visible.
                    if (storage.audiobooks > 0) Spacer(Modifier.weight(share(storage.audiobooks, storage.used)).height(10.dp).clip(CircleShape).background(audio))
                    if (storage.books > 0) Spacer(Modifier.weight(share(storage.books, storage.used)).height(10.dp).clip(CircleShape).background(text))
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Kind(Icons.Outlined.Headphones, audio, stringResource(R.string.dl_audiobooks), storage.audiobooks, Modifier.weight(1f))
                    Kind(Icons.AutoMirrored.Outlined.MenuBook, text, stringResource(R.string.dl_books), storage.books, Modifier.weight(1f))
                }
            }
        }
    }
}

private fun share(part: Long, all: Long): Float = (part.toFloat() / all).coerceAtLeast(0.02f)

@Composable
private fun Caption(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Small(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Kind(icon: ImageVector, color: Color, label: String, bytes: Long, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Small(label)
            Text(formatSize(bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SavedRow(item: DownloadEntity, onClick: () -> Unit, onDelete: () -> Unit, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(item.coverLocalPath?.let { LocalRef.parse(it).toUri() }, item.title, Modifier.width(48.dp), corner = 6.dp, alignment = Alignment.Center)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Titles(item.title, item.authors.ifBlank { null })
            when (item.status) {
                DownloadStatus.DOWNLOADING.name -> ProgressLine(item.progress, Modifier.fillMaxWidth().padding(top = 6.dp))
                DownloadStatus.FAILED.name -> {
                    Text(
                        item.lastError ?: stringResource(R.string.download_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = onRetry, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.retry)) }
                }
                else -> {
                    Small(listOfNotNull(item.format?.uppercase(), item.sizeBytes.takeIf { it > 0 }?.let(::formatSize)).joinToString(" · "))
                    if (item.status == DownloadStatus.COMPLETE_FALLBACK.name) {
                        Text(
                            stringResource(R.string.saved_to_app_storage_chosen),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete)) }
    }
}

@Composable
private fun MissingRow(book: BookCard, busy: Boolean, onClick: () -> Unit, onDownload: () -> Unit) {
    val imageUrls = LocalImageUrls.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(if (book.hasCover) imageUrls.cover(book.id) else null, book.title, Modifier.width(48.dp), corner = 6.dp, alignment = Alignment.Center)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Titles(book.title, book.authors.firstOrNull())
            BookFiles.badgeFormat(book.files)?.let { Small(it.uppercase()) }
            BookProgress(book.readingProgress, Modifier.width(130.dp))
        }
        if (busy) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
        } else {
            DiscButton(Icons.Filled.ArrowDownward, stringResource(R.string.dl_download_book, book.title.orEmpty()), onDownload)
        }
    }
}

@Composable
private fun Titles(title: String?, author: String?) {
    Text(
        title ?: stringResource(R.string.fallback_untitled),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    author?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
