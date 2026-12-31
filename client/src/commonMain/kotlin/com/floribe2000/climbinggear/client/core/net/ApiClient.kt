package com.floribe2000.climbinggear.client.core.net

import com.floribe2000.climbinggear.core.GearJson
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/**
 * Calls the server and turns every failure into an [ApiException].
 *
 * @param httpClient a plain client; this class adds timeouts, tokens and tracing itself
 * @param baseUrl address of the server without a path, for example `https://gear.floribe2000.com`
 */
class ApiClient(
    httpClient: HttpClient,
    private val baseUrl: String,
    private val session: ApiSession,
) {
    private val http =
        httpClient.config {
            expectSuccess = false
            // The API never redirects. A redirect leads to a login page, which is not an answer.
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = connectTimeout.inWholeMilliseconds
                requestTimeoutMillis = requestTimeout.inWholeMilliseconds
            }
        }

    init {
        http.plugin(HttpSend).intercept { request ->
            val token = session.accessToken() ?: return@intercept execute(request)
            request.authorize(token)
            val first = execute(request)
            if (first.response.status != HttpStatusCode.Unauthorized) return@intercept first
            val renewed = session.renewAccessToken(rejected = token) ?: return@intercept first
            request.authorize(renewed)
            execute(request)
        }
    }

    suspend fun <T> get(
        path: String,
        answer: DeserializationStrategy<T>,
        parameters: Map<String, Any> = emptyMap(),
    ): T =
        send(path, answer) {
            method = HttpMethod.Get
            parameters.forEach { (name, value) -> parameter(name, value) }
        }

    suspend fun <B, T> post(
        path: String,
        body: B,
        content: SerializationStrategy<B>,
        answer: DeserializationStrategy<T>,
    ): T = sendBody(HttpMethod.Post, path, body, content, answer)

    suspend fun <B, T> put(
        path: String,
        body: B,
        content: SerializationStrategy<B>,
        answer: DeserializationStrategy<T>,
    ): T = sendBody(HttpMethod.Put, path, body, content, answer)

    private suspend fun <B, T> sendBody(
        method: HttpMethod,
        path: String,
        body: B,
        content: SerializationStrategy<B>,
        answer: DeserializationStrategy<T>,
    ): T =
        send(path, answer) {
            this.method = method
            contentType(ContentType.Application.Json)
            setBody(GearJson.encodeToString(content, body))
        }

    private suspend fun <T> send(
        path: String,
        answer: DeserializationStrategy<T>,
        configure: HttpRequestBuilder.() -> Unit,
    ): T {
        val (status, text) = exchange(path, configure)
        if (status == HttpStatusCode.Unauthorized) {
            session.onUnauthorized()
            throw ApiException.Unauthorized()
        }
        return if (status.isSuccess()) parse(status, text, answer) else throw ApiException.Failed(status.value)
    }

    // Every engine reports a missing network with another type; the browser even uses one that is not an Exception.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun exchange(
        path: String,
        configure: HttpRequestBuilder.() -> Unit,
    ): Pair<HttpStatusCode, String> =
        try {
            val response =
                http.request(baseUrl + path) {
                    trace()
                    configure()
                }
            response.status to response.bodyAsText()
        } catch (failure: Throwable) {
            currentCoroutineContext().ensureActive()
            throw ApiException.Unreachable(failure)
        }

    private fun <T> parse(
        status: HttpStatusCode,
        text: String,
        answer: DeserializationStrategy<T>,
    ): T =
        try {
            GearJson.decodeFromString(answer, text)
        } catch (failure: IllegalArgumentException) {
            // The message of the original exception quotes the text, which can contain personal data.
            throw ApiException.Failed(status.value, failure::class.simpleName)
        }

    private fun HttpRequestBuilder.authorize(token: String) {
        headers[HttpHeaders.Authorization] = "Bearer $token"
    }

    private companion object {
        val connectTimeout = 15.seconds
        val requestTimeout = 60.seconds
    }
}

/** Connects the logs and traces of the app and the server, with random ids in the W3C format. */
private fun HttpRequestBuilder.trace() {
    val traceId = Uuid.random().toHexString()
    val spanId = Random.nextBytes(SPAN_ID_BYTES).toHexString()
    header("traceparent", "00-$traceId-$spanId-01")
    header("X-Request-Id", Uuid.random().toString())
}

private const val SPAN_ID_BYTES = 8
