package com.tvguide.app.util

/**
 * Where "random" comes from. Code that needs randomness takes this instead of calling `Random` itself,
 * so tests can script the values and stay deterministic.
 */
fun interface RandomSource {
    /** A number from 0.0 (included) up to 1.0 (not included). */
    fun nextDouble(): Double

    companion object {
        /** The real thing, used by the app. */
        val Default = RandomSource { kotlin.random.Random.nextDouble() }
    }
}
