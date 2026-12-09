package com.example.beatles.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.beatles.data.repository.GameSessionRepository
import com.example.beatles.data.repository.GameSettingsRepository
import com.example.beatles.data.repository.GoldRateRepository
import com.example.beatles.domain.AdaptiveDifficultyResolver
import com.example.beatles.domain.AdaptiveParams
import com.example.beatles.domain.Bonus
import com.example.beatles.domain.Bug
import com.example.beatles.domain.DifficultyPreset
import com.example.beatles.domain.EngineConfig
import com.example.beatles.domain.GameEngine
import com.example.beatles.domain.GameUiState
import com.example.beatles.domain.RoundStats
import com.example.beatles.domain.SettingsSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import kotlin.math.roundToInt

data class AdaptiveFeedback(
    val accuracyPercent: Int,
    val scorePerMin: Int,
    val weightedScorePerMin: Int,
    val speedText: String,
    val maxBugs: Int,
    val bonusIntervalSec: Int,
    val speedArrow: String,
    val bugsArrow: String,
    val bonusArrow: String
)

class GameViewModel(
    private val settingsRepo: GameSettingsRepository,
    private val sessionRepo: GameSessionRepository,
    private val goldRepo: GoldRateRepository,
    private val playerId: Long
) : ViewModel() {

    private val _state = MutableStateFlow<GameUiState>(GameUiState.Playing(0, 0, 0, 0))
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _bugs = MutableStateFlow<List<Bug>>(emptyList())
    val bugs: StateFlow<List<Bug>> = _bugs.asStateFlow()

    private val _bonus = MutableStateFlow<Bonus?>(null)
    val bonus: StateFlow<Bonus?> = _bonus.asStateFlow()

    private val _adaptiveParams = MutableStateFlow(settingsRepo.adaptiveParams)
    val adaptiveParams: StateFlow<AdaptiveParams> = _adaptiveParams.asStateFlow()

    private val _adaptiveFeedback = MutableStateFlow<AdaptiveFeedback?>(null)
    val adaptiveFeedback: StateFlow<AdaptiveFeedback?> = _adaptiveFeedback.asStateFlow()

    private val _bonusActivated = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val _bonusEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val bonusActivated: SharedFlow<Unit> = _bonusActivated.asSharedFlow()
    val bonusEnded: SharedFlow<Unit> = _bonusEnded.asSharedFlow()

    private var engine: GameEngine? = null
    private var tickJob: Job? = null
    private var adaptiveRefreshJob: Job? = null
    private var wasTiltActive = false
    private var goldPrice: BigDecimal? = null
    private var roundStartMs = 0L
    private var sessionSaved = false
    private var roundSpeed: Float = _adaptiveParams.value.speed
    private var roundMaxBugs: Int = _adaptiveParams.value.maxBugs
    private var roundBonusIntervalSec: Int = _adaptiveParams.value.bonusIntervalSec
    private var roundDifficultyIndex: Int = 0
    private var lastRoundAccuracy = 0
    private var lastRoundScorePerMin = 0f
    private var lastRoundWeighted = 0f

    init {
        viewModelScope.launch {
            goldRepo.observeRate().collect { goldPrice = it?.priceRubPerGram }
        }
        viewModelScope.launch {
            _adaptiveParams.value = settingsRepo.adaptiveParams
            startRound()
            startTicking()
        }
    }

    fun onScreenVisible() {
        if (_state.value is GameUiState.GameOver) return
        startTicking()
        if (engine?.isTiltModeActive == true) {
            _bonusActivated.tryEmit(Unit)
        }
    }

    fun onScreenHidden() {
        tickJob?.cancel()
    }

    fun onTiltChanged(x: Float, y: Float) {
        engine?.setTilt(x, y)
    }

    fun onTouch(logicalX: Float, logicalY: Float) {
        val e = engine ?: return
        if (_state.value is GameUiState.GameOver) return

        val activated = e.onTouch(logicalX, logicalY) { goldPrice }
        if (activated) {
            e.activateTiltMode()
            wasTiltActive = true
            _bonusActivated.tryEmit(Unit)
        }

        _bugs.value = e.snapshotBugs()
        _bonus.value = e.bonus
        publishPlaying(e)
    }

    fun restart() {
        tickJob?.cancel()
        stopTiltSound()
        viewModelScope.launch {
            try {
                adaptiveRefreshJob?.join()
            } catch (_: Exception) {
            }
            startRound()
            startTicking()
        }
    }

    private fun startRound() {
        val settings = settingsRepo.snapshot()
        applyRoundParams(settings)
        val durationMs = settings.roundDurationMin * 60_000L
        val next = GameEngine(
            EngineConfig(
                baseSpeed = 0.05f * roundSpeed,
                maxBugs = roundMaxBugs,
                bonusIntervalMs = roundBonusIntervalSec * 1000L
            )
        )
        next.start(durationMs)
        engine = next
        roundStartMs = System.currentTimeMillis()
        sessionSaved = false
        wasTiltActive = false
        _adaptiveFeedback.value = null
        _state.value = GameUiState.Playing(0, 0, 0, (durationMs / 1000).toInt())
        _bugs.value = next.snapshotBugs()
        _bonus.value = null
    }

    private fun applyRoundParams(settings: SettingsSnapshot) {
        val preset = DifficultyPreset.fromIndex(settings.presetIndex)
        when (preset) {
            DifficultyPreset.CUSTOM -> {
                roundSpeed = settings.speed.toFloat().coerceIn(1f, 5f)
                roundMaxBugs = settings.maxBugs.coerceIn(3, 20)
                roundBonusIntervalSec = settings.bonusIntervalSec.coerceIn(8, 30)
                roundDifficultyIndex = DifficultyPreset.CUSTOM.ordinal
            }
            DifficultyPreset.ADAPTIVE -> {
                val p = settingsRepo.adaptiveParams
                roundSpeed = p.speed
                roundMaxBugs = p.maxBugs
                roundBonusIntervalSec = p.bonusIntervalSec
                roundDifficultyIndex = DifficultyPreset.ADAPTIVE.ordinal
            }
            else -> {
                roundSpeed = preset.speed.toFloat().coerceIn(1f, 5f)
                roundMaxBugs = preset.maxBugs.coerceIn(3, 20)
                roundBonusIntervalSec = settings.bonusIntervalSec.coerceIn(8, 30)
                roundDifficultyIndex = preset.ordinal
            }
        }
    }

    private fun startTicking() {
        if (_state.value is GameUiState.GameOver) return
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            var last = System.nanoTime()
            var lastSec = -1
            while (true) {
                delay(FRAME_MS)
                val now = System.nanoTime()
                val dt = ((now - last) / 1_000_000_000f).coerceAtMost(MAX_DT)
                last = now
                val e = engine ?: break
                if (_state.value is GameUiState.GameOver) break

                val t = e.tick(dt)
                if (wasTiltActive && !t.isTiltModeActive) {
                    _bonusEnded.tryEmit(Unit)
                }
                wasTiltActive = t.isTiltModeActive

                _bugs.value = e.snapshotBugs()
                _bonus.value = e.bonus

                if (t.timeLeftMs <= 0L) {
                    stopTiltSound()
                    finishGame(t.score, t.hits, t.misses)
                    break
                }

                val sec = (t.timeLeftMs / 1000).toInt()
                val current = _state.value
                if (sec != lastSec || current !is GameUiState.Playing ||
                    current.score != t.score || current.hits != t.hits || current.misses != t.misses
                ) {
                    lastSec = sec
                    _state.value = GameUiState.Playing(t.score, t.hits, t.misses, sec)
                }
            }
        }
    }

    private fun publishPlaying(e: GameEngine) {
        val current = _state.value as? GameUiState.Playing ?: return
        _state.value = current.copy(score = e.score, hits = e.hits, misses = e.misses)
    }

    private fun finishGame(score: Int, hits: Int, misses: Int) {
        if (sessionSaved) return
        sessionSaved = true
        tickJob?.cancel()
        val total = hits + misses
        val accuracy = if (total > 0) hits * 100 / total else 0
        val storedScore = score.coerceAtLeast(0)
        val durationSec = ((System.currentTimeMillis() - roundStartMs) / 1000).toInt().coerceAtLeast(0)

        lastRoundAccuracy = accuracy
        lastRoundScorePerMin = if (durationSec > 0) storedScore * 60f / durationSec else 0f
        val tempRound = RoundStats(
            score = storedScore,
            hits = hits,
            misses = misses,
            durationSeconds = durationSec,
            speed = roundSpeed,
            maxBugs = roundMaxBugs,
            bonusIntervalSec = roundBonusIntervalSec,
            difficultyPreset = roundDifficultyIndex
        )
        lastRoundWeighted = AdaptiveDifficultyResolver.weightedScorePerMinute(tempRound)

        _state.value = GameUiState.GameOver(storedScore, hits, misses, accuracy)

        adaptiveRefreshJob = viewModelScope.launch {
            try {
                sessionRepo.save(playerId, tempRound)
                refreshAdaptiveParamsAndFeedback()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun refreshAdaptiveParamsAndFeedback() {
        if (playerId <= 0 ||
            settingsRepo.snapshot().presetIndex != DifficultyPreset.ADAPTIVE.ordinal
        ) {
            _adaptiveFeedback.value = null
            return
        }
        val before = settingsRepo.adaptiveParams
        val next = sessionRepo.resolveAdaptiveParams(playerId, before)
        _adaptiveParams.value = next
        settingsRepo.applyAdaptiveParams(next)
        val arrows = next.directionArrows(before)
        _adaptiveFeedback.value = AdaptiveFeedback(
            accuracyPercent = lastRoundAccuracy,
            scorePerMin = lastRoundScorePerMin.toInt(),
            weightedScorePerMin = lastRoundWeighted.toInt(),
            speedText = next.speedDisplay(),
            maxBugs = next.maxBugs,
            bonusIntervalSec = next.bonusIntervalSec,
            speedArrow = arrows.first,
            bugsArrow = arrows.second,
            bonusArrow = arrows.third
        )
    }

    private fun stopTiltSound() {
        if (!wasTiltActive) return
        wasTiltActive = false
        _bonusEnded.tryEmit(Unit)
    }

    override fun onCleared() {
        tickJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val FRAME_MS = 16L
        const val MAX_DT = 0.05f
    }
}