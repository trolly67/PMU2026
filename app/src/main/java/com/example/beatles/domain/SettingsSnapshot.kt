package com.example.beatles.domain

data class SettingsSnapshot(
    val presetIndex: Int,
    val speed: Int,
    val maxBugs: Int,
    val bonusIntervalSec: Int,
    val roundDurationMin: Int
)