package com.example.beatles.domain

object GameStatsCollector {

    fun createRoundStats(
        score: Int,
        hits: Int,
        misses: Int,
        durationSeconds: Int,
        settings: SettingsSnapshot
    ): RoundStats = RoundStats(
        score = score.coerceAtLeast(0),
        hits = hits,
        misses = misses,
        durationSeconds = durationSeconds.coerceAtLeast(0),
        speed = settings.speed.toFloat(),
        maxBugs = settings.maxBugs,
        bonusIntervalSec = settings.bonusIntervalSec,
        difficultyPreset = settings.presetIndex
    )

    fun aggregate(
        rounds: List<RoundStats>,
        maxRounds: Int = DEFAULT_WINDOW
    ): PlayerPerformanceStats {
        val window = rounds.take(maxRounds.coerceAtLeast(0))
        if (window.isEmpty()) return PlayerPerformanceStats.EMPTY

        val n = window.size.toFloat()
        return PlayerPerformanceStats(
            roundsAnalyzed = window.size,
            averageAccuracy = window.sumOf { it.accuracyRatio.toDouble() }.toFloat() / n,
            averageScorePerMinute = window.sumOf { it.scorePerMinute.toDouble() }.toFloat() / n,
            averageHitsPerMinute = window.sumOf { it.hitsPerMinute.toDouble() }.toFloat() / n,
            averageSpeed = window.sumOf { it.speed.toDouble() }.toFloat() / n,
            averageMaxBugs = window.sumOf { it.maxBugs.toDouble() }.toFloat() / n,
            averageBonusIntervalSec = window.sumOf { it.bonusIntervalSec.toDouble() }.toFloat() / n
        )
    }

    const val DEFAULT_WINDOW = 5
}