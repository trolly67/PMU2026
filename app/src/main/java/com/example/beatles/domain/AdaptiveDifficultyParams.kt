package com.example.beatles.domain

object AdaptiveDifficultyParams {

    private const val MIN_SPEED = 1
    private const val MAX_SPEED = 5
    private const val MIN_MAX_BUGS = 3
    private const val MAX_MAX_BUGS = 20

    fun speed(level: AdaptiveDifficultyLevel): Int =
        DifficultyPreset.fromIndex(level.presetIndex).speed.coerceIn(MIN_SPEED, MAX_SPEED)

    fun maxBugs(level: AdaptiveDifficultyLevel): Int =
        DifficultyPreset.fromIndex(level.presetIndex).maxBugs.coerceIn(MIN_MAX_BUGS, MAX_MAX_BUGS)
}
