package id.arafindev.sipsayacatat

import id.arafindev.sipsayacatat.data.local.BlockJson
import id.arafindev.sipsayacatat.data.local.TextSpanJson
import id.arafindev.sipsayacatat.data.remote.NetworkClientFactory
import id.arafindev.sipsayacatat.data.remote.NoOpAppLogger
import id.arafindev.sipsayacatat.data.remote.dto.LoginRequestDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncNoteItemDto
import id.arafindev.sipsayacatat.data.remote.dto.SyncRequestDto
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthInterceptorAndMoshiTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `auth interceptor attaches bearer token when signed in and omits when guest`() = runTest {
        var activeToken: String? = null
        val api = NetworkClientFactory.createApi(
            baseUrl = server.url("/api/v1/").toString(),
            tokenProvider = { activeToken },
            logger = NoOpAppLogger,
            enableHttpLogging = false
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"status":"ok","timestamp":"2026-12-14T00:00:00.000Z"}""")
        )
        val health = api.getHealth()
        val guestRequest = server.takeRequest()
        assertEquals("ok", health.status)
        assertNull(guestRequest.getHeader("Authorization"))

        activeToken = "jwt-token-123"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"user":{"id":"u1","email":"akmal@example.com","createdAt":"2026-12-14T00:00:00.000Z"}}"""
                )
        )
        val me = api.getCurrentUser()
        val authedRequest = server.takeRequest()
        assertEquals("Bearer jwt-token-123", authedRequest.getHeader("Authorization"))
        assertEquals("akmal@example.com", me.user.email)
    }

    @Test
    fun `moshi deserializes login and sync responses matching api contract`() = runTest {
        val api = NetworkClientFactory.createApi(
            baseUrl = server.url("/api/v1/").toString(),
            tokenProvider = { "jwt-token-123" },
            logger = NoOpAppLogger,
            enableHttpLogging = false
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "token": "signed.jwt.token",
                      "user": {
                        "id": "11111111-2222-4333-8444-555555555555",
                        "email": "akmal@example.com",
                        "createdAt": "2026-12-14T00:00:00.000Z"
                      }
                    }
                    """.trimIndent()
                )
        )
        val authRes = api.login(LoginRequestDto("akmal@example.com", "secretPass123"))
        assertEquals("signed.jwt.token", authRes.token)
        assertEquals("11111111-2222-4333-8444-555555555555", authRes.user.id)

        val loginWire = server.takeRequest()
        assertEquals("/api/v1/auth/login", loginWire.path)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "serverTime": "2026-12-14T01:00:00.000Z",
                      "appliedIds": ["note-1"],
                      "skippedIds": [],
                      "notes": [
                        {
                          "id": "note-1",
                          "title": "Sprint 2 Sync",
                          "blocks": [
                            {
                              "id": "blk_1",
                              "type": "h1",
                              "spans": [{"text": "Hello", "styles": ["bold"]}]
                            }
                          ],
                          "createdAt": "2026-12-14T00:00:00.000Z",
                          "updatedAt": "2026-12-14T00:30:00.000Z",
                          "deletedAt": null
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val syncRes = api.syncNotes(
            SyncRequestDto(
                lastSyncedAt = null,
                changes = listOf(
                    SyncNoteItemDto(
                        id = "note-1",
                        title = "Sprint 2 Sync",
                        blocks = listOf(
                            BlockJson(
                                id = "blk_1",
                                type = "h1",
                                spans = listOf(TextSpanJson("Hello", listOf("bold")))
                            )
                        ),
                        createdAt = "2026-12-14T00:00:00.000Z",
                        updatedAt = "2026-12-14T00:30:00.000Z",
                        deletedAt = null
                    )
                )
            )
        )

        val syncWireBody = server.takeRequest().body.readUtf8()
        assertTrue(syncWireBody.contains("\"lastSyncedAt\":null"))
        assertTrue(syncWireBody.contains("\"deletedAt\":null"))

        assertEquals("2026-12-14T01:00:00.000Z", syncRes.serverTime)
        assertEquals(listOf("note-1"), syncRes.appliedIds)
        assertEquals(1, syncRes.notes.size)
        assertEquals("h1", syncRes.notes.first().blocks.first().type)
        assertNull(syncRes.notes.first().deletedAt)
    }
}
