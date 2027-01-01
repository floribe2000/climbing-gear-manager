package com.floribe2000.climbinggear.client.core.navigation

import androidx.navigation3.runtime.NavKey
import io.ktor.http.URLDecodeException
import io.ktor.http.decodeURLPart
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.modules.SerializersModule

/** Translates routes into addresses such as `item/<id>` and `edit-item?copyOf=<id>`, and back. */
class Addresses(
    private val routes: SerializersModule,
) {
    private val json = Json { serializersModule = routes }
    private val serializer = PolymorphicSerializer(NavKey::class)

    fun of(route: NavKey): String {
        val values = json.encodeToJsonElement(serializer, route) as JsonObject
        val descriptor = checkNotNull(routes.getPolymorphic(NavKey::class, route)).descriptor
        val (optional, required) =
            descriptor.elementNames
                .withIndex()
                .filter { it.value in values }
                .partition { descriptor.isElementOptional(it.index) }

        fun value(name: String) = values.getValue(name).jsonPrimitive.content.encodeURLParameter()
        return descriptor.serialName +
            required.joinToString("") { "/" + value(it.value) } +
            optional.joinToString("&", prefix = if (optional.isEmpty()) "" else "?") { it.value + "=" + value(it.value) }
    }

    /** @return null if the address leads nowhere. Somebody can write anything into it. */
    fun routeOf(address: String): NavKey? =
        try {
            val path = address.substringBefore('?').split('/')
            val descriptor = routes.getPolymorphic(NavKey::class, path.first())?.descriptor
            descriptor?.let {
                val required = it.elementNames.filterIndexed { index, _ -> !it.isElementOptional(index) }
                require(required.size == path.size - 1)
                val values =
                    required.zip(path.drop(1)) { name, value -> name to value.decodeURLPart() } +
                        address
                            .substringAfter('?', "")
                            .split('&')
                            .filter { pair -> '=' in pair }
                            .map { pair -> pair.substringBefore('=') to pair.substringAfter('=').decodeURLQueryComponent() }
                val type = "type" to path.first()
                json.decodeFromJsonElement(
                    serializer,
                    JsonObject((values + type).associate { (name, value) -> name to JsonPrimitive(value) }),
                )
            }
        } catch (_: URLDecodeException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}
