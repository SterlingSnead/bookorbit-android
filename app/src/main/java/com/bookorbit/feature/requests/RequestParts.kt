package com.bookorbit.feature.requests

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookRequest
import java.time.Instant
import java.util.Locale

/** "3 days ago" within a week, then the date. */
fun shortWhen(iso: String?, now: Long = System.currentTimeMillis()): String {
    val at = runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull() ?: return ""
    return DateUtils.getRelativeTimeSpanString(at, now, DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_MONTH).toString()
}

/** Sources write a language as "en", "ENG" or a name; all of them read as the name. */
fun languageName(code: String?): String? {
    val tag = code?.trim()?.lowercase()?.ifEmpty { null } ?: return null
    return Locale.forLanguageTag(tag).displayLanguage.ifEmpty { code }.replaceFirstChar { it.titlecase() }
}

@Composable
fun kindLabel(kind: String): String = stringResource(if (kind == AUDIOBOOK) R.string.req_audiobook else R.string.req_ebook)

@Composable
fun statusLabel(status: String): String = stringResource(
    when (status) {
        "pending" -> R.string.req_status_pending
        "approved" -> R.string.req_status_approved
        "rejected" -> R.string.req_status_rejected
        "cancelled" -> R.string.req_status_cancelled
        "searching" -> R.string.req_status_searching
        "grabbed" -> R.string.req_status_grabbed
        "downloading" -> R.string.req_status_downloading
        "importing" -> R.string.req_status_importing
        "needs_review" -> R.string.req_status_review
        "available" -> R.string.req_status_available
        "failed" -> R.string.req_status_failed
        else -> R.string.req_status_unknown
    },
)

/** Why the request is waiting or stopped. The server's own sentence is used for reasons without a code. */
@Composable
fun reasonText(request: BookRequest): String? = when (request.failureCode) {
    "AUTOMATION_DISABLED" -> stringResource(R.string.req_why_manual)
    "NO_DESTINATION" -> stringResource(R.string.req_why_destination)
    "NO_SOURCES_CONFIGURED", "NO_SOURCES_ENABLED" -> stringResource(R.string.req_why_no_sources)
    "MEDIUM_UNCOVERED" -> stringResource(R.string.req_why_uncovered)
    "PROFILE_EXCLUDED_ALL", "BELOW_SCORE_FLOOR" -> stringResource(R.string.req_why_low)
    "ALL_TRIED", "ALL_BLOCKED", "ATTEMPT_LIMIT" -> stringResource(R.string.req_why_tried)
    "ABANDONED" -> stringResource(R.string.req_why_abandoned)
    else -> request.statusReason ?: request.download?.errorMessage?.takeIf { request.status == "failed" }
}

/** Six short bars, filled as far as the request has come. */
@Composable
fun StepBars(step: Int, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(REQUEST_STEPS) { i ->
            Box(
                Modifier.width(14.dp).height(4.dp).clip(CircleShape)
                    .background(if (i < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/** The small filled button at the end of a row. */
@Composable
fun PillButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, strong: Boolean = false) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (strong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (strong) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Box(Modifier.height(40.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** The colour the server's owner gave a source, darkened enough to tell apart on colour e-ink. */
@Composable
fun SourceDot(color: String?, modifier: Modifier = Modifier) {
    val shown = when (color) {
        "blue" -> Color(0xFF1F6FC4)
        "indigo" -> Color(0xFF4650B8)
        "purple" -> Color(0xFF7D3FB0)
        "pink" -> Color(0xFFC23A7E)
        "red" -> Color(0xFFC2362E)
        "orange" -> Color(0xFFD06A12)
        "yellow" -> Color(0xFFB89200)
        "lime" -> Color(0xFF6E9A12)
        "green" -> Color(0xFF2C8A46)
        "teal" -> Color(0xFF16858A)
        else -> MaterialTheme.colorScheme.outline
    }
    Box(modifier.size(10.dp).clip(CircleShape).background(shown))
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.req_keep)) } },
    )
}
