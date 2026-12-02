package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Renders a [Report] as one html file that needs nothing else, apart from the operations' images, which are linked
 * from where backend has them.
 *
 * The overview starts with what needs attention, followed by the lists, with the ones giving access now first, and
 * the assets. Each list has its own view, shown by a small script when the address ends with `#/lists/<id>`. It
 * answers who is on the list, where they get in and when, and then shows the members with their guests, the rules,
 * and a month calendar above a timeline of the list's events.
 *
 * With [Report.keystudioUri], the system and each list link to their pages in Keystudio, see [KeystudioLinks].
 */
internal object HtmlReport {

    private val secondsFormat = LocalDateTime.Format {
        date(LocalDate.Formats.ISO)
        chars(" ")
        hour()
        chars(":")
        minute()
        chars(":")
        second()
    }

    private val minutesFormat = LocalDateTime.Format {
        date(LocalDate.Formats.ISO)
        chars(" ")
        hour()
        chars(":")
        minute()
    }

    private val timeFormat = LocalTime.Format {
        hour()
        chars(":")
        minute()
    }

    private val timeSecondsFormat = LocalTime.Format {
        hour()
        chars(":")
        minute()
        chars(":")
        second()
    }

    private val longDateFormat = LocalDate.Format {
        dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
        chars(" ")
        day(padding = Padding.NONE)
        chars(" ")
        monthName(MonthNames.ENGLISH_FULL)
        chars(" ")
        year()
    }

    private val shortDateFormat = LocalDate.Format {
        dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
        chars(" ")
        day(padding = Padding.NONE)
        chars(" ")
        monthName(MonthNames.ENGLISH_ABBREVIATED)
    }

    private val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    /**
     * Rules can be long, so the calendar only shows the days they give access within this far from the day the report
     * was made. Events are always shown, backend keeps them for a year.
     */
    private const val CALENDAR_RULE_YEARS = 1

    /** The overview shows this many findings, and the lists can be filtered for the rest. */
    private const val OVERVIEW_FINDINGS = 8

    /** An asset links to this many of its lists, and to a filter of the lists for the rest. */
    private const val ASSET_LIST_LINKS = 5

    /** A row in the lists names this many of the list's assets. */
    private const val ROW_ASSETS = 3

    /** A list's summary shows this many of the doors it opens. */
    private const val SUMMARY_DOORS = 4

    private const val CODE_MASK = "••••••"

    // The schemes backend allows for a list's links
    private val SAFE_LINK_SCHEMES = listOf("https://", "tel:", "mailto:")

    private const val NONE = "<span class=\"muted\">-</span>"

    fun render(report: Report): String {
        val insight = ReportInsight(report)
        val keystudio = report.keystudioUri?.let { baseUri -> KeystudioLinks(baseUri) }

        return buildString {
            append("<!doctype html>\n<html lang=\"en\">\n<head>\n")
            append("<meta charset=\"utf-8\">\n")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            append("<title>").append(escape(report.system.name)).append(" – keychain report</title>\n")
            append("<style>").append(REPORT_STYLE).append("</style>\n")
            append("</head>\n<body>\n")

            pageHeader(report)

            append("<main>\n")
            append("<div id=\"overview\">\n")
            systemDetails(report, keystudio)
            stats(report, insight)
            attention(insight)
            lists(report, insight)
            assets(report.system, insight, keystudio)
            append("</div>\n")

            for (listInsight in insight.lists) {
                listView(listInsight, report, keystudio)
            }
            append("</main>\n")

            pageFooter(report)

            append("<script>").append(REPORT_SCRIPT).append("</script>\n")
            append("</body>\n</html>\n")
        }
    }

    private fun StringBuilder.pageHeader(report: Report) {
        append("<header class=\"page-header\">\n")
        append("<p class=\"eyebrow\">Keychain push report</p>\n")
        append("<h1>").append(escape(report.system.name)).append("</h1>\n")
        append("</header>\n")
    }

