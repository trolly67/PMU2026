package com.example.beatles.domain

object AdaptiveDifficultyParams {

    private const val MIN_SPEED = 1
    private const val MAX_SPEED = 5
    private const val MIN_MAX_BUGS = 3
    private const val MAX_MAX_BUGS = 20
    private const val MIN_BONUS_INTERVAL_SEC = 8
    private const val MAX_BONUS_INTERVAL_SEC = 30

    fun speed(level: AdaptiveDifficultyLevel): Int =
        DifficultyPreset.fromIndex(level.presetIndex).speed.coerceIn(MIN_SPEED, MAX_SPEED)

    fun maxBugs(level: AdaptiveDifficultyLevel): Int =
        DifficultyPreset.fromIndex(level.presetIndex).maxBugs.coerceIn(MIN_MAX_BUGS, MAX_MAX_BUGS)

    fun bonusIntervalSec(level: AdaptiveDifficultyLevel): Int {
        val value = when (level) {
            AdaptiveDifficultyLevel.EASY -> 10
            AdaptiveDifficultyLevel.NORMAL -> 15
            AdaptiveDifficultyLevel.HARD -> 18
            AdaptiveDifficultyLevel.INSANE -> 22
            AdaptiveDifficultyLevel.HARDCORE -> 28
        }
        return value.coerceIn(MIN_BONUS_INTERVAL_SEC, MAX_BONUS_INTERVAL_SEC)
    }
}
