package com.bookorbit.feature.requests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.ReleaseUnit
import com.bookorbit.core.model.RequestDownload
import com.bookorbit.core.model.RequestReview
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.asString
import com.bookorbit.ui.components.BookCover
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.components.SectionTitle
import com.bookorbit.ui.formatSize
import kotlinx.coroutines.delay

private enum class Confirm { CANCEL, DISCARD, REJECT }

/** Where one request stands, and everything this person may do about it. */
@Composable
fun RequestDetailScreen(
    onPickRelease: (Int) -> Unit,
    onOpenRequest: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
    vm: RequestDetailViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                vm.refresh()
                delay(if (vm.state.value.request?.isMoving() == true) 5_000 else 30_000)
            }
        }
    }
    val request = state.request
    if (request == null) {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Muted(state.error?.asString() ?: stringResource(R.string.req_loading))
            if (state.error != null) TextButton(onClick = vm::retry) { Text(stringResource(R.string.retry)) }
        }
        return
    }
    val access = vm.access
    var confirm by rememberSaveable { mutableStateOf<Confirm?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(request, access)
        Status(request)
        state.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }

        if (access.canDecide(request)) Decide(request, state.libraries, state.busy, vm::approve) { confirm = Confirm.REJECT }

        val units = request.download?.releaseUnits.orEmpty()
        if (access.canReview(request)) {
            if (units.isNotEmpty()) {
                Units(units, state.busy) { unit -> request.download?.let { vm.chooseUnit(it.id, unit.index) } }
            } else {
                state.review?.let { Review(request, it, vm.access.base) }
            }
        }

        Actions(request, access, state, units.isEmpty(), onPickRelease, onOpenBook, vm) { confirm = it }

        state.companion?.let { other ->
            SectionTitle(stringResource(R.string.req_other_format))
            OrbitCard(Modifier.padding(horizontal = 16.dp)) { RequestRow(other, access, onOpenRequest, onPickRelease, onOpenBook) }
        }
        if (state.attempts.isNotEmpty()) Attempts(state.attempts)
        Spacer(Modifier.height(24.dp))
    }

    when (confirm) {
        Confirm.CANCEL -> ConfirmDialog(
            stringResource(R.string.req_cancel_title),
            stringResource(if (request.isMoving()) R.string.req_cancel_moving else R.string.req_cancel_text, request.title),
            stringResource(R.string.req_cancel),
            vm::cancel,
        ) { confirm = null }
        Confirm.DISCARD -> ConfirmDialog(
            stringResource(R.string.req_discard_title),
            stringResource(R.string.req_discard_text),
            stringResource(R.string.req_discard),
            { vm.discard { onPickRelease(request.id) } },
        ) { confirm = null }
        Confirm.REJECT -> RejectDialog(vm::reject) { confirm = null }
        null -> Unit
    }
}

