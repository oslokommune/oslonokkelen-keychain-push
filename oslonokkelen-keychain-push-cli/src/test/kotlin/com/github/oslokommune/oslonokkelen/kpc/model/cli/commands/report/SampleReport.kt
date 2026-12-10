package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * A made-up system with a bit of everything the report can show: lists that give access now, later and no longer,
 * members who haven't joined, an invitation SMS that didn't arrive, guests, a course of ten evenings, an asset that opens nothing, a list near its limit,
 * and events of every type next to the ones from before backend gave them types. [SampleReportTest] writes it to a
 * file to look at.
 */
internal object SampleReport {

    private val oslo = TimeZone.of("Europe/Oslo")

    /** A Tuesday, at 13:00 in Oslo. */
    private val generatedAt = Instant.parse("2026-12-01T12:00:00Z")

    /** Backend says what kind of thing happened from here on. What is older is [ListEvents.Type.OTHER]. */
    private val typesSince = Instant.parse("2026-10-01T00:00:00Z")

    private val names = listOf(
        "Kari Nordmann", "Ola Hansen", "Ingrid Johansen", "Lars Olsen", "Nora Larsen", "Emil Andersen", "Sofie Pedersen", "Jakob Nilsen",
        "Emma Kristiansen", "Henrik Jensen", "Ida Karlsen", "Magnus Johnsen", "Thea Pettersen", "Oskar Eriksen", "Maja Berg", "Filip Haugen"
    )

    private val system = SystemDescription(
        id = "origo-booking",
        name = "Origo Booking",
        assets = listOf(
            asset("gym", "Tøyen aktivitetshus: Gymsal"),
            asset("main-entrance", "Deichman Tøyen: Hovedinngang"),
            asset("office-2", "Tøyen aktivitetshus: Hovedinngang", "Tøyen aktivitetshus: Kontor 2. etasje"),
            asset("room-3", "Deichman Tøyen: Møterom 3"),
            asset("sauna"),
            asset("storage", "Tøyen aktivitetshus: Lager"),
            asset("workshop", "Deichman Tøyen: Verksted")
        ),
        limits = SystemDescription.Limits(maxMembersPerList = 100, maxRulesPerList = 3000, maxLinksPerList = 5)
    )

