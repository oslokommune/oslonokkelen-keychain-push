package com.github.oslokommune.oslonokkelen.push.v3.ktor

import com.github.oslokommune.oslonokkelen.push.v3.ListEvents
import com.github.oslokommune.oslonokkelen.push.v3.ListIndex
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client.Companion.CLIENT_ID_HEADER_NAME
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client.Companion.CLIENT_SECRET_HEADER_NAME
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client.Companion.TRACE_ID_HEADER_NAME
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import com.github.oslokommune.oslonokkelen.push.v3.PushResult
import com.github.oslokommune.oslonokkelen.push.v3.PushV3ClientConfig
import com.github.oslokommune.oslonokkelen.push.v3.PushV3Exception
import com.github.oslokommune.oslonokkelen.push.v3.PushV3Exception.ErrorCode
import com.github.oslokommune.oslonokkelen.push.v3.PushV3Json
import com.github.oslokommune.oslonokkelen.push.v3.SystemDescription
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.content.TextContent
import io.ktor.http.takeFrom

/**
 * [OslonokkelenPushV3Client] on Ktor. Bodies are read and written with [PushV3Json], so [client] needs no plugins.
 * Network errors are thrown as Ktor throws them.
 */
class OslonokkelenPushV3KtorClient(
    private val client: HttpClient,
    private val config: PushV3ClientConfig
) : OslonokkelenPushV3Client {

    override suspend fun describeSystem(): SystemDescription {
        val response = send(HttpMethod.Get)
        return read(response, HttpStatusCode.OK) { body -> PushV3Json.decodeSystem(body) }
    }

    override suspend fun listLists(): ListIndex {
        val response = send(HttpMethod.Get, "lists")
        return read(response, HttpStatusCode.OK) { body -> PushV3Json.decodeIndex(body) }
    }

    override suspend fun findList(listId: String): PushListState? {
        val response = send(HttpMethod.Get, "lists", listId)
        return readUnlessUnknownList(response) { body -> PushV3Json.decodeList(body) }
    }

    override suspend fun findListEvents(listId: String): ListEvents? {
        val response = send(HttpMethod.Get, "lists", listId, "events")
        return readUnlessUnknownList(response) { body -> PushV3Json.decodeEvents(body) }
    }

    override suspend fun pushList(listId: String, list: PushList): PushResult {
        val response = send(HttpMethod.Put, "lists", listId, body = PushV3Json.encode(list))
        val created = response.status == HttpStatusCode.Created

        return PushResult(
            created = created,
            list = read(response, if (created) HttpStatusCode.Created else HttpStatusCode.OK) { body -> PushV3Json.decodeList(body) }
        )
    }

    override suspend fun deleteList(listId: String) {
        val response = send(HttpMethod.Delete, "lists", listId)

        if (response.status != HttpStatusCode.NoContent) {
            throw errorOf(response)
        }
    }

    private suspend fun send(method: HttpMethod, vararg path: String, body: String? = null): HttpResponse {
        return client.request {
            this.method = method
            url {
                takeFrom(config.baseUri.toString())
                // Ids are encoded as one segment each, so an id with a slash can't reach another path
                appendPathSegments(listOf("api", "push", "v3", "systems", config.systemId) + path, encodeSlash = true)
            }
            header(CLIENT_ID_HEADER_NAME, config.clientId)
            header(CLIENT_SECRET_HEADER_NAME, config.clientSecret)
            accept(ContentType.Application.Json)
            expectSuccess = false

            if (body != null) {
                setBody(TextContent(body, ContentType.Application.Json))
            }
        }
    }

    /**
     * Null when backend answers that the system has no such list, as opposed to a 404 for any other reason.
     */
    private suspend fun <T> readUnlessUnknownList(response: HttpResponse, decode: (String) -> T): T? {
        if (response.status == HttpStatusCode.NotFound) {
            val error = errorOf(response)
            if (error.code == ErrorCode.UNKNOWN_LIST) {
                return null
            }
            throw error
        }

        return read(response, HttpStatusCode.OK, decode)
    }

    private suspend fun <T> read(response: HttpResponse, expected: HttpStatusCode, decode: (String) -> T): T {
        if (response.status != expected) {
            throw errorOf(response)
        }

        return try {
            decode(response.bodyAsText())
        } catch (ex: IllegalArgumentException) {
            throw PushV3Exception(
                httpStatus = response.status.value,
                code = ErrorCode.UNKNOWN,
                message = ex.message ?: "Couldn't read the answer",
                traceId = response.headers[TRACE_ID_HEADER_NAME],
                cause = ex
            )
        }
    }

    private suspend fun errorOf(response: HttpResponse): PushV3Exception {
        val body = response.bodyAsText()
        val error = PushV3Json.decodeError(body)

        return PushV3Exception(
            httpStatus = response.status.value,
            code = ErrorCode.of(error?.code),
            message = error?.message ?: "Unexpected answer ${response.status} without an error from backend",
            traceId = response.headers[TRACE_ID_HEADER_NAME]
        )
    }
}
