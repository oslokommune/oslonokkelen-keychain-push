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
            ),
            PushListState.Member(
                phoneNumber = PhoneNumber(countryCode = "47", number = "87654321"),
                canInviteGuests = false,
                status = PushListState.Status.INVITED,
                code = "M4T9WB",
                invitedAt = Instant.parse("2026-11-30T09:00:00Z")
            )
        ),
        guests = listOf(
            PushListState.Guest(
                invitedBy = PhoneNumber(countryCode = "47", number = "12345678"),
                joinedAt = Instant.parse("2026-11-30T18:40:00Z"),
                name = "Ola Nordmann"
            )
        )
    )

    // From before backend said what kind of thing happened
    private val untypedEvents = listOf(
        // 23:30 UTC is the next day in Oslo
        ListEvents.Event(timestamp = Instant.parse("2026-11-29T23:30:00Z"), title = "Opprettet listen"),
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T09:00:00Z"), title = "Inviterte +47 12345678"),
        ListEvents.Event(timestamp = Instant.parse("2026-12-01T08:00:00Z"), title = "<b>Endret</b> listen")
    )

    private val kari = PhoneNumber(countryCode = "47", number = "12345678")

    private val typedEvents = listOf(
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T09:00:00Z"), title = "Opprettet for første gang (1 nummer)", type = ListEvents.Type.LIST_CREATED),
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T09:00:00Z"), title = "Inviterte +47 12345678 (kan dele videre)", type = ListEvents.Type.MEMBER_INVITED, member = kari),
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T09:05:00Z"), title = "Knyttet nummer +47 12345678 til Kari Nordmann", type = ListEvents.Type.MEMBER_JOINED, member = kari),
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T18:40:00Z"), title = "Ola Nordmann fikk tilgangen delt av Kari Nordmann", type = ListEvents.Type.GUEST_JOINED, member = kari),
        ListEvents.Event(timestamp = Instant.parse("2026-11-30T19:00:00Z"), title = "Per Hansen fikk tilgangen delt av Kari Nordmann", type = ListEvents.Type.GUEST_JOINED, member = kari),
        ListEvents.Event(timestamp = Instant.parse("2026-12-01T08:00:00Z"), title = "Kari Nordmann nøs", type = ListEvents.Type.UNKNOWN, member = kari),
        ListEvents.Event(timestamp = Instant.parse("2026-12-01T09:00:00Z"), title = "Beskrivelsen ble endret i Keystudio")
    )

    private fun report(list: PushListState, keystudioUri: String? = null, events: List<ListEvents.Event> = untypedEvents): Report {
        return Report(
            keystudioUri = keystudioUri,
            system = system,
            backendUri = "https://api.prod.citykey.oslo.systems",
            generatedAt = Instant.parse("2026-12-01T12:00:00Z"),
            timeZone = TimeZone.of("Europe/Oslo"),
            lists = listOf(
                ListReport(
                    list = list,
                    events = events
                )
            )
        )
    }

    private val html = HtmlReport.render(report(list))

    private fun timeline(html: String): String {
        return html.substringAfter("<ol class=\"timeline\">").substringBefore("</section>")
    }

    private val listRow = html.substringAfter("<tr data-href=\"#/lists/booking-4711\"").substringBefore("</tr>")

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
    fun `An event has the icon of its type, and one of a type without an icon is a dot that says so`() {
        val timeline = timeline(HtmlReport.render(report(list, events = typedEvents)))

        assertThat(timeline)
            .contains("<li data-type=\"member-joined\" data-member=\"+47 12345678\"><span class=\"ev-icon ev-member-joined\" role=\"img\" aria-label=\"Member joined\" title=\"Member joined\"></span><time")
            .contains("<li data-type=\"list-created\"><span class=\"ev-icon ev-list-created\" role=\"img\" aria-label=\"List created\" title=\"List created\"></span>")
            .contains("<li data-type=\"other\"><span class=\"ev-icon ev-other\" role=\"img\" aria-label=\"Other\" title=\"Other\"></span>")
            .contains("<li data-type=\"unknown\" data-member=\"+47 12345678\"><span class=\"ev-icon ev-unknown\" role=\"img\" aria-label=\"Unknown\" title=\"Unknown\"></span>")
    }

    @Test
    fun `Every type of event has an icon in the stylesheet, apart from the two that are dots`() {
        for (type in ListEvents.Type.entries.filter { type -> type.hasIcon }) {
            assertThat(REPORT_STYLE).contains(".ev-${type.cssName} { --icon: url(")
        }
        assertThat(REPORT_STYLE).doesNotContain(".ev-other { --icon").doesNotContain(".ev-unknown { --icon")
    }

    @Test
    fun `What happened to a guest is shown with the member who invited them, which the title doesn't have`() {
        val timeline = timeline(HtmlReport.render(report(list, events = typedEvents)))

        assertThat(timeline)
            .contains("<span class=\"tl-title\">Ola Nordmann fikk tilgangen delt av Kari Nordmann <span class=\"tl-member\">+47 12345678</span></span>")
            .contains("<span class=\"tl-title\">Inviterte +47 12345678 (kan dele videre)</span>")
    }

    @Test
    fun `The types of event a list has can be picked above the timeline, with how many there are of each`() {
        val filter = HtmlReport.render(report(list, events = typedEvents)).substringAfter("<div class=\"type-filter\"").substringBefore("</div>")

        assertThat(filter)
            .contains("data-type-filter=\"guest-joined\" data-label=\"Guest joined\" aria-pressed=\"false\"><span class=\"ev-icon ev-guest-joined\" aria-hidden=\"true\"></span>Guest joined <span class=\"count\">2</span></button>")
            .contains("Member joined <span class=\"count\">1</span>")
            .contains("Other <span class=\"count\">1</span>")
            .doesNotContain("Rules changed")
        assertThat(Regex("data-type-filter=\"([a-z-]+)\"").findAll(filter).map { match -> match.groupValues[1] }.toList())
            .containsExactly("list-created", "member-invited", "member-joined", "guest-joined", "other", "unknown")
    }

    @Test
    fun `Events that are all of one type have no types to pick`() {
        assertThat(html).doesNotContain("class=\"type-filter\"")
    }

    @Test
    fun `The last event of a list is shown with its icon in the overview`() {
        val typed = HtmlReport.render(report(list, events = typedEvents.take(3)))

        assertThat(typed.substringAfter("<td class=\"last-event\">").substringBefore("</td>"))
            .contains("<span class=\"sub\"><span class=\"ev-icon ev-member-joined\" role=\"img\" aria-label=\"Member joined\" title=\"Member joined\"></span>Knyttet nummer +47 12345678 til Kari Nordmann</span>")
        assertThat(html.substringAfter("<td class=\"last-event\">").substringBefore("</td>")).doesNotContain("ev-icon")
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
        assertThat(listRow).contains("<span class=\"pill access-upcoming\">Upcoming</span><span class=\"sub\">starts Tue 15 Dec 15:00, in 2 weeks</span>")
    }

    @Test
    fun `Lists can be found by a member's phone number however it is written, and by the names of members and guests`() {
        assertThat(listRow.substringAfter("data-search=\"").substringBefore("\""))
            .contains("+47 12345678")
            .contains("4712345678")
            .contains("kari &lt;nordmann&gt;")
            .contains("ola nordmann")
            .contains("room-3")
    }

    @Test
    fun `Guests are shown under the member who invited them`() {
        val members = html.substringAfter("<table class=\"members\">").substringBefore("</table>")
        val rows = members.substringAfter("<tbody>").split("</tr>").map { row -> row.trim() }

        assertThat(rows[0]).contains("+47 12345678").contains("1 guest")
        assertThat(rows[1]).startsWith("<tr class=\"guest-row\">").contains("their guest").contains("Ola Nordmann")
        assertThat(rows[2]).contains("+47 87654321").contains("<span class=\"pill status-invited\">invited</span><span class=\"sub\">for 27 hours</span>")
    }

    @Test
    fun `Codes are only shown when asked for, and can then be copied`() {
        assertThat(html)
            .contains("<code class=\"code\" data-code=\"M4T9WB\">••••••</code><button type=\"button\" class=\"copy-code\" title=\"Copy the code\" aria-label=\"Copy the code\" hidden></button>")
            .doesNotContain(">M4T9WB<")
    }

    @Test
    fun `Rules with the same from and until are shown as one time window`() {
        val bothRooms = list.copy(
            rules = list.rules + PushList.Rule(asset = "main-entrance", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))
        )
        val rules = HtmlReport.render(report(bothRooms)).substringAfter("<table class=\"rules\">").substringBefore("</table>")

        assertThat(rules.split("<tr class=\"window-").size - 1).isEqualTo(1)
        assertThat(rules)
            .contains("Tue 15 Dec 15:00–17:00")
            .contains("<code class=\"tag\">main-entrance</code> Tøyen bibliotek: Hovedinngang")
            .contains("<code class=\"tag\">room-3</code> Tøyen bibliotek: Møterom 3")
    }

    @Test
    fun `What needs attention is shown first, and on the list it is about`() {
        val sauna = list.copy(rules = listOf(PushList.Rule(asset = "unused", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))))
        val withProblem = HtmlReport.render(report(sauna))

        assertThat(html.substringAfter("<section class=\"attention\">").substringBefore("</section>")).contains("class=\"all-good\"")
        assertThat(withProblem.substringAfter("<section class=\"attention\">").substringBefore("</section>"))
            .contains("<li class=\"finding is-problem\">")
            .contains("Rules for &#39;unused&#39;, which opens nothing")
            .contains("href=\"#/lists/booking-4711\"")
        assertThat(withProblem.substringAfter("data-list=\"booking-4711\"").substringBefore("<div class=\"summary\">")).contains("<li class=\"finding is-problem\">")
    }

    @Test
    fun `A list says when it gives access and when backend removes it`() {
        val life = html.substringAfter("<ol class=\"life\">").substringBefore("</ol>")

        assertThat(life)
            .contains("<li class=\"done\"><span>First invitation</span><span class=\"life-time\">Mon 30 Nov 10:00</span></li>")
            .contains("<li><span>Access starts</span><span class=\"life-time\">Tue 15 Dec 15:00</span></li>")
            .contains("<li><span>Access ends</span><span class=\"life-time\">Tue 15 Dec 17:00</span></li>")
            .contains("<li><span>Removed</span><span class=\"life-time\">around Thu 14 Jan 2027</span></li>")
    }

    @Test
    fun `The system and the list link to their pages in Keystudio when the report knows where it is`() {
        val linked = HtmlReport.render(report(list, keystudioUri = "https://keystudio.test/"))

        assertThat(linked)
            .contains("<a class=\"keystudio\" href=\"https://keystudio.test/kontrollpanel/tredjepart/booking-system\" target=\"_blank\" rel=\"noopener\" title=\"Open the system in Keystudio\"><code>booking-system</code></a>")
            .contains("href=\"https://keystudio.test/tilgangslister/booking/booking-system_booking-4711\" target=\"_blank\" rel=\"noopener\">Open in Keystudio</a>")
            .contains("href=\"https://keystudio.test/tilgangslister/booking/booking-system_booking-4711/tilgangskontroll\"")
            .contains("href=\"https://keystudio.test/tilgangslister/booking/booking-system_booking-4711/auditlog\"")
        assertThat(html).doesNotContain("Keystudio</a>").doesNotContain("class=\"keystudio")
    }

    @Test
    fun `Keystudio is known for a backend in prod, and not for other environments`() {
        assertThat(KeystudioLinks.forBackend("https://api.prod.citykey.oslo.systems")).isEqualTo("https://admin.xn--oslonkkelen-kgb.no")
        assertThat(KeystudioLinks.forBackend("https://citykey-backend:10010")).isNull()
    }

    @Test
    fun `The months start on Monday`() {
        // 2026-11-01 is a Sunday, so six blanks come before it
        val november = html.substringAfter("<h4>November 2026</h4>").substringBefore("</div>")

        assertThat(november.split("day blank").size - 1).isEqualTo(6)
    }
}
