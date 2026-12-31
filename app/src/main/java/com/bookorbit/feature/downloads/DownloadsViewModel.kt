package com.bookorbit.feature.downloads

import android.content.Context
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.R
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.ScrollerType
import com.bookorbit.feature.bookdetail.BookDetailRepository
import com.bookorbit.feature.browse.BrowseRepository
import com.bookorbit.ui.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the books take up here, and the room left on the device. All in bytes. */
data class DeviceStorage(val audiobooks: Long = 0, val books: Long = 0, val free: Long = 0, val total: Long = 0) {
    val used: Long get() = audiobooks + books
}

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repo: DownloadsRepository,
    private val browse: BrowseRepository,
    private val books: BookDetailRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    /** Null until the saved list has been read, so an empty state doesn't flash first. */
    val downloads = repo.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val storage = repo.downloads
        .map { items ->
            val disk = runCatching { StatFs(context.filesDir.path) }.getOrNull()
            val (audio, text) = items.partition { it.isAudiobook }
            DeviceStorage(
                audiobooks = audio.sumOf { it.sizeBytes },
                books = text.sumOf { it.sizeBytes },
                free = disk?.availableBytes ?: 0,
                total = disk?.totalBytes ?: 0,
            )
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeviceStorage())

    private val current = MutableStateFlow<List<BookCard>>(emptyList())

    /** Books in progress that aren't saved here yet. */
    val notOnDevice = combine(current, repo.downloads) { cards, saved ->
        val have = saved.map { it.bookId }.toSet()
        cards.filter { it.id !in have }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Books whose details are being fetched before their download starts. */
    private val _starting = MutableStateFlow<Set<Int>>(emptySet())
    val starting = _starting.asStateFlow()

    private val _message = MutableStateFlow<UiText?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch {
            val reading = runCatching { browse.scroller(ScrollerType.CONTINUE_READING) }.getOrDefault(emptyList())
            val listening = runCatching { browse.scroller(ScrollerType.CONTINUE_LISTENING) }.getOrDefault(emptyList())
            current.value = (reading + listening).distinctBy { it.id }
        }
    }

    fun download(bookId: Int) {
        if (bookId in _starting.value) return
        _starting.update { it + bookId }
        viewModelScope.launch {
            runCatching { repo.startDownload(books.detail(bookId)) }
                .onFailure { _message.value = UiText.of(R.string.dl_couldnt_start) }
            _starting.update { it - bookId }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun delete(bookId: Int) {
        viewModelScope.launch { repo.delete(bookId) }
    }

    fun retry(bookId: Int) {
        viewModelScope.launch { repo.retryDownload(bookId) }
    }
}
