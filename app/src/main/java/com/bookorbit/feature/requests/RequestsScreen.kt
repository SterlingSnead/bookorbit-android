package com.bookorbit.feature.requests

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.RequestAvailability
import com.bookorbit.ui.asString
import com.bookorbit.ui.components.BookCover
import com.bookorbit.ui.components.Choices
import com.bookorbit.ui.components.OrbitCard
import com.bookorbit.ui.components.SectionTitle
import kotlinx.coroutines.delay

private const val FIND = 0
private const val MINE = 1

/** Find a book to ask for, follow your own requests and, for people who manage them, work the queue. */
@Composable
fun RequestsScreen(
    onOpenRequest: (Int) -> Unit,
    onPickRelease: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
    vm: RequestsViewModel = hiltViewModel(),
) {
    val find by vm.find.collectAsStateWithLifecycle()
    val mine by vm.mine.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(FIND) }
    val access = vm.access

    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                vm.refresh()
                delay(if (vm.isMoving()) 10_000 else 60_000)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        val tabs = listOf(R.string.req_find, R.string.req_mine) + if (access.canManage) listOf(R.string.req_queue) else emptyList()
        Choices(tabs.map { stringResource(it) }, tab.coerceAtMost(tabs.lastIndex), Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { tab = it }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            when (tab.coerceAtMost(tabs.lastIndex)) {
                FIND -> findTab(find, mine, vm, access, onOpenRequest, onOpenBook)
                MINE -> mineTab(mine, vm, access, onOpenRequest, onPickRelease, onOpenBook)
                else -> queueTab(queue, vm, access, onOpenRequest, onPickRelease, onOpenBook)
            }
        }
    }

    AskSheet(vm, find.format, access, onOpenRequest, onPickRelease)
}

// --- Find ---

