package com.floribe2000.climbinggear.server.core

import com.floribe2000.climbinggear.core.ApiError
import com.floribe2000.climbinggear.server.core.database.DatabaseException
import com.floribe2000.climbinggear.server.core.logging.logger
import io.ktor.http.BadContentTypeFormatException
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.contentType
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import java.io.IOException

const val API_PREFIX = "/api/"

private val log = logger("com.floribe2000.climbinggear.server.core.ErrorResponses")

private val errors =
    mapOf(
        HttpStatusCode.BadRequest to ApiError("bad_request", "The request is malformed"),
        HttpStatusCode.Unauthorized to ApiError("unauthorized", "A valid access token is required"),
        HttpStatusCode.Forbidden to ApiError("forbidden", "This user is not allowed to do that"),
        HttpStatusCode.NotFound to ApiError("not_found", "There is nothing at this address"),
        HttpStatusCode.MethodNotAllowed to ApiError("method_not_allowed", "The method is not supported here"),
        HttpStatusCode.Conflict to ApiError("conflict", "Somebody else has changed this in the meantime"),
        HttpStatusCode.PayloadTooLarge to ApiError("payload_too_large", "Send fewer mutations at once"),
        HttpStatusCode.UnsupportedMediaType to
            ApiError("unsupported_media_type", "The content type has to be application/json"),
        HttpStatusCode.InternalServerError to ApiError("internal_error", "Something went wrong on the server"),
        HttpStatusCode.ServiceUnavailable to ApiError("unavailable", "Try again later"),
    )

/** What the client wants to change is not the newest version any more. */
class ConflictException : Exception("Outdated record")

/** Gives every error of the API an [ApiError] as body. Handlers only have to set the status. */
fun Application.installErrorResponses() {
    install(StatusPages) {
        status(*errors.keys.toTypedArray()) { call, status -> call.respondError(status) }
        // Not covered by the handler above, which only sees what a route responds.
        exception<Throwable> { call, cause -> call.respondError(statusFor(cause)) }
    }
}

private suspend fun ApplicationCall.respondError(status: HttpStatusCode) {
    if (request.path().startsWith(API_PREFIX)) respond(status, errors.getValue(status)) else respond(status)
}

private fun statusFor(cause: Throwable): HttpStatusCode =
    when (cause) {
        // The messages of these can quote the request, so they are not logged.
        is BadRequestException -> {
            HttpStatusCode.BadRequest
        }

        is ConflictException -> {
            HttpStatusCode.Conflict
        }

        is PayloadTooLargeException -> {
            HttpStatusCode.PayloadTooLarge
        }

        is UnsupportedMediaTypeException -> {
            HttpStatusCode.UnsupportedMediaType
        }

        // Not a 401: the token may be fine, and the app must not sign the user out because Keycloak is restarting.
        is IOException -> {
            log.w { "Request failed: ${cause.message}" }
            HttpStatusCode.ServiceUnavailable
        }

        is DatabaseException if cause.isTemporary -> {
            log.w { "Request failed: ${cause.message}" }
            HttpStatusCode.ServiceUnavailable
        }

        else -> {
            log.e(cause) { "Request failed" }
            HttpStatusCode.InternalServerError
        }
    }

/**
 * Refuses requests that change something but are not declared as JSON. Browsers cannot send that content type from a
 * foreign page without asking first, so other sites cannot use the session cookie of a signed-in user.
 */
val JsonOnlyWrites =
    createApplicationPlugin("JsonOnlyWrites") {
        onCall { call ->
            if (call.request.httpMethod !in readOnlyMethods && !call.sendsJson()) {
                call.respond(HttpStatusCode.UnsupportedMediaType)
            }
        }
    }

private val readOnlyMethods = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Options)

private fun ApplicationCall.sendsJson() =
    try {
        request.contentType().withoutParameters() == ContentType.Application.Json
    } catch (_: BadContentTypeFormatException) {
        false
    }
