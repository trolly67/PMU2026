package com.example.beatles.domain

object AdaptiveDifficultyParams {

    private const val MIN_SPEED = 1
    private const val MAX_SPEED = 5

    fun speed(level: AdaptiveDifficultyLevel): Int =
        DifficultyPreset.fromIndex(level.presetIndex).speed.coerceIn(MIN_SPEED, MAX_SPEED)
}
