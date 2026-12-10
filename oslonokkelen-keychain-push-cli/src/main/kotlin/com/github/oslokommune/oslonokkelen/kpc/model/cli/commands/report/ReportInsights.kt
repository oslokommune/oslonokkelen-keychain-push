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
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Backend removes a list this many days after its last rule ended.
 */
internal const val LIST_KEPT_DAYS = 30

/**
 * A list this close to a limit gets a note about it.
 */
private const val NEAR_LIMIT = 0.9

/**
 * Members who haven't joined are worth a warning when access starts within this long.
 */
private val STARTS_SOON = 24.hours

/**
 * Whether a list's rules give access when the report was made.
 */
internal enum class AccessState(val label: String) {
    ACTIVE("Active"),
    UPCOMING("Upcoming"),
    ENDED("Ended"),
    NO_RULES("No rules");

    val cssName: String = name.lowercase().replace('_', '-')

    companion object {
        fun of(rules: List<PushList.Rule>, now: LocalDateTime): AccessState {
            return when {
                rules.isEmpty() -> NO_RULES
                rules.any { rule -> rule.isRunning(now) } -> ACTIVE
                rules.any { rule -> rule.from > now } -> UPCOMING
                else -> ENDED
            }
        }
    }
}

/**
 * Both ends of a rule are inclusive.
 */
internal fun PushList.Rule.isRunning(now: LocalDateTime): Boolean {
    return from <= now && now <= until
}

/**
 * Something about a list its owner probably wants to know, in the order they are worth reading.
 */
internal class Finding(
    val severity: Severity,
    val listId: String,
    val title: String,
    val detail: String
) {

    /**
     * @property PROBLEM Someone doesn't get in, or the list can't be pushed again.
     * @property WARNING Probably not what was intended.
     * @property NOTE Worth knowing, nothing is wrong yet.
     */
    enum class Severity(val label: String) {
        PROBLEM("Problem"),
        WARNING("Check"),
        NOTE("Note");

        /** Not the bare name: `note` is also the class of the report's small print. */
        val cssName: String = "is-${name.lowercase()}"
    }
}

/**
 * The rules of a list that share a `from` and an `until`, which is how a booking of several rooms is pushed.
 *
 * @property assets Sorted, each once.
 */
internal class AccessWindow(
    val from: LocalDateTime,
    val until: LocalDateTime,
    val assets: List<String>
)

/**
 * What the report works out about one list from what backend answered.
 *
 * @property now When the report was made, on the clock where the doors are.
 */
