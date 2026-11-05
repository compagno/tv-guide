package com.tvguide.app.data.remote

import com.tvguide.app.domain.model.Service
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Raised when a server answer cannot be understood at all (not when a single entry is odd). */
class CatalogParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Maps the channel name given by a data source to one of our filter services (null if none fits). */
fun serviceFromChannelName(name: String?): Service? = when (name?.trim()?.lowercase()) {
    "netflix" -> Service.NETFLIX
    "hbo", "hbo max", "max" -> Service.HBO
    "apple tv+", "apple tv", "apple tv plus" -> Service.APPLE_TV_PLUS
    "prime video", "amazon prime video" -> Service.PRIME_VIDEO
    "disney+", "disney plus" -> Service.DISNEY_PLUS
    "hulu" -> Service.HULU
    else -> null
}

/**
 * Small helpers for reading server JSON by hand. We read leniently on purpose: servers add fields,
 * leave fields out or send null, and one odd entry must never break a whole list.
 */
internal object LenientJson {
    /** Parses [text] or throws [CatalogParseException]. */
    fun parse(text: String): JsonElement = try {
        Json.parseToJsonElement(text)
    } catch (problem: SerializationException) {
        throw CatalogParseException("Not valid JSON", problem)
    } catch (problem: IllegalArgumentException) {
        throw CatalogParseException("Not valid JSON", problem)
    }

    fun parseArray(text: String): JsonArray =
        parse(text) as? JsonArray ?: throw CatalogParseException("Expected a JSON array")

    fun parseObject(text: String): JsonObject =
        parse(text) as? JsonObject ?: throw CatalogParseException("Expected a JSON object")
}

internal fun JsonElement?.asPrimitive(): JsonPrimitive? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }
internal fun JsonElement?.asText(): String? = asPrimitive()?.takeIf { it.isString }?.content
internal fun JsonElement?.asLong(): Long? = asPrimitive()?.longOrNull
internal fun JsonElement?.asInt(): Int? = asPrimitive()?.intOrNull
internal fun JsonElement?.asDouble(): Double? = asPrimitive()?.doubleOrNull
internal fun JsonElement?.asObject(): JsonObject? = this as? JsonObject
internal fun JsonElement?.asTextList(): List<String> =
    (this as? JsonArray)?.mapNotNull { it.asText() }.orEmpty()

/** Poster links from TVmaze sometimes start with http; Android blocks plain http by default. */
internal fun String.toHttps(): String = if (startsWith("http://")) "https://" + removePrefix("http://") else this

/** "2011-04-17" or "1993" -> 2011 / 1993; anything else -> null. */
internal fun String?.leadingYear(): Int? {
    if (this == null || length < 4) return null
    val digits = take(4)
    return if (digits.all { it.isDigit() }) digits.toInt() else null
}
