package com.tvguide.app.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.scan.ScanRequest
import com.tvguide.app.domain.taste.Taste

/** A title saved by the scan, so the app has data offline. [position] keeps the scan's order. */
@Entity(tableName = "cached_titles")
data class CachedTitleEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val position: Int,
    val name: String,
    val service: String?,
    val genres: String,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    val popularity: Int?,
    val premiered: String?,
    @ColumnInfo(defaultValue = "0") val isEnded: Boolean,
    /** Nullable: older rows and titles whose runtime was never fetched have none. */
    val runtimeMinutes: Int? = null,
)

/**
 * A liked or disliked title: a full snapshot of the title (it must survive the scan cache changing), when it was
 * added and the opinion ([taste] = "LIKED" or "DISLIKED"). One table for both, so the primary key makes them exclusive.
 */
@Entity(tableName = "taste_titles")
data class TasteTitleEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    val service: String?,
    val genres: String,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    val popularity: Int?,
    val premiered: String?,
    @ColumnInfo(defaultValue = "0") val isEnded: Boolean,
    /** Nullable: older rows and titles whose runtime was never fetched have none. */
    val runtimeMinutes: Int? = null,
    val addedAtMillis: Long,
    val taste: String,
)

/** When one scan request was last fetched successfully. [requestKey] comes from [requestKey]. */
@Entity(tableName = "scan_log", primaryKeys = ["kind", "requestKey"])
data class ScanLogEntity(
    val kind: String,
    val requestKey: String,
    val scannedAtMillis: Long,
)

// ---- conversions between database rows and domain objects ----------------------------------------

/** Genres are stored in one text column; this separator cannot appear in a genre name. */
private const val GENRE_SEPARATOR = "\u001F"

internal fun List<String>.joinGenres(): String = joinToString(GENRE_SEPARATOR)

internal fun String.splitGenres(): List<String> = if (isEmpty()) emptyList() else split(GENRE_SEPARATOR)

internal fun tasteFromName(name: String): Taste = Taste.entries.firstOrNull { it.name == name } ?: Taste.LIKED

internal fun serviceFromName(name: String?): Service? = Service.entries.firstOrNull { it.name == name }

private fun kindFromName(name: String): TitleKind = TitleKind.entries.firstOrNull { it.name == name } ?: TitleKind.TV

internal fun Title.toCachedEntity(position: Int) = CachedTitleEntity(
    id = id, kind = kind.name, position = position, name = name, service = service?.name,
    genres = genres.joinGenres(), imageUrl = imageUrl, year = year, rating = rating,
    popularity = popularity, premiered = premiered, isEnded = isEnded, runtimeMinutes = runtimeMinutes,
)

internal fun CachedTitleEntity.toTitle() = Title(
    id = id, kind = kindFromName(kind), name = name, service = serviceFromName(service),
    genres = genres.splitGenres(), imageUrl = imageUrl, year = year, rating = rating,
    popularity = popularity, premiered = premiered, isEnded = isEnded, runtimeMinutes = runtimeMinutes,
)

internal fun Title.toTasteEntity(taste: Taste, addedAtMillis: Long) = TasteTitleEntity(
    id = id, kind = kind.name, name = name, service = service?.name, genres = genres.joinGenres(),
    imageUrl = imageUrl, year = year, rating = rating, popularity = popularity, premiered = premiered,
    isEnded = isEnded, runtimeMinutes = runtimeMinutes, addedAtMillis = addedAtMillis, taste = taste.name,
)

internal fun TasteTitleEntity.toTitle() = Title(
    id = id, kind = kindFromName(kind), name = name, service = serviceFromName(service),
    genres = genres.splitGenres(), imageUrl = imageUrl, year = year, rating = rating,
    popularity = popularity, premiered = premiered, isEnded = isEnded, runtimeMinutes = runtimeMinutes,
)

/** Text form of a [ScanRequest] used as database key: "top:TV" or "top:MOVIE:<genre>". */
internal fun ScanRequest.requestKey(): String = when (this) {
    is ScanRequest.Top -> if (genre == null) "top:${kind.name}" else "top:${kind.name}:$genre"
}

