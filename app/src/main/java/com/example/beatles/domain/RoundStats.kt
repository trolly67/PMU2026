package com.example.beatles.domain

data class RoundStats(
    val score: Int,
    val hits: Int,
    val misses: Int,
    val durationSeconds: Int,
    val speed: Float,
    val maxBugs: Int,
    val bonusIntervalSec: Int,
    val difficultyPreset: Int
) {
    val totalTouches: Int
        get() = hits + misses

    val accuracyRatio: Float
        get() = if (totalTouches > 0) hits.toFloat() / totalTouches else 0f

    val scorePerMinute: Float
        get() = if (durationSeconds > 0) score.coerceAtLeast(0) * 60f / durationSeconds else 0f

    val hitsPerMinute: Float
        get() = if (durationSeconds > 0) hits * 60f / durationSeconds else 0f
}