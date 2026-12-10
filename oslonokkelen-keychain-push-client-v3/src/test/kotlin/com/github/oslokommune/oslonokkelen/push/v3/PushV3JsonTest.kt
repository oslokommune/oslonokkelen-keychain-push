package com.github.oslokommune.oslonokkelen.push.v3

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.time.Instant

internal class PushV3JsonTest {

    @Test
    fun `A list is written as in the example in the guide`() {
        val list = PushList(
            title = "Møterom 3",
            description = "Ta av deg skoene før du går inn.",
            links = listOf(PushList.Link(title = "Se booking", url = "https://booking.example.com/bookings/4711")),
            rules = listOf(
                PushList.Rule(asset = "main-entrance", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00")),
                PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))
            ),
            members = listOf(
                PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = true),
                PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "87654321"), canInviteGuests = false)
            )
        )

        assertJsonEquals(
            """
            {
              "title": "Møterom 3",
              "description": "Ta av deg skoene før du går inn.",
              "links": [{ "title": "Se booking", "url": "https://booking.example.com/bookings/4711" }],
              "rules": [
                { "asset": "main-entrance", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" },
                { "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }
              ],
              "members": [
                { "phoneNumber": { "countryCode": "47", "number": "12345678" }, "canInviteGuests": true },
                { "phoneNumber": { "countryCode": "47", "number": "87654321" }, "canInviteGuests": false }
              ]
            }
            """,
            PushV3Json.encode(list)
        )
    }

    @Test
    fun `A list without a description or links leaves them out, which removes them`() {
        val list = PushList(
            title = "Møterom 3",
            rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
            members = listOf(PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = false))
        )

        assertJsonEquals(
            """
            {
              "title": "Møterom 3",
              "rules": [{ "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }],
              "members": [{ "phoneNumber": { "countryCode": "47", "number": "12345678" }, "canInviteGuests": false }]
            }
            """,
            PushV3Json.encode(list)
        )
    }

    @Test
    fun `The answer in the guide is read with every member and guest`() {
        val list = PushV3Json.decodeList(
            """
            {
              "id": "booking-4711",
              "version": 3,
              "title": "Møterom 3",
              "description": "Ta av deg skoene før du går inn.",
              "links": [{ "title": "Se booking", "url": "https://booking.example.com/bookings/4711" }],
              "rules": [{ "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }],
              "members": [
                {
                  "phoneNumber": { "countryCode": "47", "number": "12345678" },
                  "canInviteGuests": true,
                  "status": "joined",
                  "code": "K7P2QX",
                  "invitedAt": "2026-12-01T09:12:44Z",
                  "joinedAt": "2026-12-01T09:15:02Z",
                  "name": "Kari Nordmann"
                },
                {
                  "phoneNumber": { "countryCode": "47", "number": "87654321" },
                  "canInviteGuests": false,
                  "status": "invited",
                  "code": "M4T9WB",
                  "invitedAt": "2026-12-01T09:12:44Z"
                }
              ],
              "guests": [
                { "invitedBy": { "countryCode": "47", "number": "12345678" }, "joinedAt": "2026-12-02T18:40:11Z", "name": "Ola Nordmann" }
              ]
            }
            """
        )

        assertEquals(
            PushListState(
                id = "booking-4711",
                version = 3,
                title = "Møterom 3",
                description = "Ta av deg skoene før du går inn.",
                links = listOf(PushList.Link(title = "Se booking", url = "https://booking.example.com/bookings/4711")),
                rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
                members = listOf(
                    PushListState.Member(
                        phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"),
                        canInviteGuests = true,
                        status = PushListState.Status.JOINED,
                        code = "K7P2QX",
                        invitedAt = Instant.parse("2026-12-01T09:12:44Z"),
                        joinedAt = Instant.parse("2026-12-01T09:15:02Z"),
                        name = "Kari Nordmann"
                    ),
                    PushListState.Member(
                        phoneNumber = PhoneNumber(countryCode = "47", number = "87654321"),
                        canInviteGuests = false,
                        status = PushListState.Status.INVITED,
                        code = "M4T9WB",
                        invitedAt = Instant.parse("2026-12-01T09:12:44Z")
                    )
                ),
                guests = listOf(
                    PushListState.Guest(
                        invitedBy = PhoneNumber(countryCode = "47", number = "12345678"),
                        joinedAt = Instant.parse("2026-12-02T18:40:11Z"),
                        name = "Ola Nordmann"
                    )
                )
            ),
            list
        )
    }

    @Test
    fun `A list is written with its source version`() {
        val list = PushList(
            title = "Møterom 3",
            rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
            members = listOf(PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = false)),
            sourceVersion = "booking-4711-rev-12"
        )

        assertJsonEquals(
            """
            {
              "title": "Møterom 3",
              "rules": [{ "asset": "room-3", "from": "2026-12-15T15:00:00", "until": "2026-12-15T17:00:00" }],
              "members": [{ "phoneNumber": { "countryCode": "47", "number": "12345678" }, "canInviteGuests": false }],
              "sourceVersion": "booking-4711-rev-12"
            }
            """,
            PushV3Json.encode(list)
        )
    }

    @Test
    fun `The lists are read with their source version, which a list can be without`() {
        val index = PushV3Json.decodeIndex("""{ "lists": [{ "id": "booking-4711", "version": 2, "sourceVersion": "booking-4711-rev-12" }, { "id": "booking-4712", "version": 1 }] }""")

        assertEquals(listOf(ListIndex.Entry("booking-4711", 2, "booking-4711-rev-12"), ListIndex.Entry("booking-4712", 1, null)), index.lists)
    }

    @Test
    fun `A list is read with its source version`() {
        val list = PushV3Json.decodeList("""{ "id": "booking-4711", "version": 2, "title": "Møterom 3", "sourceVersion": "booking-4711-rev-12" }""")

        assertEquals("booking-4711-rev-12", list.sourceVersion)
    }

    @Test
    fun `A property the client doesn't know is ignored, and so is a status it doesn't know`() {
        val list = PushV3Json.decodeList(
            """
            {
              "id": "booking-4711",
              "version": 1,
              "title": "Møterom 3",
              "colour": "green",
              "members": [
                {
                  "phoneNumber": { "countryCode": "47", "number": "12345678" },
                  "canInviteGuests": false,
                  "status": "suspended",
                  "invitedAt": "2026-12-01T09:12:44Z"
                }
              ]
            }
            """
        )

        assertEquals(PushListState.Status.UNKNOWN, list.members.single().status)
    }

    @Test
    fun `Events are read with what kind of thing happened and the member it happened to`() {
        val events = PushV3Json.decodeEvents(
            """
            {
              "events": [
                { "timestamp": 1796116364, "type": "list-created", "title": "Opprettet for første gang (1 nummer)" },
                { "timestamp": 1796116364, "type": "member-invited", "title": "Inviterte +47 12345678", "member": { "countryCode": "47", "number": "12345678" } },
                { "timestamp": 1796116500, "type": "guest-invited", "title": "Kari Nordmann laget en invitasjon for å dele tilgangen", "member": { "countryCode": "47", "number": "12345678" } },
                { "timestamp": 1796116800, "type": "guest-joined", "title": "Ola Nordmann fikk tilgangen delt av Kari Nordmann", "member": { "countryCode": "47", "number": "12345678" } }
              ]
            }
            """
        )

        assertEquals(
            listOf(
                ListEvents.Event(timestamp = Instant.parse("2026-12-01T09:12:44Z"), title = "Opprettet for første gang (1 nummer)", type = ListEvents.Type.LIST_CREATED),
                ListEvents.Event(
                    timestamp = Instant.parse("2026-12-01T09:12:44Z"),
                    title = "Inviterte +47 12345678",
                    type = ListEvents.Type.MEMBER_INVITED,
                    member = PhoneNumber(countryCode = "47", number = "12345678")
                ),
                ListEvents.Event(
                    timestamp = Instant.parse("2026-12-01T09:15:00Z"),
                    title = "Kari Nordmann laget en invitasjon for å dele tilgangen",
                    type = ListEvents.Type.GUEST_INVITED,
                    member = PhoneNumber(countryCode = "47", number = "12345678")
                ),
                ListEvents.Event(
                    timestamp = Instant.parse("2026-12-01T09:20:00Z"),
                    title = "Ola Nordmann fikk tilgangen delt av Kari Nordmann",
                    type = ListEvents.Type.GUEST_JOINED,
                    member = PhoneNumber(countryCode = "47", number = "12345678")
                )
            ),
            events.events
        )
    }

    @Test
    fun `What became of an invitation SMS is read as delivered or failed, with the member it was sent to`() {
        val events = PushV3Json.decodeEvents(
            """
            {
              "events": [
                { "timestamp": 1796116410, "type": "member-invitation-delivered", "title": "SMS-en med invitasjonen ble levert", "member": { "countryCode": "47", "number": "12345678" } },
                { "timestamp": 1796116440, "type": "member-invitation-failed", "title": "SMS-en med invitasjonen kunne ikke leveres", "member": { "countryCode": "47", "number": "87654321" } }
              ]
            }
            """
        )

        assertEquals(
            listOf(
                ListEvents.Event(
                    timestamp = Instant.parse("2026-12-01T09:13:30Z"),
                    title = "SMS-en med invitasjonen ble levert",
                    type = ListEvents.Type.MEMBER_INVITATION_DELIVERED,
                    member = PhoneNumber(countryCode = "47", number = "12345678")
                ),
                ListEvents.Event(
                    timestamp = Instant.parse("2026-12-01T09:14:00Z"),
                    title = "SMS-en med invitasjonen kunne ikke leveres",
                    type = ListEvents.Type.MEMBER_INVITATION_FAILED,
                    member = PhoneNumber(countryCode = "47", number = "87654321")
                )
            ),
            events.events
        )
    }

    @Test
    fun `An event of a type the client doesn't know is unknown, and one from a backend without types is other`() {
        val events = PushV3Json.decodeEvents(
            """
            {
              "events": [
                { "timestamp": 1796116364, "type": "member-sneezed", "title": "Kari Nordmann nøs", "member": { "countryCode": "47", "number": "12345678" } },
                { "timestamp": 1796116364, "title": "Inviterte +47 12345678" }
              ]
            }
            """
        )

        assertEquals(listOf(ListEvents.Type.UNKNOWN, ListEvents.Type.OTHER), events.events.map { event -> event.type })
        assertEquals(listOf(PhoneNumber(countryCode = "47", number = "12345678"), null), events.events.map { event -> event.member })
    }

    @Test
    fun `An error answer is read with its code and message`() {
        val error = PushV3Json.decodeError("""{ "code": "invalid-request", "message": "Unknown asset 'room-9'" }""")

        assertEquals(PushV3Json.Error(code = "invalid-request", message = "Unknown asset 'room-9'"), error)
    }

    @Test
    fun `A body that isn't an error from backend is no error`() {
        assertNull(PushV3Json.decodeError("<html>Bad gateway</html>"))
    }

    @Test
    fun `An error code the client doesn't know is unknown`() {
        assertEquals(PushV3Exception.ErrorCode.UNKNOWN, PushV3Exception.ErrorCode.of("payment-required"))
    }

    private fun assertJsonEquals(expected: String, actual: String) {
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))
    }
}
