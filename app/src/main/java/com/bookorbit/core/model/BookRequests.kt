package com.bookorbit.core.model

import kotlinx.serialization.Serializable

/** One book somebody asked for. Mirrors the server's `BookRequestItem`; unused fields are left out. */
@Serializable
data class BookRequest(
    val id: Int,
    val userId: Int,
    val title: String,
    val authors: List<String> = emptyList(),
    val coverUrl: String? = null,
    val language: String? = null,
    val publishedYear: Int? = null,
    val requesterUsername: String = "",
    val requesterName: String = "",
    val mediaKind: String = "ebook",
    val status: String = "pending",
    val narrator: String? = null,
    val note: String? = null,
    val targetLibraryId: Int? = null,
    val targetLibraryName: String? = null,
    val decisionNote: String? = null,
    val matchedBookId: Int? = null,
    val fulfillerUserId: Int? = null,
    val statusReason: String? = null,
    val failureCode: String? = null,
    val download: RequestDownload? = null,
    val dismissed: Boolean = false,
    val companionRequestId: Int? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class BookRequestPage(val items: List<BookRequest> = emptyList(), val total: Int = 0)

/** One attempt at fetching a release for a request. */
@Serializable
data class RequestDownload(
    val id: Int,
    val downloadClientName: String? = null,
    val indexerName: String? = null,
    val releaseTitle: String = "",
    val releaseSizeBytes: Long? = null,
    val status: String = "queued",
    val progressPercent: Double = 0.0,
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val errorMessage: String? = null,
    val completedAt: String? = null,
    val createdAt: String = "",
    val releaseUnits: List<ReleaseUnit>? = null,
)

/** One of several books a finished download turned out to hold. */
@Serializable
data class ReleaseUnit(
    val index: Int = 0,
    val mediaKind: String = "ebook",
    val title: String? = null,
    val contentFileCount: Int = 0,
    val sizeBytes: Long? = null,
)

@Serializable
data class RequestMetadataSource(
    val providerKey: String,
    val providerId: String,
    val providerLabel: String,
    val isbn10: String? = null,
    val isbn13: String? = null,
)

@Serializable
data class RequestHalf(val targetLibraryId: Int? = null)

/**
 * Asking for a book. [mediaKind] is set for one format; [ebook] and [audiobook] only when both are
 * asked for together, which goes to a route of its own.
 */
@Serializable
data class CreateBookRequest(
    val title: String,
    val mediaKind: String? = null,
    val subtitle: String? = null,
    val authors: List<String>? = null,
    val seriesName: String? = null,
    val seriesIndex: Int? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val coverUrl: String? = null,
    val providerKey: String? = null,
    val providerId: String? = null,
    val metadataSources: List<RequestMetadataSource>? = null,
    val selfServe: Boolean? = null,
    val targetLibraryId: Int? = null,
    val ebook: RequestHalf? = null,
    val audiobook: RequestHalf? = null,
)

/** [subscribed] means somebody had already asked for the book, and this person now follows that request. */
@Serializable
data class SubmittedRequest(val request: BookRequest, val subscribed: Boolean = false)

@Serializable
data class SubmittedPair(val ebook: SubmittedRequest, val audiobook: SubmittedRequest)

@Serializable
data class DecideRequest(val decisionNote: String? = null, val targetLibraryId: Int? = null)

@Serializable
data class DeleteFilesRequest(val deleteFiles: Boolean? = null)

@Serializable
data class SelectUnitRequest(val unitIndex: Int)

@Serializable
data class AvailabilityQuery(
    val title: String,
    val mediaKind: String,
    val author: String? = null,
    val isbn13: String? = null,
    val providerKey: String? = null,
    val providerId: String? = null,
)

@Serializable
data class AvailabilityRequest(val items: List<AvailabilityQuery>)

@Serializable
data class RequestAvailability(
    val ownedBookId: Int? = null,
    val existingRequestId: Int? = null,
    val existingRequestStatus: String? = null,
    val alreadySubscribed: Boolean = false,
)

/** Where a request lands when nobody picks a library. */
@Serializable
data class RequestDestination(val libraryId: Int? = null, val libraryName: String? = null)

@Serializable
data class RequestDestinations(
    val ebook: RequestDestination = RequestDestination(),
    val audiobook: RequestDestination = RequestDestination(),
)

/** One record from a book-information provider, as `metadata-fetch/stream` sends it. */
@Serializable
data class MetadataCandidate(
    val provider: String,
    val providerId: String,
    val title: String? = null,
    val displayTitle: String? = null,
    val subtitle: String? = null,
    val authors: List<String>? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val isbn10: String? = null,
    val isbn13: String? = null,
    val seriesName: String? = null,
    val seriesIndex: String? = null,
    val coverUrl: String? = null,
) {
    val shownTitle: String get() = displayTitle ?: title ?: ""
}

// --- Releases ---

/** A release one of the server's sources offers. It carries no download address: the server keeps that. */
@Serializable
data class ReleaseCandidate(
    val indexerId: Int,
    val indexerName: String,
    val guid: String,
    val title: String,
    val infoUrl: String? = null,
    val sizeBytes: Long? = null,
    val seeders: Int? = null,
    val format: String? = null,
    val formats: List<String> = emptyList(),
    val language: String? = null,
    val narrators: List<String> = emptyList(),
    val abridged: Boolean? = null,
    val dramatized: Boolean = false,
    val grabs: Int? = null,
    val hasCover: Boolean = false,
    val fileCount: Int? = null,
    val freeleech: Boolean = false,
    val vipOnly: Boolean = false,
    val alreadyGrabbed: Boolean = false,
    val publishedAt: String? = null,
    val score: Double = 0.0,
    val tierName: String? = null,
) {
    /** A guid is only unique within its source. */
    val key: String get() = "$indexerId|$guid"
}

/** What one source answered with. Sources are whatever plugins and indexers the server has switched on. */
@Serializable
data class SourceStatus(
    val indexerId: Int,
    val indexerName: String,
    val color: String? = null,
    val ok: Boolean = true,
    val count: Int = 0,
    val filtered: Int = 0,
    val failure: String? = null,
    val error: String? = null,
)

@Serializable
data class ReleaseCriteria(
    val title: String = "",
    val authors: List<String> = emptyList(),
    val activeIsbn: String? = null,
    val language: String? = null,
)

@Serializable
data class ReleaseSearch(
    val releases: List<ReleaseCandidate> = emptyList(),
    val criteria: ReleaseCriteria = ReleaseCriteria(),
    val indexers: List<SourceStatus> = emptyList(),
    val uncoveredIndexerCount: Int = 0,
    val enabledIndexerCount: Int = 0,
    val configuredIndexerCount: Int = 0,
    val cached: Boolean = false,
)

@Serializable
data class ReleaseRef(val indexerId: Int, val releaseGuid: String)

@Serializable
data class GrabRequest(val indexerId: Int, val releaseGuid: String, val holdForReview: Boolean? = null)

@Serializable
data class ReleaseFile(val path: String, val sizeBytes: Long? = null, val bookFile: Boolean = false)

@Serializable
data class ReleaseInspection(
    val status: String = "metadata_unavailable",
    val files: List<ReleaseFile> = emptyList(),
    val totalFiles: Int? = null,
    val unitCount: Int = 0,
) {
    /** The one answer that rules a release out: with no book file in it, it can never be filed. */
    val hasNoBook: Boolean get() = status == "no_supported_file"
}

// --- Checking a download before it is filed ---

@Serializable
data class VerificationRow(val field: String, val requested: String? = null, val imported: String? = null, val verdict: String = "unknown")

@Serializable
data class Verification(val score: Double = 0.0, val threshold: Double = 0.0, val passed: Boolean = false, val reason: String = "", val rows: List<VerificationRow> = emptyList())

@Serializable
data class ReviewFile(val fileName: String, val fileSize: Long? = null, val format: String? = null)

@Serializable
data class RequestReview(
    val bookDockFileId: Int? = null,
    val verification: Verification? = null,
    val files: List<ReviewFile> = emptyList(),
    val canFile: Boolean = false,
    val heldOnRequest: Boolean = false,
    val hasCover: Boolean = false,
)
