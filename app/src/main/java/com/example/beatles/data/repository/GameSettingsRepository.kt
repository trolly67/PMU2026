package com.example.beatles.data.repository

import android.content.Context
import com.example.beatles.domain.AdaptiveParams
import com.example.beatles.domain.DifficultyPreset
import com.example.beatles.domain.SettingsSnapshot
import kotlin.math.roundToInt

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
        val preset = DifficultyPreset.fromIndex(index)
        when (preset) {
            DifficultyPreset.CUSTOM, DifficultyPreset.ADAPTIVE -> Unit
            else -> {
                p.putInt(KEY_SPEED, preset.speed)
                p.putInt(KEY_MAX_BUGS, preset.maxBugs)
                p.putInt(KEY_DURATION, preset.roundDuration)
            }
        }
        p.apply()
    }

    fun setSpeed(v: Int) = put(KEY_SPEED, v)
    fun setMaxBugs(v: Int) = put(KEY_MAX_BUGS, v)
    fun setBonusInterval(v: Int) = put(KEY_BONUS, v)
    fun setRoundDuration(v: Int) = put(KEY_DURATION, v)

    var adaptiveParams: AdaptiveParams
        get() {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val speed = try {
                p.getFloat(KEY_ADAPTIVE_SPEED, AdaptiveParams.DEFAULT_SPEED)
            } catch (_: ClassCastException) {
                p.getInt(KEY_ADAPTIVE_SPEED, AdaptiveParams.DEFAULT_SPEED.toInt()).toFloat()
            }
            return AdaptiveParams(
                speed = speed,
                maxBugs = try {
                    p.getInt(KEY_ADAPTIVE_MAX_BUGS, AdaptiveParams.DEFAULT_MAX_BUGS)
                } catch (_: ClassCastException) {
                    AdaptiveParams.DEFAULT_MAX_BUGS
                },
                bonusIntervalSec = try {
                    p.getInt(KEY_ADAPTIVE_BONUS, AdaptiveParams.DEFAULT_BONUS)
                } catch (_: ClassCastException) {
                    AdaptiveParams.DEFAULT_BONUS
                }
            ).clamped()
        }
        set(value) {
            val v = value.clamped()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putFloat(KEY_ADAPTIVE_SPEED, v.speed)
                .putInt(KEY_ADAPTIVE_MAX_BUGS, v.maxBugs)
                .putInt(KEY_ADAPTIVE_BONUS, v.bonusIntervalSec)
                .apply()
        }

    fun applyAdaptiveParams(params: AdaptiveParams) {
        val v = params.clamped()
        adaptiveParams = v
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        p.putInt(KEY_SPEED, v.speed.roundToInt().coerceIn(1, 5))
        p.putInt(KEY_MAX_BUGS, v.maxBugs)
        p.putInt(KEY_BONUS, v.bonusIntervalSec)
        p.apply()
    }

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
        const val KEY_ADAPTIVE_SPEED = "adaptive_speed"
        const val KEY_ADAPTIVE_MAX_BUGS = "adaptive_max_bugs"
        const val KEY_ADAPTIVE_BONUS = "adaptive_bonus"
        const val DEFAULT_PRESET = 1
        const val DEFAULT_SPEED = 2
        const val DEFAULT_MAX_BUGS = 5
        const val DEFAULT_BONUS = 15
        const val DEFAULT_DURATION = 3
    }
}