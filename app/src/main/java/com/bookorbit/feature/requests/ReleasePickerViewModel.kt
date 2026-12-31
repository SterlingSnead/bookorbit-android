package com.bookorbit.feature.requests

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.R
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.ReleaseCandidate
import com.bookorbit.core.model.ReleaseInspection
import com.bookorbit.core.model.ReleaseSearch
import com.bookorbit.ui.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Picking a release by hand. The server asks every source it has switched on, plugins included, ranks
 * what they return and does the downloading; this only shows the list and says which one.
 */
@HiltViewModel
class ReleasePickerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: RequestsRepository,
) : ViewModel() {
    val id: Int = checkNotNull(savedState.get<Int>("id"))

    /** What is known about the files inside a release. */
    sealed interface Files {
        data object Loading : Files
        data class Known(val inspection: ReleaseInspection) : Files
        data class Failed(val reason: UiText) : Files
    }

    data class State(
        val request: BookRequest? = null,
        val loading: Boolean = true,
        val result: ReleaseSearch? = null,
        val error: UiText? = null,
        val sourceId: Int? = null,
        val format: String? = null,
        val sort: ReleaseSort = ReleaseSort.BEST,
        val expanded: String? = null,
        val files: Map<String, Files> = emptyMap(),
        /** The release being sent; one at a time, so two can never be sent for one request. */
        val sending: String? = null,
        /** Why the last one could not be sent, and which it was. */
        val refused: Pair<String, UiText>? = null,
        val hold: Boolean = false,
        val sent: Boolean = false,
    ) {
        val shown: List<ReleaseCandidate> get() = shownReleases(result?.releases.orEmpty(), sourceId, format, sort)
        val formats: List<String> get() = releaseFormats(result?.releases.orEmpty())
    }

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    val offersHold: Boolean get() = repo.holdsForReview
    val access: RequestAccess get() = repo.access

    private var loadJob: Job? = null

    init {
        viewModelScope.launch { attempt { repo.request(id) }.onSuccess { r -> _state.update { it.copy(request = r) } } }
        load { repo.releases(id, refresh = false) }
    }

    /** Asks every source again instead of showing the server's recent answer. */
    fun searchAgain() = load { repo.releases(id, refresh = true) }

    fun searchFor(title: String, author: String, anyLanguage: Boolean) = load { repo.searchReleases(id, title, author, anyLanguage) }

    private fun load(block: suspend () -> ReleaseSearch) {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null, refused = null, expanded = null) }
        loadJob = viewModelScope.launch {
            attempt { block() }.fold(
                onSuccess = { result ->
                    _state.update { s ->
                        s.copy(
                            loading = false,
                            result = result,
                            files = emptyMap(),
                            // A filter the new list has nothing for would show an empty page.
                            sourceId = s.sourceId?.takeIf { id -> result.releases.any { it.indexerId == id } },
                            format = s.format?.takeIf { f -> f in releaseFormats(result.releases) },
                        )
                    }
                },
                onFailure = { e -> _state.update { it.copy(loading = false, error = repo.explain(e)) } },
            )
        }
    }

    fun onSource(id: Int?) = _state.update { it.copy(sourceId = id) }
    fun onFormat(format: String?) = _state.update { it.copy(format = format) }
    fun onSort(sort: ReleaseSort) = _state.update { it.copy(sort = sort) }
    fun onHold(hold: Boolean) = _state.update { it.copy(hold = hold) }

    fun toggle(release: ReleaseCandidate) {
        val opening = _state.value.expanded != release.key
        _state.update { it.copy(expanded = if (opening) release.key else null) }
    }

    fun loadFiles(release: ReleaseCandidate) {
        viewModelScope.launch { inspect(release) }
    }

    private suspend fun inspect(release: ReleaseCandidate): Files {
        val known = _state.value.files[release.key]
        if (known is Files.Known) return known
        _state.update { it.copy(files = it.files + (release.key to Files.Loading)) }
        val answer = attempt { repo.inspect(id, release) }.fold({ Files.Known(it) }, { Files.Failed(repo.explain(it)) })
        _state.update { it.copy(files = it.files + (release.key to answer)) }
        return answer
    }

    fun send(release: ReleaseCandidate) {
        if (_state.value.sending != null || _state.value.sent) return
        _state.update { it.copy(sending = release.key, refused = null) }
        viewModelScope.launch {
            // Looked at first, as the web app does: a release with no book in it only wastes a download.
            val refusal = when (val files = inspect(release)) {
                is Files.Failed -> files.reason
                is Files.Known -> if (files.inspection.hasNoBook) UiText.of(R.string.rel_no_book) else null
                Files.Loading -> null
            } ?: attempt { repo.grab(id, release, _state.value.hold) }.exceptionOrNull()?.let(repo::explain)
            _state.update { it.copy(sending = null, refused = refusal?.let { why -> release.key to why }, sent = refusal == null) }
        }
    }
}
