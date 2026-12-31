package com.bookorbit.feature.requests

import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.MetadataCandidate
import com.bookorbit.core.model.ReleaseCandidate
import java.text.Normalizer

const val EBOOK = "ebook"
const val AUDIOBOOK = "audiobook"

/** What the request asks for. */
enum class RequestFormat(val kinds: List<String>) { EBOOK_ONLY(listOf(EBOOK)), AUDIOBOOK_ONLY(listOf(AUDIOBOOK)), BOTH(listOf(EBOOK, AUDIOBOOK)) }

/** What this account may do with book requests. The server checks all of it again. */
data class RequestAccess(
    val userId: Int?,
    /** May ask for books and see their own requests. */
    val canRequest: Boolean = false,
    /** Sees everybody's requests, decides on them and picks releases for any of them. */
    val canManage: Boolean = false,
    /** Requests skip the approval step. */
    val autoApproves: Boolean = false,
    /** May pick the release for their own requests. */
    val picksOwn: Boolean = false,
) {
    /** The address the release routes live under for this account; they answer alike, to different people. */
    val base: String get() = if (canManage) "admin/book-requests" else "book-request-fulfilment"

    private fun drives(request: BookRequest) = canManage || (picksOwn && (request.fulfillerUserId ?: request.userId) == userId)

    fun canPickRelease(request: BookRequest) = request.status in setOf("approved", "searching", "failed") && drives(request)

    fun canReview(request: BookRequest) = request.status == "needs_review" && drives(request)

    fun canSeeAttempts(request: BookRequest) = drives(request)

    fun canDecide(request: BookRequest) = canManage && request.status == "pending"

    fun canCancel(request: BookRequest) = (!request.isSettled() || request.status == "failed") && (request.userId == userId || drives(request))

    companion object {
        fun of(user: AuthUser?): RequestAccess {
            if (user == null) return RequestAccess(null)
            fun has(permission: String) = user.isSuperuser || permission in user.permissions
            val canRequest = has("book_request_access")
            return RequestAccess(
                userId = user.id,
                canRequest = canRequest,
                canManage = canRequest && has("manage_book_requests"),
                autoApproves = canRequest && has("book_request_auto_approve"),
                picksOwn = canRequest && has("book_request_self_fulfill"),
            )
        }
    }
}

/** Nothing is still working on a settled request, so it can be taken off the list. */
fun BookRequest.isSettled() = status in setOf("rejected", "cancelled", "available", "failed")

/** The server is busy with it, so the screen should keep asking how it is going. */
fun BookRequest.isMoving() = status in setOf("searching", "grabbed", "downloading", "importing")

const val REQUEST_STEPS = 6

/** How far along a request is, from 1 (asked for) to 6 (in the library). */
fun BookRequest.step(): Int = when (status) {
    "pending" -> 1
    "approved", "rejected", "cancelled" -> 2
    "searching" -> 3
    "grabbed", "downloading" -> 4
    "importing", "needs_review" -> 5
    "available" -> REQUEST_STEPS
    "failed" -> if (download == null) 3 else if (download.completedAt != null) 5 else 4
    else -> 1
}

private val AUDIO_FORMATS = setOf("m4b", "mp3", "m4a", "opus", "ogg", "flac")

/** Whether files of [kind] may go into this library, by its own list of formats. */
fun Library.takes(kind: String): Boolean {
    if (readOnly) return false
    val allowed = allowedFormats.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    return allowed.isEmpty() || allowed.any { (it in AUDIO_FORMATS) == (kind == AUDIOBOOK) }
}

// --- Search results ---

/** Every provider's record of one book, shown as a single result. */
data class BookMatch(
    val key: String,
    val title: String,
    val authors: List<String>,
    val year: Int?,
    val coverUrl: String?,
    val best: MetadataCandidate,
    val records: List<MetadataCandidate>,
    /** The ISBN most of the records agree on. */
    val isbn13: String?,
)

/** Letters and digits only, without accents, the way the server compares titles. */
fun workToken(value: String): String =
    Normalizer.normalize(value.lowercase(), Normalizer.Form.NFKD)
        .replace(Regex("[\\u0300-\\u036f]"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")

fun groupMatches(records: List<MetadataCandidate>): List<BookMatch> =
    records.filter { it.shownTitle.isNotBlank() }
        .groupBy { "${workToken(it.shownTitle).ifEmpty { it.shownTitle.trim().lowercase() }}:${workToken(it.authors?.firstOrNull().orEmpty())}" }
        .map { (key, same) ->
            val best = same.maxBy { (if (webUrl(it.coverUrl) != null) 4 else 0) + (if (it.isbn13 != null) 2 else 0) + (if (it.publishedYear != null) 1 else 0) }
            BookMatch(
                key = key,
                title = best.shownTitle,
                authors = best.authors.orEmpty(),
                year = same.mapNotNull { it.publishedYear }.minOrNull(),
                coverUrl = webUrl(best.coverUrl),
                best = best,
                records = same,
                isbn13 = same.mapNotNull { isbn13(it.isbn13) ?: isbn13(it.isbn10) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
            )
        }

fun webUrl(value: String?): String? = value?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

/** A valid ISBN as its 13 digits, or null when [value] isn't one. */
fun isbn13(value: String?): String? {
    val s = value.orEmpty().filter { it.isDigit() || it == 'x' || it == 'X' }.uppercase()
    fun check13(body: String) = (10 - body.mapIndexed { i, c -> (c - '0') * (if (i % 2 == 0) 1 else 3) }.sum() % 10) % 10
    return when {
        s.length == 13 && s.all(Char::isDigit) && (s.startsWith("978") || s.startsWith("979")) && s.last() - '0' == check13(s.dropLast(1)) -> s
        s.length == 10 && s.dropLast(1).all(Char::isDigit) &&
            s.mapIndexed { i, c -> (if (c == 'X') 10 else c - '0') * (10 - i) }.sum() % 11 == 0 -> "978${s.dropLast(1)}".let { it + check13(it) }
        else -> null
    }
}

/** The newest search first, each once, and only a handful. */
fun rememberSearch(recent: List<String>, search: String, limit: Int = 8): List<String> =
    (listOf(search.trim()) + recent.filterNot { it.equals(search.trim(), ignoreCase = true) }).filter { it.isNotEmpty() }.take(limit)

// --- Releases ---

enum class ReleaseSort { BEST, SEEDERS, NEWEST, SMALLEST, LARGEST }

/** [sourceId] and [format] narrow the list; the server's own order is kept for the best match. */
fun shownReleases(all: List<ReleaseCandidate>, sourceId: Int?, format: String?, sort: ReleaseSort): List<ReleaseCandidate> {
    val kept = all.filter { r -> (sourceId == null || r.indexerId == sourceId) && (format == null || r.formats.any { it.equals(format, ignoreCase = true) }) }
    return when (sort) {
        ReleaseSort.BEST -> kept
        ReleaseSort.SEEDERS -> kept.sortedByDescending { it.seeders ?: -1 }
        ReleaseSort.NEWEST -> kept.sortedByDescending { it.publishedAt.orEmpty() }
        ReleaseSort.SMALLEST -> kept.sortedBy { it.sizeBytes ?: Long.MAX_VALUE }
        ReleaseSort.LARGEST -> kept.sortedByDescending { it.sizeBytes ?: -1 }
    }
}

/** The formats on offer, most common first. */
fun releaseFormats(all: List<ReleaseCandidate>): List<String> =
    all.flatMap { r -> r.formats.map { it.uppercase() }.distinct() }.groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }
