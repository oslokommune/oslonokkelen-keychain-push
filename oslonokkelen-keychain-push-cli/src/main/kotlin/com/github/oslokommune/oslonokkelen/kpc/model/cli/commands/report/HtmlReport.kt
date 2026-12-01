package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Renders a [Report] as one html file that needs nothing else, apart from the operations' images, which are linked
 * from where backend has them.
 *
 * The overview shows the assets and the lists. Each list has its own view, shown by a small script when the address
 * ends with `#/lists/<id>`, with its events in a month calendar above a table of them. Clicking a day in the calendar
 * shows only that day's events in the table.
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

    private val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    fun render(report: Report): String {
        val listsByAsset = report.lists
            .flatMap { listReport -> listReport.list.rules.map { rule -> rule.asset to listReport.list.id } }
            .groupBy({ (asset, _) -> asset }, { (_, listId) -> listId })
            .mapValues { (_, listIds) -> listIds.distinct() }

        return buildString {
            append("<!doctype html>\n<html lang=\"en\">\n<head>\n")
            append("<meta charset=\"utf-8\">\n")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            append("<title>").append(escape(report.system.name)).append(" – keychain report</title>\n")
            append("<style>").append(STYLE).append("</style>\n")
            append("</head>\n<body>\n")

            pageHeader(report)

            append("<main>\n")
            append("<div id=\"overview\">\n")
            assets(report.system.assets, listsByAsset)
            lists(report)
            append("</div>\n")

            for (listReport in report.lists) {
                listView(listReport, report)
            }
            append("</main>\n")

            append("<script>").append(SCRIPT).append("</script>\n")
            append("</body>\n</html>\n")
        }
    }

    private fun StringBuilder.pageHeader(report: Report) {
        append("<header class=\"page-header\">\n")
        append("<p class=\"eyebrow\">Keychain push report</p>\n")
        append("<h1>").append(escape(report.system.name)).append("</h1>\n")
        append("<dl class=\"meta\">")
        meta("System", "<code>${escape(report.system.id)}</code>")
        meta("Backend", escape(report.backendUri))
        meta("Generated", "${formatInstant(report.generatedAt, report.timeZone)} (${escape(report.timeZone.id)})")
        meta("Limits", "${report.system.limits.maxMembersPerList} members, ${report.system.limits.maxRulesPerList} rules, ${report.system.limits.maxLinksPerList} links per list")
        append("</dl>\n")
        append("</header>\n")
    }

    private fun StringBuilder.meta(term: String, html: String) {
        append("<div><dt>").append(term).append("</dt><dd>").append(html).append("</dd></div>")
    }

    private fun StringBuilder.assets(assets: List<SystemDescription.Asset>, listsByAsset: Map<String, List<String>>) {
        append("<section>\n")
        sectionHeading("Assets", assets.size)

        if (assets.isEmpty()) {
            append("<p class=\"empty\">The system has no assets.</p>\n")
        } else {
            append("<div class=\"assets\">\n")
            for (asset in assets) {
                append("<article class=\"asset\">\n")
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

    private fun StringBuilder.lists(report: Report) {
        append("<section>\n")
        sectionHeading("Lists", report.lists.size)

        if (report.lists.isEmpty()) {
            append("<p class=\"empty\">The system has no lists.</p>\n")
        } else {
            append("<div class=\"table-wrap\"><table class=\"lists\">\n")
            append("<thead><tr><th>List</th><th>Title</th><th class=\"num\">Version</th><th class=\"num\">Members</th><th class=\"num\">Guests</th><th class=\"num\">Rules</th><th>Period</th><th class=\"num\">Events</th><th>Last event</th></tr></thead>\n<tbody>\n")
            for (listReport in report.lists) {
                val list = listReport.list
                val joined = list.members.count { member -> member.status == PushListState.Status.JOINED }

                append("<tr>")
                append("<td>").append(listLink(list.id)).append("</td>")
                append("<td>").append(escape(list.title)).append("</td>")
                append("<td class=\"num\">").append(list.version).append("</td>")
                append("<td class=\"num\">").append(list.members.size).append(" <span class=\"muted\">(").append(joined).append(" joined)</span></td>")
                append("<td class=\"num\">").append(list.guests.size).append("</td>")
                append("<td class=\"num\">").append(list.rules.size).append("</td>")
                append("<td class=\"nowrap\">").append(period(list.rules)).append("</td>")
                append("<td class=\"num\">").append(listReport.events.size).append("</td>")
                append("<td class=\"nowrap\">").append(listReport.events.lastOrNull()?.let { event -> formatInstant(event.timestamp, report.timeZone) } ?: "-").append("</td>")
                append("</tr>\n")
            }
            append("</tbody></table></div>\n")
        }
        append("</section>\n")
    }

    private fun StringBuilder.listView(listReport: ListReport, report: Report) {
        val list = listReport.list
        val operationsByAsset = report.system.assets.associate { asset -> asset.id to asset.opens }

        append("<section class=\"list-view\" data-list=\"").append(escape(list.id)).append("\" hidden>\n")
        append("<a class=\"back\" href=\"#\">← All lists</a>\n")
        append("<h2 class=\"list-title\">").append(escape(list.title)).append("</h2>\n")
        append("<p class=\"muted\"><code>").append(escape(list.id)).append("</code> · version ").append(list.version).append("</p>\n")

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

        events(listReport.events, report.timeZone)
        rules(list.rules, operationsByAsset)
        members(list, report.timeZone)

        append("</section>\n")
    }

    private fun StringBuilder.events(events: List<ListEvents.Event>, timeZone: TimeZone) {
        append("<section>\n")
        sectionHeading("Events", events.size, level = 3)

        if (events.isEmpty()) {
            append("<p class=\"empty\">No events. Backend keeps a list's events for a year.</p>\n")
            append("</section>\n")
            return
        }

        val localTimes = events.map { event -> event to event.timestamp.toLocalDateTime(timeZone) }
        calendar(localTimes.groupingBy { (_, time) -> time.date }.eachCount())

        val allLabel = "All ${events.size} events"
        append("<div class=\"filter-bar\"><span class=\"filter-label\" data-all=\"").append(allLabel).append("\">").append(allLabel).append("</span>")
        append("<button type=\"button\" class=\"clear-day\" hidden>Show all</button></div>\n")

        append("<div class=\"table-wrap\"><table class=\"events\">\n<thead><tr><th>Time</th><th>Event</th></tr></thead>\n<tbody>\n")
        for ((event, time) in localTimes) {
            append("<tr data-date=\"").append(time.date).append("\">")
            append("<td class=\"nowrap\">").append(secondsFormat.format(time)).append("</td>")
            append("<td>").append(escape(event.title)).append("</td>")
            append("</tr>\n")
        }
        append("</tbody></table></div>\n")
        append("</section>\n")
    }

    /**
     * One month grid, weeks starting on Monday, for every month from the first event to the last.
     */
    private fun StringBuilder.calendar(eventsPerDay: Map<LocalDate, Int>) {
        val first = eventsPerDay.keys.min()
        val last = eventsPerDay.keys.max()
        var month = LocalDate(first.year, first.month, 1)
        val lastMonth = LocalDate(last.year, last.month, 1)

        append("<div class=\"calendar\">\n")
        while (month <= lastMonth) {
            month(month, eventsPerDay)
            month = month.plus(1, DateTimeUnit.MONTH)
        }
        append("</div>\n")
    }

    private fun StringBuilder.month(firstDay: LocalDate, eventsPerDay: Map<LocalDate, Int>) {
        val monthName = firstDay.month.name.lowercase().replaceFirstChar { char -> char.uppercase() }

        append("<div class=\"month\">\n<h4>").append(monthName).append(" ").append(firstDay.year).append("</h4>\n<div class=\"grid\">")
        for (weekday in weekdays) {
            append("<span class=\"weekday\">").append(weekday).append("</span>")
        }
        repeat(firstDay.dayOfWeek.isoDayNumber - 1) {
            append("<span class=\"day blank\"></span>")
        }

        var day = firstDay
        while (day.month == firstDay.month) {
            val count = eventsPerDay[day]
            if (count != null) {
                append("<button type=\"button\" class=\"day has-events level-").append(level(count)).append("\" data-date=\"").append(day).append("\" title=\"")
                append(count).append(if (count == 1) " event" else " events").append(" on ").append(day).append("\">")
                append("<span class=\"day-number\">").append(day.day).append("</span><span class=\"badge\">").append(count).append("</span></button>")
            } else {
                append("<span class=\"day\"><span class=\"day-number\">").append(day.day).append("</span></span>")
            }
            day = day.plus(1, DateTimeUnit.DAY)
        }
        append("</div>\n</div>\n")
    }

    private fun level(count: Int): Int {
        return when {
            count >= 10 -> 4
            count >= 4 -> 3
            count >= 2 -> 2
            else -> 1
        }
    }

    private fun StringBuilder.rules(rules: List<PushList.Rule>, operationsByAsset: Map<String, List<SystemDescription.Operation>>) {
        append("<section>\n")
        sectionHeading("Rules", rules.size, level = 3)
        append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Asset</th><th>Opens</th><th>From</th><th>Until</th></tr></thead>\n<tbody>\n")
        for (rule in rules) {
            val opens = operationsByAsset[rule.asset]?.joinToString(", ") { operation -> operation.name }
            append("<tr>")
            append("<td><code>").append(escape(rule.asset)).append("</code></td>")
            append("<td>").append(if (opens != null) escape(opens) else "<span class=\"muted\">Not one of the system's assets</span>").append("</td>")
            append("<td class=\"nowrap\">").append(minutesFormat.format(rule.from)).append("</td>")
            append("<td class=\"nowrap\">").append(minutesFormat.format(rule.until)).append("</td>")
            append("</tr>\n")
        }
        append("</tbody></table></div>\n")
        append("</section>\n")
    }

    private fun StringBuilder.members(list: PushListState, timeZone: TimeZone) {
        append("<section>\n")
        sectionHeading("Members", list.members.size, level = 3)
        append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Phone number</th><th>Status</th><th>Name</th><th>Code</th><th>Guests</th><th>Invited</th><th>Joined</th></tr></thead>\n<tbody>\n")
        for (member in list.members) {
            val status = member.status.value ?: "unknown"
            append("<tr>")
            append("<td class=\"nowrap\">").append(escape(member.phoneNumber.toString())).append("</td>")
            append("<td><span class=\"status status-").append(escape(status)).append("\">").append(escape(status)).append("</span></td>")
            append("<td>").append(escape(member.name ?: "-")).append("</td>")
            append("<td><code>").append(escape(member.code ?: "-")).append("</code></td>")
            append("<td>").append(if (member.canInviteGuests) "May invite" else "-").append("</td>")
            append("<td class=\"nowrap\">").append(formatInstant(member.invitedAt, timeZone)).append("</td>")
            append("<td class=\"nowrap\">").append(member.joinedAt?.let { joinedAt -> formatInstant(joinedAt, timeZone) } ?: "-").append("</td>")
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

    private fun period(rules: List<PushList.Rule>): String {
        val from = rules.minOfOrNull { rule -> rule.from } ?: return "-"
        val until = rules.maxOf { rule -> rule.until }
        return "${minutesFormat.format(from)} – ${minutesFormat.format(until)}"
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
  --bg: #f6f7f9;
  --surface: #ffffff;
  --text: #1b1f24;
  --muted: #5f6b7a;
  --border: #dde1e6;
  --accent: #2a5bd7;
  --accent-soft: #e6edfc;
  --level-1: #dbe6fb;
  --level-2: #aec6f5;
  --level-3: #6f98ea;
  --level-4: #2a5bd7;
  --joined: #1f7a3d;
  --invited: #9a6400;
}
@media (prefers-color-scheme: dark) {
  :root {
    color-scheme: dark;
    --bg: #14171c;
    --surface: #1c2027;
    --text: #e6e9ee;
    --muted: #98a2b0;
    --border: #2f353f;
    --accent: #7ea4f7;
    --accent-soft: #233150;
    --level-1: #26375a;
    --level-2: #34508a;
    --level-3: #4a71c4;
    --level-4: #7ea4f7;
    --joined: #6fcf8f;
    --invited: #e3b25a;
  }
}
[hidden] { display: none !important; }
* { box-sizing: border-box; }
body { margin: 0; background: var(--bg); color: var(--text); font: 14px/1.5 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
.page-header, main { max-width: 1200px; margin: 0 auto; padding-inline: 16px; }
.page-header { padding-block: 32px 8px; }
.eyebrow { margin: 0; color: var(--muted); text-transform: uppercase; letter-spacing: .08em; font-size: 12px; }
h1 { margin: 4px 0 12px; font-size: 28px; }
h2 { margin: 32px 0 12px; font-size: 20px; }
h3 { margin: 28px 0 10px; font-size: 16px; }
h4 { margin: 0 0 8px; font-size: 14px; }
.count { color: var(--muted); font-weight: normal; }
.meta { display: flex; flex-wrap: wrap; gap: 8px 32px; margin: 0; }
.meta dt { color: var(--muted); font-size: 12px; }
.meta dd { margin: 0; }
main { padding-block: 0 48px; }
a { color: var(--accent); text-decoration: none; }
a:hover { text-decoration: underline; }
code { font: 13px ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.muted { color: var(--muted); }
.empty { color: var(--muted); font-style: italic; }
.nowrap { white-space: nowrap; }
.chip { display: inline-block; padding: 1px 8px; margin: 2px 0; border-radius: 999px; background: var(--accent-soft); }
.assets { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; }
.asset { background: var(--surface); border: 1px solid var(--border); border-radius: 8px; padding: 12px 14px; }
.asset h3 { margin: 0 0 8px; }
.operations { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.operations li { display: flex; gap: 10px; align-items: center; }
.thumb { flex: none; width: 64px; height: 64px; border-radius: 6px; overflow: hidden; background: var(--bg); border: 1px solid var(--border); display: flex; align-items: center; justify-content: center; }
.thumb img { width: 100%; height: 100%; object-fit: cover; }
.thumb.none { font-size: 11px; color: var(--muted); text-align: center; }
.operation-name { display: flex; flex-direction: column; }
.operation-name .muted { font-size: 12px; }
.used-by { margin: 10px 0 0; font-size: 12px; color: var(--muted); }
.table-wrap { overflow-x: auto; background: var(--surface); border: 1px solid var(--border); border-radius: 8px; }
table { width: 100%; border-collapse: collapse; }
th, td { text-align: left; padding: 7px 12px; border-bottom: 1px solid var(--border); vertical-align: top; }
th { font-size: 12px; color: var(--muted); font-weight: 600; }
tbody tr:last-child td { border-bottom: none; }
th.num, td.num { text-align: right; white-space: nowrap; }
table.lists tbody tr:hover { background: var(--accent-soft); }
table.events td:first-child { width: 1%; }
.back { display: inline-block; margin-top: 24px; }
.list-title { margin-top: 12px; margin-bottom: 0; font-size: 24px; }
.description { white-space: pre-wrap; max-width: 70ch; }
.status { font-size: 12px; font-weight: 600; }
.status-joined { color: var(--joined); }
.status-invited { color: var(--invited); }
.calendar { display: flex; flex-wrap: wrap; gap: 16px; margin-bottom: 12px; }
.month { background: var(--surface); border: 1px solid var(--border); border-radius: 8px; padding: 10px 12px; }
.grid { display: grid; grid-template-columns: repeat(7, 34px); gap: 3px; }
.weekday { font-size: 11px; color: var(--muted); text-align: center; }
.day { position: relative; height: 34px; border-radius: 5px; display: flex; align-items: center; justify-content: center; font: inherit; font-size: 12px; color: var(--muted); border: 1px solid transparent; background: none; padding: 0; }
.day.blank { visibility: hidden; }
.day.has-events { cursor: pointer; color: var(--text); }
.day.level-1 { background: var(--level-1); }
.day.level-2 { background: var(--level-2); }
.day.level-3 { background: var(--level-3); color: #fff; }
.day.level-4 { background: var(--level-4); color: #fff; }
.day.has-events:hover { border-color: var(--text); }
.day.selected { outline: 2px solid var(--text); outline-offset: 1px; }
.badge { position: absolute; top: 1px; right: 3px; font-size: 9px; font-weight: 700; }
.filter-bar { display: flex; align-items: center; gap: 12px; margin: 4px 0 8px; min-height: 28px; }
.filter-label { color: var(--muted); }
.clear-day { font: inherit; padding: 3px 10px; border-radius: 6px; border: 1px solid var(--border); background: var(--surface); color: var(--text); cursor: pointer; }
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

  function selectDay(view, date) {
    view.querySelectorAll('.day.selected').forEach(function (day) { day.classList.remove('selected'); });
    var count = 0;
    view.querySelectorAll('tr[data-date]').forEach(function (row) {
      var show = !date || row.getAttribute('data-date') === date;
      row.hidden = !show;
      if (show) { count++; }
    });
    var label = view.querySelector('.filter-label');
    var clear = view.querySelector('.clear-day');
    if (date) {
      view.querySelector('.day[data-date="' + date + '"]').classList.add('selected');
      label.textContent = count + (count === 1 ? ' event on ' : ' events on ') + date;
    } else {
      label.textContent = label.getAttribute('data-all');
    }
    clear.hidden = !date;
  }

  document.addEventListener('click', function (event) {
    var day = event.target.closest('.day[data-date]');
    if (day) {
      selectDay(day.closest('.list-view'), day.classList.contains('selected') ? null : day.getAttribute('data-date'));
      return;
    }
    var clear = event.target.closest('.clear-day');
    if (clear) {
      selectDay(clear.closest('.list-view'), null);
    }
  });

  window.addEventListener('hashchange', route);
  route();
})();
"""
}
