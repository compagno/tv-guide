package com.tvguide.app.testutil

import com.tvguide.app.domain.cast.Credit
import com.tvguide.app.domain.cast.CreditsStore
import com.tvguide.app.domain.cast.MovieCreditsSource
import com.tvguide.app.domain.cast.PersonCredits
import com.tvguide.app.domain.cast.PersonCreditsSource
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.cast.SavedCredits
import com.tvguide.app.domain.cast.TvCredits
import com.tvguide.app.domain.cast.TvCreditsSource
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import kotlinx.coroutines.CompletableDeferred

/** A TV credit with the given language (null = unknown). */
fun tvCredit(
    id: String,
    name: String = id,
    year: Int? = 2020,
    role: String? = null,
    language: String? = "English",
    country: String? = null,
) = Credit(title(id, name, kind = TitleKind.TV, year = year).copy(language = language, country = country), role)

/** A movie credit with Wikidata languages and country (both may be empty = unknown). */
fun movieCredit(
    id: String,
    name: String = id,
    year: Int? = 2020,
    languages: Set<String> = setOf("English"),
    country: String? = null,
) = Credit(title(id, name, kind = TitleKind.MOVIE, year = year).copy(country = country), role = null, originalLanguages = languages)

/** Saved credits in memory. */
class InMemoryCreditsStore : CreditsStore {
    val saved = mutableMapOf<String, SavedCredits>()
    override suspend fun load(key: String): SavedCredits? = saved[key]
    override suspend fun save(key: String, saved: SavedCredits) {
        this.saved[key] = saved
    }
}

/** Online credits scripted by the test. [failWith] makes every call throw; [gate] holds the answer back. */
class FakePersonCreditsSource(
    var answer: PersonCredits = PersonCredits(emptyList(), emptyList()),
    var failWith: Throwable? = null,
    var gate: CompletableDeferred<Unit>? = null,
) : PersonCreditsSource {
    val asked = mutableListOf<Pair<PersonRef, TitleRef>>()
    override suspend fun fetch(person: PersonRef, origin: TitleRef): PersonCredits {
        asked += person to origin
        gate?.await()
        failWith?.let { throw it }
        return answer
    }
}

class FakeTvCreditsSource(var answer: TvCredits, var failWith: Throwable? = null) : TvCreditsSource {
    val asked = mutableListOf<Pair<PersonRef, TitleRef>>()
    override suspend fun tvCredits(person: PersonRef, origin: TitleRef): TvCredits {
        asked += person to origin
        failWith?.let { throw it }
        return answer
    }
}

class FakeMovieCreditsSource(var answer: List<Credit> = emptyList(), var failWith: Throwable? = null) : MovieCreditsSource {
    /** The `tvMazeConfirmed` value of every call. */
    val confirmedFlags = mutableListOf<Boolean>()
    override suspend fun movieCredits(person: PersonRef, origin: TitleRef, tvMazeConfirmed: Boolean): List<Credit> {
        confirmedFlags += tvMazeConfirmed
        failWith?.let { throw it }
        return answer
    }
}
