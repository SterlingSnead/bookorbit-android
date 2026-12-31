package com.bookorbit.feature.requests

import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.BookRequest
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.MetadataCandidate
import com.bookorbit.core.model.ReleaseCandidate
import com.bookorbit.core.model.RequestDownload
import com.bookorbit.feature.main.NavItem
import com.bookorbit.feature.main.hiddenNavItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestRulesTest {
    private fun user(vararg permissions: String, superuser: Boolean = false) =
        AuthUser(id = 7, username = "u", isSuperuser = superuser, permissions = permissions.toList())

    private fun request(status: String, owner: Int = 7, fulfiller: Int? = null, download: RequestDownload? = null) =
        BookRequest(id = 1, userId = owner, title = "t", status = status, fulfillerUserId = fulfiller, download = download)

    private fun release(guid: String, source: Int = 1, formats: List<String> = listOf("epub"), seeders: Int? = null, size: Long? = null) =
        ReleaseCandidate(indexerId = source, indexerName = "s$source", guid = guid, title = guid, formats = formats, seeders = seeders, sizeBytes = size)

    @Test
    fun `requests are only offered to accounts that may make them`() {
        assertTrue(NavItem.REQUESTS in user().hiddenNavItems())
        assertFalse(NavItem.REQUESTS in user("book_request_access").hiddenNavItems())
        assertFalse(NavItem.REQUESTS in user(superuser = true).hiddenNavItems())
    }

    @Test
    fun `picking a release needs the permission and a request that is waiting for one`() {
        val asks = RequestAccess.of(user("book_request_access"))
        val own = RequestAccess.of(user("book_request_access", "book_request_self_fulfill"))
        val manager = RequestAccess.of(user("book_request_access", "manage_book_requests"))

        assertFalse(asks.canPickRelease(request("approved")))
        assertTrue(own.canPickRelease(request("approved")))
        assertFalse(own.canPickRelease(request("approved", owner = 8)))
        assertTrue(own.canPickRelease(request("approved", owner = 8, fulfiller = 7)))
        assertFalse(own.canPickRelease(request("approved", owner = 7, fulfiller = 8)))
        assertTrue(manager.canPickRelease(request("failed", owner = 8)))
        assertFalse(manager.canPickRelease(request("pending")))
        assertFalse(manager.canPickRelease(request("downloading")))
    }

    @Test
    fun `managers use the queue's address and others their own`() {
        assertEquals("admin/book-requests", RequestAccess.of(user(superuser = true)).base)
        assertEquals("book-request-fulfilment", RequestAccess.of(user("book_request_access", "book_request_self_fulfill")).base)
    }

    @Test
    fun `cancelling is for the owner or whoever drives the request, until it has finished`() {
        val asks = RequestAccess.of(user("book_request_access"))
        assertTrue(asks.canCancel(request("downloading")))
        assertTrue(asks.canCancel(request("failed")))
        assertFalse(asks.canCancel(request("available")))
        assertFalse(asks.canCancel(request("pending", owner = 8)))
    }

    @Test
    fun `steps match how far the request came`() {
        assertEquals(2, request("approved").step())
        assertEquals(5, request("needs_review").step())
        assertEquals(6, request("available").step())
        assertEquals(3, request("failed").step())
        assertEquals(4, request("failed", download = RequestDownload(1)).step())
        assertEquals(5, request("failed", download = RequestDownload(1, completedAt = "2026-01-01T00:00:00Z")).step())
    }

    @Test
    fun `queue sections come in working order`() {
        val sections = queueSections(listOf(request("downloading"), request("failed"), request("approved"), request("needs_review"), request("pending")))
        assertEquals(listOf(QueueSection.CHECK, QueueSection.APPROVE, QueueSection.RELEASE, QueueSection.MOVING), sections.keys.toList())
        assertEquals(2, sections[QueueSection.RELEASE]!!.size)
    }

    @Test
    fun `one book from several providers is one result`() {
        val matches = groupMatches(
            listOf(
                MetadataCandidate("a", "1", title = "Les Misérables", authors = listOf("Victor Hugo"), publishedYear = 1987),
                MetadataCandidate("b", "2", title = "les miserables", authors = listOf("Victor  Hugo"), publishedYear = 1862, coverUrl = "https://x/c.jpg", isbn10 = "0306406152"),
                MetadataCandidate("b", "3", title = "Notre-Dame", authors = listOf("Victor Hugo"), coverUrl = "file:///etc/passwd"),
                MetadataCandidate("c", "4"),
            ),
        )
        assertEquals(listOf("les miserables", "Notre-Dame"), matches.map { it.title })
        assertEquals(1862, matches[0].year)
        assertEquals("9780306406157", matches[0].isbn13)
        assertEquals("https://x/c.jpg", matches[0].coverUrl)
        assertNull(matches[1].coverUrl)
    }

    @Test
    fun `titles in other alphabets stay apart`() {
        assertEquals(2, groupMatches(listOf(MetadataCandidate("a", "1", title = "Война и мир"), MetadataCandidate("a", "2", title = "Идиот"))).size)
        assertEquals(2, groupMatches(listOf(MetadataCandidate("a", "1", title = "!!!"), MetadataCandidate("a", "2", title = "???"))).size)
    }

    @Test
    fun `only real isbns are searched as one`() {
        assertEquals("9780306406157", isbn13("978-0-306-40615-7"))
        assertEquals("9780306406157", isbn13("0-306-40615-2"))
        assertNull(isbn13("9780306406158"))
        assertNull(isbn13("1984"))
        assertNull(isbn13(null))
    }

    @Test
    fun `libraries only take the kinds they allow`() {
        fun library(vararg formats: String, readOnly: Boolean = false) = Library(id = 1, name = "l", createdAt = "", updatedAt = "", readOnly = readOnly, allowedFormats = formats.toList())
        assertTrue(library().takes(AUDIOBOOK))
        assertFalse(library("epub", "pdf").takes(AUDIOBOOK))
        assertTrue(library("epub", "M4B").takes(AUDIOBOOK))
        assertFalse(library("m4b").takes(EBOOK))
        assertFalse(library(readOnly = true).takes(EBOOK))
    }

    @Test
    fun `releases filter by source and by any format they hold`() {
        val all = listOf(release("a", 1, listOf("epub", "mobi"), 2, 30), release("b", 2, listOf("PDF"), 9, 10), release("c", 1, listOf("azw3", "epub"), null, null))
        assertEquals(listOf("a", "b", "c"), shownReleases(all, null, null, ReleaseSort.BEST).map { it.guid })
        assertEquals(listOf("a", "c"), shownReleases(all, 1, null, ReleaseSort.BEST).map { it.guid })
        assertEquals(listOf("a"), shownReleases(all, null, "MOBI", ReleaseSort.BEST).map { it.guid })
        assertEquals(listOf("b", "a", "c"), shownReleases(all, null, null, ReleaseSort.SEEDERS).map { it.guid })
        assertEquals(listOf("b", "a", "c"), shownReleases(all, null, null, ReleaseSort.SMALLEST).map { it.guid })
        assertEquals(listOf("EPUB", "AZW3", "MOBI", "PDF"), releaseFormats(all))
    }

    @Test
    fun `recent searches keep the newest once`() {
        assertEquals(listOf("Moss", "Dune"), rememberSearch(listOf("Dune", "moss"), " Moss "))
        assertEquals(8, rememberSearch((1..8).map { "s$it" }, "new").size)
    }
}
