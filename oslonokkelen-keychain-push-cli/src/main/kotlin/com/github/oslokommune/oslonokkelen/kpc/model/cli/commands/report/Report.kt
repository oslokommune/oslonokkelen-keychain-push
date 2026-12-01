package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/**
 * Everything the html report shows, fetched in one go.
 *
 * @property timeZone Event times are shown, and placed in the calendar, in this zone.
 * @property lists Sorted by id.
 * @property keystudioUri Where Keystudio is, for links to the system and its lists there. Null for a report without
 * them.
 */
class Report(
    val system: SystemDescription,
    val backendUri: String,
    val generatedAt: Instant,
    val timeZone: TimeZone,
    val lists: List<ListReport>,
    val keystudioUri: String? = null
)

/**
 * @property events Oldest first.
 */
class ListReport(
    val list: PushListState,
    val events: List<ListEvents.Event>
)

/**
 * Lists are read a few at a time, so a system with many lists doesn't take one round trip per list in a row.
 */
private const val PARALLEL_LIST_REQUESTS = 8

/**
 * The system, every list and the events of each. A list deleted between reading the index and reading the list is
 * left out.
 */
internal suspend fun OslonokkelenPushV3Client.fetchReport(
    backendUri: String,
    generatedAt: Instant,
    timeZone: TimeZone,
    keystudioUri: String?
): Report = coroutineScope {
    val system = async { describeSystem() }
    val index = listLists()
    val permits = Semaphore(PARALLEL_LIST_REQUESTS)

    val lists = index.lists
        .map { entry -> async { permits.withPermit { fetchListReport(entry.id) } } }
        .awaitAll()
        .filterNotNull()
        .sortedBy { report -> report.list.id }

    Report(
        system = system.await(),
        backendUri = backendUri,
        generatedAt = generatedAt,
        timeZone = timeZone,
        lists = lists,
        keystudioUri = keystudioUri
    )
}

private suspend fun OslonokkelenPushV3Client.fetchListReport(listId: String): ListReport? = coroutineScope {
    val events = async { findListEvents(listId) }
    val list = findList(listId) ?: return@coroutineScope null

    ListReport(list = list, events = events.await()?.events ?: emptyList())
}
