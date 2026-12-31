package com.bookorbit.feature.requests

import com.bookorbit.core.appinfo.AppInfoRepository
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.AppInfo
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.MetadataCandidate
import com.bookorbit.core.model.ReleaseCandidate
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.network.AuthInterceptor
import com.bookorbit.core.network.BaseUrlInterceptor
import com.bookorbit.ui.UiText
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Checks the exact messages sent to the server, which refuses any field it doesn't know. */
class RequestsRepositoryTest {
    private val server = MockWebServer()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
    private val session = mockk<SessionManager>()
    private val info = MutableStateFlow<AppInfo?>(AppInfo("1", features = listOf("book-request-pairs", "book-request-review-hold")))
    private lateinit var client: OkHttpClient
    private lateinit var repo: RequestsRepository
    private val made = """{"request":{"id":5,"userId":7,"title":"Dune","status":"approved","seriesIndex":null},"subscribed":false}"""
    private val match = groupMatches(listOf(MetadataCandidate("google", "g1", title = "Dune", authors = listOf("Frank Herbert"), seriesIndex = "1.5", isbn13 = "9780306406157"))).single()

    @Before
    fun setUp() {
        server.start()
        every { session.serverUrl } answers { server.url("/orbit").toString() }
        every { session.accessToken } returns "secret"
        every { session.currentUser } returns AuthUser(7, "u", isSuperuser = true)
        client = OkHttpClient.Builder().addInterceptor(BaseUrlInterceptor(session)).addInterceptor(AuthInterceptor(session)).build()
        val api = Retrofit.Builder().baseUrl("http://localhost/").client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(ApiService::class.java)
        val appInfo = mockk<AppInfoRepository> { every { appInfo } returns info }
        repo = RequestsRepository(api, session, appInfo, client, json)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    private fun sent(): Pair<String, JsonObject> = server.takeRequest().let { it.path!! to json.parseToJsonElement(it.body.readUtf8()).jsonObject }

    @Test
    fun `one format goes to the plain route, without empty fields`() = runBlocking {
        answer(made)
        val result = repo.submit(match.toRequest("en", chooseRelease = true), RequestFormat.AUDIOBOOK_ONLY, 3)
        val (path, body) = sent()
        assertEquals("/orbit/api/v1/book-requests", path)
        assertEquals("\"audiobook\"", body["mediaKind"].toString())
        assertEquals("1", body["seriesIndex"].toString())
        assertEquals("true", body["selfServe"].toString())
        assertEquals("3", body["targetLibraryId"].toString())
        assertFalse("coverUrl" in body || "ebook" in body || "isbn10" in body)
        assertEquals(5, result.single().id)
    }

    @Test
    fun `both formats go together, each with its library`() = runBlocking {
        answer("""{"ebook":$made,"audiobook":$made}""")
        assertEquals(2, repo.submit(match.toRequest(null, chooseRelease = false), RequestFormat.BOTH, 3).size)
        val (path, body) = sent()
        assertEquals("/orbit/api/v1/book-requests/pairs", path)
        assertEquals("""{"targetLibraryId":3}""", body["ebook"].toString())
        assertFalse("mediaKind" in body || "selfServe" in body || "language" in body || "targetLibraryId" in body)
    }

    @Test
    fun `a typed request names no provider`() {
        val typed = groupMatches(listOf(MetadataCandidate("", "", title = "Odd Zine"))).single().toRequest("en", false)
        assertNull(typed.providerKey)
        assertTrue(typed.metadataSources!!.isEmpty())
    }

    @Test
    fun `picking a release names it and nothing else`() = runBlocking {
        val release = ReleaseCandidate(indexerId = 4, indexerName = "My plugin", guid = "https://x/1?a=b", title = "Dune")
        answer("""{"id":5,"userId":7,"title":"Dune","status":"grabbed"}""")
        repo.grab(5, release, hold = false)
        val (path, body) = sent()
        assertEquals("/orbit/api/v1/admin/book-requests/5/grab", path)
        assertEquals("""{"indexerId":4,"releaseGuid":"https://x/1?a=b"}""", body.toString())

        every { session.currentUser } returns AuthUser(7, "u", permissions = listOf("book_request_access", "book_request_self_fulfill"))
        answer("""{"id":5,"userId":7,"title":"Dune","status":"grabbed"}""")
        repo.grab(5, release, hold = true)
        val (ownPath, held) = sent()
        assertEquals("/orbit/api/v1/book-request-fulfilment/5/grab", ownPath)
        assertEquals("true", held["holdForReview"].toString())
    }

    @Test
    fun `any language is sent as null, not left out`() = runBlocking {
        answer("""{"releases":[],"criteria":{"title":"Dune","authors":[],"language":null},"indexers":[]}""")
        repo.searchReleases(5, "Dune", " ", anyLanguage = true)
        val (path, body) = sent()
        assertEquals("/orbit/api/v1/admin/book-requests/5/releases/search", path)
        assertEquals(JsonNull, body["language"])
        assertEquals(JsonNull, body["isbn"])
        assertEquals("[]", body["authors"].toString())
        assertFalse("language" in searchWords("Dune", "", anyLanguage = false).jsonObject)
    }

    @Test
    fun `search reads the books and skips the status events`() = runBlocking {
        answer("event: provider-status\nid: 1\ndata: {\"provider\":\"google\",\"outcome\":\"ok\"}\n\nid: 2\ndata: {\"provider\":\"google\",\"providerId\":\"1\",\"title\":\"Dune\"}\n\ndata: broken\n\ndata: {\"provider\":\"b\",\"providerId\":\"2\",\"title\":\"Dune 2\"}\n\n")
        val found = repo.search("Dune & more", "", null, listOf("ebook", "audiobook")).toList()
        assertEquals(listOf("Dune", "Dune 2"), found.map { it.title })
        val request = server.takeRequest()
        assertEquals("/orbit/api/v1/metadata-fetch/stream?title=Dune%20%26%20more&mediaKinds=ebook%2Caudiobook", request.path)
        assertEquals("Bearer secret", request.getHeader("Authorization"))
    }

    @Test
    fun `the server's own words explain a refusal`() = runBlocking {
        answer("""{"message":"Set a destination library on this request before grabbing a release","statusCode":400}""", 400)
        val error = runCatching { repo.fileIt(5) }.exceptionOrNull()!!
        assertEquals(UiText.raw("Set a destination library on this request before grabbing a release"), repo.explain(error))
        assertEquals("first", serverMessage("""{"message":["first","second"]}""", json))
        assertNull(serverMessage("<html>", json))
    }

    @Test
    fun `covers from other sites never get the sign-in token`() {
        val elsewhere = MockWebServer().apply { start(); enqueue(MockResponse()) }
        answer("ok")
        val images = OkHttpClient.Builder().addInterceptor(AuthInterceptor(session)).build()
        images.newCall(Request.Builder().url(elsewhere.url("/cover.jpg")).build()).execute().close()
        images.newCall(Request.Builder().url(server.url("/orbit/api/v1/books/1/cover")).build()).execute().close()
        assertNull(elsewhere.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer secret", server.takeRequest().getHeader("Authorization"))
        elsewhere.shutdown()
    }
}
