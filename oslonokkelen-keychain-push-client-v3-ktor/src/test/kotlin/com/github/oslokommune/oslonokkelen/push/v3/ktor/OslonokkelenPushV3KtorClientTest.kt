package com.github.oslokommune.oslonokkelen.push.v3.ktor

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.ListIndex
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushV3ClientConfig
import com.github.oslokommune.oslonokkelen.push.v3.PushV3Exception
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.URI
import kotlin.time.Instant

internal class OslonokkelenPushV3KtorClientTest {

    private val requests = mutableListOf<HttpRequestData>()

    @Test
    fun `A request is sent to the system's path with the client's credentials`() = runTest {
        val client = clientAnswering { respondJson(HttpStatusCode.OK, """{ "lists": [{ "id": "booking-4711", "version": 3 }] }""") }

        val index = client.listLists()

        val request = requests.single()
        assertEquals(ListIndex(listOf(ListIndex.Entry(id = "booking-4711", version = 3))), index)
        assertEquals("https://backend.example.com/api/push/v3/systems/origo-booking/lists", request.url.toString())
        assertEquals("booking-client", request.headers["X-Client-Id"])
        assertEquals("secret-of-the-booking-client", request.headers["X-Client-Secret"])
    }

    @Test
    fun `The system is read with what each asset opens and an image of it when backend has one`() = runTest {
        val client = clientAnswering {
            respondJson(
                HttpStatusCode.OK,
                """
                {
                  "id": "origo-booking",
                  "name": "Origo Booking",
                  "assets": [
                    {
                      "id": "main-entrance",
                      "opens": [{ "name": "Deichman Tøyen: Hovedinngang", "imageUri": "https://images.example.com/deichman-toyen.jpg" }]
                    },
                    { "id": "room-3", "opens": [{ "name": "Deichman Tøyen: Møterom 3" }] }
                  ],
                  "limits": { "maxMembersPerList": 100, "maxRulesPerList": 3000, "maxLinksPerList": 5 }
                }
                """
            )
        }

        val description = client.describeSystem()

        assertEquals(
            SystemDescription(
                id = "origo-booking",
                name = "Origo Booking",
                assets = listOf(
                    SystemDescription.Asset(
                        id = "main-entrance",
                        opens = listOf(SystemDescription.Operation(name = "Deichman Tøyen: Hovedinngang", imageUri = "https://images.example.com/deichman-toyen.jpg"))
                    ),
                    SystemDescription.Asset(
                        id = "room-3",
                        opens = listOf(SystemDescription.Operation(name = "Deichman Tøyen: Møterom 3", imageUri = null))
                    )
                ),
                limits = SystemDescription.Limits(maxMembersPerList = 100, maxRulesPerList = 3000, maxLinksPerList = 5)
            ),
            description
        )
        assertEquals("https://backend.example.com/api/push/v3/systems/origo-booking", requests.single().url.toString())
    }

    @Test
    fun `A list is pushed as JSON to its own path, and a new list is answered as created`() = runTest {
        val client = clientAnswering { respondJson(HttpStatusCode.Created, LIST_ANSWER) }

        val result = client.pushList(
            "booking-4711",
            PushList(
                title = "Møterom 3",
                rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
                members = listOf(PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = false))
            )
        )

