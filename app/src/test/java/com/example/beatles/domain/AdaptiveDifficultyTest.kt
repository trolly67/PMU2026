package com.example.beatles.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDifficultyTest {

    @Test
    fun strongResultsRaiseDifficultyByOneStep() {
        val stats = performance(
            rounds = 3,
            accuracy = 0.85f,
            scorePerMin = 180f,
            hitsPerMin = 25f
        )

        val next = AdaptiveDifficultyResolver.resolve(stats, AdaptiveDifficultyLevel.NORMAL)

        assertEquals(AdaptiveDifficultyLevel.HARD, next)
    }

    @Test
    fun weakResultsLowerDifficultyByOneStep() {
        val stats = performance(
            rounds = 3,
            accuracy = 0.30f,
            scorePerMin = 10f,
            hitsPerMin = 3f
        )

        val next = AdaptiveDifficultyResolver.resolve(stats, AdaptiveDifficultyLevel.HARD)

        assertEquals(AdaptiveDifficultyLevel.NORMAL, next)
    }

    @Test
    fun insufficientRoundsKeepCurrentLevel() {
        val stats = performance(
            rounds = 1,
            accuracy = 0.95f,
            scorePerMin = 200f,
            hitsPerMin = 30f
        )

        val next = AdaptiveDifficultyResolver.resolve(stats, AdaptiveDifficultyLevel.EASY)

        assertEquals(AdaptiveDifficultyLevel.EASY, next)
    }

    @Test
    fun difficultyDoesNotJumpBeyondBounds() {
        val strong = performance(
            rounds = 5,
            accuracy = 0.95f,
            scorePerMin = 250f,
            hitsPerMin = 40f
        )
        val weak = performance(
            rounds = 5,
            accuracy = 0.10f,
            scorePerMin = 0f,
            hitsPerMin = 0f
        )

        assertEquals(
            AdaptiveDifficultyLevel.HARDCORE,
            AdaptiveDifficultyResolver.resolve(strong, AdaptiveDifficultyLevel.HARDCORE)
        )
        assertEquals(
            AdaptiveDifficultyLevel.EASY,
            AdaptiveDifficultyResolver.resolve(weak, AdaptiveDifficultyLevel.EASY)
        )
    }

    @Test
    fun adaptedParamsScaleWithLevelAndStayWithinBounds() {
        val easySpeed = AdaptiveDifficultyParams.speed(AdaptiveDifficultyLevel.EASY)
        val hardcoreSpeed = AdaptiveDifficultyParams.speed(AdaptiveDifficultyLevel.HARDCORE)
        val easyBugs = AdaptiveDifficultyParams.maxBugs(AdaptiveDifficultyLevel.EASY)
        val hardcoreBugs = AdaptiveDifficultyParams.maxBugs(AdaptiveDifficultyLevel.HARDCORE)
        val easyBonus = AdaptiveDifficultyParams.bonusIntervalSec(AdaptiveDifficultyLevel.EASY)
        val hardcoreBonus = AdaptiveDifficultyParams.bonusIntervalSec(AdaptiveDifficultyLevel.HARDCORE)

        assertTrue(easySpeed < hardcoreSpeed)
        assertTrue(easyBugs < hardcoreBugs)
        assertTrue(easyBonus < hardcoreBonus)

        AdaptiveDifficultyLevel.entries.forEach { level ->
            val speed = AdaptiveDifficultyParams.speed(level)
            val maxBugs = AdaptiveDifficultyParams.maxBugs(level)
            val bonus = AdaptiveDifficultyParams.bonusIntervalSec(level)
            assertTrue(speed in 1..5)
            assertTrue(maxBugs in 3..20)
            assertTrue(bonus in 8..30)
        }
    }

    @Test
    fun collectorAggregateFeedsResolverForMixedWindow() {
        val settings = SettingsSnapshot(
            presetIndex = AdaptiveDifficultyLevel.NORMAL.presetIndex,
            speed = 2,
            maxBugs = 5,
            bonusIntervalSec = 15,
            roundDurationMin = 3
        )
        val strong = GameStatsCollector.createRoundStats(
            score = 300,
            hits = 40,
            misses = 5,
            durationSeconds = 60,
            settings = settings
        )
        val alsoStrong = GameStatsCollector.createRoundStats(
            score = 280,
            hits = 38,
            misses = 6,
            durationSeconds = 60,
            settings = settings
        )
        val stats = GameStatsCollector.aggregate(listOf(strong, alsoStrong))

        val next = AdaptiveDifficultyResolver.resolve(stats, AdaptiveDifficultyLevel.NORMAL)

        assertEquals(2, stats.roundsAnalyzed)
        assertEquals(AdaptiveDifficultyLevel.HARD, next)
    }

    private fun performance(
        rounds: Int,
        accuracy: Float,
        scorePerMin: Float,
        hitsPerMin: Float
    ) = PlayerPerformanceStats(
        roundsAnalyzed = rounds,
        averageAccuracy = accuracy,
        averageScorePerMinute = scorePerMin,
        averageHitsPerMinute = hitsPerMin,
        averageSpeed = 2f,
        averageMaxBugs = 5f,
        averageBonusIntervalSec = 15f
    )
}
