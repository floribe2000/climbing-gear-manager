package com.floribe2000.climbinggear.client.core.net

/** Why a call to the server failed. The messages are for the log and contain neither payloads nor tokens. */
sealed class ApiException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** No answer: no network, a timeout or an unreachable server. */
    class Unreachable(
        cause: Throwable? = null,
    ) : ApiException("No answer from the server", cause)

    /** The session is not valid any more. The user has to sign in again. */
    class Unauthorized : ApiException("The server requires a login")

    /** The server answered, but not with what was asked for. */
    class Failed(
        val status: Int,
        problem: String? = null,
    ) : ApiException("Unexpected answer from the server, status $status, problem $problem")
}
