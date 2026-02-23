package com.vaultpass.android.data.remote

import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class SyncApiClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var apiService: VaultPassApiService
    private lateinit var authInterceptor: AuthInterceptor
    private lateinit var client: SyncApiClient
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Before
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        authInterceptor = AuthInterceptor()

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .build()

        apiService = Retrofit.Builder()
            .baseUrl(mockWebServer.url("/"))
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(VaultPassApiService::class.java)

        client = SyncApiClient(apiService, authInterceptor, json)
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    // -- Register tests --

    @Test
    fun `register returns success on 201`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"jwt-token","user":{"id":1,"email":"test@example.com","created_at":"2026-01-01T00:00:00Z"}}""")
        )

        val result = client.register("test@example.com", "password123")

        assertTrue(result is ApiResult.Success)
        val data = (result as ApiResult.Success).data
        assertEquals("jwt-token", data.token)
        assertEquals("test@example.com", data.user.email)
        assertEquals(1L, data.user.id)
    }

    @Test
    fun `register returns http error on 409 conflict`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"email already taken"}""")
        )

        val result = client.register("test@example.com", "password123")

        assertTrue(result is ApiResult.HttpError)
        val error = result as ApiResult.HttpError
        assertEquals(409, error.code)
        assertEquals("email already taken", error.message)
    }

    // -- Login tests --

    @Test
    fun `login returns success and sets auth token`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"session-jwt","user":{"id":2,"email":"user@example.com","created_at":"2026-01-01T00:00:00Z"}}""")
        )

        val result = client.login("user@example.com", "password123")

        assertTrue(result is ApiResult.Success)
        assertEquals("session-jwt", (result as ApiResult.Success).data.token)

        // Verify auth token was set by making an authenticated request
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":2,"email":"user@example.com","created_at":"2026-01-01T00:00:00Z"}""")
        )
        client.getMe()
        val meRequest = mockWebServer.takeRequest() // login request
        mockWebServer.takeRequest().let { req -> // getMe request
            assertEquals("Bearer session-jwt", req.getHeader("Authorization"))
        }
    }

    @Test
    fun `login returns http error on 401`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"invalid credentials"}""")
        )

        val result = client.login("user@example.com", "wrong-password")

        assertTrue(result is ApiResult.HttpError)
        assertEquals(401, (result as ApiResult.HttpError).code)
        assertEquals("invalid credentials", result.message)
    }

    // -- Auth interceptor tests --

    @Test
    fun `register request does not include auth header`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"t","user":{"id":1,"email":"a@b.com","created_at":"2026-01-01T00:00:00Z"}}""")
        )

        authInterceptor.setToken("existing-token")
        client.register("a@b.com", "pass")

        val request = mockWebServer.takeRequest()
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun `login request does not include auth header`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"t","user":{"id":1,"email":"a@b.com","created_at":"2026-01-01T00:00:00Z"}}""")
        )

        authInterceptor.setToken("existing-token")
        client.login("a@b.com", "pass")

        val request = mockWebServer.takeRequest()
        assertNull(request.getHeader("Authorization"))
    }

    // -- List entries tests --

    @Test
    fun `listEntries returns success with entries`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""[{"entry_id":"abc-123","encrypted_data":"ZW5jcnlwdGVk","version":1,"updated_at":"2026-01-01T00:00:00Z","deleted":false}]""")
        )

        authInterceptor.setToken("jwt")
        val result = client.listEntries()

        assertTrue(result is ApiResult.Success)
        val entries = (result as ApiResult.Success).data
        assertEquals(1, entries.size)
        assertEquals("abc-123", entries[0].entryId)
        assertEquals("ZW5jcnlwdGVk", entries[0].encryptedData)
        assertEquals(1, entries[0].version)
    }

    // -- Create entry tests --

    @Test
    fun `createEntry sends correct request body`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"entry_id":"new-id","encrypted_data":"ZGF0YQ==","version":1,"updated_at":"2026-01-01T00:00:00Z","deleted":false}""")
        )

        authInterceptor.setToken("jwt")
        val request = VaultEntryRequest(
            entryId = "new-id",
            encryptedData = "ZGF0YQ==",
            version = 1,
        )
        val result = client.createEntry(request)

        assertTrue(result is ApiResult.Success)
        val serverRequest = mockWebServer.takeRequest()
        val body = serverRequest.body.readUtf8()
        assertTrue(body.contains("\"entry_id\":\"new-id\""))
        assertTrue(body.contains("\"encrypted_data\":\"ZGF0YQ==\""))
    }

    // -- Delete entry tests --

    @Test
    fun `deleteEntry returns success on 204`() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(204))

        authInterceptor.setToken("jwt")
        val result = client.deleteEntry("entry-id-1")

        assertTrue(result is ApiResult.Success)
    }

    @Test
    fun `deleteEntry returns http error on 404`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"entry not found"}""")
        )

        authInterceptor.setToken("jwt")
        val result = client.deleteEntry("nonexistent")

        assertTrue(result is ApiResult.HttpError)
        assertEquals(404, (result as ApiResult.HttpError).code)
    }

    // -- Sync tests --

    @Test
    fun `sync sends entries and receives response`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"synced_at":"2026-01-15T12:00:00Z","entries":[{"entry_id":"server-entry","encrypted_data":"c2VydmVy","version":2,"updated_at":"2026-01-15T12:00:00Z","deleted":false}],"skipped":0}""")
        )

        authInterceptor.setToken("jwt")
        val request = SyncRequest(
            lastSyncedAt = "2026-01-01T00:00:00Z",
            entries = listOf(
                VaultEntryRequest(
                    entryId = "local-entry",
                    encryptedData = "bG9jYWw=",
                    version = 1,
                )
            ),
        )
        val result = client.sync(request)

        assertTrue(result is ApiResult.Success)
        val data = (result as ApiResult.Success).data
        assertEquals("2026-01-15T12:00:00Z", data.syncedAt)
        assertEquals(1, data.entries.size)
        assertEquals("server-entry", data.entries[0].entryId)
        assertEquals(0, data.skipped)
    }

    // -- Retry tests --

    @Test
    fun `sync retries on 500 and succeeds`() = runTest {
        // First attempt: 500
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"internal server error"}""")
        )
        // Retry: 200
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"synced_at":"2026-01-15T12:00:00Z","entries":[],"skipped":0}""")
        )

        authInterceptor.setToken("jwt")
        val result = client.sync(SyncRequest(entries = emptyList()))

        assertTrue(result is ApiResult.Success)
        assertEquals(2, mockWebServer.requestCount)
    }

    @Test
    fun `sync does not retry on 400`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"invalid request body"}""")
        )

        authInterceptor.setToken("jwt")
        val result = client.sync(SyncRequest(entries = emptyList()))

        assertTrue(result is ApiResult.HttpError)
        assertEquals(400, (result as ApiResult.HttpError).code)
        assertEquals(1, mockWebServer.requestCount)
    }

    // -- ApiResult tests --

    @Test
    fun `ApiResult map transforms success data`() {
        val result: ApiResult<Int> = ApiResult.Success(42)
        val mapped = result.map { it.toString() }

        assertTrue(mapped is ApiResult.Success)
        assertEquals("42", (mapped as ApiResult.Success).data)
    }

    @Test
    fun `ApiResult map preserves HttpError`() {
        val result: ApiResult<Int> = ApiResult.HttpError(404, "not found")
        val mapped = result.map { it.toString() }

        assertTrue(mapped is ApiResult.HttpError)
    }

    @Test
    fun `ApiResult getOrNull returns data on success`() {
        val result: ApiResult<String> = ApiResult.Success("hello")
        assertEquals("hello", result.getOrNull())
    }

    @Test
    fun `ApiResult getOrNull returns null on error`() {
        val result: ApiResult<String> = ApiResult.HttpError(500, "error")
        assertNull(result.getOrNull())
    }

    // -- Network error tests --

    @Test
    fun `network error returns NetworkError result`() = runTest {
        mockWebServer.shutdown() // Force connection failure

        val result = client.register("test@example.com", "pass")

        assertTrue(result is ApiResult.NetworkError)
        assertNotNull((result as ApiResult.NetworkError).exception)
    }

    // -- clearAuthToken tests --

    @Test
    fun `clearAuthToken removes bearer header`() = runTest {
        authInterceptor.setToken("my-token")
        client.clearAuthToken()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":1,"email":"a@b.com","created_at":"2026-01-01T00:00:00Z"}""")
        )
        client.getMe()

        val request = mockWebServer.takeRequest()
        assertNull(request.getHeader("Authorization"))
    }
}