internal class ListInsight(
    listReport: ListReport,
    system: SystemDescription,
    val now: LocalDateTime,
    private val timeZone: TimeZone
) {

    val list: PushListState = listReport.list
    val events: List<ListEvents.Event> = listReport.events
    val state: AccessState = AccessState.of(list.rules, now)

    val firstFrom: LocalDateTime? = list.rules.minOfOrNull { rule -> rule.from }
    val lastUntil: LocalDateTime? = list.rules.maxOfOrNull { rule -> rule.until }

    /** When the access that is running now ends. */
    val runningUntil: LocalDateTime? = list.rules.filter { rule -> rule.isRunning(now) }.maxOfOrNull { rule -> rule.until }

    /** When access starts the next time. */
    val nextFrom: LocalDateTime? = list.rules.filter { rule -> rule.from > now }.minOfOrNull { rule -> rule.from }

    /** The day backend removes the list, give or take when its clean-up runs. */
    val removedAround: LocalDate? = lastUntil?.date?.plus(LIST_KEPT_DAYS, DateTimeUnit.DAY)

    val joined: List<PushListState.Member> = list.members.filter { member -> member.status == PushListState.Status.JOINED }
    val waiting: List<PushListState.Member> = list.members.filter { member -> member.status == PushListState.Status.INVITED }
    val guestsByMember: Map<PhoneNumber, List<PushListState.Guest>> = list.guests.groupBy { guest -> guest.invitedBy }

    /** Sorted by `from` and then `until`. */
    val windows: List<AccessWindow> = list.rules
        .groupBy { rule -> rule.from to rule.until }
        .map { (time, rules) -> AccessWindow(from = time.first, until = time.second, assets = rules.map { rule -> rule.asset }.distinct().sorted()) }
        .sortedWith(compareBy({ window -> window.from }, { window -> window.until }))

    val findings: List<Finding> = findFindings(system).sortedBy { finding -> finding.severity }

    /**
     * How long it is from when the report was made until [time] on the clock where the doors are. Negative when it
     * has passed.
     */
    fun timeUntil(time: LocalDateTime): Duration {
        return time.toInstant(timeZone) - now.toInstant(timeZone)
    }

    /**
     * A list whose rules have all ended has nothing left to go wrong, so it has no findings.
     */
    private fun findFindings(system: SystemDescription): List<Finding> {
        if (state == AccessState.ENDED) {
            return emptyList()
        }

        return buildList {
            if (state == AccessState.NO_RULES) {
                add(finding(Finding.Severity.WARNING, "The list has no rules", "It gives access to nothing."))
            }
            addAll(assetFindings(system))
            undeliveredFinding()?.let { finding -> add(finding) }
            waitingFinding()?.let { finding -> add(finding) }
            addAll(limitFindings(system.limits))

            val pointless = list.rules.count { rule -> rule.until <= rule.from }
            if (pointless > 0) {
                add(
                    finding(
                        Finding.Severity.WARNING,
                        "${count(pointless, "rule")} ${if (pointless == 1) "ends" else "end"} when ${if (pointless == 1) "it starts" else "they start"}",
                        "A rule like that gives no access, and a push of the list with it is refused."
                    )
                )
            }

            val twice = list.members.groupingBy { member -> member.phoneNumber }.eachCount().filterValues { times -> times > 1 }.keys
            if (twice.isNotEmpty()) {
                add(
                    finding(
                        Finding.Severity.WARNING,
                        "${twice.joinToString(", ")} ${if (twice.size == 1) "is" else "are"} on the list more than once",
                        "Push API v2 allowed it. A push of the list with the same phone number twice is refused."
                    )
                )
            }

            val unknown = list.members.count { member -> member.status == PushListState.Status.UNKNOWN }
            if (unknown > 0) {
                add(
                    finding(
                        Finding.Severity.NOTE,
                        "${count(unknown, "member")} ${if (unknown == 1) "has" else "have"} a status this version of the CLI doesn't know",
                        "Backend has probably got a new status. A newer version of the CLI will show it."
                    )
                )
            }
        }
    }

    private fun assetFindings(system: SystemDescription): List<Finding> {
        val systemAssets = system.assets.associateBy { asset -> asset.id }
        // Rules that have ended can't keep anyone out any more
        val assetsInUse = list.rules.filter { rule -> rule.until >= now }.map { rule -> rule.asset }.distinct().sorted()

        return assetsInUse.mapNotNull { assetId ->
            val asset = systemAssets[assetId]
            when {
                asset == null -> finding(
                    Finding.Severity.PROBLEM,
                    "Rules for '$assetId', which isn't one of the system's assets",
                    "They open nothing. The asset has probably been removed from the system's asset mapping in Oslonøkkelen."
                )

                asset.opens.isEmpty() -> finding(
                    Finding.Severity.PROBLEM,
                    "Rules for '$assetId', which opens nothing",
                    "The asset isn't mapped to a door in Oslonøkkelen, so the door stays shut for everyone on the list."
                )

                else -> null
            }
        }
    }

    /**
     * Members who haven't joined, and whose latest invitation SMS failed. A new invitation after that, when the member
     * was removed and pushed again, has an SMS that hasn't failed yet, and a reminder that got through makes up for it.
     */
    private fun undeliveredFinding(): Finding? {
        val sms = setOf(ListEvents.Type.MEMBER_INVITED, ListEvents.Type.MEMBER_INVITATION_DELIVERED, ListEvents.Type.MEMBER_INVITATION_FAILED)
        val latest = events.filter { event -> event.type in sms && event.member != null }.associateBy { event -> event.member }
        val undelivered = waiting.map { member -> member.phoneNumber }.filter { phoneNumber -> latest[phoneNumber]?.type == ListEvents.Type.MEMBER_INVITATION_FAILED }

        if (undelivered.isEmpty()) {
            return null
        }
        return finding(
            Finding.Severity.PROBLEM,
            "The invitation SMS to ${undelivered.joinToString(", ")} didn't arrive",
            "${if (undelivered.size == 1) "The member has" else "They have"} no code to join with unless it is given to them some other way. The members table has the codes."
        )
    }

    private fun waitingFinding(): Finding? {
        if (waiting.isEmpty()) {
            return null
        }
        val title = "${waiting.size} of ${count(list.members.size, "member")} ${if (waiting.size == 1) "hasn't" else "haven't"} joined"
        val help = "Nothing opens for ${if (waiting.size == 1) "them until they have" else "any of them until they have each"} entered the code from the SMS in the app. The members table has the codes."
        val starts = nextFrom

        return when {
            state == AccessState.ACTIVE -> finding(Finding.Severity.WARNING, title, "Access is running. $help")
            starts != null && timeUntil(starts) <= STARTS_SOON -> finding(Finding.Severity.WARNING, title, "Access starts ${relative(timeUntil(starts))}. $help")
            else -> null
        }
    }

    private fun limitFindings(limits: SystemDescription.Limits): List<Finding> {
        return listOfNotNull(
            limitFinding("member", list.members.size, limits.maxMembersPerList),
            limitFinding("rule", list.rules.size, limits.maxRulesPerList),
            limitFinding("link", list.links.size, limits.maxLinksPerList)
        )
    }

    private fun limitFinding(thing: String, size: Int, limit: Int): Finding? {
        return when {
            size > limit -> finding(
                Finding.Severity.PROBLEM,
                "${count(size, thing)}, and the limit is $limit",
                "The list can be read, but a push of it is refused until it has fewer."
            )

            // Small limits, like five links, are reached all the time without it meaning anything
            limit >= 20 && size >= limit * NEAR_LIMIT -> finding(
                Finding.Severity.NOTE,
                "$size of $limit ${thing}s",
                "The list is close to the limit, and a push that takes it over is refused."
            )

            else -> null
        }
    }

    private fun finding(severity: Finding.Severity, title: String, detail: String): Finding {
        return Finding(severity = severity, listId = list.id, title = title, detail = detail)
    }
}

