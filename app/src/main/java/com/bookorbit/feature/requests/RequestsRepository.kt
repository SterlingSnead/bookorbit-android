package com.bookorbit.feature.requests

import com.bookorbit.R
import com.bookorbit.core.appinfo.AppInfoRepository
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.AvailabilityQuery
import com.bookorbit.core.model.AvailabilityRequest
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.CreateBookRequest
import com.bookorbit.core.model.DecideRequest
import com.bookorbit.core.model.DeleteFilesRequest
import com.bookorbit.core.model.GrabRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.MetadataCandidate
import com.bookorbit.core.model.ReleaseCandidate
import com.bookorbit.core.model.ReleaseInspection
import com.bookorbit.core.model.ReleaseRef
import com.bookorbit.core.model.ReleaseSearch
import com.bookorbit.core.model.RequestAvailability
import com.bookorbit.core.model.RequestDestinations
import com.bookorbit.core.model.RequestDownload
import com.bookorbit.core.model.RequestHalf
import com.bookorbit.core.model.RequestMetadataSource
import com.bookorbit.core.model.RequestReview
import com.bookorbit.core.model.SelectUnitRequest
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.network.MainClient
import com.bookorbit.ui.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RequestsRepository @Inject constructor(
    private val api: ApiService,
    private val session: SessionManager,
    private val appInfo: AppInfoRepository,
    @MainClient client: OkHttpClient,
    private val json: Json,
) {
    val access: RequestAccess get() = RequestAccess.of(session.currentUser)

    // The search answers as each provider does, and a slow one can be quiet for a while.
    private val streamClient = client.newBuilder().readTimeout(120, TimeUnit.SECONDS).build()

    // --- Lists ---

    suspend fun mine(view: String): List<BookRequest> = everyPage { api.getMyRequests(view, it, PAGE) }

    suspend fun queue(view: String): List<BookRequest> = everyPage { api.getRequestQueue(view, it, PAGE) }

    /** The newest few, for lists that only ever show the top. */
    suspend fun recent(view: String, all: Boolean): List<BookRequest> =
        (if (all) api.getRequestQueue(view, 1, 30) else api.getMyRequests(view, 1, 30)).items

    private suspend fun everyPage(load: suspend (Int) -> com.bookorbit.core.model.BookRequestPage): List<BookRequest> {
        val items = mutableListOf<BookRequest>()
        for (page in 1..MAX_PAGES) {
            val got = load(page)
            items += got.items
            if (got.items.isEmpty() || items.size >= got.total) break
        }
        return items.distinctBy { it.id }
    }

    suspend fun request(id: Int): BookRequest = api.getRequest(id)

    // --- Finding and asking ---

    fun search(title: String, author: String, isbn: String?, kinds: List<String>): Flow<MetadataCandidate> = callbackFlow {
        val url = "http://localhost/metadata-fetch/stream".toHttpUrl().newBuilder().apply {
            if (isbn != null) addQueryParameter("isbn", isbn) else if (title.isNotBlank()) addQueryParameter("title", title.trim())
            if (author.isNotBlank()) addQueryParameter("author", author.trim())
            if (kinds.size == 1) addQueryParameter("mediaKind", kinds.single()) else addQueryParameter("mediaKinds", kinds.joinToString(","))
            if (hasFeature("metadata-search-results-per-provider")) addQueryParameter("resultsPerProvider", "20")
        }.build()
        val call = streamClient.newCall(Request.Builder().url(url).header("Accept", "text/event-stream").build())
        launch(Dispatchers.IO) {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val source = response.body!!.source()
                    val events = EventReader()
                    while (true) {
                        val line = source.readUtf8Line() ?: break
                        val data = events.accept(line) ?: continue
                        runCatching { json.decodeFromString(MetadataCandidate.serializer(), data) }.getOrNull()?.let { send(it) }
                    }
                }
                close()
            } catch (e: IOException) {
                close(e)
            }
        }
        awaitClose { call.cancel() }
    }

    /** What the library already has, and what was already asked for; one answer per match and kind. */
    suspend fun availability(matches: List<BookMatch>, kinds: List<String>): Map<String, Map<String, RequestAvailability>> {
        val asked = matches.flatMap { match -> kinds.map { match to it } }
        val found = mutableMapOf<String, MutableMap<String, RequestAvailability>>()
        asked.chunked(50).forEach { batch ->
            val answers = api.checkRequestAvailability(
                AvailabilityRequest(
                    batch.map { (m, kind) ->
                        AvailabilityQuery(m.title.take(500), kind, m.authors.firstOrNull()?.take(255), m.isbn13, m.best.provider.ifEmpty { null }, m.best.providerId.ifEmpty { null })
                    },
                ),
            )
            batch.zip(answers).forEach { (asked, answer) -> found.getOrPut(asked.first.key) { mutableMapOf() }[asked.second] = answer }
        }
        return found
    }

    suspend fun libraries(): List<Library> = api.getLibraries().filterNot { it.readOnly }

    suspend fun destinations(): RequestDestinations = api.getRequestDestinations()

    val takesPairs: Boolean get() = hasFeature("book-request-pairs")
    val holdsForReview: Boolean get() = hasFeature("book-request-review-hold")

    private fun hasFeature(name: String) = name in appInfo.appInfo.value?.features.orEmpty()

    /** Returns the requests this made, or the ones already there that it joined. */
    suspend fun submit(work: CreateBookRequest, format: RequestFormat, libraryId: Int?): List<BookRequest> {
        if (format != RequestFormat.BOTH) {
            return listOf(api.createRequest(work.copy(mediaKind = format.kinds.single(), targetLibraryId = libraryId)).request)
        }
        if (takesPairs) {
            val half = RequestHalf(libraryId)
            val pair = api.createRequestPair(work.copy(ebook = half, audiobook = half))
            return listOf(pair.ebook.request, pair.audiobook.request)
        }
        return format.kinds.map { api.createRequest(work.copy(mediaKind = it, targetLibraryId = libraryId)).request }
    }

    // --- Deciding ---

    suspend fun approve(id: Int, libraryId: Int?) = api.approveRequest(id, DecideRequest(targetLibraryId = libraryId))
    suspend fun reject(id: Int, note: String) = api.rejectRequest(id, DecideRequest(decisionNote = note.trim().ifEmpty { null }))
    suspend fun cancel(id: Int) = api.cancelRequest(id, DeleteFilesRequest())
    suspend fun hide(id: Int) = api.hideRequest(id)
    suspend fun unhide(id: Int) = api.unhideRequest(id)

    // --- Releases ---

    suspend fun releases(id: Int, refresh: Boolean): ReleaseSearch = api.getReleases(access.base, id, refresh)

    suspend fun searchReleases(id: Int, title: String, author: String, anyLanguage: Boolean): ReleaseSearch =
        api.searchReleases(access.base, id, searchWords(title, author, anyLanguage))

    suspend fun inspect(id: Int, release: ReleaseCandidate): ReleaseInspection =
        api.inspectRelease(access.base, id, ReleaseRef(release.indexerId, release.guid))

    suspend fun grab(id: Int, release: ReleaseCandidate, hold: Boolean): BookRequest =
        api.grabRelease(access.base, id, GrabRequest(release.indexerId, release.guid, if (hold) true else null))

    suspend fun attempts(id: Int): List<RequestDownload> = api.getRequestAttempts(access.base, id)

    // --- Checking what arrived ---

    suspend fun review(id: Int): RequestReview = api.getRequestReview(access.base, id)
    suspend fun fileIt(id: Int): BookRequest = api.fileHeldImport(access.base, id)
    suspend fun discard(id: Int): BookRequest = api.discardHeldImport(access.base, id)
    suspend fun chooseUnit(id: Int, downloadId: Int, index: Int) = api.selectReleaseUnit(access.base, id, downloadId, SelectUnitRequest(index)).close()

    /** What went wrong, in the server's own words where it gave any. */
    fun explain(error: Throwable): UiText = when (error) {
        is HttpException -> serverMessage(error.response()?.errorBody()?.string(), json)?.let(UiText::raw)
            ?: UiText.of(if (error.code() == 403) R.string.req_not_allowed else R.string.req_server_error, error.code())
        is IOException -> UiText.of(R.string.req_no_connection)
        else -> UiText.of(R.string.req_failed)
    }

    private companion object {
        const val PAGE = 100
        const val MAX_PAGES = 5
    }
}

