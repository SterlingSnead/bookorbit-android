package com.bookorbit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookFiles
import com.bookorbit.ui.LocalImageUrls

/** Cover with its title beneath, used in grids and scrollers. */
@Composable
fun BookCard(
    book: BookCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    showAuthor: Boolean = true,
) {
    val imageUrls = LocalImageUrls.current
    val format = BookFiles.badgeFormat(book.files)

    Column(modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)) {
        BookCover(
            model = if (book.hasCover) imageUrls.cover(book.id) else null,
            title = book.title,
            modifier = Modifier.fillMaxWidth(),
            // EPUB is the usual case, so only the others are labelled.
            overlay = { if (format != null && format != "epub") FormatBadge(format) },
        )
        BookProgress(book.readingProgress, Modifier.padding(top = 6.dp))
        if (showTitle) {
            Text(
                book.title ?: stringResource(R.string.card_unknown_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (showAuthor) {
            Text(
                book.authors.joinToString(", ").ifBlank { stringResource(R.string.card_unknown_author) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FormatBadge(format: String) {
    Box(Modifier.fillMaxSize()) {
        Text(
            format.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .clip(CircleShape)
                .background(Color(0xD9241F16))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/** A thin progress line with its percentage; nothing for a book that isn't started. */
@Composable
fun BookProgress(percent: Double?, modifier: Modifier = Modifier) {
    if (percent == null || percent <= 0) return
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ProgressLine((percent / 100).toFloat(), Modifier.weight(1f))
        Text(
            "${percent.toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface)
                .padding(vertical = 2.dp),
        )
    }
}

/** One book as a row, for the list layout. */
@Composable
fun BookRow(book: BookCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val imageUrls = LocalImageUrls.current
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(if (book.hasCover) imageUrls.cover(book.id) else null, null, Modifier.width(48.dp), corner = 6.dp, alignment = Alignment.Center)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                book.title ?: stringResource(R.string.card_unknown_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                book.authors.joinToString(", ").ifBlank { stringResource(R.string.card_unknown_author) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BookProgress(book.readingProgress, Modifier.padding(top = 4.dp).width(130.dp))
        }
        BookFiles.badgeFormat(book.files)?.let {
            Text(it.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
