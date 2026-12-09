package com.example.beatles.domain

object AdaptiveDifficultyResolver {

    fun resolve(current: AdaptiveParams, recentRounds: List<RoundStats>): AdaptiveParams {
        if (recentRounds.isEmpty()) return current.clamped()

        val last = recentRounds.first()
        if (last.accuracyRatio <= 0.20f) {
            return current.copy(
                speed = current.speed - HALF_SPEED_STEP,
                maxBugs = current.maxBugs - 1,
                bonusIntervalSec = current.bonusIntervalSec - HALF_BONUS_STEP
            ).clamped()
        }
        val accuracy = last.accuracyRatio
        val weightedScorePerMin = weightedScorePerMinute(last)

        var speed = current.speed
        var maxBugs = current.maxBugs
        var bonus = current.bonusIntervalSec

        val raise = accuracy >= RAISE_ACCURACY &&
                weightedScorePerMin >= RAISE_WEIGHTED_SCORE_PER_MIN
        val lower = accuracy <= LOWER_ACCURACY ||
                weightedScorePerMin <= LOWER_WEIGHTED_SCORE_PER_MIN

        when {
            raise && !lower -> {
                if (stableForRaise(recentRounds)) {
                    speed += FULL_SPEED_STEP
                    maxBugs += 1
                    bonus += FULL_BONUS_STEP
                } else {
                    speed += HALF_SPEED_STEP
                    bonus += HALF_BONUS_STEP
                }
            }
            lower && !raise -> {
                if (stableForLower(recentRounds)) {
                    speed -= FULL_SPEED_STEP
                    maxBugs -= 1
                    bonus -= FULL_BONUS_STEP
                } else {
                    speed -= HALF_SPEED_STEP
                    bonus -= HALF_BONUS_STEP
                }
            }
            else -> {
                if (accuracy >= RAISE_ACCURACY) {
                    maxBugs += 1
                } else if (accuracy <= LOWER_ACCURACY) {
                    maxBugs -= 1
                }
                if (weightedScorePerMin >= RAISE_WEIGHTED_SCORE_PER_MIN) {
                    speed += HALF_SPEED_STEP
                } else if (weightedScorePerMin <= LOWER_WEIGHTED_SCORE_PER_MIN) {
                    speed -= HALF_SPEED_STEP
                }
            }
        }

        return AdaptiveParams(speed, maxBugs, bonus).clamped()
    }

    fun weightedScorePerMinute(round: RoundStats): Float {
        val scorePerMin = round.scorePerMinute.coerceAtLeast(0f)
        val weight = 1f +
                SPEED_WEIGHT * (round.speed - AdaptiveParams.MIN_SPEED) +
                BUGS_WEIGHT * (round.maxBugs - AdaptiveParams.MIN_MAX_BUGS)
        return scorePerMin * weight
    }

    private fun stableForRaise(recentRounds: List<RoundStats>): Boolean {
        val window = recentRounds.take(STABILITY_WINDOW)
        if (window.size < STABILITY_WINDOW) return false
        return window.all {
            it.accuracyRatio >= RAISE_ACCURACY * 0.9f &&
                    weightedScorePerMinute(it) >= RAISE_WEIGHTED_SCORE_PER_MIN * 0.85f
        }
    }

    private fun stableForLower(recentRounds: List<RoundStats>): Boolean {
        val window = recentRounds.take(STABILITY_WINDOW)
        if (window.size < STABILITY_WINDOW) return false
        return window.all {
            it.accuracyRatio <= LOWER_ACCURACY * 1.1f ||
                    weightedScorePerMinute(it) <= LOWER_WEIGHTED_SCORE_PER_MIN * 1.15f
        }
    }

    private const val RAISE_ACCURACY = 0.72f
    private const val LOWER_ACCURACY = 0.42f
    private const val RAISE_WEIGHTED_SCORE_PER_MIN = 110f
    private const val LOWER_WEIGHTED_SCORE_PER_MIN = 35f
    private const val SPEED_WEIGHT = 0.28f
    private const val BUGS_WEIGHT = 0.04f
    private const val STABILITY_WINDOW = 2
    private const val HALF_SPEED_STEP = 0.5f
    private const val FULL_SPEED_STEP = 1f
    private const val HALF_BONUS_STEP = 1
    private const val FULL_BONUS_STEP = 2
}