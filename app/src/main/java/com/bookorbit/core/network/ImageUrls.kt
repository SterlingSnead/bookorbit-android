package com.bookorbit.core.network

import com.bookorbit.core.auth.SessionManager
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds absolute cover/author-thumbnail image URLs for Coil. Auth is supplied by the [ImageClient]
 * OkHttp client's interceptor, so no per-request headers are needed here.
 */
@Singleton
class ImageUrls @Inject constructor(
    private val session: SessionManager,
) {
    private fun base(): String = "${session.serverUrl.orEmpty()}/api/v1"

    fun cover(bookId: Int): String = "${base()}/books/$bookId/cover"

    fun thumbnail(bookId: Int): String = "${base()}/books/$bookId/thumbnail"

    fun authorThumbnail(authorId: Int): String = "${base()}/authors/$authorId/thumbnail"

    /** One page of a comic file, rendered by the server (works for CBZ, CBR and CB7). */
    fun comicPage(fileId: Int, index: Int): String = "${base()}/cbz/files/$fileId/pages/$index"

    /** A release's cover, fetched by the server because its source may need the server's own sign-in. */
    fun releaseCover(base: String, requestId: Int, indexerId: Int, guid: String): String =
        "${base()}/$base/$requestId/releases/cover?indexerId=$indexerId&releaseGuid=${URLEncoder.encode(guid, "UTF-8")}"

    /** The cover found inside a download that is waiting to be checked. */
    fun requestReviewCover(base: String, requestId: Int): String = "${base()}/$base/$requestId/review/cover"

    fun bookDockCover(fileId: Int): String = "${base()}/book-dock/files/$fileId/cover"
}
