package com.example.beatles.domain

enum class AdaptiveDifficultyLevel {
    EASY,
    NORMAL,
    HARD,
    INSANE,
    HARDCORE;

    val presetIndex: Int
        get() = ordinal

    fun shiftedBy(delta: Int): AdaptiveDifficultyLevel {
        val next = (ordinal + delta).coerceIn(0, entries.lastIndex)
        return entries[next]
    }

    companion object {
        fun fromPresetIndex(index: Int): AdaptiveDifficultyLevel =
            entries.getOrNull(index) ?: NORMAL
    }
}