private fun LazyListScope.findTab(
    find: RequestsViewModel.Find,
    mine: RequestsViewModel.Lists,
    vm: RequestsViewModel,
    access: RequestAccess,
    onOpenRequest: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
) {
    item(key = "form") { SearchForm(find, vm) }
    if (find.searchedFormat != null) {
        item(key = "results") {
            SectionTitle(stringResource(R.string.req_results)) {
                TextButton(onClick = vm::clearSearch) { Text(stringResource(R.string.req_clear)) }
            }
        }
        items(find.matches, key = { "m:${it.key}" }) { match ->
            MatchRow(match, find.availability[match.key], find.searchedFormat, { vm.ask(match) }, onOpenRequest, onOpenBook)
        }
        item(key = "after") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    find.searching -> Muted(stringResource(R.string.req_searching))
                    find.error != null -> Muted(find.error.asString())
                    find.matches.isEmpty() -> Muted(stringResource(R.string.req_nothing))
                }
                if (!find.searching && find.title.isNotBlank()) {
                    TextButton(onClick = vm::askAsTyped) { Text(stringResource(R.string.req_as_typed, find.title.trim()), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        return
    }
    if (find.recent.isNotEmpty()) {
        item(key = "recent") {
            SectionTitle(stringResource(R.string.req_recent)) {
                TextButton(onClick = vm::clearRecent) { Text(stringResource(R.string.req_clear)) }
            }
            RecentSearches(find.recent, vm::searchFor)
        }
    }
    if (mine.open.isNotEmpty()) {
        item(key = "open") {
            SectionTitle(stringResource(R.string.req_open)) { Muted(stringResource(R.string.req_active, mine.open.size)) }
            OrbitCard(Modifier.padding(horizontal = 16.dp)) {
                val shown = mine.open.sortedByDescending { it.step() * 10 + if (it.isMoving()) 5 else 0 }.take(3)
                shown.forEachIndexed { i, request ->
                    if (i > 0) RowDivider()
                    ProgressRow(request) { onOpenRequest(request.id) }
                }
            }
        }
    }
    if (mine.finished.isNotEmpty()) {
        item(key = "arrived") {
            SectionTitle(stringResource(R.string.req_arrived))
            OrbitCard(Modifier.padding(horizontal = 16.dp)) {
                mine.finished.take(5).forEachIndexed { i, request ->
                    if (i > 0) RowDivider()
                    RequestRow(request, access, onOpenRequest, {}, onOpenBook)
                }
            }
        }
    }
}

@Composable
private fun SearchForm(find: RequestsViewModel.Find, vm: RequestsViewModel) {
    val keyboard = LocalSoftwareKeyboardController.current
    fun go() {
        // Clearing the focus instead would hand a physical Enter key on to the Back button.
        keyboard?.hide()
        vm.search()
    }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        OrbitCard {
            Field(find.title, vm::onTitle, R.string.req_title, Icons.Outlined.Search, ::go)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Field(find.author, vm::onAuthor, R.string.req_author, Icons.Outlined.PersonOutline, ::go)
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choices(
                listOf(R.string.req_ebook, R.string.req_audiobook, R.string.req_both).map { stringResource(it) },
                find.format.ordinal,
                Modifier.weight(1f),
            ) { vm.onFormat(RequestFormat.entries[it]) }
            PillButton(stringResource(R.string.req_search), ::go, enabled = find.canSearch && !find.searching, strong = find.canSearch && !find.searching)
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, @StringRes hint: Int, icon: ImageVector, onSearch: () -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(stringResource(hint)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = if (value.isEmpty()) null else ({ IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.req_clear)) } }),
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearches(recent: List<String>, onPick: (String) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        recent.forEach { search ->
            SuggestionChip(
                onClick = { onPick(search) },
                label = { Text(search, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                icon = { Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun MatchRow(
    match: BookMatch,
    known: Map<String, RequestAvailability>?,
    format: RequestFormat,
    onAsk: () -> Unit,
    onOpenRequest: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
) {
    // Both formats asked for: the row only stops offering a request once neither is left to ask for.
    val answers = format.kinds.map { known?.get(it) }
    val owned = answers.firstNotNullOfOrNull { it?.ownedBookId }?.takeIf { answers.all { a -> a?.ownedBookId != null } }
    val requested = answers.firstNotNullOfOrNull { it?.existingRequestId }?.takeIf { answers.all { a -> a?.ownedBookId != null || a?.existingRequestId != null } }
    OrbitCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(match.coverUrl, match.title, Modifier.width(56.dp), corner = 6.dp, alignment = Alignment.Center)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(match.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val by = listOfNotNull(match.authors.take(2).joinToString(", ").ifEmpty { null }, match.year?.toString()).joinToString(" · ")
                if (by.isNotEmpty()) Muted(by, maxLines = 1)
                when {
                    owned != null -> Note(stringResource(R.string.req_in_library), Icons.Outlined.Info)
                    requested != null -> Note(stringResource(R.string.req_already), Icons.Outlined.Info)
                }
            }
            when {
                owned != null -> PillButton(stringResource(R.string.req_open_book), { onOpenBook(owned) })
                requested != null -> PillButton(stringResource(R.string.req_view), { onOpenRequest(requested) })
                else -> PillButton(stringResource(R.string.req_request), onAsk)
            }
        }
    }
}

/** Where the book should go, and whether to pick its release now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AskSheet(vm: RequestsViewModel, format: RequestFormat, access: RequestAccess, onOpenRequest: (Int) -> Unit, onPickRelease: (Int) -> Unit) {
    val asking by vm.asking.collectAsStateWithLifecycle()
    val shown = asking ?: return
    ModalBottomSheet(onDismissRequest = vm::stopAsking, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        AskForm(vm, shown, format, access, onOpenRequest, onPickRelease)
    }
}

@Composable
internal fun AskForm(
    vm: RequestsViewModel,
    asking: RequestsViewModel.Asking,
    format: RequestFormat,
    access: RequestAccess,
    onOpenRequest: (Int) -> Unit,
    onPickRelease: (Int) -> Unit,
) {
    val libraries by vm.libraries.collectAsStateWithLifecycle()
    val defaults by vm.destinations.collectAsStateWithLifecycle()
    val chosen by vm.libraryId.collectAsStateWithLifecycle()
    var anyLanguage by rememberSaveable { mutableStateOf(false) }
    val fitting = libraries.filter { library -> format.kinds.all(library::takes) }
    val target = vm.libraryFor(format, chosen, libraries, defaults)
    val hasDefault = vm.hasDefault(format, defaults)
    // Nobody looks at these requests later, so this is the only chance to say where the book goes.
    val needsLibrary = (access.autoApproves || access.picksOwn) && target == null && !hasDefault

    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCover(asking.match.coverUrl, asking.match.title, Modifier.width(64.dp), corner = 6.dp, alignment = Alignment.Center)
            Column(Modifier.padding(start = 16.dp)) {
                Text(asking.match.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (asking.match.authors.isNotEmpty()) Muted(asking.match.authors.take(2).joinToString(", "))
                Muted(stringResource(when (format) { RequestFormat.EBOOK_ONLY -> R.string.req_ebook; RequestFormat.AUDIOBOOK_ONLY -> R.string.req_audiobook; RequestFormat.BOTH -> R.string.req_both_long }))
            }
        }

        if (fitting.isNotEmpty()) {
            Label(stringResource(R.string.req_library))
            if (hasDefault) {
                val names = format.kinds.mapNotNull { (if (it == AUDIOBOOK) defaults.audiobook else defaults.ebook).libraryName }.distinct()
                LibraryRow(if (names.isEmpty()) stringResource(R.string.req_default) else stringResource(R.string.req_default_named, names.joinToString(", ")), target == null) { vm.onLibrary(null) }
            }
            fitting.forEach { library -> LibraryRow(library.name, target == library.id) { vm.onLibrary(library.id) } }
        }

        languageName(vm.deviceLanguage)?.let { language ->
            Label(stringResource(R.string.req_language))
            Choices(listOf(language, stringResource(R.string.req_any_language)), if (anyLanguage) 1 else 0) { anyLanguage = it == 1 }
        }

        asking.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 16.dp)) }
        if (needsLibrary) Muted(stringResource(R.string.req_pick_library), Modifier.padding(top = 16.dp))

        val language = if (anyLanguage) null else vm.deviceLanguage
        val ready = !asking.sending && !needsLibrary
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                stringResource(if (asking.sending) R.string.req_sending else R.string.req_request),
                { vm.submit(language, chooseRelease = false) {} },
                Modifier.weight(1f),
                enabled = ready,
                strong = !access.picksOwn,
            )
            if (access.picksOwn) {
                PillButton(
                    stringResource(R.string.req_choose_release),
                    {
                        vm.submit(language, chooseRelease = true) { made ->
                            // The request page goes underneath, so Back from the releases leads somewhere useful.
                            val first = made.firstOrNull(access::canPickRelease) ?: made.firstOrNull() ?: return@submit
                            onOpenRequest(first.id)
                            if (access.canPickRelease(first)) onPickRelease(first.id)
                        }
                    },
                    Modifier.weight(1f),
                    enabled = ready,
                    strong = true,
                )
            }
        }
    }
}

@Composable
private fun LibraryRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// --- Mine and Queue ---

private fun LazyListScope.mineTab(
    lists: RequestsViewModel.Lists,
    vm: RequestsViewModel,
    access: RequestAccess,
    onOpenRequest: (Int) -> Unit,
    onPickRelease: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
) {
    if (notReady(lists, vm)) return
    if (lists.open.isEmpty() && lists.finished.isEmpty() && lists.closed.isEmpty()) {
        item(key = "none") { Empty(stringResource(R.string.req_none_mine)) }
        return
    }
    section("open", R.string.req_open, lists.open) { RequestRow(it, access, onOpenRequest, onPickRelease, onOpenBook) }
    section("arrived", R.string.req_arrived_short, lists.finished, { vm.hide(lists.finished) }) { RequestRow(it, access, onOpenRequest, onPickRelease, onOpenBook) }
    section("closed", R.string.req_closed, lists.closed, { vm.hide(lists.closed) }) { RequestRow(it, access, onOpenRequest, onPickRelease, onOpenBook) }
}

private fun LazyListScope.queueTab(
    lists: RequestsViewModel.Lists,
    vm: RequestsViewModel,
    access: RequestAccess,
    onOpenRequest: (Int) -> Unit,
    onPickRelease: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
) {
    if (notReady(lists, vm)) return
    if (lists.open.isEmpty() && lists.finished.isEmpty()) {
        item(key = "none") { Empty(stringResource(R.string.req_none_queue)) }
        return
    }
    queueSections(lists.open).forEach { (section, requests) ->
        section(section.name, section.title, requests) { RequestRow(it, access, onOpenRequest, onPickRelease, onOpenBook, showsRequester = true) }
    }
    section("done", R.string.req_done, lists.finished.take(10)) { RequestRow(it, access, onOpenRequest, onPickRelease, onOpenBook, showsRequester = true) }
}

private fun LazyListScope.notReady(lists: RequestsViewModel.Lists, vm: RequestsViewModel): Boolean {
    if (lists.loaded) return false
    item(key = "wait") {
        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Muted(lists.error?.asString() ?: stringResource(R.string.req_loading))
            if (lists.error != null) TextButton(onClick = vm::retry) { Text(stringResource(R.string.retry)) }
        }
    }
    return true
}

private fun LazyListScope.section(
    key: String,
    @StringRes title: Int,
    requests: List<BookRequest>,
    onHideAll: (() -> Unit)? = null,
    row: @Composable (BookRequest) -> Unit,
) {
    if (requests.isEmpty()) return
    item(key = "t:$key") {
        SectionTitle(stringResource(title)) {
            Muted(requests.size.toString())
            if (onHideAll != null) TextButton(onClick = onHideAll) { Text(stringResource(R.string.req_hide_all)) }
        }
    }
    // One card per row rather than one round the whole section, so a long queue still scrolls lazily.
    items(requests, key = { "$key:${it.id}" }) { request ->
        OrbitCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { row(request) }
    }
}

/** A request with the one thing there is to do about it. */
@Composable
internal fun RequestRow(
    request: BookRequest,
    access: RequestAccess,
    onOpen: (Int) -> Unit,
    onPickRelease: (Int) -> Unit,
    onOpenBook: (Int) -> Unit,
    showsRequester: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().clickable { onOpen(request.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(webUrl(request.coverUrl), request.title, Modifier.width(48.dp), corner = 6.dp, alignment = Alignment.Center)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(request.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val who = if (!showsRequester) null else if (request.userId == access.userId) stringResource(R.string.req_you) else request.requesterName.ifEmpty { request.requesterUsername }
            Muted(listOfNotNull(who, kindLabel(request.mediaKind), shortWhen(request.createdAt)).joinToString(" · "), maxLines = 2)
            when {
                request.status == "needs_review" -> Note(stringResource(R.string.req_held), Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.primary)
                request.status == "failed" -> Note(reasonText(request) ?: stringResource(R.string.req_download_failed), Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error)
                request.status == "available" -> Unit
                else -> Note(reasonText(request) ?: progressText(request), Icons.Outlined.Info)
            }
            if (request.status == "downloading") request.download?.let {
                LinearProgressIndicator(progress = { (it.progressPercent / 100).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), drawStopIndicator = {})
            }
        }
        val book = request.matchedBookId
        when {
            access.canReview(request) -> PillButton(stringResource(R.string.req_review), { onOpen(request.id) })
            access.canPickRelease(request) -> PillButton(stringResource(R.string.req_pick), { onPickRelease(request.id) })
            access.canDecide(request) -> PillButton(stringResource(R.string.req_decide), { onOpen(request.id) })
            request.status == "available" && book != null -> PillButton(stringResource(R.string.req_open_book), { onOpenBook(book) })
            else -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProgressRow(request: BookRequest, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BookCover(webUrl(request.coverUrl), request.title, Modifier.width(48.dp), corner = 6.dp, alignment = Alignment.Center)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(request.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (request.authors.isNotEmpty()) Muted(request.authors.joinToString(", "), maxLines = 1)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                StepBars(request.step())
                Text(
                    stringResource(R.string.req_step, statusLabel(request.status), request.step(), REQUEST_STEPS),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun progressText(request: BookRequest): String {
    val percent = request.download?.progressPercent
    return if (request.status == "downloading" && percent != null) stringResource(R.string.req_downloading_percent, percent.toInt()) else statusLabel(request.status)
}

// --- Small parts ---

@Composable
internal fun RowDivider() = HorizontalDivider(Modifier.padding(start = 74.dp, end = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
internal fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
)

@Composable
internal fun Note(text: String, icon: ImageVector, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun Empty(text: String) = Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Muted(text)
    Spacer(Modifier.height(8.dp))
}
