package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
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
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Renders a [Report] as one html file that needs nothing else, apart from the operations' images, which are linked
 * from where backend has them.
 *
 * The overview shows the assets and the lists. Each list has its own view, shown by a small script when the address
 * ends with `#/lists/<id>`, with a month calendar of its events and the days its rules give access, above a timeline
 * of the events grouped by day. Clicking a day in the calendar shows only that day in the timeline.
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

    private val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    /**
     * Rules can be long, so the calendar only shows the days they give access within this far from the day the report
     * was made. Events are always shown, backend keeps them for a year.
     */
    private const val CALENDAR_RULE_YEARS = 1

    fun render(report: Report): String {
        val listsByAsset = report.lists
            .flatMap { listReport -> listReport.list.rules.map { rule -> rule.asset to listReport.list.id } }
            .groupBy({ (asset, _) -> asset }, { (_, listId) -> listId })
            .mapValues { (_, listIds) -> listIds.distinct() }

        val now = report.generatedAt.toLocalDateTime(report.timeZone)

        return buildString {
            append("<!doctype html>\n<html lang=\"en\">\n<head>\n")
            append("<meta charset=\"utf-8\">\n")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            append("<title>").append(escape(report.system.name)).append(" – keychain report</title>\n")
            append("<style>").append(STYLE).append("</style>\n")
            append("</head>\n<body>\n")

            pageHeader(report, now)

            append("<main>\n")
            append("<div id=\"overview\">\n")
            lists(report, now)
            assets(report.system.assets, listsByAsset)
            append("</div>\n")

            for (listReport in report.lists) {
                listView(listReport, report, now)
            }
            append("</main>\n")

            append("<script>").append(SCRIPT).append("</script>\n")
            append("</body>\n</html>\n")
        }
    }

    private fun StringBuilder.pageHeader(report: Report, now: LocalDateTime) {
        val lists = report.lists.map { listReport -> listReport.list }
        val members = lists.flatMap { list -> list.members }
        val joined = members.count { member -> member.status == PushListState.Status.JOINED }
        val active = lists.count { list -> AccessState.of(list.rules, now) == AccessState.ACTIVE }
        val events = report.lists.sumOf { listReport -> listReport.events.size }

        append("<header class=\"page-header\">\n")
        append("<p class=\"eyebrow\">Keychain push report</p>\n")
        append("<h1>").append(escape(report.system.name)).append("</h1>\n")
        append("<dl class=\"meta\">")
        meta("System", "<code>${escape(report.system.id)}</code>")
        meta("Backend", escape(report.backendUri))
        meta("Generated", "${formatInstant(report.generatedAt, report.timeZone)} (${escape(report.timeZone.id)})")
        meta("Limits", "${report.system.limits.maxMembersPerList} members, ${report.system.limits.maxRulesPerList} rules, ${report.system.limits.maxLinksPerList} links per list")
        append("</dl>\n")

        append("<div class=\"stats\">")
        stat("Lists", lists.size, "$active active now")
        stat("Members", members.size, "$joined joined")
        stat("Events", events, "kept for a year")
        stat("Assets", report.system.assets.size, "${report.system.assets.sumOf { asset -> asset.opens.size }} doors")
        append("</div>\n")
        append("</header>\n")
    }

    private fun StringBuilder.meta(term: String, html: String) {
        append("<div><dt>").append(term).append("</dt><dd>").append(html).append("</dd></div>")
    }

    private fun StringBuilder.stat(label: String, value: Int, detail: String) {
        append("<div class=\"stat\"><span class=\"stat-label\">").append(label).append("</span>")
        append("<span class=\"stat-value\">").append(value).append("</span>")
        append("<span class=\"stat-detail\">").append(escape(detail)).append("</span></div>")
    }

    private fun StringBuilder.assets(assets: List<SystemDescription.Asset>, listsByAsset: Map<String, List<String>>) {
        append("<section>\n")
        sectionHeading("Assets", assets.size)

        if (assets.isEmpty()) {
            append("<p class=\"empty\">The system has no assets.</p>\n")
        } else {
            append("<div class=\"assets\">\n")
            for (asset in assets) {
                append("<article class=\"asset card\">\n")
                append("<h3><code>").append(escape(asset.id)).append("</code></h3>\n")

                if (asset.opens.isEmpty()) {
                    append("<p class=\"empty\">Opens nothing</p>\n")
                } else {
                    append("<ul class=\"operations\">\n")
                    for (operation in asset.opens) {
                        operation(operation)
                    }
                    append("</ul>\n")
                }

                val listIds = listsByAsset[asset.id].orEmpty()
                append("<p class=\"used-by\">")
                if (listIds.isEmpty()) {
                    append("Not used by any list")
                } else {
                    append("Used by ")
                    append(listIds.joinToString(" ") { listId -> listLink(listId, cssClass = "chip") })
                }
                append("</p>\n")
                append("</article>\n")
            }
            append("</div>\n")
        }
        append("</section>\n")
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
            append("<span class=\"thumb none\" aria-hidden=\"true\">No image</span>")
        }
        append("<span class=\"operation-name\"><strong>").append(escape(door)).append("</strong>")
        if (place.isNotEmpty()) {
            append("<span class=\"muted\">").append(escape(place)).append("</span>")
        }
        append("</span></li>\n")
    }

    private fun StringBuilder.lists(report: Report, now: LocalDateTime) {
        append("<section>\n")
        sectionHeading("Lists", report.lists.size)

        if (report.lists.isEmpty()) {
            append("<p class=\"empty\">The system has no lists.</p>\n")
        } else {
            append("<div class=\"table-wrap\"><table class=\"lists\">\n")
            append("<thead><tr><th>List</th><th>Access</th><th>Period</th><th class=\"num\">Members</th><th class=\"num\">Rules</th><th class=\"num\">Events</th><th>Last event</th></tr></thead>\n<tbody>\n")
            for (listReport in report.lists) {
                val list = listReport.list
                val joined = list.members.count { member -> member.status == PushListState.Status.JOINED }

                append("<tr data-href=\"#/lists/").append(escape(list.id)).append("\">")
                append("<td><span class=\"list-name\">").append(listLink(list.id)).append("<span>").append(escape(list.title)).append("</span></span></td>")
                append("<td>").append(AccessState.of(list.rules, now).pill()).append("</td>")
                append("<td class=\"nowrap\">").append(period(list.rules)).append("</td>")
                append("<td class=\"num\">").append(list.members.size).append("<span class=\"sub\">").append(joined).append(" joined")
                if (list.guests.isNotEmpty()) {
                    append(", ").append(list.guests.size).append(if (list.guests.size == 1) " guest" else " guests")
                }
                append("</span></td>")
                append("<td class=\"num\">").append(list.rules.size).append("</td>")
                append("<td class=\"num\">").append(listReport.events.size).append("</td>")
                append("<td class=\"nowrap\">").append(listReport.events.lastOrNull()?.let { event -> formatInstant(event.timestamp, report.timeZone) } ?: "<span class=\"muted\">-</span>").append("</td>")
                append("</tr>\n")
            }
            append("</tbody></table></div>\n")
        }
        append("</section>\n")
    }

    private fun StringBuilder.listView(listReport: ListReport, report: Report, now: LocalDateTime) {
        val list = listReport.list
        val operationsByAsset = report.system.assets.associate { asset -> asset.id to asset.opens }

        append("<section class=\"list-view\" data-list=\"").append(escape(list.id)).append("\" hidden>\n")
        append("<a class=\"back\" href=\"#\">← All lists</a>\n")
        append("<header class=\"list-header\">\n")
        append("<h2 class=\"list-title\">").append(escape(list.title)).append(" ").append(AccessState.of(list.rules, now).pill()).append("</h2>\n")
        append("<p class=\"muted\"><code>").append(escape(list.id)).append("</code> · version ").append(list.version)
        append(" · ").append(list.members.size).append(if (list.members.size == 1) " member" else " members")
        append(" · ").append(list.rules.size).append(if (list.rules.size == 1) " rule" else " rules")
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

        val localEvents = listReport.events.map { event -> event to event.timestamp.toLocalDateTime(report.timeZone) }
        calendar(localEvents, list.rules, now.date)
        timeline(localEvents)
        rules(list.rules, operationsByAsset, report.timeZone, now)
        members(list, report.timeZone)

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

        append("<div class=\"legend\"><span><i class=\"swatch heat\"></i>Events, darker on busy days</span><span><i class=\"swatch bar\"></i>Rules give access</span><span><i class=\"swatch today\"></i>Today</span></div>\n")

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
            add(
                if (events == null) {
                    "no events"
                } else if (events == 1) {
                    "1 event"
                } else {
                    "$events events"
                }
            )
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
     * The events grouped by day, oldest first, with the quiet stretches between them called out.
     */
    private fun StringBuilder.timeline(events: List<Pair<ListEvents.Event, LocalDateTime>>) {
        append("<section>\n")
        sectionHeading("Event timeline", events.size, level = 3)

        if (events.isEmpty()) {
            append("<p class=\"empty\">No events. Backend keeps a list's events for a year.</p>\n")
            append("</section>\n")
            return
        }

        val allLabel = if (events.size == 1) "1 event" else "All ${events.size} events"
        append("<div class=\"filter-bar\"><span class=\"filter-label\" data-all=\"").append(allLabel).append("\">").append(allLabel).append("</span>")
        append("<button type=\"button\" class=\"clear-day\" hidden>Show all days</button></div>\n")
        append("<p class=\"empty no-events\" hidden>No events this day.</p>\n")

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
            append(" <span class=\"count\">").append(if (dayEvents.size == 1) "1 event" else "${dayEvents.size} events").append("</span></h4>\n")
            append("<ol class=\"tl-events\">\n")
            for ((event, time) in dayEvents) {
                append("<li><time datetime=\"").append(time).append("\">").append(timeSecondsFormat.format(time.time)).append("</time>")
                append("<span class=\"tl-title\">").append(escape(event.title)).append("</span></li>\n")
            }
            append("</ol>\n</li>\n")
        }
        append("</ol>\n")
        append("</section>\n")
    }

    private fun gapText(days: Int): String {
        return when {
            days < 14 -> "$days days later"
            days < 60 -> "${days / 7} weeks later"
            else -> "${days / 30} months later"
        }
    }

    private fun StringBuilder.rules(
        rules: List<PushList.Rule>,
        operationsByAsset: Map<String, List<SystemDescription.Operation>>,
        timeZone: TimeZone,
        now: LocalDateTime
    ) {
        append("<section>\n")
        sectionHeading("Rules", rules.size, level = 3)

        if (rules.isEmpty()) {
            append("<p class=\"empty\">The list has no rules, so it gives access to nothing.</p>\n</section>\n")
            return
        }

        append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Asset</th><th>Opens</th><th>From</th><th>Until</th><th class=\"num\">Duration</th><th></th></tr></thead>\n<tbody>\n")
        for (rule in rules.sortedBy { rule -> rule.from }) {
            val opens = operationsByAsset[rule.asset]?.joinToString(", ") { operation -> operation.name }
            append("<tr>")
            append("<td><code>").append(escape(rule.asset)).append("</code></td>")
            append("<td>").append(if (opens != null) escape(opens) else "<span class=\"muted\">Not one of the system's assets</span>").append("</td>")
            append("<td class=\"nowrap\">").append(minutesFormat.format(rule.from)).append("</td>")
            append("<td class=\"nowrap\">").append(minutesFormat.format(rule.until)).append("</td>")
            append("<td class=\"num\">").append(formatDuration(rule.until.toInstant(timeZone) - rule.from.toInstant(timeZone))).append("</td>")
            append("<td>").append(AccessState.of(listOf(rule), now).pill()).append("</td>")
            append("</tr>\n")
        }
        append("</tbody></table></div>\n")
        append("</section>\n")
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

    private fun StringBuilder.members(list: PushListState, timeZone: TimeZone) {
        append("<section>\n")
        sectionHeading("Members", list.members.size, level = 3)

        if (list.members.isEmpty()) {
            append("<p class=\"empty\">The list has no members.</p>\n</section>\n")
            return
        }

        append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Phone number</th><th>Status</th><th>Name</th><th>Code</th><th>Guests</th><th>Invited</th><th>Joined</th></tr></thead>\n<tbody>\n")
        for (member in list.members) {
            val status = member.status.value ?: "unknown"
            append("<tr>")
            append("<td class=\"nowrap\">").append(escape(member.phoneNumber.toString())).append("</td>")
            append("<td><span class=\"pill status-").append(escape(status)).append("\">").append(escape(status)).append("</span></td>")
            append("<td>").append(escape(member.name ?: "-")).append("</td>")
            append("<td><code>").append(escape(member.code ?: "-")).append("</code></td>")
            append("<td>").append(if (member.canInviteGuests) "May invite" else "<span class=\"muted\">-</span>").append("</td>")
            append("<td class=\"nowrap\">").append(formatInstant(member.invitedAt, timeZone)).append("</td>")
            append("<td class=\"nowrap\">").append(member.joinedAt?.let { joinedAt -> formatInstant(joinedAt, timeZone) } ?: "<span class=\"muted\">-</span>").append("</td>")
            append("</tr>\n")
        }
        append("</tbody></table></div>\n")
        append("</section>\n")

        if (list.guests.isNotEmpty()) {
            append("<section>\n")
            sectionHeading("Guests", list.guests.size, level = 3)
            append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Name</th><th>Invited by</th><th>Joined</th></tr></thead>\n<tbody>\n")
            for (guest in list.guests) {
                append("<tr>")
                append("<td>").append(escape(guest.name)).append("</td>")
                append("<td class=\"nowrap\">").append(escape(guest.invitedBy.toString())).append("</td>")
                append("<td class=\"nowrap\">").append(formatInstant(guest.joinedAt, timeZone)).append("</td>")
                append("</tr>\n")
            }
            append("</tbody></table></div>\n")
            append("</section>\n")
        }
    }

    private fun StringBuilder.sectionHeading(title: String, count: Int, level: Int = 2) {
        append("<h").append(level).append(">").append(title).append(" <span class=\"count\">").append(count).append("</span></h").append(level).append(">\n")
    }

    /**
     * Whether a list's rules give access when the report was made.
     */
    private enum class AccessState(val label: String) {
        ACTIVE("Active"),
        UPCOMING("Upcoming"),
        ENDED("Ended"),
        NO_RULES("No rules");

        fun pill(): String {
            return "<span class=\"pill access-${name.lowercase().replace('_', '-')}\">$label</span>"
        }

        companion object {
            fun of(rules: List<PushList.Rule>, now: LocalDateTime): AccessState {
                return when {
                    rules.isEmpty() -> NO_RULES
                    rules.any { rule -> rule.from <= now && now < rule.until } -> ACTIVE
                    rules.any { rule -> rule.from > now } -> UPCOMING
                    else -> ENDED
                }
            }
        }
    }

    private fun period(rules: List<PushList.Rule>): String {
        val from = rules.minOfOrNull { rule -> rule.from } ?: return "<span class=\"muted\">-</span>"
        val until = rules.maxOf { rule -> rule.until }
        return if (from.date == until.date) {
            "${from.date} ${timeFormat.format(from.time)}–${timeFormat.format(until.time)}"
        } else {
            "${minutesFormat.format(from)} – ${minutesFormat.format(until)}"
        }
    }

    private fun listLink(listId: String, cssClass: String? = null): String {
        val classAttribute = if (cssClass != null) " class=\"$cssClass\"" else ""
        return "<a$classAttribute href=\"#/lists/${escape(listId)}\"><code>${escape(listId)}</code></a>"
    }

    private fun formatInstant(instant: Instant, timeZone: TimeZone): String {
        return secondsFormat.format(instant.toLocalDateTime(timeZone))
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

    // The schemes backend allows for a list's links
    private val SAFE_LINK_SCHEMES = listOf("https://", "tel:", "mailto:")

    private val STYLE = """
:root {
  color-scheme: light;
  --bg: #f4f5f7;
  --surface: #ffffff;
  --text: #1b1f24;
  --muted: #667180;
  --border: #e1e4e9;
  --shadow: 0 1px 2px rgba(20, 30, 50, .05), 0 1px 1px rgba(20, 30, 50, .03);
  --accent: #2a5bd7;
  --accent-soft: #e8eefc;
  --level-1: #dce6fb;
  --level-2: #b1c8f6;
  --level-3: #6e97ea;
  --level-4: #2a5bd7;
  --access: #2f9e6a;
  --access-soft: #dcf2e6;
  --upcoming: #2a5bd7;
  --upcoming-soft: #e8eefc;
  --ended: #6b7380;
  --ended-soft: #eceef1;
  --warn: #9a6400;
  --warn-soft: #fbf0d9;
  --line: #cfd5dd;
}
@media (prefers-color-scheme: dark) {
  :root {
    color-scheme: dark;
    --bg: #121519;
    --surface: #1a1e24;
    --text: #e6e9ee;
    --muted: #949eac;
    --border: #2b313a;
    --shadow: none;
    --accent: #7ea4f7;
    --accent-soft: #212d46;
    --level-1: #25365a;
    --level-2: #33508a;
    --level-3: #4a71c4;
    --level-4: #7ea4f7;
    --access: #5cc98f;
    --access-soft: #1b3428;
    --upcoming: #7ea4f7;
    --upcoming-soft: #212d46;
    --ended: #9aa3af;
    --ended-soft: #262b33;
    --warn: #e3b25a;
    --warn-soft: #3a2e17;
    --line: #353c47;
  }
}
[hidden] { display: none !important; }
* { box-sizing: border-box; }
body { margin: 0; background: var(--bg); color: var(--text); font: 14px/1.5 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
.page-header, main { max-width: 1200px; margin: 0 auto; padding-inline: 16px; }
.page-header { padding-block: 32px 8px; }
.eyebrow { margin: 0; color: var(--muted); text-transform: uppercase; letter-spacing: .08em; font-size: 12px; font-weight: 600; }
h1 { margin: 4px 0 12px; font-size: 30px; letter-spacing: -.01em; }
h2 { margin: 36px 0 12px; font-size: 20px; }
h3 { margin: 32px 0 12px; font-size: 16px; }
h4 { margin: 0 0 8px; font-size: 14px; }
.count { color: var(--muted); font-weight: normal; }
.meta { display: flex; flex-wrap: wrap; gap: 8px 32px; margin: 0; }
.meta dt { color: var(--muted); font-size: 12px; }
.meta dd { margin: 0; }
.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; margin-top: 24px; }
.stat, .card { background: var(--surface); border: 1px solid var(--border); border-radius: 10px; box-shadow: var(--shadow); }
.stat { padding: 12px 16px; display: flex; flex-direction: column; }
.stat-label { font-size: 12px; color: var(--muted); }
.stat-value { font-size: 26px; font-weight: 650; line-height: 1.2; font-variant-numeric: tabular-nums; }
.stat-detail { font-size: 12px; color: var(--muted); }
main { padding-block: 0 64px; }
a { color: var(--accent); text-decoration: none; }
a:hover { text-decoration: underline; }
code { font: 13px ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.muted { color: var(--muted); }
.empty { color: var(--muted); font-style: italic; }
.note { color: var(--muted); font-size: 12px; margin: 8px 0 0; }
.nowrap { white-space: nowrap; }
.sub { display: block; font-size: 12px; color: var(--muted); }
.chip { display: inline-block; padding: 1px 8px; margin: 2px 0; border-radius: 999px; background: var(--accent-soft); }
.pill { display: inline-block; padding: 1px 9px; border-radius: 999px; font-size: 12px; font-weight: 600; white-space: nowrap; vertical-align: middle; background: var(--ended-soft); color: var(--ended); }
.pill.access-active, .pill.status-joined { background: var(--access-soft); color: var(--access); }
.pill.access-upcoming { background: var(--upcoming-soft); color: var(--upcoming); }
.pill.status-invited { background: var(--warn-soft); color: var(--warn); }
.assets { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; }
.asset { padding: 14px 16px; }
.asset h3 { margin: 0 0 10px; }
.operations { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.operations li { display: flex; gap: 10px; align-items: center; }
.thumb { flex: none; width: 64px; height: 64px; border-radius: 8px; overflow: hidden; background: var(--bg); border: 1px solid var(--border); display: flex; align-items: center; justify-content: center; }
.thumb img { width: 100%; height: 100%; object-fit: cover; }
.thumb.none { font-size: 11px; color: var(--muted); text-align: center; }
.operation-name { display: flex; flex-direction: column; }
.operation-name .muted { font-size: 12px; }
.used-by { margin: 12px 0 0; font-size: 12px; color: var(--muted); }
.table-wrap { overflow-x: auto; background: var(--surface); border: 1px solid var(--border); border-radius: 10px; box-shadow: var(--shadow); }
table { width: 100%; border-collapse: collapse; }
th, td { text-align: left; padding: 9px 14px; border-bottom: 1px solid var(--border); vertical-align: top; }
th { font-size: 12px; color: var(--muted); font-weight: 600; background: var(--bg); }
tbody tr:last-child td { border-bottom: none; }
th.num, td.num { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
table.lists tbody tr { cursor: pointer; }
table.lists tbody tr:hover { background: var(--accent-soft); }
.list-name { display: flex; flex-direction: column; }
.list-name a { width: fit-content; }
.back { display: inline-block; margin-top: 24px; }
.list-header .muted { margin: 4px 0 0; }
.list-title { margin: 12px 0 0; font-size: 26px; display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.description { white-space: pre-wrap; max-width: 70ch; }
.legend { display: flex; flex-wrap: wrap; gap: 6px 20px; margin: -4px 0 12px; font-size: 12px; color: var(--muted); }
.legend span { display: inline-flex; align-items: center; gap: 6px; }
.swatch { display: inline-block; width: 14px; height: 14px; border-radius: 50%; }
.swatch.heat { background: linear-gradient(135deg, var(--level-1) 50%, var(--level-3) 50%); }
.swatch.bar { width: 20px; height: 5px; border-radius: 3px; background: var(--access); }
.swatch.today { box-shadow: inset 0 0 0 2px var(--text); }
.calendar { display: flex; flex-wrap: wrap; gap: 14px; }
.month { padding: 12px 12px 8px; }
.grid { display: grid; grid-template-columns: repeat(7, 36px); row-gap: 2px; }
.weekday { font-size: 11px; color: var(--muted); text-align: center; padding-bottom: 4px; }
.day { position: relative; height: 38px; display: flex; align-items: flex-start; justify-content: center; padding: 3px 0 0; font: inherit; font-size: 12px; color: var(--muted); border: 0; background: none; }
.day.blank { visibility: hidden; }
.day-number { width: 28px; height: 28px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-variant-numeric: tabular-nums; }
button.day { cursor: pointer; color: var(--text); }
button.day:hover .day-number { box-shadow: inset 0 0 0 1px var(--muted); }
.day.level-1 .day-number { background: var(--level-1); }
.day.level-2 .day-number { background: var(--level-2); }
.day.level-3 .day-number { background: var(--level-3); color: #fff; }
.day.level-4 .day-number { background: var(--level-4); color: #fff; font-weight: 600; }
.day.today .day-number { box-shadow: inset 0 0 0 2px var(--text); }
.day.access::after { content: ""; position: absolute; left: 0; right: 0; bottom: 2px; height: 5px; background: var(--access); }
.day.access-start::after { left: 6px; border-top-left-radius: 3px; border-bottom-left-radius: 3px; }
.day.access-end::after { right: 6px; border-top-right-radius: 3px; border-bottom-right-radius: 3px; }
.day.selected .day-number { outline: 2px solid var(--accent); outline-offset: 1px; }
.filter-bar { position: sticky; top: 0; z-index: 1; display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; margin: 0 0 8px; padding: 8px 0; min-height: 28px; background: var(--bg); }
.filter-label { color: var(--muted); }
.clear-day { font: inherit; padding: 3px 10px; border-radius: 6px; border: 1px solid var(--border); background: var(--surface); color: var(--text); cursor: pointer; }
.timeline { --tl-date: 210px; list-style: none; margin: 0; padding: 0; }
.tl-day { display: grid; grid-template-columns: var(--tl-date) 1fr; }
.tl-date { margin: 0; padding: 6px 20px 10px 0; font-size: 13px; text-align: right; }
.tl-date .count { display: block; font-size: 12px; }
.tl-events { list-style: none; margin: 0; padding: 2px 0 10px 22px; border-left: 2px solid var(--line); }
.tl-day:first-child .tl-events { padding-top: 6px; }
.tl-events li { position: relative; display: flex; gap: 14px; padding: 4px 0; }
.tl-events li::before { content: ""; position: absolute; left: -29px; top: 10px; width: 8px; height: 8px; border-radius: 50%; background: var(--surface); border: 2px solid var(--accent); }
.tl-events li:first-child::before { background: var(--accent); }
.tl-events time { flex: none; color: var(--muted); font: 12px/1.75 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.tl-title { min-width: 0; overflow-wrap: anywhere; }
.tl-gap { margin: 0 0 0 var(--tl-date); padding: 6px 0 10px 22px; border-left: 2px dashed var(--line); color: var(--muted); font-size: 12px; font-style: italic; }
@media (max-width: 600px) {
  .grid { grid-template-columns: repeat(7, 1fr); }
  .month { flex: 1 1 100%; }
  .timeline { --tl-date: 0px; }
  .tl-day { grid-template-columns: 1fr; }
  .tl-date { text-align: left; padding: 8px 0 4px; }
  .tl-date .count { display: inline; }
}
"""

    private val SCRIPT = """
(function () {
  var overview = document.getElementById('overview');
  var views = document.querySelectorAll('.list-view');

  function route() {
    var match = location.hash.match(/^#\/lists\/(.+)${'$'}/);
    var listId = match ? decodeURIComponent(match[1]) : null;
    var found = false;
    views.forEach(function (view) {
      var show = view.getAttribute('data-list') === listId;
      view.hidden = !show;
      if (show) { found = true; }
    });
    overview.hidden = found;
    window.scrollTo(0, 0);
  }

  function selectDay(view, day) {
    var date = day ? day.getAttribute('data-date') : null;
    view.querySelectorAll('.day.selected').forEach(function (selected) { selected.classList.remove('selected'); });
    var shown = 0;
    view.querySelectorAll('.tl-day').forEach(function (group) {
      var show = !date || group.getAttribute('data-date') === date;
      group.hidden = !show;
      if (show) { shown++; }
    });
    view.querySelectorAll('.tl-gap').forEach(function (gap) { gap.hidden = !!date; });
    var label = view.querySelector('.filter-label');
    var clear = view.querySelector('.clear-day');
    var noEvents = view.querySelector('.no-events');
    if (day) { day.classList.add('selected'); }
    if (label) { label.textContent = day ? day.getAttribute('data-summary') : label.getAttribute('data-all'); }
    if (clear) { clear.hidden = !date; }
    if (noEvents) { noEvents.hidden = !date || shown > 0; }
  }

  document.addEventListener('click', function (event) {
    var day = event.target.closest('.day[data-date]');
    if (day) {
      selectDay(day.closest('.list-view'), day.classList.contains('selected') ? null : day);
      return;
    }
    var clear = event.target.closest('.clear-day');
    if (clear) {
      selectDay(clear.closest('.list-view'), null);
      return;
    }
    var row = event.target.closest('tr[data-href]');
    if (row && !event.target.closest('a')) {
      location.hash = row.getAttribute('data-href');
    }
  });

  window.addEventListener('hashchange', route);
  route();
})();
"""
}
