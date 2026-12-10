package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal class ReportInsightsTest {

    private val system = SystemDescription(
        id = "booking-system",
        name = "Booking system",
        assets = listOf(
            SystemDescription.Asset(id = "main-entrance", opens = listOf(SystemDescription.Operation(name = "Tøyen bibliotek: Hovedinngang"))),
            SystemDescription.Asset(id = "room-3", opens = listOf(SystemDescription.Operation(name = "Tøyen bibliotek: Møterom 3"))),
            SystemDescription.Asset(id = "sauna")
        ),
        limits = SystemDescription.Limits(maxMembersPerList = 20, maxRulesPerList = 50, maxLinksPerList = 3)
    )

    @Test
    fun `A list gives access from the start of a rule until its end, both included`() {
        val rules = listOf(rule("room-3", "2026-12-01T13:00", "2026-12-01T15:00"))

        assertThat(AccessState.of(rules, LocalDateTime.parse("2026-12-01T12:59"))).isEqualTo(AccessState.UPCOMING)
        assertThat(AccessState.of(rules, LocalDateTime.parse("2026-12-01T13:00"))).isEqualTo(AccessState.ACTIVE)
        assertThat(AccessState.of(rules, LocalDateTime.parse("2026-12-01T15:00"))).isEqualTo(AccessState.ACTIVE)
        assertThat(AccessState.of(rules, LocalDateTime.parse("2026-12-01T15:01"))).isEqualTo(AccessState.ENDED)
        assertThat(AccessState.of(emptyList(), LocalDateTime.parse("2026-12-01T15:01"))).isEqualTo(AccessState.NO_RULES)
    }

    @Test
    fun `Lists giving access now come first, then the upcoming by when they start, then the ended with the latest first`() {
        val insight = insight(
            list("ended-long-ago", rules = listOf(rule("room-3", "2026-10-01T10:00", "2026-10-01T12:00"))),
            list("starts-next-week", rules = listOf(rule("room-3", "2026-12-08T10:00", "2026-12-08T12:00"))),
            list("ended-yesterday", rules = listOf(rule("room-3", "2026-11-30T10:00", "2026-11-30T12:00"))),
            list("running", rules = listOf(rule("room-3", "2026-12-01T10:00", "2026-12-01T15:00"))),
            list("starts-tomorrow", rules = listOf(rule("room-3", "2026-12-02T10:00", "2026-12-02T12:00")))
        )

        assertThat(insight.lists.map { list -> list.list.id }).containsExactly("running", "starts-tomorrow", "starts-next-week", "ended-yesterday", "ended-long-ago")
    }

    @Test
    fun `A course knows when its running evening ends, when the next one starts and when it is removed`() {
        val course = insight(
            list(
                "course",
                rules = listOf(
                    rule("room-3", "2026-11-24T18:00", "2026-11-24T20:00"),
                    rule("room-3", "2026-12-01T12:00", "2026-12-01T14:00"),
                    rule("room-3", "2026-12-08T18:00", "2026-12-08T20:00")
                )
            )
        ).lists.single()

        assertThat(course.state).isEqualTo(AccessState.ACTIVE)
        assertThat(course.runningUntil).isEqualTo(LocalDateTime.parse("2026-12-01T14:00"))
        assertThat(course.nextFrom).isEqualTo(LocalDateTime.parse("2026-12-08T18:00"))
        assertThat(course.removedAround).isEqualTo(LocalDate.parse("2027-01-07"))
    }

    @Test
    fun `Rules with the same from and until make up one time window`() {
        val booking = insight(
            list(
                "booking",
                rules = listOf(
                    rule("room-3", "2026-12-15T15:00", "2026-12-15T17:00"),
                    rule("main-entrance", "2026-12-15T15:00", "2026-12-15T17:00"),
                    rule("room-3", "2026-12-16T15:00", "2026-12-16T17:00")
                )
            )
        ).lists.single()

        assertThat(booking.windows.map { window -> "${window.from} ${window.assets}" }).containsExactly("2026-12-15T15:00 [main-entrance, room-3]", "2026-12-16T15:00 [room-3]")
    }

    @Test
    fun `Members who haven't joined need attention while access is running, and when it starts within a day`() {
        val members = listOf(member("11111111", joined = true), member("22222222", joined = false))

        val running = findings(list("running", rules = listOf(rule("room-3", "2026-12-01T10:00", "2026-12-01T15:00")), members = members))
        val soon = findings(list("soon", rules = listOf(rule("room-3", "2026-12-02T10:00", "2026-12-02T12:00")), members = members))
        val later = findings(list("later", rules = listOf(rule("room-3", "2026-12-08T10:00", "2026-12-08T12:00")), members = members))
        val ended = findings(list("ended", rules = listOf(rule("room-3", "2026-11-30T10:00", "2026-11-30T12:00")), members = members))

        assertThat(running.single().title).isEqualTo("1 of 2 members hasn't joined")
        assertThat(running.single().severity).isEqualTo(Finding.Severity.WARNING)
        assertThat(soon.single().detail).startsWith("Access starts in 21 hours.")
        assertThat(later).isEmpty()
        assertThat(ended).isEmpty()
    }

    @Test
    fun `A member who hasn't joined and whose latest invitation SMS failed is a problem, even when access starts in a week`() {
        val findings = findings(
            list(
                "later",
                rules = listOf(rule("room-3", "2026-12-08T10:00", "2026-12-08T12:00")),
                members = listOf(member("11111111", joined = true), member("22222222", joined = false), member("33333333", joined = false), member("44444444", joined = false))
            ),
            events = listOf(
                event("2026-11-30T09:00:00Z", ListEvents.Type.MEMBER_INVITED, "11111111"),
                event("2026-11-30T09:00:00Z", ListEvents.Type.MEMBER_INVITED, "22222222"),
                event("2026-11-30T09:00:00Z", ListEvents.Type.MEMBER_INVITED, "33333333"),
                event("2026-11-30T09:00:00Z", ListEvents.Type.MEMBER_INVITED, "44444444"),
                event("2026-11-30T09:01:00Z", ListEvents.Type.MEMBER_INVITATION_FAILED, "11111111"),
                event("2026-11-30T09:01:00Z", ListEvents.Type.MEMBER_INVITATION_FAILED, "22222222"),
                event("2026-11-30T09:01:00Z", ListEvents.Type.MEMBER_INVITATION_FAILED, "33333333"),
                event("2026-11-30T09:01:00Z", ListEvents.Type.MEMBER_INVITATION_FAILED, "44444444"),
                // A reminder that arrived, and a new invitation after the member was pushed again
                event("2026-12-01T09:00:00Z", ListEvents.Type.MEMBER_INVITATION_DELIVERED, "33333333"),
                event("2026-12-01T10:00:00Z", ListEvents.Type.MEMBER_REMOVED, "44444444"),
                event("2026-12-01T10:05:00Z", ListEvents.Type.MEMBER_INVITED, "44444444")
            )
        )

        assertThat(findings.single().title).isEqualTo("The invitation SMS to +47 22222222 didn't arrive")
        assertThat(findings.single().severity).isEqualTo(Finding.Severity.PROBLEM)
    }

    @Test
    fun `A rule that opens no door is a problem, until it has ended`() {
        val findings = findings(
            list(
                "booking",
                rules = listOf(
                    rule("sauna", "2026-12-15T15:00", "2026-12-15T17:00"),
                    rule("removed", "2026-12-15T15:00", "2026-12-15T17:00"),
                    rule("removed-long-ago", "2026-11-15T15:00", "2026-11-15T17:00")
                )
            )
        )

        assertThat(findings.map { finding -> finding.title }).containsExactly(
            "Rules for 'removed', which isn't one of the system's assets",
            "Rules for 'sauna', which opens nothing"
        )
        assertThat(findings).allMatch { finding -> finding.severity == Finding.Severity.PROBLEM }
    }

    @Test
    fun `A list over a limit can't be pushed again, and one close to it gets a note`() {
        val running = listOf(rule("room-3", "2026-12-01T10:00", "2026-12-01T15:00"))
        val over = findings(list("over", rules = running, members = (1..21).map { number -> member("111111$number", joined = true) }))
        val close = findings(list("close", rules = running, members = (1..18).map { number -> member("111111$number", joined = true) }))
        val fine = findings(list("fine", rules = running, members = (1..17).map { number -> member("111111$number", joined = true) }))

        assertThat(over.single().title).isEqualTo("21 members, and the limit is 20")
        assertThat(over.single().severity).isEqualTo(Finding.Severity.PROBLEM)
        assertThat(close.single().title).isEqualTo("18 of 20 members")
        assertThat(close.single().severity).isEqualTo(Finding.Severity.NOTE)
        assertThat(fine).isEmpty()
    }

    @Test
    fun `What push API v2 let through and v3 refuses is pointed out`() {
        val findings = findings(
            list(
                "from-v2",
                rules = listOf(rule("room-3", "2026-12-15T15:00", "2026-12-15T17:00"), rule("room-3", "2026-12-16T15:00", "2026-12-16T15:00")),
                members = listOf(member("11111111", joined = true), member("11111111", joined = true))
            )
        )

        assertThat(findings.map { finding -> finding.title }).containsExactly("1 rule ends when it starts", "+47 11111111 is on the list more than once")
    }

    @Test
    fun `The findings of all the lists come with the problems first`() {
        val insight = insight(
            list("waiting", rules = listOf(rule("room-3", "2026-12-01T10:00", "2026-12-01T15:00")), members = listOf(member("11111111", joined = false))),
            list("shut", rules = listOf(rule("sauna", "2026-12-15T15:00", "2026-12-15T17:00")))
        )

        assertThat(insight.findings.map { finding -> finding.listId }).containsExactly("shut", "waiting")
    }

    @Test
    fun `Time is told in the one unit that suits it`() {
        assertThat(relative(20.seconds)).isEqualTo("now")
        assertThat(relative(45.minutes)).isEqualTo("in 45 minutes")
        assertThat(relative(3.hours)).isEqualTo("in 3 hours")
        assertThat(relative((-1).hours * 30)).isEqualTo("30 hours ago")
        assertThat(relative(5.days)).isEqualTo("in 5 days")
        assertThat(relative((-20).days)).isEqualTo("2 weeks ago")
        assertThat(relative(100.days)).isEqualTo("in 3 months")
        assertThat(length(1.minutes)).isEqualTo("1 minute")
    }

    private fun insight(vararg lists: PushListState): ReportInsight {
        return insight(lists.map { list -> ListReport(list = list, events = emptyList()) })
    }

    private fun insight(lists: List<ListReport>): ReportInsight {
        return ReportInsight(
            Report(
                system = system,
                backendUri = "https://api.prod.citykey.oslo.systems",
                // 13:00 in Oslo
                generatedAt = Instant.parse("2026-12-01T12:00:00Z"),
                timeZone = TimeZone.of("Europe/Oslo"),
                lists = lists
            )
        )
    }

    private fun findings(list: PushListState): List<Finding> {
        return insight(list).findings
    }

    private fun findings(list: PushListState, events: List<ListEvents.Event>): List<Finding> {
        return insight(listOf(ListReport(list = list, events = events))).findings
    }

    private fun event(at: String, type: ListEvents.Type, member: String): ListEvents.Event {
        return ListEvents.Event(timestamp = Instant.parse(at), title = type.label, type = type, member = PhoneNumber(countryCode = "47", number = member))
    }

    private fun list(id: String, rules: List<PushList.Rule>, members: List<PushListState.Member> = listOf(member("12345678", joined = true))): PushListState {
        return PushListState(id = id, version = 1, title = "List $id", rules = rules, members = members)
    }

    private fun rule(asset: String, from: String, until: String): PushList.Rule {
        return PushList.Rule(asset = asset, from = LocalDateTime.parse(from), until = LocalDateTime.parse(until))
    }

    private fun member(number: String, joined: Boolean): PushListState.Member {
        return PushListState.Member(
            phoneNumber = PhoneNumber(countryCode = "47", number = number),
            canInviteGuests = false,
            status = if (joined) PushListState.Status.JOINED else PushListState.Status.INVITED,
            invitedAt = Instant.parse("2026-11-30T09:00:00Z"),
            joinedAt = if (joined) Instant.parse("2026-11-30T09:05:00Z") else null
        )
    }
}
