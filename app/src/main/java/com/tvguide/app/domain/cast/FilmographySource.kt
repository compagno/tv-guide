package com.tvguide.app.domain.cast

import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind

/** Joins the TV credits (TVmaze) and the movie credits (Wikidata) of one person. Any failure is passed on. */
class FilmographySource(
    private val tv: TvCreditsSource,
    private val movies: MovieCreditsSource,
) : PersonCreditsSource {
    override suspend fun fetch(person: PersonRef, origin: TitleRef): PersonCredits {
        val tvCredits = tv.tvCredits(person, origin)
        // TVmaze only vouches for the person when the owner came from a TV show (a movie cannot be checked there).
        val tvMazeConfirmed = tvCredits.found && tvCredits.tvMazeId != null && origin.kind == TitleKind.TV
        val movieCredits = movies.movieCredits(person, origin, tvMazeConfirmed)
        return PersonCredits(tv = tvCredits.credits, movies = movieCredits, tvFound = tvCredits.found)
    }
}
