package com.example.beatles.domain

object AdaptiveDifficultyResolver {

    fun resolve(
        stats: PlayerPerformanceStats,
        currentLevel: AdaptiveDifficultyLevel
    ): AdaptiveDifficultyLevel {
        if (stats.roundsAnalyzed < MIN_ROUNDS) return currentLevel

        val direction = performanceDirection(stats)
        return currentLevel.shiftedBy(direction)
    }

    private fun performanceDirection(stats: PlayerPerformanceStats): Int {
        val scorePerMin = stats.averageScorePerMinute.coerceAtLeast(0f)
        val hitsPerMin = stats.averageHitsPerMinute.coerceAtLeast(0f)
        val strong = stats.averageAccuracy >= RAISE_ACCURACY &&
            hitsPerMin >= RAISE_HITS_PER_MIN &&
            scorePerMin >= RAISE_SCORE_PER_MIN

        val weak = stats.averageAccuracy <= LOWER_ACCURACY ||
            hitsPerMin <= LOWER_HITS_PER_MIN ||
            scorePerMin <= LOWER_SCORE_PER_MIN

        return when {
            strong && !weak -> 1
            weak && !strong -> -1
            else -> 0
        }
    }

    private const val MIN_ROUNDS = 2
    private const val RAISE_ACCURACY = 0.72f
    private const val LOWER_ACCURACY = 0.42f
    private const val RAISE_HITS_PER_MIN = 18f
    private const val LOWER_HITS_PER_MIN = 6f
    private const val RAISE_SCORE_PER_MIN = 100f
    private const val LOWER_SCORE_PER_MIN = 20f
}
