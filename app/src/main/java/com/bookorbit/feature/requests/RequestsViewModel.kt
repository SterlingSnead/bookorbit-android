package com.bookorbit.feature.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.R
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.MetadataCandidate
import com.bookorbit.core.model.RequestAvailability
import com.bookorbit.core.model.RequestDestinations
import com.bookorbit.core.settings.AppSettingsStore
import com.bookorbit.ui.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/** Runs [block] and hands back a failure, without swallowing a cancelled screen. */
internal suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

@HiltViewModel
class RequestsViewModel @Inject constructor(
    private val repo: RequestsRepository,
    private val settings: AppSettingsStore,
) : ViewModel() {

    data class Find(
        val title: String = "",
        val author: String = "",
        val format: RequestFormat = RequestFormat.EBOOK_ONLY,
        val searching: Boolean = false,
        /** What the shown results are for; null before the first search. */
        val searchedFormat: RequestFormat? = null,
        val matches: List<BookMatch> = emptyList(),
        val availability: Map<String, Map<String, RequestAvailability>> = emptyMap(),
        val error: UiText? = null,
        val recent: List<String> = emptyList(),
    ) {
        val canSearch: Boolean get() = title.isNotBlank() || author.isNotBlank()
    }

    data class Lists(
        val loaded: Boolean = false,
        val error: UiText? = null,
        val open: List<BookRequest> = emptyList(),
        val finished: List<BookRequest> = emptyList(),
        val closed: List<BookRequest> = emptyList(),
    )

    /** The open sheet that asks where the book should go. */
    data class Asking(val match: BookMatch, val sending: Boolean = false, val error: UiText? = null)

    private val _find = MutableStateFlow(Find())
    val find = _find.asStateFlow()
    private val _mine = MutableStateFlow(Lists())
    val mine = _mine.asStateFlow()
    private val _queue = MutableStateFlow(Lists())
    val queue = _queue.asStateFlow()
    private val _asking = MutableStateFlow<Asking?>(null)
    val asking = _asking.asStateFlow()
    private val _libraries = MutableStateFlow<List<Library>>(emptyList())
    val libraries = _libraries.asStateFlow()
    private val _destinations = MutableStateFlow(RequestDestinations())
    val destinations = _destinations.asStateFlow()
    private val _libraryId = MutableStateFlow<Int?>(null)
    val libraryId = _libraryId.asStateFlow()

    val access: RequestAccess get() = repo.access
    val deviceLanguage: String = Locale.getDefault().language

    private var searchJob: Job? = null

    init {
        viewModelScope.launch { settings.requestSearches.collect { recent -> _find.update { it.copy(recent = recent) } } }
        viewModelScope.launch {
            val libraries = attempt { repo.libraries() }.getOrDefault(emptyList())
            _libraries.value = libraries
            _destinations.value = attempt { repo.destinations() }.getOrDefault(RequestDestinations())
            _libraryId.value = settings.requestLibrary.first()?.takeIf { id -> libraries.any { it.id == id } }
        }
    }

    // --- Find ---

    fun onTitle(value: String) = _find.update { it.copy(title = value) }
    fun onAuthor(value: String) = _find.update { it.copy(author = value) }

    fun onFormat(format: RequestFormat) {
        _find.update { it.copy(format = format) }
        if (_find.value.searchedFormat != null && _find.value.canSearch) search()
    }

    fun searchFor(title: String) {
        _find.update { it.copy(title = title, author = "") }
        search()
    }

    fun clearSearch() {
        searchJob?.cancel()
        _find.update { Find(format = it.format, recent = it.recent) }
    }

    fun clearRecent() {
        viewModelScope.launch { settings.setRequestSearches(emptyList()) }
    }

    fun search() {
        val asked = _find.value
        if (!asked.canSearch) return
        searchJob?.cancel()
        _find.update { it.copy(searching = true, searchedFormat = asked.format, matches = emptyList(), availability = emptyMap(), error = null) }
        searchJob = viewModelScope.launch {
            if (asked.title.isNotBlank()) settings.setRequestSearches(rememberSearch(settings.requestSearches.first(), asked.title))
            val records = mutableListOf<MetadataCandidate>()
            var shownAt = 0L
            val outcome = attempt {
                repo.search(asked.title, asked.author, isbn13(asked.title), asked.format.kinds).collect { record ->
                    records += record
                    // Results arrive one by one; redrawing for each would keep an e-ink screen flashing.
                    val now = System.nanoTime() / 1_000_000
                    if (shownAt == 0L || now - shownAt >= REDRAW_MS) {
                        shownAt = now
                        _find.update { it.copy(matches = groupMatches(records)) }
                    }
                }
            }
            val matches = groupMatches(records)
            _find.update {
                it.copy(searching = false, matches = matches, error = outcome.exceptionOrNull()?.takeIf { matches.isEmpty() }?.let(repo::explain))
            }
            loadAvailability(matches, asked.format)
        }
    }

    private suspend fun loadAvailability(matches: List<BookMatch>, format: RequestFormat) {
        if (matches.isEmpty()) return
        attempt { repo.availability(matches, format.kinds) }.getOrNull()?.let { known -> _find.update { it.copy(availability = known) } }
    }

    // --- Asking ---

    fun ask(match: BookMatch) = _asking.update { Asking(match) }

    /** For a book no provider knows: the typed words are the request. */
    fun askAsTyped() {
        val typed = _find.value
        if (typed.title.isBlank()) return
        val record = MetadataCandidate(provider = "", providerId = "", title = typed.title.trim(), authors = listOfNotNull(typed.author.trim().ifEmpty { null }))
        _asking.value = Asking(groupMatches(listOf(record)).single())
    }

    fun stopAsking() {
        if (_asking.value?.sending != true) _asking.value = null
    }

    fun onLibrary(id: Int?) {
        _libraryId.value = id
    }

    /**
     * Where the request would go: the chosen library, or null for the server's own default. A request
     * nobody approves later has to name a library when there is no default, so an only library is used.
     */
    fun libraryFor(format: RequestFormat, chosen: Int?, libraries: List<Library>, defaults: RequestDestinations): Int? {
        val fitting = libraries.filter { library -> format.kinds.all(library::takes) }
        if (fitting.any { it.id == chosen }) return chosen
        return if (hasDefault(format, defaults)) null else fitting.singleOrNull()?.id
    }

    fun hasDefault(format: RequestFormat, defaults: RequestDestinations): Boolean =
        format.kinds.all { (if (it == AUDIOBOOK) defaults.audiobook else defaults.ebook).libraryId != null }

    /** [chooseRelease] keeps the request with this person, who picks the release next. */
    fun submit(language: String?, chooseRelease: Boolean, onDone: (List<BookRequest>) -> Unit) {
        val asking = _asking.value ?: return
        if (asking.sending) return
        val format = _find.value.format
        val library = libraryFor(format, _libraryId.value, _libraries.value, _destinations.value)
        _asking.value = asking.copy(sending = true, error = null)
        viewModelScope.launch {
            attempt { repo.submit(asking.match.toRequest(language, chooseRelease), format, library) }.fold(
                onSuccess = { made ->
                    settings.setRequestLibrary(library)
                    _asking.value = null
                    refresh()
                    loadAvailability(_find.value.matches, format)
                    onDone(made)
                },
                onFailure = { e -> _asking.value = asking.copy(sending = false, error = repo.explain(e)) },
            )
        }
    }

    // --- Lists ---

    /** True while the server is working on something the lists show. */
    fun isMoving(): Boolean = (_mine.value.open + _queue.value.open).any { it.isMoving() }

    suspend fun refresh() = coroutineScope {
        launch { load(_mine, all = false) }
        if (access.canManage) launch { load(_queue, all = true) }
    }

    fun retry() {
        viewModelScope.launch { refresh() }
    }

    private suspend fun load(into: MutableStateFlow<Lists>, all: Boolean) {
        val outcome = attempt {
            coroutineScope {
                suspend fun view(name: String) = if (all) repo.queue(name) else repo.mine(name)
                val action = async { view("needs_action") }
                val moving = async { view("in_progress") }
                val finished = async { repo.recent("finished", all) }
                val closed = async { if (all) emptyList() else repo.recent("closed", all = false) }
                Lists(loaded = true, open = action.await() + moving.await(), finished = finished.await(), closed = closed.await())
            }
        }
        outcome.fold(
            onSuccess = { into.value = it },
            onFailure = { e -> into.update { it.copy(error = if (it.loaded) null else repo.explain(e)) } },
        )
    }

    /** Takes everything that has finished off this person's list. */
    fun hide(requests: List<BookRequest>) {
        viewModelScope.launch {
            requests.forEach { r -> attempt { repo.hide(r.id) } }
            refresh()
        }
    }

    private companion object {
        const val REDRAW_MS = 1_200L
    }
}

/** The queue's sections, in the order a person would work through them. */
enum class QueueSection(val title: Int) {
    CHECK(R.string.req_to_check),
    APPROVE(R.string.req_to_approve),
    RELEASE(R.string.req_needs_release),
    MOVING(R.string.req_in_progress),
}

fun queueSections(open: List<BookRequest>): Map<QueueSection, List<BookRequest>> = open.groupBy {
    when (it.status) {
        "needs_review" -> QueueSection.CHECK
        "pending" -> QueueSection.APPROVE
        "approved", "failed" -> QueueSection.RELEASE
        else -> QueueSection.MOVING
    }
}.toSortedMap()