        val request = requests.single()
        assertEquals("PUT https://backend.example.com/api/push/v3/systems/origo-booking/lists/booking-4711", "${request.method.value} ${request.url}")
        assertEquals(
            Json.parseToJsonElement(
                """
                {
                  "title": "Møterom 3",
                  "rules": [{ "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }],
                  "members": [{ "phoneNumber": { "countryCode": "47", "number": "12345678" }, "canInviteGuests": false }]
                }
                """
            ),
            Json.parseToJsonElement((request.body as TextContent).text)
        )
        assertEquals(true to 1L, result.created to result.list.version)
    }

    @Test
    fun `A list that is replaced is answered as not created`() = runTest {
        val client = clientAnswering { respondJson(HttpStatusCode.OK, LIST_ANSWER) }

        val result = client.pushList(
            "booking-4711",
            PushList(
                title = "Møterom 3",
                rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
                members = listOf(PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = false))
            )
        )

        assertEquals(false, result.created)
    }

    @Test
    fun `A list that doesn't exist is found as null`() = runTest {
        val client = clientAnswering {
            respondJson(HttpStatusCode.NotFound, """{ "code": "unknown-list", "message": "The system origo-booking has no list 'booking-4711'" }""")
        }

        assertNull(client.findList("booking-4711"))
    }

    @Test
    fun `The events of a list are read with their times from epoch seconds`() = runTest {
        val client = clientAnswering {
            respondJson(
                HttpStatusCode.OK,
                """
                {
                  "events": [
                    { "timestamp": 1796116364, "type": "member-invited", "title": "Inviterte +47 12345678", "member": { "countryCode": "47", "number": "12345678" } },
                    { "timestamp": 1796116502, "type": "member-joined", "title": "Knyttet nummer +47 12345678 til Kari Nordmann", "member": { "countryCode": "47", "number": "12345678" } }
                  ]
                }
                """
            )
        }

        val listEvents = client.findListEvents("booking-4711")
        val member = PhoneNumber(countryCode = "47", number = "12345678")

        assertEquals(
            ListEvents(
                events = listOf(
                    ListEvents.Event(timestamp = Instant.parse("2026-12-01T09:12:44Z"), title = "Inviterte +47 12345678", type = ListEvents.Type.MEMBER_INVITED, member = member),
                    ListEvents.Event(timestamp = Instant.parse("2026-12-01T09:15:02Z"), title = "Knyttet nummer +47 12345678 til Kari Nordmann", type = ListEvents.Type.MEMBER_JOINED, member = member)
                )
            ),
            listEvents
        )
        assertEquals("https://backend.example.com/api/push/v3/systems/origo-booking/lists/booking-4711/events", requests.single().url.toString())
    }

    @Test
    fun `The events of a list that doesn't exist are found as null`() = runTest {
        val client = clientAnswering {
            respondJson(HttpStatusCode.NotFound, """{ "code": "unknown-list", "message": "The system origo-booking has no list 'booking-4711'" }""")
        }

        assertNull(client.findListEvents("booking-4711"))
    }

    @Test
    fun `A list id is sent as one path segment, whatever it contains`() = runTest {
        val client = clientAnswering {
            respondJson(HttpStatusCode.BadRequest, """{ "code": "invalid-request", "message": "A list id is 1-40 characters" }""")
        }

        assertThrows<PushV3Exception> { client.findList("../booking 4711") }

        assertEquals("https://backend.example.com/api/push/v3/systems/origo-booking/lists/..%2Fbooking%204711", requests.single().url.toString())
    }

    @Test
    fun `An error answer is thrown with its status, code, message and trace id`() = runTest {
        val client = clientAnswering {
            respond(
                content = """{ "code": "invalid-request", "message": "Invalid phone number '1234': expected 5-13 digits" }""",
                status = HttpStatusCode.BadRequest,
                headers = headersOf(HttpHeaders.ContentType to listOf("application/json"), "X-Trace-Id" to listOf("4bf92f3577b34da6"))
            )
        }

        val ex = assertThrows<PushV3Exception> { client.describeSystem() }

        assertEquals(
            "400 invalid-request: Invalid phone number '1234': expected 5-13 digits [trace-id: 4bf92f3577b34da6]",
            ex.message
        )
        assertEquals(PushV3Exception.ErrorCode.INVALID_REQUEST, ex.code)
    }

    @Test
    fun `An answer that isn't an error from backend is thrown as unknown`() = runTest {
        val client = clientAnswering { respond(content = "<html>Bad gateway</html>", status = HttpStatusCode.BadGateway) }

        val ex = assertThrows<PushV3Exception> { client.listLists() }

        assertEquals("502 unknown: Unexpected answer 502 Bad Gateway without an error from backend [trace-id: none]", ex.message)
    }

    @Test
    fun `A deleted list is answered with no content`() = runTest {
        val client = clientAnswering { respond(content = "", status = HttpStatusCode.NoContent) }

        client.deleteList("booking-4711")

        assertEquals("DELETE https://backend.example.com/api/push/v3/systems/origo-booking/lists/booking-4711", requests.single().let { "${it.method.value} ${it.url}" })
    }

    private fun clientAnswering(answer: MockRequestHandleScope.() -> HttpResponseData): OslonokkelenPushV3KtorClient {
        val engine = MockEngine { request ->
            requests.add(request)
            answer()
        }

        return OslonokkelenPushV3KtorClient(
            client = HttpClient(engine),
            config = PushV3ClientConfig(
                baseUri = URI.create("https://backend.example.com/"),
                systemId = "origo-booking",
                clientId = "booking-client",
                clientSecret = "secret-of-the-booking-client"
            )
        )
    }

    private fun MockRequestHandleScope.respondJson(status: HttpStatusCode, body: String): HttpResponseData {
        return respond(content = body, status = status, headers = headersOf(HttpHeaders.ContentType, "application/json"))
    }

    companion object {
        private const val LIST_ANSWER = """
            {
              "id": "booking-4711",
              "version": 1,
              "title": "Møterom 3",
              "rules": [{ "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }],
              "members": [
                {
                  "phoneNumber": { "countryCode": "47", "number": "12345678" },
                  "canInviteGuests": false,
                  "status": "invited",
                  "code": "K7P2QX",
                  "invitedAt": "2026-12-01T09:12:44Z"
                }
              ],
              "guests": []
            }
        """
    }
}