/** Reverse of [requestKey]; null for unknown text, e.g. keys written by older app versions (they are simply scanned again). */
internal fun requestFromKey(key: String): ScanRequest? {
    val parts = key.split(":", limit = 3)
    if (parts.size < 2 || parts[0] != "top") return null
    val kind = TitleKind.entries.firstOrNull { it.name == parts[1] } ?: return null
    return ScanRequest.Top(kind, parts.getOrNull(2))
}

/** One saved TVmaze lookup: which service an IMDb id streams on (null = none known). */
@Entity(tableName = "service_lookup")
data class ServiceLookupEntity(
    @PrimaryKey val imdbId: String,
    val service: String?,
)

/** A title on the Watch later list: same snapshot as a favourite, in its own table so the lists stay independent. */
@Entity(tableName = "watch_later")
data class WatchLaterTitleEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    val service: String?,
    val genres: String,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    val popularity: Int?,
    val premiered: String?,
    @ColumnInfo(defaultValue = "0") val isEnded: Boolean,
    /** Nullable: older rows and titles whose runtime was never fetched have none. */
    val runtimeMinutes: Int? = null,
    val addedAtMillis: Long,
)

/**
 * A saved copy of the detail screen data. [episodesJson] holds the episode list as JSON text
 * (season, number, date, name); [savedAtMillis] is when the copy was made.
 */
@Entity(tableName = "title_details")
data class TitleDetailsEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    val service: String?,
    val genres: String,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    val premiered: String?,
    @ColumnInfo(defaultValue = "0") val isEnded: Boolean,
    val overview: String?,
    val runtimeMinutes: Int?,
    val episodesJson: String,
    val castJson: String,
    val trailerUrl: String?,
    val savedAtMillis: Long,
)

/** A user-made collection. The id is made by the database. */
@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMillis: Long,
)

/**
 * One title inside a collection: its own full copy (same columns as Watch later) plus [collectionId]. The primary key
 * lets a title live in several collections but only once in each; deleting a collection deletes its titles.
 */
@Entity(
    tableName = "collection_titles",
    primaryKeys = ["collectionId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("collectionId")],
)
data class CollectionTitleEntity(
    val collectionId: Long,
    val id: String,
    val kind: String,
    val name: String,
    val service: String?,
    val genres: String,
    val imageUrl: String?,
    val year: Int?,
    val rating: Double?,
    val popularity: Int?,
    val premiered: String?,
    @ColumnInfo(defaultValue = "0") val isEnded: Boolean,
    val addedAtMillis: Long,
)

internal fun CollectionEntry.toEntity(collectionId: Long) = CollectionTitleEntity(
    collectionId = collectionId, id = title.id, kind = title.kind.name, name = title.name, service = title.service?.name,
    genres = title.genres.joinGenres(), imageUrl = title.imageUrl, year = title.year, rating = title.rating,
    popularity = title.popularity, premiered = title.premiered, isEnded = title.isEnded,
    addedAtMillis = addedAt.toEpochMilli(),
)

internal fun CollectionTitleEntity.toEntry() = CollectionEntry(
    title = Title(
        id = id, kind = kindFromName(kind), name = name, service = serviceFromName(service),
        genres = genres.splitGenres(), imageUrl = imageUrl, year = year, rating = rating,
        popularity = popularity, premiered = premiered, isEnded = isEnded,
    ),
    addedAt = java.time.Instant.ofEpochMilli(addedAtMillis),
)

/**
 * Saved credits of one person (Cast page). [key] is `PersonRef.key`. The two lists are JSON text (read and written
 * as a whole, like the cast in `title_details`); [savedAtMillis] is when the copy was made.
 */
@Entity(tableName = "person_credits")
data class PersonCreditsEntity(
    @PrimaryKey val key: String,
    val tvFound: Boolean,
    val tvJson: String,
    val moviesJson: String,
    val savedAtMillis: Long,
)
