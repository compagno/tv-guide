package com.tvguide.app.domain.suggest

import com.tvguide.app.domain.model.Title
import com.tvguide.app.util.RandomSource

/**
 * Top randomisation: the first [PICK_COUNT] titles are chosen at random from the best [POOL_SIZE], so the row is not
 * always the same, but better ranks are more likely. Everything else keeps its ranked order (See all stays ranked).
 */
object TopRanking {
    /** Titles are picked from this many best ranks. */
    const val POOL_SIZE = 30

    /** How many titles are picked at random and put first. */
    const val PICK_COUNT = 10

    /** [ranked] best first. Returns the picked titles (in rank order) followed by all others in rank order. */
    fun arrange(ranked: List<Title>, random: RandomSource): List<Title> {
        val titles = ranked.distinctBy { it.id }
        val pickedIndexes = pickIndexes(minOf(POOL_SIZE, titles.size), random)
        return build(titles, pickedIndexes)
    }

    /**
     * Like [arrange], but the first [PICK_COUNT] titles are a different set than the first ones of [previous].
     * Returns null when no different set exists (no more than [PICK_COUNT] titles).
     */
    fun arrangeDifferent(ranked: List<Title>, previous: List<Title>, random: RandomSource): List<Title>? {
        val titles = ranked.distinctBy { it.id }
        if (titles.size <= PICK_COUNT) return null
        val before = previous.take(PICK_COUNT).map { it.id }.toSet()
        val poolSize = minOf(POOL_SIZE, titles.size)
        val picked = pickIndexes(poolSize, random).toMutableList()
        if (picked.map { titles[it].id }.toSet() != before) return build(titles, picked)
        // The random choice repeated the old set: swap the worst picked title for the best one left out.
        val bestLeftOut = (0 until poolSize).first { it !in picked }
        picked.remove(picked.max())
        picked.add(bestLeftOut)
        return build(titles, picked)
    }

    /**
     * Keeps the picks of an earlier arrangement ([rememberedIds], picks first): picks still in [ranked] stay, each
     * missing one is replaced by the best-ranked title not picked yet. Null when none of the picks is left (the caller
     * then chooses again with [arrange]).
     */
    fun keepPicks(ranked: List<Title>, rememberedIds: List<String>): List<Title>? {
        val titles = ranked.distinctBy { it.id }
        val wanted = minOf(PICK_COUNT, titles.size)
        val ids = titles.map { it.id }.toSet()
        val picked = rememberedIds.take(PICK_COUNT).filter { it in ids }.distinct().take(wanted).toMutableSet()
        if (picked.isEmpty()) return null
        for (title in titles) {
            if (picked.size >= wanted) break
            picked.add(title.id)
        }
        return build(titles, titles.indices.filter { titles[it].id in picked })
    }

    /** Roulette-wheel picking without repeats: rank 1 has the weight [poolSize], the last rank has weight 1. */
    private fun pickIndexes(poolSize: Int, random: RandomSource): List<Int> {
        val left = (0 until poolSize).toMutableList()
        val picked = mutableListOf<Int>()
        repeat(minOf(PICK_COUNT, poolSize)) {
            val total = left.sumOf { poolSize - it }
            var spot = random.nextDouble() * total
            var chosen = left.last()
            for (index in left) {
                spot -= poolSize - index
                if (spot < 0) {
                    chosen = index
                    break
                }
            }
            left.remove(chosen)
            picked.add(chosen)
        }
        return picked.sorted()
    }

    private fun build(titles: List<Title>, pickedIndexes: List<Int>): List<Title> {
        val picked = pickedIndexes.sorted().map { titles[it] }
        return picked + titles.filterIndexed { index, _ -> index !in pickedIndexes }
    }
}
