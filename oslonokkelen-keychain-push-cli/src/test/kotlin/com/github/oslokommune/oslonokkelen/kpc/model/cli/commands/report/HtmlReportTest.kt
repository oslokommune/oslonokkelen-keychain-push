package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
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
            .contains("data-date=\"2026-11-30\" title=\"2 events on 2026-11-30\"")
            .contains("data-date=\"2026-12-01\" title=\"1 event on 2026-12-01\"")
            .contains("<tr data-date=\"2026-11-30\"><td class=\"nowrap\">2026-11-30 00:30:00</td>")
    }

    @Test
    fun `The months start on Monday`() {
        // 2026-11-01 is a Sunday, so six blanks come before it
        val november = html.substringAfter("<h4>November 2026</h4>").substringBefore("</div>")

        assertThat(november.split("day blank").size - 1).isEqualTo(6)
    }
}