/**
 * What the report works out across the lists.
 *
 * @property lists The ones giving access now first, then the upcoming ones by when they start, then the ended ones
 * with the latest first.
 */
internal class ReportInsight(report: Report) {

    val now: LocalDateTime = report.generatedAt.toLocalDateTime(report.timeZone)

    val lists: List<ListInsight> = report.lists
        .map { listReport -> ListInsight(listReport, report.system, now, report.timeZone) }
        .sortedWith(
            compareBy<ListInsight> { insight -> insight.state }
                .thenComparator { a, b ->
                    when (a.state) {
                        AccessState.ACTIVE -> compareValues(a.runningUntil, b.runningUntil)
                        AccessState.UPCOMING -> compareValues(a.nextFrom, b.nextFrom)
                        else -> compareValues(b.lastUntil, a.lastUntil)
                    }
                }
                .thenBy { insight -> insight.list.id }
        )

    val findings: List<Finding> = lists.flatMap { insight -> insight.findings }.sortedBy { finding -> finding.severity }

    /** The lists with a rule for each asset, in the order of [lists]. */
    val listsByAsset: Map<String, List<ListInsight>> = lists
        .flatMap { insight -> insight.list.rules.map { rule -> rule.asset }.distinct().map { asset -> asset to insight } }
        .groupBy({ (asset, _) -> asset }, { (_, insight) -> insight })
}

/**
 * What the report calls a type of event.
 */
internal val ListEvents.Type.label: String
    get() = when (this) {
        ListEvents.Type.LIST_CREATED -> "List created"
        ListEvents.Type.RULES_CHANGED -> "Rules changed"
        ListEvents.Type.MEMBER_INVITED -> "Member invited"
        ListEvents.Type.MEMBER_JOINED -> "Member joined"
        ListEvents.Type.MEMBER_REMOVED -> "Member removed"
        ListEvents.Type.MEMBER_CAN_INVITE_GUESTS_CHANGED -> "Guest invites changed"
        ListEvents.Type.MEMBER_INVITATION_DELIVERED -> "Invitation delivered"
        ListEvents.Type.MEMBER_INVITATION_FAILED -> "Invitation not delivered"
        ListEvents.Type.GUEST_INVITED -> "Guest invited"
        ListEvents.Type.GUEST_JOINED -> "Guest joined"
        ListEvents.Type.GUEST_REMOVED -> "Guest removed"
        ListEvents.Type.GUEST_INVITATION_CANCELLED -> "Guest invitation cancelled"
        ListEvents.Type.OTHER -> "Other"
        ListEvents.Type.UNKNOWN -> "Unknown"
    }

/**
 * The type the way backend writes it, which is what the report's stylesheet and script know it by.
 */
internal val ListEvents.Type.cssName: String
    get() = value ?: "unknown"

/**
 * Whether the type has an icon of its own. The rest are a plain dot on the timeline.
 */
internal val ListEvents.Type.hasIcon: Boolean
    get() = this != ListEvents.Type.OTHER && this != ListEvents.Type.UNKNOWN

internal fun count(number: Int, thing: String): String {
    return if (number == 1) "1 $thing" else "$number ${thing}s"
}

/**
 * How far away something is, like `in 3 hours` or `2 days ago`.
 */
internal fun relative(duration: Duration): String {
    val length = length(duration.absoluteValue)
    return when {
        duration.absoluteValue.inWholeMinutes < 1 -> "now"
        duration.isNegative() -> "$length ago"
        else -> "in $length"
    }
}

/**
 * A length of time in the one unit that suits it, like `3 hours` or `2 weeks`.
 */
internal fun length(duration: Duration): String {
    return when {
        duration.inWholeMinutes < 1 -> "less than a minute"
        duration.inWholeMinutes < 90 -> count(duration.inWholeMinutes.toInt(), "minute")
        duration.inWholeHours < 48 -> count(duration.inWholeHours.toInt(), "hour")
        duration.inWholeDays < 14 -> count(duration.inWholeDays.toInt(), "day")
        duration.inWholeDays < 60 -> count((duration.inWholeDays / 7).toInt(), "week")
        else -> count((duration.inWholeDays / 30).toInt(), "month")
    }
}
