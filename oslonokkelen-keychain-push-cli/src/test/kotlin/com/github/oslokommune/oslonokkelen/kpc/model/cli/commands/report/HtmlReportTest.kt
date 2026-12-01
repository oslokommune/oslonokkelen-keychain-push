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
import kotlin.time.Instant

internal class HtmlReportTest {

    private val system = SystemDescription(
        id = "booking-system",
        name = "Booking <system>",
        assets = listOf(
            SystemDescription.Asset(
                id = "main-entrance",
                opens = listOf(SystemDescription.Operation(name = "Tøyen bibliotek: Hovedinngang", imageUri = "https://images.example.com/entrance.jpg"))
            ),
            SystemDescription.Asset(
                id = "room-3",
                opens = listOf(SystemDescription.Operation(name = "Tøyen bibliotek: Møterom 3", imageUri = "javascript:alert(1)"))
            ),
            SystemDescription.Asset(id = "unused")
        ),
        limits = SystemDescription.Limits(maxMembersPerList = 100, maxRulesPerList = 50, maxLinksPerList = 3)
    )

    private val list = PushListState(
        id = "booking-4711",
        version = 3,
        title = "Møterom 3 & kaffe",
        rules = listOf(
            PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))
        ),
        members = listOf(
            PushListState.Member(
                phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"),
                canInviteGuests = true,
                status = PushListState.Status.JOINED,
                invitedAt = Instant.parse("2026-11-30T09:00:00Z"),
                joinedAt = Instant.parse("2026-11-30T09:05:00Z"),
                name = "Kari <Nordmann>"
            )
        )
    )

    private val report = Report(
        system = system,
        backendUri = "https://api.prod.citykey.oslo.systems",
        generatedAt = Instant.parse("2026-12-01T12:00:00Z"),
        timeZone = TimeZone.of("Europe/Oslo"),
        lists = listOf(
            ListReport(
                list = list,
                events = listOf(
                    // 23:30 UTC is the next day in Oslo
                    ListEvents.Event(timestamp = Instant.parse("2026-11-29T23:30:00Z"), title = "Opprettet listen"),
                    ListEvents.Event(timestamp = Instant.parse("2026-11-30T09:00:00Z"), title = "Inviterte +47 12345678"),
                    ListEvents.Event(timestamp = Instant.parse("2026-12-01T08:00:00Z"), title = "<b>Endret</b> listen")
                )
            )
        )
    )

    private val html = HtmlReport.render(report)

    @Test
    fun `Text from backend is escaped`() {
        assertThat(html)
            .contains("Booking &lt;system&gt;")
            .contains("Møterom 3 &amp; kaffe")
            .contains("Kari &lt;Nordmann&gt;")
            .contains("&lt;b&gt;Endret&lt;/b&gt; listen")
            .doesNotContain("<b>Endret</b>")
    }

    @Test
    fun `Operations are shown with their image, and images that aren't http are left out`() {
        assertThat(html)
            .contains("<img src=\"https://images.example.com/entrance.jpg\" alt=\"Tøyen bibliotek: Hovedinngang\"")
            .doesNotContain("javascript:")
    }

    @Test
    fun `Assets link to the lists using them`() {
        val roomCard = html.substringAfter("<code>room-3</code></h3>").substringBefore("</article>")
        val unusedCard = html.substringAfter("<code>unused</code></h3>").substringBefore("</article>")

        assertThat(roomCard).contains("href=\"#/lists/booking-4711\"")
        assertThat(unusedCard).contains("Not used by any list")
    }

    @Test
    fun `Events are placed in the calendar by their day in the report's time zone`() {
        val listView = html.substringAfter("data-list=\"booking-4711\"")

        assertThat(listView)
            .contains("<h4>November 2026</h4>")
            .contains("<h4>December 2026</h4>")
            .contains("data-date=\"2026-11-30\" data-summary=\"Monday 30 November 2026 · 2 events\"")
            .contains("data-date=\"2026-12-01\" data-summary=\"Tuesday 1 December 2026 · 1 event\"")
    }

    @Test
    fun `The timeline groups events by day and calls out the gaps between them`() {
        val timeline = html.substringAfter("<ol class=\"timeline\">").substringBefore("</section>")

        assertThat(timeline)
            .contains("<li class=\"tl-day\" data-date=\"2026-11-30\">")
            .contains("<h4 class=\"tl-date\">Monday 30 November 2026 <span class=\"count\">2 events</span></h4>")
            .contains("<time datetime=\"2026-11-30T00:30\">00:30:00</time><span class=\"tl-title\">Opprettet listen</span>")
            .doesNotContain("tl-gap")
    }

    @Test
    fun `The calendar marks the days the rules give access, and today`() {
        val december = html.substringAfter("data-list=\"booking-4711\"").substringAfter("<h4>December 2026</h4>").substringBefore("</div>")

        assertThat(december)
            .contains("class=\"day has-events level-1 today\" data-date=\"2026-12-01\"")
            .contains("class=\"day access access-start access-end\" data-date=\"2026-12-15\" data-summary=\"Tuesday 15 December 2026 · no events · access to room-3 15:00–17:00\"")
    }

    @Test
    fun `A rule over several days gives access on each of them`() {
        val rules = listOf(
            PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-04T16:00"), until = LocalDateTime.parse("2026-12-07T00:00")),
            PushList.Rule(asset = "main-entrance", from = LocalDateTime.parse("2026-12-04T16:00"), until = LocalDateTime.parse("2026-12-06T12:00"))
        )

        val access = HtmlReport.accessPerDay(rules, shownFrom = LocalDate.parse("2026-01-01"), shownUntil = LocalDate.parse("2027-01-01"))

        assertThat(access).containsExactlyInAnyOrderEntriesOf(
            mapOf(
                LocalDate.parse("2026-12-04") to listOf("room-3, main-entrance from 16:00"),
                LocalDate.parse("2026-12-05") to listOf("room-3, main-entrance all day"),
                // Ending at midnight gives no access on the 7th
                LocalDate.parse("2026-12-06") to listOf("room-3 all day", "main-entrance until 12:00")
            )
        )
    }

    @Test
    fun `Access is only worked out for the days the calendar shows`() {
        val rules = listOf(
            PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2020-01-01T00:00"), until = LocalDateTime.parse("2030-01-01T00:00"))
        )

        val access = HtmlReport.accessPerDay(rules, shownFrom = LocalDate.parse("2026-12-01"), shownUntil = LocalDate.parse("2026-12-03"))

        assertThat(access.keys).containsExactly(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-02"), LocalDate.parse("2026-12-03"))
    }

    @Test
    fun `Lists show whether their rules give access when the report was made`() {
        val row = html.substringAfter("<tr data-href=\"#/lists/booking-4711\">").substringBefore("</tr>")

        assertThat(row).contains("<span class=\"pill access-upcoming\">Upcoming</span>")
    }

    @Test
    fun `The months start on Monday`() {
        // 2026-11-01 is a Sunday, so six blanks come before it
        val november = html.substringAfter("<h4>November 2026</h4>").substringBefore("</div>")

        assertThat(november.split("day blank").size - 1).isEqualTo(6)
    }
}
