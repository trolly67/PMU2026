package com.example.beatles.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDifficultyTest {

    @Test
    fun singleStrongRoundDoesHalfRaise() {
        val current = AdaptiveParams(speed = 2f, maxBugs = 5, bonusIntervalSec = 15)
        val rounds = listOf(strongRound(speed = 2f, maxBugs = 5))

        val next = AdaptiveDifficultyResolver.resolve(current, rounds)

        assertEquals(2.5f, next.speed, 0.01f)
        assertEquals(5, next.maxBugs)
        assertEquals(16, next.bonusIntervalSec)
    }

    @Test
    fun twoStableStrongRoundsDoFullRaise() {
        val current = AdaptiveParams(speed = 2f, maxBugs = 5, bonusIntervalSec = 15)
        val rounds = listOf(
            strongRound(speed = 2f, maxBugs = 5),
            strongRound(speed = 2f, maxBugs = 5)
        )

        val next = AdaptiveDifficultyResolver.resolve(current, rounds)

        assertEquals(3f, next.speed, 0.01f)
        assertEquals(6, next.maxBugs)
        assertEquals(17, next.bonusIntervalSec)
    }

    @Test
    fun singleWeakRoundDoesHalfLower() {
        val current = AdaptiveParams(speed = 3f, maxBugs = 8, bonusIntervalSec = 18)
        val rounds = listOf(weakRound(speed = 3f, maxBugs = 8))

        val next = AdaptiveDifficultyResolver.resolve(current, rounds)

        assertEquals(2.5f, next.speed, 0.01f)
        assertEquals(8, next.maxBugs)
        assertEquals(17, next.bonusIntervalSec)
    }

    @Test
    fun twoStableWeakRoundsDoFullLower() {
        val current = AdaptiveParams(speed = 3f, maxBugs = 8, bonusIntervalSec = 18)
        val rounds = listOf(
            weakRound(speed = 3f, maxBugs = 8),
            weakRound(speed = 3f, maxBugs = 8)
        )

        val next = AdaptiveDifficultyResolver.resolve(current, rounds)

        assertEquals(2f, next.speed, 0.01f)
        assertEquals(7, next.maxBugs)
        assertEquals(16, next.bonusIntervalSec)
    }

    @Test
    fun paramsStayWithinBounds() {
        val atMax = AdaptiveParams(
            speed = AdaptiveParams.MAX_SPEED,
            maxBugs = AdaptiveParams.MAX_MAX_BUGS,
            bonusIntervalSec = AdaptiveParams.MAX_BONUS
        )
        val strong = listOf(
            strongRound(speed = AdaptiveParams.MAX_SPEED, maxBugs = AdaptiveParams.MAX_MAX_BUGS),
            strongRound(speed = AdaptiveParams.MAX_SPEED, maxBugs = AdaptiveParams.MAX_MAX_BUGS)
        )
        val raised = AdaptiveDifficultyResolver.resolve(atMax, strong)
        assertEquals(AdaptiveParams.MAX_SPEED, raised.speed, 0.01f)
        assertEquals(AdaptiveParams.MAX_MAX_BUGS, raised.maxBugs)
        assertEquals(AdaptiveParams.MAX_BONUS, raised.bonusIntervalSec)

        val atMin = AdaptiveParams(
            speed = AdaptiveParams.MIN_SPEED,
            maxBugs = AdaptiveParams.MIN_MAX_BUGS,
            bonusIntervalSec = AdaptiveParams.MIN_BONUS
        )
        val weak = listOf(
            weakRound(speed = AdaptiveParams.MIN_SPEED, maxBugs = AdaptiveParams.MIN_MAX_BUGS),
            weakRound(speed = AdaptiveParams.MIN_SPEED, maxBugs = AdaptiveParams.MIN_MAX_BUGS)
        )
        val lowered = AdaptiveDifficultyResolver.resolve(atMin, weak)
        assertEquals(AdaptiveParams.MIN_SPEED, lowered.speed, 0.01f)
        assertEquals(AdaptiveParams.MIN_MAX_BUGS, lowered.maxBugs)
        assertEquals(AdaptiveParams.MIN_BONUS, lowered.bonusIntervalSec)
    }

    @Test
    fun emptyHistoryKeepsCurrent() {
        val current = AdaptiveParams(speed = 2.5f, maxBugs = 7, bonusIntervalSec = 14)
        val next = AdaptiveDifficultyResolver.resolve(current, emptyList())
        assertEquals(current, next)
    }

    @Test
    fun weightedScoreGrowsWithDifficulty() {
        val easy = round(score = 100, hits = 20, misses = 5, duration = 60, speed = 1f, maxBugs = 3)
        val hard = round(score = 100, hits = 20, misses = 5, duration = 60, speed = 4f, maxBugs = 12)

        val wEasy = AdaptiveDifficultyResolver.weightedScorePerMinute(easy)
        val wHard = AdaptiveDifficultyResolver.weightedScorePerMinute(hard)

        assertTrue(wHard > wEasy)
        assertEquals(100f, easy.scorePerMinute, 0.01f)
        assertTrue(wEasy >= 100f)
    }

    @Test
    fun collectorAggregateFeedsWindowSize() {
        val settings = SettingsSnapshot(
            presetIndex = DifficultyPreset.ADAPTIVE.ordinal,
            speed = 2,
            maxBugs = 5,
            bonusIntervalSec = 15,
            roundDurationMin = 3
        )
        val a = GameStatsCollector.createRoundStats(300, 40, 5, 60, settings)
        val b = GameStatsCollector.createRoundStats(280, 38, 6, 60, settings)
        val stats = GameStatsCollector.aggregate(listOf(a, b))

        assertEquals(2, stats.roundsAnalyzed)
        assertTrue(stats.averageAccuracy > 0.8f)
        assertTrue(stats.averageScorePerMinute > 250f)
    }

    @Test
    fun speedDisplayFormatsHalfSteps() {
        assertEquals("2", AdaptiveParams(speed = 2f).speedDisplay())
        assertEquals("2.5", AdaptiveParams(speed = 2.5f).speedDisplay())
    }

    @Test
    fun directionArrowsReflectChanges() {
        val before = AdaptiveParams(2f, 5, 15)
        val after = AdaptiveParams(2.5f, 6, 15)
        val (s, b, bonus) = after.directionArrows(before)
        assertEquals("↑", s)
        assertEquals("↑", b)
        assertEquals("=", bonus)
    }

    private fun strongRound(speed: Float, maxBugs: Int) = round(
        score = 300,
        hits = 40,
        misses = 5,
        duration = 60,
        speed = speed,
        maxBugs = maxBugs
    )

    private fun weakRound(speed: Float, maxBugs: Int) = round(
        score = 20,
        hits = 5,
        misses = 20,
        duration = 60,
        speed = speed,
        maxBugs = maxBugs
    )

    private fun round(
        score: Int,
        hits: Int,
        misses: Int,
        duration: Int,
        speed: Float,
        maxBugs: Int
    ) = RoundStats(
        score = score,
        hits = hits,
        misses = misses,
        durationSeconds = duration,
        speed = speed,
        maxBugs = maxBugs,
        bonusIntervalSec = 15,
        difficultyPreset = DifficultyPreset.ADAPTIVE.ordinal
    )
}