    /**
     * Which system the report is of and when it was made. Only on the overview: a list has no use for it.
     */
    private fun StringBuilder.systemDetails(report: Report, keystudio: KeystudioLinks?) {
        val limits = report.system.limits
        val generated = report.generatedAt.toLocalDateTime(report.timeZone)

        append("<dl class=\"meta\">")

        val systemId = "<code>${escape(report.system.id)}</code>"
        meta("System", if (keystudio != null) keystudioLink(keystudio.system(report.system.id), systemId, title = "Open the system in Keystudio") else systemId)
        // Without the scheme, which says nothing as long as it is https
        meta("Backend", "<span title=\"${escape(report.backendUri)}\">${escape(report.backendUri.removePrefix("https://"))}</span>")
        meta(
            "Generated",
            "<time datetime=\"${report.generatedAt}\" title=\"${secondsFormat.format(generated)}\">${shortDateFormat.format(generated.date)} ${generated.year}, ${timeFormat.format(generated.time)}</time>" +
                " <span class=\"unit\">${escape(report.timeZone.id)}</span>"
        )
        meta("Limits per list", "${limit(limits.maxMembersPerList, "members")} ${limit(limits.maxRulesPerList, "rules")} ${limit(limits.maxLinksPerList, "links")}")
        append("</dl>\n")
    }

    private fun limit(size: Int, things: String): String {
        return "<span class=\"limit\">$size <span class=\"unit\">$things</span></span>"
    }

    private fun StringBuilder.meta(term: String, html: String) {
        append("<div><dt>").append(term).append("</dt><dd>").append(html).append("</dd></div>")
    }

    private fun StringBuilder.pageFooter(report: Report) {
        append("<footer class=\"page-footer\">\n")
        append("<p><strong>Times.</strong> A rule's from and until are the local time where the door is, exactly as they were pushed. ")
        append("Invitations, joins and events are moments, shown on the clock in ").append(escape(report.timeZone.id)).append(".</p>\n")
        append("<p><strong>Keep this file to yourself.</strong> It has the members' phone numbers, names and codes, and whoever enters a code in the app joins the list.</p>\n")
        append("</footer>\n")
    }

    private fun StringBuilder.stats(report: Report, insight: ReportInsight) {
        val lists = insight.lists
        val active = lists.count { list -> list.state == AccessState.ACTIVE }
        val upcoming = lists.count { list -> list.state == AccessState.UPCOMING }
        val ended = lists.size - active - upcoming

        val members = lists.sumOf { list -> list.list.members.size }
        val joined = lists.sumOf { list -> list.joined.size }
        val waiting = lists.sumOf { list -> list.waiting.size }

        val guests = lists.sumOf { list -> list.list.guests.size }
        val hosts = lists.sumOf { list -> list.guestsByMember.size }
        val mayInvite = lists.sumOf { list -> list.list.members.count { member -> member.canInviteGuests } }

        val assets = report.system.assets
        val doors = assets.sumOf { asset -> asset.opens.size }
        val doorless = assets.count { asset -> asset.opens.isEmpty() }

        append("<div class=\"stats\">\n")

        append("<div class=\"stat\"><span class=\"stat-label\">Lists</span><span class=\"stat-value\">").append(lists.size).append("</span>")
        bar("seg-active" to active, "seg-upcoming" to upcoming, "seg-ended" to ended)
        append("<span class=\"stat-detail\">")
        key("seg-active", "$active active now")
        key("seg-upcoming", "$upcoming upcoming")
        key("seg-ended", "$ended ended")
        append("</span></div>\n")

        append("<div class=\"stat\"><span class=\"stat-label\">Members</span><span class=\"stat-value\">").append(members).append("</span>")
        bar("seg-joined" to joined, "seg-waiting" to waiting, "seg-ended" to members - joined - waiting)
        append("<span class=\"stat-detail\">")
        key("seg-joined", "$joined joined")
        key("seg-waiting", "$waiting not yet")
        append("</span></div>\n")

        append("<div class=\"stat\"><span class=\"stat-label\">Guests</span><span class=\"stat-value\">").append(guests).append("</span>")
        append("<span class=\"stat-detail\">")
        append(if (guests == 0) "nobody has invited any" else "invited by ${count(hosts, "member")}")
        append("<br>").append(count(mayInvite, "member")).append(" may invite</span></div>\n")

        append("<div class=\"stat\"><span class=\"stat-label\">Doors</span><span class=\"stat-value\">").append(doors).append("</span>")
        append("<span class=\"stat-detail\">through ").append(count(assets.size, "asset"))
        if (doorless > 0) {
            append("<br>").append(doorless).append(if (doorless == 1) " asset opens nothing" else " assets open nothing")
        }
        append("</span></div>\n")

        append("</div>\n")
    }

    /**
     * A bar split by the sizes of its segments. The numbers are in the text next to it.
     */
    private fun StringBuilder.bar(vararg segments: Pair<String, Int>) {
        append("<span class=\"bar\" aria-hidden=\"true\">")
        for ((cssClass, size) in segments) {
            if (size > 0) {
                append("<i class=\"").append(cssClass).append("\" style=\"flex-grow:").append(size).append("\"></i>")
            }
        }
        append("</span>")
    }

    private fun StringBuilder.key(cssClass: String, text: String) {
        append("<span class=\"key ").append(cssClass).append("\">").append(escape(text)).append("</span>")
    }

    private fun StringBuilder.attention(insight: ReportInsight) {
        append("<section class=\"attention\">\n")
        sectionHeading("Needs attention", insight.findings.size)

        if (insight.findings.isEmpty()) {
            append("<p class=\"all-good\">Nothing. Everyone has joined the lists that give access now or within a day, every rule opens a door, and no list is near a limit.</p>\n")
        } else {
            val titles = insight.lists.associate { list -> list.list.id to list.list.title }
            append("<ul class=\"findings\">\n")
            for (finding in insight.findings.take(OVERVIEW_FINDINGS)) {
                finding(finding, listTitle = titles[finding.listId])
            }
            append("</ul>\n")

            val more = insight.findings.size - OVERVIEW_FINDINGS
            if (more > 0) {
                append("<p class=\"note\">And ").append(more).append(" more. <a href=\"#lists\" data-state-link=\"attention\">Show the lists that need attention</a></p>\n")
            }
        }
        append("</section>\n")
    }

    /**
     * @param listTitle Says which list the finding is about, for where that isn't given.
     */
    private fun StringBuilder.finding(finding: Finding, listTitle: String?) {
        append("<li class=\"finding ").append(finding.severity.cssName).append("\">")
        append("<span class=\"severity\" title=\"").append(finding.severity.label).append("\">").append(if (finding.severity == Finding.Severity.NOTE) "i" else "!").append("</span>")
        append("<div><p class=\"finding-title\"><strong>").append(escape(finding.title)).append("</strong>")
        if (listTitle != null) {
            append(" <span class=\"muted\">in</span> <a href=\"#/lists/").append(escape(finding.listId)).append("\">").append(escape(listTitle)).append("</a> <code class=\"muted\">").append(escape(finding.listId)).append("</code>")
        }
        append("</p><p class=\"finding-detail\">").append(escape(finding.detail)).append("</p></div></li>\n")
    }

    private fun StringBuilder.lists(report: Report, insight: ReportInsight) {
        append("<section id=\"lists\">\n")
        sectionHeading("Lists", insight.lists.size)

        if (insight.lists.isEmpty()) {
            append("<p class=\"empty\">The system has no lists.</p>\n</section>\n")
            return
        }

        append("<div class=\"toolbar\">")
        append("<input type=\"search\" id=\"list-filter\" placeholder=\"Filter by title, list id, asset, phone number or name\" aria-label=\"Filter the lists\">")
        append("<div class=\"filters\" role=\"group\" aria-label=\"Show\">")
        stateFilter("all", "All", insight.lists.size, pressed = true)
        for (state in AccessState.entries) {
            val size = insight.lists.count { list -> list.state == state }
            if (size > 0) {
                stateFilter(state.cssName, state.label, size)
            }
        }
        val needAttention = insight.lists.count { list -> list.findings.isNotEmpty() }
        if (needAttention > 0) {
            stateFilter("attention", "Needs attention", needAttention)
        }
        append("</div></div>\n")

        append("<div class=\"table-wrap\"><table class=\"lists\">\n")
        append("<thead><tr><th>List</th><th>Access</th><th>Opens</th><th>Members</th><th class=\"num\">Version</th><th>Last event</th></tr></thead>\n<tbody>\n")
        for (list in insight.lists) {
            listRow(list, report.timeZone)
        }
        append("</tbody></table></div>\n")
        append("<p class=\"empty no-match\" hidden>No list matches.</p>\n")
        append("</section>\n")
    }

    private fun StringBuilder.stateFilter(
        state: String,
        label: String,
        size: Int,
        pressed: Boolean = false
    ) {
        append("<button type=\"button\" class=\"filter\" data-state-filter=\"").append(state).append("\" aria-pressed=\"").append(pressed).append("\">")
        append(label).append(" <span class=\"count\">").append(size).append("</span></button>")
    }

    private fun StringBuilder.listRow(insight: ListInsight, timeZone: TimeZone) {
        val list = insight.list

        append("<tr data-href=\"#/lists/").append(escape(list.id)).append("\"")
        append(" data-state=\"").append(insight.state.cssName).append("\"")
        append(" data-attention=\"").append(if (insight.findings.isEmpty()) 0 else 1).append("\"")
        append(" data-search=\"").append(escape(searchText(list))).append("\">")

        append("<td><span class=\"list-name\"><span>").append(listLink(list.id, escape(list.title)))
        val worst = insight.findings.firstOrNull()
        if (worst != null) {
            val summary = insight.findings.joinToString(". ") { finding -> finding.title }
            append("&nbsp;<span class=\"flag ").append(worst.severity.cssName).append("\" title=\"").append(escape(summary)).append("\">")
            append(if (worst.severity == Finding.Severity.NOTE) "i" else "!").append("</span>")
        }
        append("</span><code class=\"muted\">").append(escape(list.id)).append("</code></span></td>")

        append("<td>").append(statePill(insight.state))
        val detail = accessDetail(insight)
        if (detail != null) {
            append("<span class=\"sub\">").append(detail).append("</span>")
        }
        append("</td>")

        val assets = list.rules.map { rule -> rule.asset }.distinct()
        append("<td>")
        if (assets.isEmpty()) {
            append(NONE)
        } else {
            append(assets.take(ROW_ASSETS).joinToString(" ") { asset -> "<code class=\"tag\">${escape(asset)}</code>" })
            if (assets.size > ROW_ASSETS) {
                append(" <span class=\"muted nowrap\">+").append(assets.size - ROW_ASSETS).append("</span>")
            }
        }
        append("</td>")

        append("<td class=\"members-cell\">")
        if (list.members.isEmpty()) {
            append(NONE)
        } else {
            append("<span class=\"nowrap\">").append(insight.joined.size).append(" of ").append(list.members.size).append(" joined</span>")
            bar("seg-joined" to insight.joined.size, "seg-waiting" to insight.waiting.size, "seg-ended" to list.members.size - insight.joined.size - insight.waiting.size)
            if (list.guests.isNotEmpty()) {
                append("<span class=\"sub\">").append(count(list.guests.size, "guest")).append("</span>")
            }
        }
        append("</td>")

        append("<td class=\"num\">").append(list.version).append("</td>")

        val lastEvent = insight.events.lastOrNull()
        append("<td class=\"last-event\">")
        if (lastEvent == null) {
            append(NONE)
        } else {
            append("<span class=\"nowrap\">").append(instant(lastEvent.timestamp, timeZone)).append("</span>")
            append("<span class=\"sub\">")
            if (lastEvent.type.hasIcon) {
                append(eventIcon(lastEvent.type))
            }
            append(escape(lastEvent.title)).append("</span>")
        }
        append("</td>")
        append("</tr>\n")
    }

    /**
     * What the lists are filtered on: everything someone looking for a list, a door or a person might type.
     */
    private fun searchText(list: PushListState): String {
        return buildList {
            add(list.id)
            add(list.title)
            addAll(list.rules.map { rule -> rule.asset }.distinct())
            for (member in list.members) {
                add(member.phoneNumber.toString())
                add(member.phoneNumber.countryCode + member.phoneNumber.number)
                member.name?.let { name -> add(name) }
            }
            addAll(list.guests.map { guest -> guest.name })
        }.joinToString(" | ").lowercase()
    }

    /**
     * When the list's access changes next, or what has become of it.
     */
    private fun accessDetail(insight: ListInsight): String? {
        val now = insight.now
        return when (insight.state) {
            AccessState.ACTIVE -> insight.runningUntil?.let { until -> "until ${moment(until, now)}" }
            AccessState.UPCOMING -> insight.nextFrom?.let { from -> "starts ${moment(from, now)}, ${relative(insight.timeUntil(from))}" }
            AccessState.ENDED -> insight.lastUntil?.let { until ->
                "ended ${moment(until, now)}" + insight.removedAround?.let { removed -> ", removed around ${day(removed, now)}" }.orEmpty()
            }

            AccessState.NO_RULES -> null
        }
    }

    private fun StringBuilder.assets(system: SystemDescription, insight: ReportInsight, keystudio: KeystudioLinks?) {
        val assets = system.assets

        append("<section id=\"assets\">\n")
        append("<div class=\"section-head\">")
        sectionHeading("Assets", assets.size)
        if (keystudio != null) {
            append(keystudioLink(keystudio.system(system.id), "Asset mapping in Keystudio"))
        }
        append("</div>\n")

        if (assets.isEmpty()) {
            append("<p class=\"empty\">The system has no assets.</p>\n")
        } else {
            append("<div class=\"assets\">\n")
            for (asset in assets) {
                append("<article class=\"asset card\">\n")
                append("<h3><code>").append(escape(asset.id)).append("</code></h3>\n")

                if (asset.opens.isEmpty()) {
                    append("<p class=\"opens-nothing\">Opens nothing. It isn't mapped to a door in Oslonøkkelen.</p>\n")
                } else {
                    append("<ul class=\"operations\">\n")
                    for (operation in asset.opens) {
                        operation(operation)
                    }
                    append("</ul>\n")
                }

                assetUse(asset, insight.listsByAsset[asset.id].orEmpty(), insight.now)
                append("</article>\n")
            }
            append("</div>\n")
        }
        append("</section>\n")
    }

    /**
     * Whether the asset is open to someone now and when it is next, and the lists that have rules for it.
     */
    private fun StringBuilder.assetUse(asset: SystemDescription.Asset, lists: List<ListInsight>, now: LocalDateTime) {
        val assetId = asset.id

        append("<div class=\"asset-use\">")
        if (lists.isEmpty()) {
            append("<p class=\"muted\">Not used by any list</p></div>\n")
            return
        }

        // An asset that opens nothing isn't open to anyone, whatever the rules say
        if (asset.opens.isNotEmpty()) {
            val rules = lists.flatMap { list -> list.list.rules.filter { rule -> rule.asset == assetId } }
            val openThrough = lists.count { list -> list.list.rules.any { rule -> rule.asset == assetId && rule.isRunning(now) } }
            val next = rules.filter { rule -> rule.from > now }.minOfOrNull { rule -> rule.from }

            append("<p>")
            if (openThrough > 0) {
                append("<span class=\"key seg-active\">Open now through ").append(count(openThrough, "list")).append("</span>")
            } else if (next != null) {
                append("<span class=\"key seg-upcoming\">Next access ").append(moment(next, now)).append("</span>")
            } else {
                append("<span class=\"key seg-ended\">No access now or ahead</span>")
            }
            append("</p>")
        }

        append("<p class=\"used-by\">Used by ")
        append(lists.take(ASSET_LIST_LINKS).joinToString(" ") { list -> listLink(list.list.id, "<code>${escape(list.list.id)}</code>", cssClass = "chip") })
        if (lists.size > ASSET_LIST_LINKS) {
            append(" <a href=\"#lists\" data-list-filter=\"").append(escape(assetId)).append("\">and ").append(lists.size - ASSET_LIST_LINKS).append(" more</a>")
        }
        append("</p></div>\n")
    }

    private fun StringBuilder.operation(operation: SystemDescription.Operation) {
        // Written as "<place>: <door>"
        val place = operation.name.substringBefore(": ", missingDelimiterValue = "")
        val door = operation.name.substringAfter(": ")
        val imageUri = operation.imageUri?.takeIf { uri -> uri.startsWith("https://") || uri.startsWith("http://") }

        append("<li>")
        if (imageUri != null) {
            append("<a class=\"thumb\" href=\"").append(escape(imageUri)).append("\" target=\"_blank\" rel=\"noopener\">")
            append("<img src=\"").append(escape(imageUri)).append("\" alt=\"").append(escape(operation.name)).append("\" loading=\"lazy\">")
            append("</a>")
        } else {
            append("<span class=\"thumb none\" aria-hidden=\"true\"></span>")
        }
        append("<span class=\"operation-name\"><strong>").append(escape(door)).append("</strong>")
        if (place.isNotEmpty()) {
            append("<span class=\"muted\">").append(escape(place)).append("</span>")
        }
        append("</span></li>\n")
    }

    private fun StringBuilder.listView(insight: ListInsight, report: Report, keystudio: KeystudioLinks?) {
        val list = insight.list
        val limits = report.system.limits
        val assetsById = report.system.assets.associateBy { asset -> asset.id }

        append("<section class=\"list-view\" data-list=\"").append(escape(list.id)).append("\" hidden>\n")
        append("<a class=\"back\" href=\"#\">← All lists</a>\n")
        append("<header class=\"list-header\">\n")
        append("<h2 class=\"list-title\">").append(escape(list.title)).append(" ").append(statePill(insight.state))
        if (keystudio != null) {
            append(keystudioLink(keystudio.list(report.system.id, list.id), "Open in Keystudio", cssClass = "keystudio button"))
        }
        append("</h2>\n")
        append("<p class=\"muted\"><code>").append(escape(list.id)).append("</code> · version ").append(list.version)
        append(" · ").append(list.members.size).append(" of ").append(limits.maxMembersPerList).append(" members")
        append(" · ").append(list.rules.size).append(" of ").append(limits.maxRulesPerList).append(" rules")
        append(" · ").append(list.links.size).append(" of ").append(limits.maxLinksPerList).append(" links")
        append("</p>\n")

        if (list.description != null) {
            append("<p class=\"description\">").append(escape(list.description!!)).append("</p>\n")
        }
        val links = list.links.filter { link -> SAFE_LINK_SCHEMES.any { scheme -> link.url.startsWith(scheme) } }
        if (links.isNotEmpty()) {
            append("<p class=\"links\">")
            for (link in links) {
                append("<a class=\"chip\" href=\"").append(escape(link.url)).append("\" target=\"_blank\" rel=\"noopener\">").append(escape(link.title)).append("</a> ")
            }
            append("</p>\n")
        }
        append("</header>\n")

        if (insight.findings.isNotEmpty()) {
            append("<ul class=\"findings\">\n")
            for (finding in insight.findings) {
                finding(finding, listTitle = null)
            }
            append("</ul>\n")
        }

        append("<div class=\"summary\">\n")
        who(insight, report)
        where(insight, assetsById)
        whenCard(insight, report.timeZone)
        append("</div>\n")

        members(insight, report, keystudio)
        rules(insight, assetsById)

        val localEvents = insight.events.map { event -> event to event.timestamp.toLocalDateTime(report.timeZone) }
        calendar(localEvents, list.rules, insight.now.date)
        timeline(localEvents, auditLog = keystudio?.listAuditLog(report.system.id, list.id))

        append("</section>\n")
    }

    private fun StringBuilder.who(insight: ListInsight, report: Report) {
        val list = insight.list
        val unknown = list.members.size - insight.joined.size - insight.waiting.size

        append("<div class=\"card\">\n<h3>Who</h3>\n")
        if (list.members.isEmpty()) {
            append("<p class=\"empty\">The list has no members.</p>\n</div>\n")
            return
        }

        append("<p class=\"lead\">").append(insight.joined.size).append(" of ").append(count(list.members.size, "member")).append(" joined</p>\n")
        bar("seg-joined" to insight.joined.size, "seg-waiting" to insight.waiting.size, "seg-ended" to unknown)

        append("<ul class=\"facts\">\n")
        if (insight.waiting.isNotEmpty()) {
            val longest = report.generatedAt - insight.waiting.minOf { member -> member.invitedAt }
            append("<li>").append(insight.waiting.size).append(if (insight.waiting.size == 1) " hasn't entered the code yet, after " else " haven't entered their code yet, the longest for ").append(length(longest)).append("</li>\n")
        }
        val mayInvite = list.members.count { member -> member.canInviteGuests }
        append("<li>").append(if (mayInvite == 0) "Nobody" else count(mayInvite, "member")).append(" may invite guests</li>\n")
        if (list.guests.isNotEmpty()) {
            append("<li>").append(count(list.guests.size, "guest")).append(", invited by ").append(count(insight.guestsByMember.size, "member")).append("</li>\n")
        }
        append("</ul>\n</div>\n")
    }

    private fun StringBuilder.where(insight: ListInsight, assetsById: Map<String, SystemDescription.Asset>) {
        val assetIds = insight.list.rules.map { rule -> rule.asset }.distinct()
        val doors = assetIds.flatMap { assetId -> assetsById[assetId]?.opens.orEmpty() }.distinctBy { operation -> operation.name }
        val doorless = assetIds.filter { assetId -> assetsById[assetId]?.opens.isNullOrEmpty() }

        append("<div class=\"card\">\n<h3>Where</h3>\n")
        if (assetIds.isEmpty()) {
            append("<p class=\"empty\">No rules, so no doors.</p>\n</div>\n")
            return
        }

        append("<p class=\"lead\">").append(count(doors.size, "door")).append(" through ").append(count(assetIds.size, "asset")).append("</p>\n")
        if (doors.isNotEmpty()) {
            append("<ul class=\"operations\">\n")
            for (operation in doors.take(SUMMARY_DOORS)) {
                operation(operation)
            }
            append("</ul>\n")
        }
        if (doors.size > SUMMARY_DOORS) {
            append("<p class=\"note\">And ").append(doors.size - SUMMARY_DOORS).append(" more, see the rules.</p>\n")
        }
        for (assetId in doorless) {
            append("<p class=\"opens-nothing\"><code>").append(escape(assetId)).append("</code> opens nothing</p>\n")
        }
        append("</div>\n")
    }

    /**
     * The life of the list: invitations go out, access starts and ends, and backend removes it some weeks later.
     */
    private fun StringBuilder.whenCard(insight: ListInsight, timeZone: TimeZone) {
        val now = insight.now
        val firstFrom = insight.firstFrom
        val lastUntil = insight.lastUntil
        val removedAround = insight.removedAround

        append("<div class=\"card\">\n<h3>When</h3>\n")
        if (firstFrom == null || lastUntil == null || removedAround == null) {
            append("<p class=\"empty\">No rules, so never.</p>\n</div>\n")
            return
        }

        append("<p class=\"lead\">")
        append(
            when (insight.state) {
                AccessState.ACTIVE -> "Gives access now"
                AccessState.UPCOMING -> "Gives access ${relative(insight.timeUntil(insight.nextFrom ?: firstFrom))}"
                else -> "Gave access until ${length(-insight.timeUntil(lastUntil))} ago"
            }
        )
        append("</p>\n")

        append("<ol class=\"life\">\n")
        val firstInvitation = insight.list.members.minOfOrNull { member -> member.invitedAt }?.toLocalDateTime(timeZone)
        if (firstInvitation != null) {
            lifeStep("First invitation", moment(firstInvitation, now), done = true)
        }
        lifeStep("Access starts", moment(firstFrom, now), done = firstFrom <= now)

        val nextFrom = insight.nextFrom
        if (insight.state == AccessState.UPCOMING && nextFrom != null && nextFrom != firstFrom) {
            lifeStep("Next access", moment(nextFrom, now), done = false)
        }
        val runningUntil = insight.runningUntil
        if (runningUntil != null && runningUntil != lastUntil) {
            lifeStep("This access ends", moment(runningUntil, now), done = false)
        }

        lifeStep(if (insight.windows.size > 1) "Last access ends" else "Access ends", moment(lastUntil, now), done = lastUntil < now)
        lifeStep("Removed", "around ${day(removedAround, now)}", done = false)
        append("</ol>\n</div>\n")
    }

    private fun StringBuilder.lifeStep(label: String, time: String, done: Boolean) {
        append("<li").append(if (done) " class=\"done\"" else "").append("><span>").append(label).append("</span><span class=\"life-time\">").append(time).append("</span></li>\n")
    }

    /**
     * The members, each followed by the guests they invited.
     */
    private fun StringBuilder.members(insight: ListInsight, report: Report, keystudio: KeystudioLinks?) {
        val list = insight.list

        append("<section>\n")
        append("<div class=\"section-head\">")
        sectionHeading("Members", list.members.size, level = 3)
        append("<span class=\"head-actions\">")
        if (keystudio != null) {
            append(keystudioLink(keystudio.listMembers(report.system.id, list.id), "Keys in Keystudio"))
        }
        if (list.members.any { member -> member.code != null }) {
            append("<button type=\"button\" class=\"toggle-codes\" aria-pressed=\"false\">Show codes</button>")
        }
        append("</span></div>\n")

        if (list.members.isEmpty()) {
            append("<p class=\"empty\">The list has no members.</p>\n</section>\n")
            return
        }

        append("<div class=\"table-wrap\"><table class=\"members\">\n")
        append("<thead><tr><th>Phone number</th><th>Name</th><th>Status</th><th>Guests</th><th>Code</th><th>Invited</th><th>Joined</th><th></th></tr></thead>\n<tbody>\n")
        for (member in list.members) {
            val guests = insight.guestsByMember[member.phoneNumber].orEmpty()
            val status = member.status.value ?: "unknown"
            val phoneNumber = escape(member.phoneNumber.toString())

            append("<tr>")
            append("<td class=\"nowrap\">").append(phoneNumber).append("</td>")
            append("<td>").append(member.name?.let { name -> escape(name) } ?: NONE).append("</td>")
            append("<td>").append(pill("status-${escape(status)}", status))
            if (member.status == PushListState.Status.INVITED) {
                append("<span class=\"sub\">for ").append(length(report.generatedAt - member.invitedAt)).append("</span>")
            }
            append("</td>")

            append("<td>")
            append(
                when {
                    guests.isNotEmpty() -> count(guests.size, "guest")
                    member.canInviteGuests -> "May invite"
                    else -> NONE
                }
            )
            if (guests.isNotEmpty() && !member.canInviteGuests) {
                append("<span class=\"sub\">may no longer invite</span>")
            }
            append("</td>")

            append("<td class=\"nowrap\">")
            val code = member.code
            if (code == null) {
                append(NONE)
            } else {
                append("<code class=\"code\" data-code=\"").append(escape(code)).append("\">").append(CODE_MASK).append("</code>")
                // Shown by the script together with the code
                append("<button type=\"button\" class=\"copy-code\" title=\"Copy the code\" aria-label=\"Copy the code\" hidden></button>")
            }
            append("</td>")
            append("<td class=\"nowrap\">").append(instant(member.invitedAt, report.timeZone)).append("</td>")
            append("<td class=\"nowrap\">").append(member.joinedAt?.let { joinedAt -> instant(joinedAt, report.timeZone) } ?: NONE).append("</td>")
            append("<td class=\"num\"><button type=\"button\" class=\"link\" data-events-for=\"").append(phoneNumber).append("\">Events</button></td>")
            append("</tr>\n")

            for (guest in guests) {
                guestRow(guest, invitedBy = null, report.timeZone)
            }
        }

        // Backend only answers with guests of members on the list, so there shouldn't be any of these
        val memberNumbers = list.members.map { member -> member.phoneNumber }.toSet()
        for (guest in list.guests.filter { guest -> guest.invitedBy !in memberNumbers }) {
            guestRow(guest, invitedBy = guest.invitedBy.toString(), report.timeZone)
        }
        append("</tbody></table></div>\n")
        append("</section>\n")
    }

    /**
     * @param invitedBy Only for a guest whose member isn't on the row above.
     */
    private fun StringBuilder.guestRow(guest: PushListState.Guest, invitedBy: String?, timeZone: TimeZone) {
        append("<tr class=\"guest-row\">")
        append("<td class=\"nowrap muted\">↳ ").append(if (invitedBy != null) "guest of ${escape(invitedBy)}" else "their guest").append("</td>")
        append("<td>").append(escape(guest.name)).append("</td>")
        append("<td>").append(pill("status-guest", "guest")).append("</td>")
        append("<td></td><td></td><td></td>")
        append("<td class=\"nowrap\">").append(instant(guest.joinedAt, timeZone)).append("</td>")
        append("<td></td></tr>\n")
    }

    /**
     * The rules as the time windows they make up, each with the assets it opens.
     */
    private fun StringBuilder.rules(insight: ListInsight, assetsById: Map<String, SystemDescription.Asset>) {
        val windows = insight.windows

        append("<section>\n")
        sectionHeading("Rules", insight.list.rules.size, level = 3)

        if (windows.isEmpty()) {
            append("<p class=\"empty\">The list has no rules, so it gives access to nothing.</p>\n</section>\n")
            return
        }
        if (windows.size < insight.list.rules.size) {
            append("<p class=\"note above\">Rules with the same from and until are shown together, as ").append(count(windows.size, "time window")).append(".</p>\n")
        }

        append("<div class=\"table-wrap\"><table class=\"rules\">\n<thead><tr><th>From and until</th><th class=\"num\">Lasts</th><th>Opens</th><th></th></tr></thead>\n<tbody>\n")
        for (window in windows) {
            val state = AccessState.of(listOf(PushList.Rule(asset = "", from = window.from, until = window.until)), insight.now)

            append("<tr class=\"window-").append(state.cssName).append("\">")
            append("<td class=\"nowrap\" title=\"").append(window.from).append(" until ").append(window.until).append("\">").append(period(window.from, window.until, insight.now)).append("</td>")
            append("<td class=\"num\">").append(formatDuration(insight.timeUntil(window.until) - insight.timeUntil(window.from))).append("</td>")
            append("<td><ul class=\"window-assets\">")
            for (assetId in window.assets) {
                val asset = assetsById[assetId]
                append("<li><code class=\"tag\">").append(escape(assetId)).append("</code> ")
                append(
                    when {
                        asset == null -> "<span class=\"opens-nothing\">Not one of the system's assets</span>"
                        asset.opens.isEmpty() -> "<span class=\"opens-nothing\">Opens nothing</span>"
                        else -> escape(asset.opens.joinToString(", ") { operation -> operation.name })
                    }
                )
                append("</li>")
            }
            append("</ul></td>")
            append("<td>").append(statePill(state)).append("</td>")
            append("</tr>\n")
        }
        append("</tbody></table></div>\n")
        append("</section>\n")
    }

    /**
     * One month grid, weeks starting on Monday, for every month from the first day with something to show to the last.
     */
    private fun StringBuilder.calendar(events: List<Pair<ListEvents.Event, LocalDateTime>>, rules: List<PushList.Rule>, today: LocalDate) {
        val eventsPerDay = events.groupingBy { (_, time) -> time.date }.eachCount()
        val shownFrom = today.minus(CALENDAR_RULE_YEARS, DateTimeUnit.YEAR)
        val shownUntil = today.plus(CALENDAR_RULE_YEARS, DateTimeUnit.YEAR)
        val accessPerDay = accessPerDay(rules, shownFrom, shownUntil)
        val days = eventsPerDay.keys + accessPerDay.keys

        append("<section>\n")
        append("<h3>Calendar</h3>\n")
        if (days.isEmpty()) {
            append("<p class=\"empty\">No events and no rules to show.</p>\n</section>\n")
            return
        }

        append("<div class=\"legend\"><span><i class=\"swatch heat\"></i>Events, darker on busy days</span><span><i class=\"swatch access-bar\"></i>Rules give access</span><span><i class=\"swatch today\"></i>Today</span><span>Click a day to see its events</span></div>\n")

        var month = days.min().let { first -> LocalDate(first.year, first.month, 1) }
        val lastMonth = days.max().let { last -> LocalDate(last.year, last.month, 1) }

        append("<div class=\"calendar\">\n")
        while (month <= lastMonth) {
            month(month, eventsPerDay, accessPerDay, today)
            month = month.plus(1, DateTimeUnit.MONTH)
        }
        append("</div>\n")

        val clipped = rules.any { rule -> rule.from.date < shownFrom || rule.until.date > shownUntil }
        if (clipped) {
            append("<p class=\"note\">Rules are shown from ").append(shownFrom).append(" until ").append(shownUntil).append(".</p>\n")
        }
        append("</section>\n")
    }

    private fun StringBuilder.month(
        firstDay: LocalDate,
        eventsPerDay: Map<LocalDate, Int>,
        accessPerDay: Map<LocalDate, List<String>>,
        today: LocalDate
    ) {
        val monthName = MonthNames.ENGLISH_FULL.names[firstDay.month.ordinal]

        append("<div class=\"month card\">\n<h4>").append(monthName).append(" ").append(firstDay.year).append("</h4>\n<div class=\"grid\">")
        for (weekday in weekdays) {
            append("<span class=\"weekday\">").append(weekday).append("</span>")
        }
        repeat(firstDay.dayOfWeek.isoDayNumber - 1) {
            append("<span class=\"day blank\"></span>")
        }

        var day = firstDay
        while (day.month == firstDay.month) {
            val count = eventsPerDay[day]
            val access = accessPerDay[day]
            val classes = buildList {
                add("day")
                if (count != null) {
                    add("has-events")
                    add("level-${level(count)}")
                }
                if (access != null) {
                    add("access")
                    if (day.minus(1, DateTimeUnit.DAY) !in accessPerDay) add("access-start")
                    if (day.plus(1, DateTimeUnit.DAY) !in accessPerDay) add("access-end")
                }
                if (day == today) add("today")
            }.joinToString(" ")

            if (count != null || access != null) {
                val summary = daySummary(day, count, access)
                append("<button type=\"button\" class=\"").append(classes).append("\" data-date=\"").append(day).append("\" data-summary=\"").append(escape(summary)).append("\" title=\"").append(escape(summary)).append("\">")
                append("<span class=\"day-number\">").append(day.day).append("</span></button>")
            } else {
                append("<span class=\"").append(classes).append("\"><span class=\"day-number\">").append(day.day).append("</span></span>")
            }
            day = day.plus(1, DateTimeUnit.DAY)
        }
        append("</div>\n</div>\n")
    }

    private fun daySummary(day: LocalDate, events: Int?, access: List<String>?): String {
        return buildList {
            add(longDateFormat.format(day))
            add(if (events == null) "no events" else count(events, "event"))
            if (access != null) {
                add("access to ${access.joinToString("; ")}")
            }
        }.joinToString(" · ")
    }

    /**
     * What the rules give access to on each day between [shownFrom] and [shownUntil], like `room-3 from 16:00`. Assets
     * with the same times that day are named together.
     */
    internal fun accessPerDay(rules: List<PushList.Rule>, shownFrom: LocalDate, shownUntil: LocalDate): Map<LocalDate, List<String>> {
        class Access(val asset: String, val start: LocalDateTime, val text: String)

        val accessPerDay = mutableMapOf<LocalDate, MutableList<Access>>()
        for (rule in rules) {
            if (rule.until <= rule.from) {
                continue
            }
            // A rule ending at midnight doesn't give access the day it ends
            val lastDay = if (rule.until.time == LocalTime(0, 0)) rule.until.date.minus(1, DateTimeUnit.DAY) else rule.until.date
            var day = maxOf(rule.from.date, shownFrom)
            while (day <= minOf(lastDay, shownUntil)) {
                val dayStart = day.atTime(0, 0)
                val nextDayStart = day.plus(1, DateTimeUnit.DAY).atTime(0, 0)
                val start = maxOf(rule.from, dayStart)
                val end = minOf(rule.until, nextDayStart)
                val text = when {
                    start == dayStart && end == nextDayStart -> "all day"
                    start == dayStart -> "until ${timeFormat.format(end.time)}"
                    end == nextDayStart -> "from ${timeFormat.format(start.time)}"
                    else -> "${timeFormat.format(start.time)}–${timeFormat.format(end.time)}"
                }
                accessPerDay.getOrPut(day) { mutableListOf() }.add(Access(rule.asset, start, text))
                day = day.plus(1, DateTimeUnit.DAY)
            }
        }

        return accessPerDay.mapValues { (_, accesses) ->
            accesses
                .sortedBy { access -> access.start }
                .groupBy { access -> access.text }
                .map { (text, sameTime) -> "${sameTime.map { access -> access.asset }.distinct().joinToString(", ")} $text" }
        }
    }

    private fun level(count: Int): Int {
        return when {
            count >= 10 -> 4
            count >= 4 -> 3
            count >= 2 -> 2
            else -> 1
        }
    }

    /**
     * The events grouped by day, oldest first, with the quiet stretches between them called out. Each has the icon of
     * its type, and carries the member it happened to, which is how a member's events include what happened to their
     * guests. The script filters them by the day picked in the calendar, by the types picked above them and by the
     * text typed there.
     *
     * @param auditLog Where the list's audit log is in Keystudio, which is where backend has the events from.
     */
    private fun StringBuilder.timeline(events: List<Pair<ListEvents.Event, LocalDateTime>>, auditLog: String?) {
        append("<section class=\"events\">\n")
        append("<div class=\"section-head\">")
        sectionHeading("Events", events.size, level = 3)
        if (auditLog != null) {
            append(keystudioLink(auditLog, "Audit log in Keystudio"))
        }
        append("</div>\n")

        if (events.isEmpty()) {
            append("<p class=\"empty\">No events. Backend keeps a list's events for a year.</p>\n")
            append("</section>\n")
            return
        }

        val allLabel = if (events.size == 1) "1 event" else "All ${events.size} events"
        append("<div class=\"card events-card\">\n")
        append("<div class=\"filter-bar\">")
        append("<input type=\"search\" class=\"event-filter\" placeholder=\"Filter events, like a phone number\" aria-label=\"Filter the events\">")
        append("<span class=\"filter-label\" data-all=\"").append(allLabel).append("\">").append(allLabel).append("</span>")
        append("<button type=\"button\" class=\"clear-filter\" hidden>Show all events</button>")
        typeFilter(events.map { (event, _) -> event.type })
        append("</div>\n")
        append("<p class=\"empty no-events\" hidden>No events to show.</p>\n")

        append("<ol class=\"timeline\">\n")
        var previousDay: LocalDate? = null
        for ((day, dayEvents) in events.groupBy { (_, time) -> time.date }) {
            if (previousDay != null) {
                val gap = previousDay.daysUntil(day)
                if (gap > 1) {
                    append("<li class=\"tl-gap\">").append(gapText(gap)).append("</li>\n")
                }
            }
            previousDay = day

            append("<li class=\"tl-day\" data-date=\"").append(day).append("\">\n")
            append("<h4 class=\"tl-date\">").append(longDateFormat.format(day))
            append(" <span class=\"count\">").append(count(dayEvents.size, "event")).append("</span></h4>\n")
            append("<ol class=\"tl-events\">\n")
            for ((event, time) in dayEvents) {
                val member = event.member
                append("<li data-type=\"").append(event.type.cssName).append("\"")
                if (member != null) {
                    append(" data-member=\"").append(escape(member.toString())).append("\"")
                }
                append(">").append(eventIcon(event.type))
                append("<time datetime=\"").append(time).append("\">").append(timeSecondsFormat.format(time.time)).append("</time>")
                append("<span class=\"tl-title\">").append(escape(event.title))
                // What happens to a guest is told with names, so the member it belongs to is added
                if (member != null && !mentions(event.title, member)) {
                    append(" <span class=\"tl-member\">").append(escape(member.toString())).append("</span>")
                }
                append("</span></li>\n")
            }
            append("</ol>\n</li>\n")
        }
        append("</ol>\n")
        append("</div>\n")
        append("</section>\n")
    }

    /**
     * One button per type of event the list has, to show only those. They are also what tells the icons apart, so
     * they are left out only when every event is of the same type.
     */
    private fun StringBuilder.typeFilter(types: List<ListEvents.Type>) {
        val numberOfEach = types.groupingBy { type -> type }.eachCount().toSortedMap()
        if (numberOfEach.size < 2) {
            return
        }

        append("<div class=\"type-filter\" role=\"group\" aria-label=\"Show only\">")
        for ((type, number) in numberOfEach) {
            append("<button type=\"button\" class=\"filter type-chip\" data-type-filter=\"").append(type.cssName).append("\" data-label=\"").append(type.label).append("\" aria-pressed=\"false\">")
            append(eventIcon(type, decorative = true)).append(type.label)
            append(" <span class=\"count\">").append(number).append("</span></button>")
        }
        append("</div>")
    }

    /**
     * The mark of a type of event: an icon for the types the report knows, a dot for the rest.
     *
     * @param decorative The type is written next to it, so the icon has nothing to add for a screen reader.
     */
    private fun eventIcon(type: ListEvents.Type, decorative: Boolean = false): String {
        val name = if (decorative) "aria-hidden=\"true\"" else "role=\"img\" aria-label=\"${type.label}\" title=\"${type.label}\""
        return "<span class=\"ev-icon ev-${type.cssName}\" $name></span>"
    }

    /**
     * Whether a title has the phone number in it, however it is spaced.
     */
    private fun mentions(title: String, phoneNumber: PhoneNumber): Boolean {
        return title.filterNot(Char::isWhitespace).contains(phoneNumber.toString().filterNot(Char::isWhitespace))
    }

    private fun gapText(days: Int): String {
        return when {
            days < 14 -> "$days days later"
            days < 60 -> "${days / 7} weeks later"
            else -> "${days / 30} months later"
        }
    }

    private fun formatDuration(duration: Duration): String {
        if (!duration.isPositive()) {
            return "-"
        }
        return duration.toComponents { days, hours, minutes, _, _ ->
            listOfNotNull(
                days.takeIf { it > 0 }?.let { "$it d" },
                hours.takeIf { it > 0 }?.let { "$it h" },
                minutes.takeIf { it > 0 }?.let { "$it min" }
            ).joinToString(" ").ifEmpty { "< 1 min" }
        }
    }

    private fun StringBuilder.sectionHeading(title: String, count: Int, level: Int = 2) {
        append("<h").append(level).append(">").append(title).append(" <span class=\"count\">").append(count).append("</span></h").append(level).append(">\n")
    }

    private fun statePill(state: AccessState): String {
        return pill("access-${state.cssName}", state.label)
    }

    private fun pill(cssClass: String, label: String): String {
        return "<span class=\"pill $cssClass\">${escape(label)}</span>"
    }

    /**
     * A day the way people say it, like `Tue 15 Dec`, with the year when it isn't the one the report was made in.
     */
    private fun day(date: LocalDate, now: LocalDateTime): String {
        val day = shortDateFormat.format(date)
        return if (date.year == now.year) day else "$day ${date.year}"
    }

    private fun moment(time: LocalDateTime, now: LocalDateTime): String {
        return "${day(time.date, now)} ${timeFormat.format(time.time)}"
    }

    private fun period(from: LocalDateTime, until: LocalDateTime, now: LocalDateTime): String {
        return if (from.date == until.date) {
            "${moment(from, now)}–${timeFormat.format(until.time)}"
        } else {
            "${moment(from, now)} – ${moment(until, now)}"
        }
    }

    /**
     * @param html What to click, already escaped.
     */
    private fun keystudioLink(
        href: String,
        html: String,
        title: String? = null,
        cssClass: String = "keystudio"
    ): String {
        val titleAttribute = if (title != null) " title=\"${escape(title)}\"" else ""
        return "<a class=\"$cssClass\" href=\"${escape(href)}\" target=\"_blank\" rel=\"noopener\"$titleAttribute>$html</a>"
    }

    private fun listLink(listId: String, html: String, cssClass: String? = null): String {
        val classAttribute = if (cssClass != null) " class=\"$cssClass\"" else ""
        return "<a$classAttribute href=\"#/lists/${escape(listId)}\">$html</a>"
    }

    /**
     * A moment to the minute, with the seconds for whoever hovers over it.
     */
    private fun instant(instant: Instant, timeZone: TimeZone): String {
        val local = instant.toLocalDateTime(timeZone)
        return "<time datetime=\"$instant\" title=\"${secondsFormat.format(local)}\">${minutesFormat.format(local)}</time>"
    }

    internal fun escape(text: String): String {
        return buildString(text.length) {
            for (char in text) {
                when (char) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(char)
                }
            }
        }
    }
}
