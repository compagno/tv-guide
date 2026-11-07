package com.tvguide.app.domain.exchange

import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * Turns a [ListsFile] into JSON text and back.
 *
 * The text looks like `{"version":1,"exportedAt":"...","liked":[{title},...],"watch_later":[...]}`.
 * Reading is forgiving on purpose: unknown lists and unknown title fields are ignored (a future app may add them),
 * and a damaged title entry is skipped instead of failing the whole file.
 */
object ListsFileCodec {
    private const val VERSION = "version"

    /** Same limit as the name dialog; longer names in a file are cut. */
    private const val MAX_COLLECTION_NAME = 40
    private const val EXPORTED_AT = "exportedAt"
    private const val COLLECTIONS = "collections"

    /** The JSON key of each list. Never change an existing key: old files would stop working. */
    private fun keyOf(list: TransferList): String = when (list) {
        TransferList.LIKED -> "liked"
        TransferList.WATCH_LATER -> "watch_later"
        TransferList.DISLIKED -> "disliked"
    }

    /** JSON text for [file]. Empty lists are left out. */
    fun encode(file: ListsFile): String {
        val root = buildJsonObject {
            put(VERSION, file.version)
            file.exportedAt?.let { put(EXPORTED_AT, it.toString()) }
            TransferList.entries.forEach { list ->
                val titles = file.lists[list].orEmpty()
                if (titles.isNotEmpty()) put(keyOf(list), buildJsonArray { titles.forEach { add(titleToJson(it)) } })
            }
            val withTitles = file.collections.filter { it.titles.isNotEmpty() }
            if (withTitles.isNotEmpty()) put(COLLECTIONS, buildJsonArray { withTitles.forEach { add(collectionToJson(it)) } })
        }
        return root.toString()
    }

    /** Reads [text]. See [DecodeResult] for the three outcomes. */
    fun decode(text: String): DecodeResult {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return DecodeResult.Invalid

        val versionValue = root[VERSION] as? JsonPrimitive
        val version = if (versionValue == null || versionValue.isString) null else versionValue.intOrNull
        if (version == null || version <= 0) return DecodeResult.Invalid
        if (version > ListsFile.CURRENT_VERSION) return DecodeResult.NewerVersion(version)

        val lists = mutableMapOf<TransferList, List<Title>>()
        TransferList.entries.forEach { list ->
            val element = root[keyOf(list)] ?: return@forEach
            val array = element as? JsonArray ?: return DecodeResult.Invalid
            lists[list] = array.mapNotNull { titleFromJson(it) }.distinctBy { it.id }
        }
        val collections = root[COLLECTIONS]?.let { element ->
            val array = element as? JsonArray ?: return DecodeResult.Invalid
            readCollections(array)
        }.orEmpty()
        return DecodeResult.Valid(ListsFile(version, lists, exportedAtOf(root), collections))
    }

    /** Collections that have a usable name; a repeated name (ignoring case) keeps the first. */
    private fun readCollections(array: JsonArray): List<CollectionFile> {
        val result = mutableListOf<CollectionFile>()
        array.forEach { element ->
            val json = element as? JsonObject ?: return@forEach
            val name = json.text("name")?.trim()?.take(MAX_COLLECTION_NAME)?.trimEnd().orEmpty()
            if (name.isEmpty() || result.any { it.name.equals(name, ignoreCase = true) }) return@forEach
            val titles = (json["titles"] as? JsonArray).orEmpty().mapNotNull { titleFromJson(it) }.distinctBy { it.id }
            result += CollectionFile(name, titles)
        }
        return result
    }

    private fun collectionToJson(collection: CollectionFile): JsonObject = buildJsonObject {
        put("name", collection.name)
        put("titles", buildJsonArray { collection.titles.forEach { add(titleToJson(it)) } })
    }

    private fun exportedAtOf(root: JsonObject): Instant? =
        (root[EXPORTED_AT] as? JsonPrimitive)?.takeIf { it.isString }?.let { runCatching { Instant.parse(it.content) }.getOrNull() }

    private fun titleToJson(title: Title): JsonObject = buildJsonObject {
        put("id", title.id)
        put("kind", title.kind.name)
        put("name", title.name)
        title.service?.let { put("service", it.name) }
        put("genres", buildJsonArray { title.genres.forEach { add(JsonPrimitive(it)) } })
        title.imageUrl?.let { put("imageUrl", it) }
        title.year?.let { put("year", it) }
        title.rating?.let { put("rating", it) }
        title.popularity?.let { put("popularity", it) }
        title.premiered?.let { put("premiered", it) }
        put("isEnded", title.isEnded)
        title.country?.let { put("country", it) }
        title.language?.let { put("language", it) }
    }

    /** A title, or null when the entry is unusable (no id, no name, unknown kind). */
    private fun titleFromJson(element: JsonElement): Title? {
        val json = element as? JsonObject ?: return null
        val id = json.text("id")?.takeIf { it.isNotBlank() } ?: return null
        val name = json.text("name")?.takeIf { it.isNotBlank() } ?: return null
        val kind = TitleKind.entries.firstOrNull { it.name == json.text("kind") } ?: return null
        val genres = (json["genres"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        return Title(
            id = id,
            kind = kind,
            name = name,
            service = Service.entries.firstOrNull { it.name == json.text("service") },
            genres = genres,
            imageUrl = json.text("imageUrl"),
            year = json.number("year")?.intOrNull,
            rating = json.number("rating")?.doubleOrNull,
            popularity = json.number("popularity")?.intOrNull,
            premiered = json.text("premiered"),
            isEnded = (json["isEnded"] as? JsonPrimitive)?.booleanOrNull ?: false,
            country = json.text("country"),
            language = json.text("language"),
        )
    }

    /** A text value, or null when missing or not text. */
    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** A number value, or null when missing or not a number. */
    private fun JsonObject.number(key: String): JsonPrimitive? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }
}
