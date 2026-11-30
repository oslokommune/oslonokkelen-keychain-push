package com.github.oslokommune.oslonokkelen.push.v3

/**
 * Backend answered with an error, or with something the client couldn't read.
 *
 * @property httpStatus The status of the answer.
 * @property code What kind of error it is. Retry [ErrorCode.CONFLICT] right away, and [ErrorCode.TOO_MANY_REQUESTS]
 * and [ErrorCode.INTERNAL_ERROR] with backoff. The others won't go away by retrying.
 * @property traceId Quote it when you ask the Oslonøkkelen team about an error.
 */
class PushV3Exception(
    val httpStatus: Int,
    val code: ErrorCode,
    message: String,
    val traceId: String? = null,
    cause: Throwable? = null
) : Exception("$httpStatus ${code.value ?: "unknown"}: $message [trace-id: ${traceId ?: "none"}]", cause) {

    /**
     * The `code` of an error answer. [UNKNOWN] is a code this version of the client doesn't know, or an answer without
     * one.
     */
    enum class ErrorCode(val value: String?) {
        INVALID_REQUEST("invalid-request"),
        UNAUTHORIZED("unauthorized"),
        FORBIDDEN("forbidden"),
        UNKNOWN_LIST("unknown-list"),
        CONFLICT("conflict"),
        TOO_MANY_REQUESTS("too-many-requests"),
        INTERNAL_ERROR("internal-error"),
        UNKNOWN(null);

        companion object {

            fun of(value: String?): ErrorCode {
                return entries.firstOrNull { code -> code.value != null && code.value == value } ?: UNKNOWN
            }
        }
    }
}
