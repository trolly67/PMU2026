package com.example.beatles.domain

data class PlayerPerformanceStats(
    val roundsAnalyzed: Int,
    val averageAccuracy: Float,
    val averageScorePerMinute: Float,
    val averageHitsPerMinute: Float,
    val averageSpeed: Float,
    val averageMaxBugs: Float,
    val averageBonusIntervalSec: Float
) {
    companion object {
        val EMPTY = PlayerPerformanceStats(
            roundsAnalyzed = 0,
            averageAccuracy = 0f,
            averageScorePerMinute = 0f,
            averageHitsPerMinute = 0f,
            averageSpeed = 0f,
            averageMaxBugs = 0f,
            averageBonusIntervalSec = 0f
        )
    }
}
