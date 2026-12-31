package com.bookorbit.feature.reader

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readerDataStore by preferencesDataStore("reader_settings")

/** Persists reader render settings in DataStore. */
@Singleton
class ReaderSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    private val key = stringPreferencesKey("settings")
    private val pagingHintSeenKey = booleanPreferencesKey("paging_hint_seen")

    suspend fun load(): ReaderSettings {
        val raw = context.readerDataStore.data.first()[key] ?: return ReaderSettings()
        return runCatching { json.decodeFromString<ReaderSettings>(raw) }.getOrDefault(ReaderSettings())
    }

    suspend fun save(settings: ReaderSettings) {
        context.readerDataStore.edit { it[key] = json.encodeToString(ReaderSettings.serializer(), settings) }
    }

    private fun bookKey(bookId: Int) = stringPreferencesKey("settings_book_$bookId")

    /** The look saved for this one book, or null when it uses the shared one. */
    suspend fun loadForBook(bookId: Int): ReaderSettings? =
        context.readerDataStore.data.first()[bookKey(bookId)]
            ?.let { raw -> runCatching { json.decodeFromString<ReaderSettings>(raw) }.getOrNull() }

    suspend fun saveForBook(bookId: Int, settings: ReaderSettings?) {
        context.readerDataStore.edit {
            if (settings == null) it.remove(bookKey(bookId))
            else it[bookKey(bookId)] = json.encodeToString(ReaderSettings.serializer(), settings)
        }
    }

    /** Whether the one-time paginated tap-zones coach overlay has already been shown. */
    suspend fun hasSeenPagingHint(): Boolean =
        context.readerDataStore.data.first()[pagingHintSeenKey] ?: false

    suspend fun markPagingHintSeen() {
        context.readerDataStore.edit { it[pagingHintSeenKey] = true }
    }
}
