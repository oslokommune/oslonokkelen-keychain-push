package com.github.oslokommune.oslonokkelen.push.v3

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The JSON of push API v3, for an implementation of [OslonokkelenPushV3Client] on any HTTP client.
 *
 * Answers are read the way clients are asked to: properties this version doesn't know are ignored, and so new
 * properties in backend's answers don't break it. Requests leave out properties that are null.
 */
object PushV3Json {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun encode(list: PushList): String = json.encodeToString(list)

    fun decodeSystem(body: String): SystemDescription = decode(body)

    fun decodeIndex(body: String): ListIndex = decode(body)

    fun decodeList(body: String): PushListState = decode(body)

    fun decodeEvents(body: String): ListEvents = decode(body)

    /**
     * The error in an answer, or null when the body isn't an error in backend's format.
     */
    fun decodeError(body: String): Error? {
        return try {
            json.decodeFromString<Error>(body)
        } catch (_: IllegalArgumentException) {
            // Includes SerializationException
            null
        }
    }

    private inline fun <reified T> decode(body: String): T {
        return try {
            json.decodeFromString<T>(body)
        } catch (ex: SerializationException) {
            throw IllegalArgumentException("Couldn't read the answer as ${T::class.simpleName}: ${ex.message}", ex)
        }
    }

    /**
     * An error answer: `{ "code": "invalid-request", "message": "..." }`.
     */
    @Serializable
    data class Error(
        val code: String? = null,
        val message: String? = null
    )
}
