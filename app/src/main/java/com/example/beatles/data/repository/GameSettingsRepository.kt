package com.example.beatles.data.repository

import android.content.Context
import com.example.beatles.domain.DifficultyPreset
import com.example.beatles.domain.SettingsSnapshot

class GameSettingsRepository(private val context: Context) {

    fun snapshot(): SettingsSnapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return SettingsSnapshot(
            presetIndex = p.getInt(KEY_PRESET, DEFAULT_PRESET),
            speed = p.getInt(KEY_SPEED, DEFAULT_SPEED),
            maxBugs = p.getInt(KEY_MAX_BUGS, DEFAULT_MAX_BUGS),
            bonusIntervalSec = p.getInt(KEY_BONUS, DEFAULT_BONUS),
            roundDurationMin = p.getInt(KEY_DURATION, DEFAULT_DURATION)
        )
    }

    fun setPreset(index: Int) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        p.putInt(KEY_PRESET, index)
        if (index != DifficultyPreset.CUSTOM.ordinal) {
            val preset = DifficultyPreset.fromIndex(index)
            p.putInt(KEY_SPEED, preset.speed)
            p.putInt(KEY_MAX_BUGS, preset.maxBugs)
            p.putInt(KEY_DURATION, preset.roundDuration)
        }
        p.apply()
    }

    fun setSpeed(v: Int) = put(KEY_SPEED, v)
    fun setMaxBugs(v: Int) = put(KEY_MAX_BUGS, v)
    fun setBonusInterval(v: Int) = put(KEY_BONUS, v)
    fun setRoundDuration(v: Int) = put(KEY_DURATION, v)

    var currentPlayerId: Long
        get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_PLAYER_ID, -1L)
        set(value) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_PLAYER_ID, value).apply()

    private fun put(k: String, v: Int) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(k, v).apply()

    private companion object {
        const val PREFS = "game_settings"
        const val KEY_SPEED = "speed"
        const val KEY_MAX_BUGS = "max_bugs"
        const val KEY_BONUS = "bonus_interval"
        const val KEY_DURATION = "round_duration"
        const val KEY_PRESET = "preset_index"
        const val KEY_PLAYER_ID = "current_player_id"
        const val DEFAULT_PRESET = 1
        const val DEFAULT_SPEED = 2
        const val DEFAULT_MAX_BUGS = 5
        const val DEFAULT_BONUS = 15
        const val DEFAULT_DURATION = 3
    }
}