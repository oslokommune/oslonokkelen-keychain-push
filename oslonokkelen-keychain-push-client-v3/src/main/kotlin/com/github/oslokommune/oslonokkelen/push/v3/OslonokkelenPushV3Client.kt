package com.github.oslokommune.oslonokkelen.push.v3

import java.net.URI

/**
 * Push API v3: give people access to doors in Oslonøkkelen by pushing lists. Everything is under
 * `/api/push/v3/systems/{systemId}`, as JSON.
 *
 * Every method throws [PushV3Exception] when backend answers with an error.
 */
interface OslonokkelenPushV3Client {

    /**
     * The system: the assets it may use in rules and what each opens, and the limits.
     */
    suspend fun describeSystem(): SystemDescription

    /**
     * Every list of the system with its version. Keep the version of each list, and read the lists whose version has
     * changed with [findList].
     */
    suspend fun listLists(): ListIndex

    /**
     * The list as backend holds it, or null when the system has no list with that id.
     */
    suspend fun findList(listId: String): PushListState?

    /**
     * What has happened to the list, oldest first, or null when the system has no list with that id. Backend keeps the
     * events of a list for a year.
     */
    suspend fun findListEvents(listId: String): ListEvents?

    /**
     * Creates the list or replaces everything about it. Pushing the same list twice has the same effect as pushing it
     * once.
     *
     * @param listId Chosen by your system, like a booking number: 1-40 characters a-z, 0-9, `-` and `_`.
     */
    suspend fun pushList(listId: String, list: PushList): PushResult

    /**
     * Removes the list, the keys of all its members and guests, and every invitation not yet used. Succeeds whether or
     * not the list exists.
     */
    suspend fun deleteList(listId: String)

    companion object {
        const val CLIENT_ID_HEADER_NAME: String = "X-Client-Id"
        const val CLIENT_SECRET_HEADER_NAME: String = "X-Client-Secret"
        const val TRACE_ID_HEADER_NAME: String = "X-Trace-Id"
    }
}

/**
 * @property created Whether the list was new, as opposed to replaced.
 * @property list The list as backend holds it after the push.
 */
data class PushResult(
    val created: Boolean,
    val list: PushListState
)

/**
 * @property baseUri Where Oslonøkkelen's backend is, without `/api/...`.
 * @property systemId The third party system the client pushes for.
 * @property clientId The id of the API client, which has the grant `write:push` for the system.
 * @property clientSecret Keep this secret.
 */
class PushV3ClientConfig(
    val baseUri: URI,
    val systemId: String,
    val clientId: String,
    val clientSecret: String
) {

    override fun toString(): String {
        return "PushV3ClientConfig(baseUri=$baseUri, systemId=$systemId, clientId=$clientId)"
    }
}