    val report: Report = Report(
        system = system,
        backendUri = "https://api.prod.citykey.oslo.systems",
        generatedAt = generatedAt,
        timeZone = oslo,
        keystudioUri = KeystudioLinks.PROD,
        lists = listOf(
            list(
                id = "booking-4702",
                title = "Møterom 3",
                created = "2026-11-27T10:14",
                rules = rules("2026-12-01T12:00", "2026-12-01T15:00", "main-entrance", "room-3"),
                members = listOf(member(1, joinedAfter = 4.minutes, guests = true), member(2, joinedAfter = 3.hours), member(3))
            ),
            list(
                id = "booking-4711",
                title = "Møterom 3",
                description = "Ta av deg skoene før du går inn.",
                links = listOf(PushList.Link(title = "Se booking", url = "https://booking.example.com/bookings/4711")),
                created = "2026-11-30T09:12",
                rules = rules("2026-12-15T15:00", "2026-12-15T17:00", "main-entrance", "room-3"),
                members = listOf(member(4, joinedAfter = 3.minutes, guests = true), member(5)),
                guests = listOf(guest(4, "Ola Nordmann", "2026-11-30T18:40")),
                more = listOf(
                    event("2026-11-30T09:13", ListEvents.Type.MEMBER_INVITATION_DELIVERED, "SMS-en med invitasjonen ble levert", member = 5),
                    event("2026-11-30T13:05", ListEvents.Type.RULES_CHANGED, "Tilgangen gjelder nå fra 15.12.2026 15:00 til 15.12.2026 17:00"),
                    event("2026-11-30T13:05", ListEvents.Type.MEMBER_CAN_INVITE_GUESTS_CHANGED, "Invitasjonen til ${phoneNumber(5)} gir ikke lenger lov til å dele tilgangen videre", member = 5),
                    event("2026-11-30T14:20", ListEvents.Type.MEMBER_REMOVED, "Invitasjonen til ${phoneNumber(7)} ble kansellert", member = 7),
                    event("2026-11-30T15:02", ListEvents.Type.OTHER, "Beskrivelsen ble endret i Keystudio")
                )
            ),
            list(
                id = "booking-4720",
                title = "Verksted, helgeleie",
                created = "2026-12-01T08:30",
                rules = rules("2026-12-19T16:00", "2026-12-21T10:00", "main-entrance", "workshop"),
                members = listOf(member(6, guests = true)),
                more = listOf(event("2026-12-01T08:31", ListEvents.Type.MEMBER_INVITATION_FAILED, "SMS-en med invitasjonen kunne ikke leveres", member = 6))
            ),
            list(
                id = "course-yoga-h26",
                title = "Yoga høst 2026",
                description = "Ta med egen matte. Døren åpner et kvarter før timen starter.",
                links = listOf(
                    PushList.Link(title = "Kursside", url = "https://booking.example.com/courses/yoga-h26"),
                    PushList.Link(title = "Ring oss", url = "tel:+4721802180")
                ),
                created = "2026-09-21T14:02",
                rules = (0 until 10).flatMap { week ->
                    val day = LocalDate.parse("2026-09-29").plus(week * 7, DateTimeUnit.DAY)
                    rules(day.atTime(17, 45).toString(), day.atTime(19, 30).toString(), "gym")
                },
                members = (10 until 22).map { number -> member(number, joinedAfter = if (number == 17) null else (number * 7).hours, guests = number % 3 == 0) },
                guests = listOf(guest(12, "Mari Nordmann", "2026-10-05T19:01"), guest(12, "Per Hansen", "2026-10-12T16:20"), guest(15, "Anne Lie", "2026-11-02T08:44")),
                // Someone who signed up late, shared the key twice and then left the course
                more = listOf(
                    event("2026-11-03T09:00", ListEvents.Type.MEMBER_INVITED, "Inviterte ${phoneNumber(23)} (kan dele videre)", member = 23),
                    event("2026-11-03T09:26", ListEvents.Type.MEMBER_JOINED, "Knyttet nummer ${phoneNumber(23)} til Jonas Lie", member = 23),
                    event("2026-11-03T17:05", ListEvents.Type.GUEST_INVITED, "Jonas Lie laget en invitasjon for å dele tilgangen", member = 23),
                    event("2026-11-03T17:31", ListEvents.Type.GUEST_JOINED, "Eva Lie fikk tilgangen delt av Jonas Lie", member = 23),
                    event("2026-11-10T20:14", ListEvents.Type.GUEST_INVITED, "Jonas Lie laget en invitasjon for å dele tilgangen", member = 23),
                    event("2026-11-17T08:12", ListEvents.Type.MEMBER_REMOVED, "Jonas Lie mistet tilgang", member = 23),
                    event("2026-11-17T08:12", ListEvents.Type.GUEST_REMOVED, "Eva Lie mistet tilgangen delt av Jonas Lie", member = 23),
                    event("2026-11-17T08:12", ListEvents.Type.GUEST_INVITATION_CANCELLED, "Invitasjon delt av Jonas Lie ble kansellert", member = 23)
                )
            ),
            list(
                id = "tenancy-kontor-2",
                title = "Kontorfellesskap 2. etasje",
                created = "2026-01-02T08:00",
                rules = rules("2026-01-01T00:00", "2027-12-31T23:59", "office-2", "storage"),
                members = (30 until 38).map { number -> member(number, joinedAfter = (number - 29).days, guests = true) },
                guests = listOf(guest(31, "Vaktmester Vik", "2026-03-11T07:15"))
            ),
            list(
                id = "rental-sauna-118",
                title = "Badstue, kveldsleie",
                created = "2026-11-30T20:05",
                rules = rules("2026-12-01T16:00", "2026-12-01T22:00", "main-entrance", "sauna"),
                members = listOf(member(40), member(41, joinedAfter = 10.minutes)),
                // The invitation didn't arrive, and the reminder the next morning did
                more = listOf(
                    event("2026-11-30T20:06", ListEvents.Type.MEMBER_INVITATION_FAILED, "SMS-en med invitasjonen kunne ikke leveres", member = 40),
                    event("2026-11-30T20:06", ListEvents.Type.MEMBER_INVITATION_DELIVERED, "SMS-en med invitasjonen ble levert", member = 41),
                    event("2026-12-01T10:00", ListEvents.Type.MEMBER_INVITATION_DELIVERED, "Påminnelsen ble levert", member = 40)
                )
            ),
            list(
                id = "membership-verksted",
                title = "Verkstedmedlemmer 2026",
                created = "2026-01-05T12:00",
                rules = rules("2026-01-05T07:00", "2026-12-31T23:00", "main-entrance", "workshop"),
                members = (100 until 196).map { number -> member(number, joinedAfter = if (number % 9 == 0) null else (number - 90).hours) }
            ),
            list(
                id = "booking-4650",
                title = "Gymsal, bursdag",
                created = "2026-11-10T11:30",
                rules = rules("2026-11-21T12:00", "2026-11-21T16:00", "gym"),
                members = listOf(member(50, joinedAfter = 2.days, guests = true)),
                guests = listOf(guest(50, "Tante Solveig", "2026-11-20T21:10"), guest(50, "Onkel Arne", "2026-11-21T11:52"))
            ),
            list(
                id = "booking-4688",
                title = "Møterom 3",
                created = "2026-11-25T15:45",
                rules = rules("2026-11-29T09:00", "2026-11-29T11:00", "main-entrance", "room-3"),
                members = listOf(member(51))
            )
        )
    )