/** Pulls the text of each default-type event out of a server-sent stream; named events are skipped. */
internal class EventReader {
    private var name = ""
    private val data = StringBuilder()

    /** The finished event's data when [line] ends one. */
    fun accept(line: String): String? {
        when {
            line.isEmpty() -> {
                val done = data.toString().takeIf { it.isNotEmpty() && (name.isEmpty() || name == "message") }
                name = ""
                data.clear()
                return done
            }
            line.startsWith("event:") -> name = line.substring(6).trim()
            line.startsWith("data:") -> {
                if (data.isNotEmpty()) data.append('\n')
                data.append(line.substring(5).removePrefix(" "))
            }
        }
        return null
    }
}

/** The server's error text: `message` is either a sentence or a list of them. */
internal fun serverMessage(body: String?, json: Json): String? {
    val message = runCatching { (json.parseToJsonElement(body.orEmpty()) as JsonObject)["message"] }.getOrNull()
    val first = if (message is JsonArray) message.firstOrNull() else message
    return (first as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
}

/** Typed search words. A null ISBN means "by title and author" and a null language "in any", so both are written out. */
internal fun searchWords(title: String, author: String, anyLanguage: Boolean): JsonElement = buildJsonObject {
    if (title.isNotBlank()) put("title", title.trim())
    put("authors", JsonArray(listOf(author.trim()).filter { it.isNotEmpty() }.map(::JsonPrimitive)))
    put("isbn", JsonNull)
    if (anyLanguage) put("language", JsonNull)
}

/** Everything the search knew about the book, so the server can match releases against it. */
internal fun BookMatch.toRequest(language: String?, chooseRelease: Boolean): CreateBookRequest = CreateBookRequest(
    title = title.take(500),
    subtitle = best.subtitle?.take(500),
    authors = authors.take(50).map { it.take(255) },
    seriesName = best.seriesName?.take(500),
    seriesIndex = best.seriesIndex?.toDoubleOrNull()?.toInt()?.takeIf { it >= 0 },
    isbn13 = isbn13,
    publishedYear = year?.takeIf { it in 0..9999 },
    language = language,
    coverUrl = coverUrl?.takeIf { it.length <= 2048 },
    // A request typed by hand has no provider behind it.
    providerKey = best.provider.ifEmpty { null },
    providerId = best.providerId.ifEmpty { null },
    metadataSources = records.filter { it.provider.isNotEmpty() }.distinctBy { it.provider to it.providerId }.take(20)
        .map { RequestMetadataSource(it.provider, it.providerId, it.provider, it.isbn10, it.isbn13) },
    selfServe = if (chooseRelease) true else null,
)
