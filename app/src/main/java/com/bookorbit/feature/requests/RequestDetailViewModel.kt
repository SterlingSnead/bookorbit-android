package com.bookorbit.feature.requests

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.RequestDownload
import com.bookorbit.core.model.RequestReview
import com.bookorbit.ui.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: RequestsRepository,
) : ViewModel() {
    val id: Int = checkNotNull(savedState.get<Int>("id"))

    data class State(
        val request: BookRequest? = null,
        /** The other half of an ebook and audiobook pair. */
        val companion: BookRequest? = null,
        val review: RequestReview? = null,
        val attempts: List<RequestDownload> = emptyList(),
        val libraries: List<Library> = emptyList(),
        val busy: Boolean = false,
        val error: UiText? = null,
    )

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    val access: RequestAccess get() = repo.access

    suspend fun refresh() {
        attempt { repo.request(id) }.fold(
            onSuccess = { show(it) },
            onFailure = { e -> _state.update { s -> if (s.request == null) s.copy(error = repo.explain(e)) else s } },
        )
    }

    fun retry() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch { refresh() }
    }

    private suspend fun show(request: BookRequest) {
        val old = _state.value
        _state.update { it.copy(request = request) }
        val review = if (access.canReview(request)) attempt { repo.review(id) }.getOrNull() ?: old.review else null
        val attempts = if (request.download != null && access.canSeeAttempts(request)) attempt { repo.attempts(id) }.getOrDefault(old.attempts) else emptyList()
        val companion = request.companionRequestId?.let { other -> attempt { repo.request(other) }.getOrNull() }
        val libraries = if (access.canDecide(request) && old.libraries.isEmpty()) {
            attempt { repo.libraries() }.getOrDefault(emptyList()).filter { it.takes(request.mediaKind) }
        } else {
            old.libraries
        }
        _state.update { it.copy(review = review, attempts = attempts, companion = companion, libraries = libraries) }
    }

    fun approve(libraryId: Int?) = act { repo.approve(id, libraryId) }
    fun reject(note: String) = act { repo.reject(id, note) }
    fun cancel() = act { repo.cancel(id) }
    fun hide() = act { repo.hide(id) }
    fun unhide() = act { repo.unhide(id) }
    fun fileIt() = act { repo.fileIt(id) }

    /** The download was the wrong book: it is thrown away, and [then] offers the other releases. */
    fun discard(then: () -> Unit) = act(then) { repo.discard(id) }

    fun chooseUnit(downloadId: Int, index: Int) = act {
        repo.chooseUnit(id, downloadId, index)
        repo.request(id)
    }

    private fun act(then: () -> Unit = {}, block: suspend () -> BookRequest) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            attempt { block() }.fold(
                onSuccess = { request ->
                    show(request)
                    _state.update { it.copy(busy = false) }
                    then()
                },
                onFailure = { e ->
                    _state.update { it.copy(busy = false, error = repo.explain(e)) }
                    refresh()
                },
            )
        }
    }
}
