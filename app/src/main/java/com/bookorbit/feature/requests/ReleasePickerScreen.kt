package com.bookorbit.feature.requests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.ReleaseCandidate
import com.bookorbit.core.model.ReleaseSearch
import com.bookorbit.core.model.SourceStatus
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.asString
import com.bookorbit.ui.components.BookCover
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.formatSize

/** Every release the server's sources have for one request, best first, with a button to fetch it. */
@Composable
fun ReleasePickerScreen(onSent: () -> Unit, vm: ReleasePickerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.sent) { if (state.sent) onSent() }
    var editing by rememberSaveable { mutableStateOf(false) }
    val result = state.result
    val colors = result?.indexers.orEmpty().associate { it.indexerId to it.color }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "top") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                val title = result?.criteria?.title?.ifEmpty { null } ?: state.request?.title.orEmpty()
                val authors = (result?.criteria?.authors ?: state.request?.authors).orEmpty()
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Muted(listOfNotNull(authors.take(2).joinToString(", ").ifEmpty { null }, state.request?.let { kindLabel(it.mediaKind) }).joinToString(" · "), maxLines = 1)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(stringResource(R.string.rel_change_search), { editing = true }, enabled = !state.loading)
                PillButton(stringResource(R.string.rel_again), vm::searchAgain, enabled = !state.loading)
                SortMenu(state.sort, vm::onSort)
            }
        }
        if (state.loading) {
            item(key = "loading") { Muted(stringResource(R.string.rel_searching), Modifier.padding(24.dp)) }
        } else if (state.error != null) {
            item(key = "error") { Text(state.error?.asString().orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp)) }
        } else if (result != null) {
            item(key = "sources") { Sources(result, state, vm) }
            if (vm.offersHold && result.releases.isNotEmpty()) item(key = "hold") { HoldRow(state.hold, vm::onHold) }
            if (state.shown.isEmpty()) item(key = "empty") { Muted(emptyText(result), Modifier.padding(24.dp)) }
            items(state.shown, key = { it.key }) { release -> ReleaseRow(release, colors[release.indexerId], state, vm) }
        }
    }

    if (editing) {
        val criteria = result?.criteria
        SearchDialog(
            criteria?.title?.ifEmpty { null } ?: state.request?.title.orEmpty(),
            (criteria?.authors ?: state.request?.authors)?.firstOrNull().orEmpty(),
            languageName(criteria?.language ?: state.request?.language),
            vm::searchFor,
        ) { editing = false }
    }
}

/** Why there is nothing to pick, since "not found" and "nowhere to look" need different fixes. */
@Composable
private fun emptyText(result: ReleaseSearch): String = when {
    result.releases.isNotEmpty() -> stringResource(R.string.rel_none_filtered)
    result.configuredIndexerCount == 0 -> stringResource(R.string.rel_no_sources)
    result.enabledIndexerCount == 0 -> stringResource(R.string.rel_sources_off)
    result.indexers.isEmpty() && result.uncoveredIndexerCount > 0 -> stringResource(R.string.req_why_uncovered)
    result.indexers.isNotEmpty() && result.indexers.none { it.ok } -> stringResource(R.string.rel_all_failed)
    else -> stringResource(R.string.rel_none)
}

/** One chip per source, which also filters by it, then one per format. */
@Composable
private fun Sources(result: ReleaseSearch, state: ReleasePickerViewModel.State, vm: ReleasePickerViewModel) {
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(state.sourceId == null, { vm.onSource(null) }, { Text(stringResource(R.string.rel_all_sources, result.releases.size)) })
            result.indexers.filter { it.ok && it.count > 0 }.forEach { source ->
                FilterChip(
                    selected = state.sourceId == source.indexerId,
                    onClick = { vm.onSource(if (state.sourceId == source.indexerId) null else source.indexerId) },
                    label = { Text("${source.indexerName} · ${source.count}") },
                    leadingIcon = { SourceDot(source.color) },
                )
            }
        }
        if (state.formats.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.formats.take(8).forEach { format -> FilterChip(state.format == format, { vm.onFormat(if (state.format == format) null else format) }, { Text(format) }) }
            }
        }
        result.indexers.filter { !it.ok || it.count == 0 }.forEach { source ->
            Row(Modifier.padding(horizontal = 24.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceDot(source.color)
                Muted("${source.indexerName}: ${sourceProblem(source)}", Modifier.padding(start = 10.dp))
            }
        }
        if (result.cached) Muted(stringResource(R.string.rel_cached), Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    }
}

@Composable
private fun sourceProblem(source: SourceStatus): String = when {
    source.ok && source.filtered > 0 -> stringResource(R.string.rel_src_filtered, source.filtered)
    source.ok -> stringResource(R.string.rel_src_none)
    source.failure == "unauthorized" -> stringResource(R.string.rel_src_unauthorized)
    source.failure == "throttled" -> stringResource(R.string.rel_src_throttled)
    source.failure == "timeout" || source.failure == "unreachable" -> stringResource(R.string.rel_src_silent)
    source.failure == "unsupportedMedium" -> stringResource(R.string.rel_src_medium)
    else -> source.error ?: stringResource(R.string.rel_src_error)
}

