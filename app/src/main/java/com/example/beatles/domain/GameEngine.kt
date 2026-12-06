package com.example.beatles.domain

import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class EngineConfig(
    val baseSpeed: Float,
    val maxBugs: Int,
    val bonusIntervalMs: Long
)

data class EngineTick(
    val score: Int,
    val hits: Int,
    val misses: Int,
    val timeLeftMs: Long,
    val isTiltModeActive: Boolean
)

class GameEngine(
    private val config: EngineConfig,
    private val random: Random = Random.Default
) {
    private val bugs = mutableListOf<Bug>()
    var bonus: Bonus? = null
        private set

    var score: Int = 0
        private set
    var hits: Int = 0
        private set
    var misses: Int = 0
        private set

    var timeLeftMs: Long = 0L
        private set

    private var bonusTimerMs = 0L
    private var bonusElapsedMs = 0L
    private var goldenBugTimerMs = 0L

    var isTiltModeActive: Boolean = false
        private set
    private var tiltModeRemainingMs = 0L
    private var tiltX = 0f
    private var tiltY = 0f

    fun start(timeLeftMs: Long, score: Int = 0, hits: Int = 0, misses: Int = 0) {
        this.timeLeftMs = timeLeftMs
        this.score = score.coerceAtLeast(0)
        this.hits = hits
        this.misses = misses
        bugs.clear()
        repeat(config.maxBugs) { spawnBug() }
    }

    fun setTilt(x: Float, y: Float) {
        tiltX = x
        tiltY = y
    }

    fun activateTiltMode() {
        isTiltModeActive = true
        tiltModeRemainingMs = TILT_DURATION_MS
    }

    fun tick(dtSec: Float): EngineTick {
        timeLeftMs = (timeLeftMs - (dtSec * 1000).toLong()).coerceAtLeast(0L)

        if (isTiltModeActive) {
            tiltModeRemainingMs -= (dtSec * 1000).toLong()
            if (tiltModeRemainingMs <= 0L) {
                isTiltModeActive = false
                tiltModeRemainingMs = 0L
                resetBugSpeeds()
            }
        }

        moveBugs(dtSec)
        tickBonus(dtSec)
        tickGoldenBug(dtSec)

        return EngineTick(score, hits, misses, timeLeftMs, isTiltModeActive)
    }

    private fun resetBugSpeeds() {
        for (bug in bugs) {
            val baseSpeed = config.baseSpeed * bug.type.speedMultiplier
            val angle = Math.atan2(bug.vy.toDouble(), bug.vx.toDouble())
            bug.vx = cos(angle).toFloat() * baseSpeed
            bug.vy = sin(angle).toFloat() * baseSpeed
        }
    }

    fun onTouch(logicalX: Float, logicalY: Float, goldPrice: () -> java.math.BigDecimal?): Boolean {
        val b = bonus
        if (b != null &&
            logicalX in b.x..(b.x + b.size) &&
            logicalY in b.y..(b.y + b.size)
        ) {
            bonus = null
            bonusElapsedMs = 0L
            addScore(BONUS_SCORE)
            return true
        }

        val hitBug = bugs.findLast {
            logicalX in it.x..(it.x + it.size) &&
                    logicalY in it.y..(it.y + it.size)
        }
        if (hitBug != null) {
            bugs.remove(hitBug)
            val gained = if (hitBug.isGolden) {
                goldenBugTimerMs = 0L
                goldScore(goldPrice())
            } else hitBug.scoreValue
            addScore(gained)
            hits++
            if (bugs.size < config.maxBugs) spawnBug()
        } else {
            addScore(-MISS_PENALTY)
            misses++
        }
        return false
    }

    private fun addScore(delta: Int) {
        score = (score + delta).coerceAtLeast(0)
    }

    fun snapshotBugs(): List<Bug> = bugs.toList()

    private fun moveBugs(dt: Float) {
        for (bug in bugs) {
            if (isTiltModeActive) {
                bug.vx -= tiltX * TILT_ACCEL * dt
                bug.vy += tiltY * TILT_ACCEL * dt

                val maxSpeed = config.baseSpeed * bug.type.speedMultiplier * TILT_MAX_MULT
                val speed = hypot(bug.vx, bug.vy)
                if (speed > maxSpeed) {
                    bug.vx = bug.vx / speed * maxSpeed
                    bug.vy = bug.vy / speed * maxSpeed
                }
            }

            bug.x += bug.vx * dt
            bug.y += bug.vy * dt

            if (bug.x < 0f) { bug.x = 0f; bug.vx = -bug.vx }
            if (bug.x + bug.size > 1f) { bug.x = 1f - bug.size; bug.vx = -bug.vx }
            if (bug.y < 0f) { bug.y = 0f; bug.vy = -bug.vy }
            if (bug.y + bug.size > 1f) { bug.y = 1f - bug.size; bug.vy = -bug.vy }
        }
    }

    private fun tickBonus(dtSec: Float) {
        val b = bonus
        if (b == null) {
            bonusTimerMs += (dtSec * 1000).toLong()
            if (bonusTimerMs >= config.bonusIntervalMs) {
                bonusTimerMs = 0L
                bonus = Bonus(
                    x = random.nextFloat() * 0.85f,
                    y = random.nextFloat() * 0.85f,
                    size = BONUS_SIZE
                )
            }
        } else {
            bonusElapsedMs += (dtSec * 1000).toLong()
            if (bonusElapsedMs >= BONUS_LIFETIME_MS) {
                bonus = null
                bonusElapsedMs = 0L
            }
        }
    }

    private fun tickGoldenBug(dtSec: Float) {
        if (bugs.any { it.isGolden }) return
        goldenBugTimerMs += (dtSec * 1000).toLong()
        if (goldenBugTimerMs >= GOLDEN_BUG_INTERVAL_MS) {
            goldenBugTimerMs = 0L
            spawnGoldenBug()
        }
    }

    private fun spawnBug() {
        val type = pickBugType()
        val speed = config.baseSpeed * type.speedMultiplier
        val angle = random.nextFloat() * 2f * Math.PI.toFloat()
        bugs += Bug(
            type = type,
            x = random.nextFloat() * 0.9f,
            y = random.nextFloat() * 0.9f,
            vx = Math.cos(angle.toDouble()).toFloat() * speed,
            vy = Math.sin(angle.toDouble()).toFloat() * speed,
            baseSize = 0.08f
        )
    }

    private fun spawnGoldenBug() {
        val speed = config.baseSpeed * 1.2f
        val angle = random.nextFloat() * 2f * Math.PI.toFloat()
        bugs += Bug(
            type = BugType.NORMAL,
            x = random.nextFloat() * 0.85f,
            y = random.nextFloat() * 0.85f,
            vx = Math.cos(angle.toDouble()).toFloat() * speed,
            vy = Math.sin(angle.toDouble()).toFloat() * speed,
            baseSize = GOLDEN_BUG_SIZE,
            isGolden = true
        )
    }

    private fun pickBugType(): BugType {
        val total = BugType.values().sumOf { it.spawnWeight }
        var r = random.nextInt(total)
        for (t in BugType.values()) {
            r -= t.spawnWeight
            if (r < 0) return t
        }
        return BugType.NORMAL
    }

    private companion object {
        private const val BONUS_LIFETIME_MS = 5_000L
        private const val BONUS_SIZE = 0.12f
        private const val BONUS_SCORE = 100
        private const val MISS_PENALTY = 5
        private const val GOLDEN_BUG_INTERVAL_MS = 20_000L
        private const val GOLDEN_BUG_SIZE = 0.10f

        private const val TILT_DURATION_MS = 10_000L
        private const val TILT_ACCEL = 1.5f
        private const val TILT_MAX_MULT = 3f
    }
}