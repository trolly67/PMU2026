package com.example.beatles.domain

import kotlin.math.roundToInt

data class AdaptiveParams(
    val speed: Float = DEFAULT_SPEED,
    val maxBugs: Int = DEFAULT_MAX_BUGS,
    val bonusIntervalSec: Int = DEFAULT_BONUS
) {
    fun clamped(): AdaptiveParams = copy(
        speed = (kotlin.math.round(speed * 2f) / 2f).coerceIn(MIN_SPEED, MAX_SPEED),
        maxBugs = maxBugs.coerceIn(MIN_MAX_BUGS, MAX_MAX_BUGS),
        bonusIntervalSec = bonusIntervalSec.coerceIn(MIN_BONUS, MAX_BONUS)
    )

    fun speedDisplay(): String {
        val v = clamped().speed
        return if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()
    }

    fun directionArrows(previous: AdaptiveParams): Triple<String, String, String> {
        fun arrowFloat(new: Float, old: Float) = when {
            new > old + 0.01f -> "↑"
            new < old - 0.01f -> "↓"
            else -> "="
        }
        fun arrowInt(new: Int, old: Int) = when {
            new > old -> "↑"
            new < old -> "↓"
            else -> "="
        }
        return Triple(
            arrowFloat(speed, previous.speed),
            arrowInt(maxBugs, previous.maxBugs),
            arrowInt(bonusIntervalSec, previous.bonusIntervalSec)
        )
    }

    companion object {
        const val MIN_SPEED = 1f
        const val MAX_SPEED = 5f
        const val MIN_MAX_BUGS = 3
        const val MAX_MAX_BUGS = 20
        const val MIN_BONUS = 8
        const val MAX_BONUS = 30
        const val DEFAULT_SPEED = 2f
        const val DEFAULT_MAX_BUGS = 5
        const val DEFAULT_BONUS = 15

        val DEFAULT = AdaptiveParams()
    }
}