@Composable
private fun HoldRow(hold: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(hold, role = Role.Switch, onValueChange = onChange).padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.rel_hold), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(hold, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseRow(release: ReleaseCandidate, color: String?, state: ReleasePickerViewModel.State, vm: ReleasePickerViewModel) {
    val open = state.expanded == release.key
    OrbitCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
        Column(Modifier.clickable { vm.toggle(release) }.padding(16.dp)) {
            Text(release.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = if (open) 8 else 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceDot(color)
                        Text(release.indexerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                    }
                    val formats = release.formats.ifEmpty { listOfNotNull(release.format) }.joinToString(", ") { it.uppercase() }
                    Muted(
                        listOfNotNull(
                            formats.ifEmpty { null },
                            release.sizeBytes?.let(::formatSize),
                            release.seeders?.let { stringResource(R.string.rel_seeders, it) },
                            languageName(release.language),
                        ).joinToString(" · "),
                    )
                    if (release.narrators.isNotEmpty()) Muted(stringResource(R.string.rel_narrated, release.narrators.joinToString(", ")), maxLines = 2)
                }
                val sending = state.sending == release.key
                PillButton(stringResource(if (sending) R.string.req_sending else R.string.rel_get), { vm.send(release) }, enabled = state.sending == null, strong = true)
            }
            val tags = listOfNotNull(
                release.tierName,
                if (release.freeleech) stringResource(R.string.rel_freeleech) else null,
                if (release.vipOnly) stringResource(R.string.rel_vip) else null,
                if (release.alreadyGrabbed) stringResource(R.string.rel_had) else null,
                if (release.abridged == true) stringResource(R.string.rel_abridged) else null,
                if (release.dramatized) stringResource(R.string.rel_dramatized) else null,
            )
            if (tags.isNotEmpty()) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { tags.forEach { Tag(it) } }
            state.refused?.takeIf { it.first == release.key }?.let { (_, why) -> Note(why.asString(), Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error) }
            if (open) Details(release, state.files[release.key], vm)
        }
    }
}

@Composable
private fun Details(release: ReleaseCandidate, files: ReleasePickerViewModel.Files?, vm: ReleasePickerViewModel) {
    val uriHandler = LocalUriHandler.current
    Row(Modifier.padding(top = 12.dp)) {
        if (release.hasCover) {
            BookCover(LocalImageUrls.current.releaseCover(vm.access.base, vm.id, release.indexerId, release.guid), release.title, Modifier.width(84.dp).padding(end = 14.dp), alignment = Alignment.TopCenter)
        }
        Column {
            val published = shortWhen(release.publishedAt)
            if (published.isNotEmpty()) Muted(stringResource(R.string.rel_added, published))
            release.grabs?.let { Muted(stringResource(R.string.rel_grabs, it)) }
            when (files) {
                null -> TextButton(onClick = { vm.loadFiles(release) }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.rel_show_files)) }
                ReleasePickerViewModel.Files.Loading -> Muted(stringResource(R.string.req_loading))
                is ReleasePickerViewModel.Files.Failed -> Muted(files.reason.asString())
                is ReleasePickerViewModel.Files.Known -> {
                    val shown = files.inspection.files
                    if (shown.isEmpty()) Muted(stringResource(if (files.inspection.hasNoBook) R.string.rel_no_book else R.string.rel_files_unknown))
                    shown.take(12).forEach { file -> Muted(listOfNotNull(file.path.substringAfterLast('/'), file.sizeBytes?.let(::formatSize)).joinToString(" · "), maxLines = 2) }
                    val rest = (files.inspection.totalFiles ?: shown.size) - shown.size.coerceAtMost(12)
                    if (rest > 0 && shown.isNotEmpty()) Muted(stringResource(R.string.req_more_files, rest))
                }
            }
            webUrl(release.infoUrl)?.let { url ->
                TextButton(onClick = { runCatching { uriHandler.openUri(url) } }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.rel_page)) }
            }
        }
    }
}

@Composable
private fun SortMenu(sort: ReleaseSort, onSort: (ReleaseSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null)
            Text(sortLabel(sort), Modifier.padding(start = 6.dp))
        }
        DropdownMenu(open, { open = false }) {
            ReleaseSort.entries.forEach { choice -> DropdownMenuItem({ Text(sortLabel(choice)) }, { open = false; onSort(choice) }) }
        }
    }
}

@Composable
private fun sortLabel(sort: ReleaseSort): String = stringResource(
    when (sort) {
        ReleaseSort.BEST -> R.string.rel_sort_best
        ReleaseSort.SEEDERS -> R.string.rel_sort_seeders
        ReleaseSort.NEWEST -> R.string.rel_sort_newest
        ReleaseSort.SMALLEST -> R.string.rel_sort_smallest
        ReleaseSort.LARGEST -> R.string.rel_sort_largest
    },
)

@Composable
private fun SearchDialog(startTitle: String, startAuthor: String, language: String?, onSearch: (String, String, Boolean) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(startTitle) }
    var author by rememberSaveable { mutableStateOf(startAuthor) }
    var any by rememberSaveable { mutableStateOf(language == null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rel_change_search)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(500) }, label = { Text(stringResource(R.string.req_title)) })
                OutlinedTextField(author, { author = it.take(255) }, label = { Text(stringResource(R.string.req_author)) })
                if (language != null) {
                    Row(Modifier.fillMaxWidth().toggleable(any, role = Role.Switch) { any = it }, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.rel_beyond_language, language), Modifier.weight(1f))
                        Switch(any, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onSearch(title, author, any) }, enabled = title.isNotBlank()) { Text(stringResource(R.string.req_search)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