@Composable
private fun Header(request: BookRequest, access: RequestAccess) {
    Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(webUrl(request.coverUrl), request.title, Modifier.width(104.dp), alignment = Alignment.Center)
        Column(Modifier.padding(start = 20.dp)) {
            Text(request.title, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (request.authors.isNotEmpty()) Text(request.authors.joinToString(", "), color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            Muted(kindLabel(request.mediaKind), Modifier.padding(top = 4.dp))
            val who = if (request.userId == access.userId) stringResource(R.string.req_you) else request.requesterName.ifEmpty { request.requesterUsername }
            Muted("$who · ${shortWhen(request.createdAt)}")
            request.targetLibraryName?.let { Muted(stringResource(R.string.req_going_to, it)) }
        }
    }
}

@Composable
private fun Status(request: BookRequest) {
    OrbitCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text(statusLabel(request.status), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StepBars(request.step(), Modifier.padding(vertical = 10.dp))
            reasonText(request)?.let { Muted(it) }
            request.decisionNote?.let { Muted(stringResource(R.string.req_note_from_manager, it)) }
            request.note?.let { Muted("“$it”") }
            val download = request.download
            if (download != null && request.status in setOf("grabbed", "downloading", "importing")) {
                Muted(download.releaseTitle, Modifier.padding(top = 4.dp), maxLines = 2)
                LinearProgressIndicator(
                    progress = { (download.progressPercent / 100).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    drawStopIndicator = {},
                )
                val total = download.totalBytes ?: download.releaseSizeBytes
                val amount = if (total != null) stringResource(R.string.req_amount, formatSize(download.downloadedBytes), formatSize(total)) else formatSize(download.downloadedBytes)
                Muted(listOfNotNull("${download.progressPercent.toInt()}%", amount, download.downloadClientName).joinToString(" · "))
            }
        }
    }
}

@Composable
private fun Decide(request: BookRequest, libraries: List<Library>, busy: Boolean, onApprove: (Int?) -> Unit, onReject: () -> Unit) {
    var picked by rememberSaveable(request.id) { mutableStateOf(request.targetLibraryId) }
    SectionTitle(stringResource(R.string.req_library))
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(8.dp)) {
            libraries.forEach { library ->
                Row(Modifier.fillMaxWidth().clickable { picked = library.id }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = picked == library.id, onClick = { picked = library.id })
                    Text(library.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(stringResource(R.string.req_reject), onReject, Modifier.weight(1f), enabled = !busy)
        PillButton(stringResource(R.string.req_approve), { onApprove(picked) }, Modifier.weight(1f), enabled = !busy, strong = true)
    }
}

/** What was asked for beside what the download says it is. */
@Composable
private fun Review(request: BookRequest, review: RequestReview, base: String) {
    SectionTitle(stringResource(R.string.req_check_title))
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp)) {
            val check = review.verification
            Text(
                when {
                    review.bookDockFileId == null -> stringResource(R.string.req_check_gone)
                    review.heldOnRequest -> stringResource(R.string.req_check_asked)
                    check == null -> stringResource(R.string.req_check_unscored)
                    check.reason == "author_mismatch" -> stringResource(R.string.req_check_author)
                    check.reason == "edition_mismatch" -> stringResource(R.string.req_check_edition)
                    check.reason == "no_title" -> stringResource(R.string.req_check_no_title)
                    else -> stringResource(R.string.req_check_score, check.score.toInt(), check.threshold.toInt())
                },
            )
            if (review.hasCover) {
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    LabelledCover(webUrl(request.coverUrl), request.title, stringResource(R.string.req_asked_for))
                    LabelledCover(LocalImageUrls.current.requestReviewCover(base, request.id), request.title, stringResource(R.string.req_got))
                }
            }
            check?.rows.orEmpty().filter { it.requested != null || it.imported != null }.forEach { row ->
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                val name = stringResource(
                    when (row.field) { "title" -> R.string.req_field_title; "authors" -> R.string.req_field_author; "isbn13" -> R.string.req_field_isbn; else -> R.string.req_field_year },
                )
                val verdict = stringResource(when (row.verdict) { "match" -> R.string.req_match; "mismatch" -> R.string.req_mismatch; else -> R.string.req_not_compared })
                Text("$name · $verdict", style = MaterialTheme.typography.labelLarge, color = if (row.verdict == "mismatch") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.req_asked_value, row.requested ?: "–"), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.req_got_value, row.imported ?: "–"), style = MaterialTheme.typography.bodyMedium)
            }
            if (review.files.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                review.files.take(8).forEach { file -> Muted(listOfNotNull(file.fileName, file.fileSize?.let(::formatSize)).joinToString(" · "), maxLines = 2) }
                if (review.files.size > 8) Muted(stringResource(R.string.req_more_files, review.files.size - 8))
            }
            if (!review.canFile && review.bookDockFileId != null) Muted(stringResource(R.string.req_cannot_file), Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun LabelledCover(model: Any?, title: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BookCover(model, title, Modifier.width(88.dp), alignment = Alignment.Center)
        Muted(label, Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Units(units: List<ReleaseUnit>, busy: Boolean, onChoose: (ReleaseUnit) -> Unit) {
    SectionTitle(stringResource(R.string.req_which_book))
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        units.forEachIndexed { i, unit ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(unit.title ?: stringResource(R.string.card_unknown_title), fontWeight = FontWeight.SemiBold)
                    Muted(listOfNotNull(kindLabel(unit.mediaKind), unit.sizeBytes?.let(::formatSize)).joinToString(" · "))
                }
                PillButton(stringResource(R.string.req_keep_this), { onChoose(unit) }, enabled = !busy)
            }
        }
    }
}

@Composable
private fun Actions(
    request: BookRequest,
    access: RequestAccess,
    state: RequestDetailViewModel.State,
    singleBook: Boolean,
    onPickRelease: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
    vm: RequestDetailViewModel,
    onConfirm: (Confirm) -> Unit,
) {
    val idle = !state.busy
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val wide = Modifier.fillMaxWidth()
        request.matchedBookId?.takeIf { request.status == "available" }?.let { book -> PillButton(stringResource(R.string.req_open_book_long), { onOpenBook(book) }, wide, strong = true) }
        if (access.canPickRelease(request)) PillButton(stringResource(R.string.req_pick), { onPickRelease(request.id) }, wide, idle, strong = true)
        if (access.canReview(request)) {
            if (singleBook && state.review?.canFile == true) PillButton(stringResource(R.string.req_file_it), vm::fileIt, wide, idle, strong = true)
            if (state.review != null) PillButton(stringResource(R.string.req_discard), { onConfirm(Confirm.DISCARD) }, wide, idle)
        }
        if (request.isSettled()) {
            if (request.dismissed) PillButton(stringResource(R.string.req_unhide), vm::unhide, wide, idle) else PillButton(stringResource(R.string.req_hide), vm::hide, wide, idle)
        }
        if (access.canCancel(request)) PillButton(stringResource(R.string.req_cancel), { onConfirm(Confirm.CANCEL) }, wide, idle)
    }
}

@Composable
private fun Attempts(attempts: List<RequestDownload>) {
    SectionTitle(stringResource(R.string.req_attempts))
    OrbitCard(Modifier.padding(horizontal = 16.dp)) {
        attempts.forEachIndexed { i, attempt ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(attempt.releaseTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Muted(listOfNotNull(attempt.indexerName, attempt.releaseSizeBytes?.let(::formatSize), shortWhen(attempt.createdAt).ifEmpty { null }).joinToString(" · "))
                attempt.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun RejectDialog(onReject: (String) -> Unit, onDismiss: () -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.req_reject_title)) },
        text = { OutlinedTextField(note, { note = it.take(2000) }, label = { Text(stringResource(R.string.req_reject_note)) }) },
        confirmButton = { TextButton(onClick = { onDismiss(); onReject(note) }) { Text(stringResource(R.string.req_reject)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