    private fun asset(id: String, vararg opens: String): SystemDescription.Asset {
        return SystemDescription.Asset(
            id = id,
            opens = opens.map { name -> SystemDescription.Operation(name = name, imageUri = "https://images.example.com/${name.hashCode()}.jpg".takeIf { name.length % 3 != 0 }) }
        )
    }

    private fun rules(from: String, until: String, vararg assets: String): List<PushList.Rule> {
        return assets.map { asset -> PushList.Rule(asset = asset, from = LocalDateTime.parse(from), until = LocalDateTime.parse(until)) }
    }

    /**
     * A member who hasn't been invited yet: [list] sets that to when the list was made.
     */
    private class MemberSeed(val number: Int, val joinedAfter: Duration?, val guests: Boolean)

    private fun member(number: Int, joinedAfter: Duration? = null, guests: Boolean = false): MemberSeed {
        return MemberSeed(number, joinedAfter, guests)
    }

    private fun phoneNumber(number: Int): PhoneNumber {
        return PhoneNumber(countryCode = "47", number = (40000000 + number * 104729).toString())
    }

    private fun guest(invitedBy: Int, name: String, joinedAt: String): PushListState.Guest {
        return PushListState.Guest(invitedBy = phoneNumber(invitedBy), joinedAt = LocalDateTime.parse(joinedAt).toInstant(oslo), name = name)
    }

    private fun event(
        at: String,
        type: ListEvents.Type,
        title: String,
        member: Int? = null
    ): ListEvents.Event {
        return event(LocalDateTime.parse(at).toInstant(oslo), type, title, member?.let { number -> phoneNumber(number) })
    }

    /**
     * An event as backend answers it: with its type and member, or as [ListEvents.Type.OTHER] with neither when it
     * is from before [typesSince].
     */
    private fun event(
        at: Instant,
        type: ListEvents.Type,
        title: String,
        member: PhoneNumber? = null
    ): ListEvents.Event {
        return if (at < typesSince) {
            ListEvents.Event(timestamp = at, title = title)
        } else {
            ListEvents.Event(timestamp = at, title = title, type = type, member = member.takeIf { type != ListEvents.Type.OTHER })
        }
    }

    private fun list(
        id: String,
        title: String,
        created: String,
        rules: List<PushList.Rule>,
        members: List<MemberSeed>,
        guests: List<PushListState.Guest> = emptyList(),
        description: String? = null,
        links: List<PushList.Link> = emptyList(),
        more: List<ListEvents.Event> = emptyList()
    ): ListReport {
        val createdAt = LocalDateTime.parse(created).toInstant(oslo)

        val listMembers = members.map { seed ->
            val joinedAt = seed.joinedAfter?.let { after -> createdAt + after }?.takeIf { joined -> joined < generatedAt }
            PushListState.Member(
                phoneNumber = phoneNumber(seed.number),
                canInviteGuests = seed.guests,
                status = if (joinedAt != null) PushListState.Status.JOINED else PushListState.Status.INVITED,
                code = Integer.toString(seed.number * 7919 + 1679616, 36).uppercase().takeLast(6).takeIf { joinedAt == null || seed.number % 2 == 0 },
                invitedAt = createdAt,
                joinedAt = joinedAt,
                name = if (joinedAt != null) names[seed.number % names.size] else null
            )
        }

        val events = buildList {
            add(event(createdAt, ListEvents.Type.LIST_CREATED, "Opprettet for første gang (${members.size} nummer)"))
            for (member in listMembers) {
                add(event(createdAt, ListEvents.Type.MEMBER_INVITED, "Inviterte ${member.phoneNumber}" + if (member.canInviteGuests) " (kan dele videre)" else "", member.phoneNumber))
                member.joinedAt?.let { joinedAt -> add(event(joinedAt, ListEvents.Type.MEMBER_JOINED, "Knyttet nummer ${member.phoneNumber} til ${member.name}", member.phoneNumber)) }
            }
            for (guest in guests) {
                val invitedBy = listMembers.first { member -> member.phoneNumber == guest.invitedBy }
                add(event(guest.joinedAt - 25.minutes, ListEvents.Type.GUEST_INVITED, "${invitedBy.name} laget en invitasjon for å dele tilgangen", guest.invitedBy))
                add(event(guest.joinedAt, ListEvents.Type.GUEST_JOINED, "${guest.name} fikk tilgangen delt av ${invitedBy.name}", guest.invitedBy))
            }
            addAll(more)
        }.sortedBy { event -> event.timestamp }

        return ListReport(
            list = PushListState(
                id = id,
                version = 1L + listMembers.count { member -> member.joinedAt != null } + guests.size,
                title = title,
                description = description,
                links = links,
                rules = rules,
                members = listMembers.sortedBy { member -> member.phoneNumber.number },
                guests = guests.sortedBy { guest -> guest.joinedAt }
            ),
            events = events
        )
    }
}
