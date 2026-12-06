package com.example.beatles.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.beatles.data.repository.GameSessionRepository
import com.example.beatles.data.repository.GameSettingsRepository
import com.example.beatles.data.repository.GoldRateRepository
import com.example.beatles.domain.AdaptiveDifficultyLevel
import com.example.beatles.domain.AdaptiveDifficultyParams
import com.example.beatles.domain.Bonus
import com.example.beatles.domain.Bug
import com.example.beatles.domain.DifficultyPreset
import com.example.beatles.domain.EngineConfig
import com.example.beatles.domain.GameEngine
import com.example.beatles.domain.GameUiState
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

    private val _adaptiveLevel = MutableStateFlow(settingsRepo.adaptiveLevel)
    val adaptiveLevel: StateFlow<AdaptiveDifficultyLevel> = _adaptiveLevel.asStateFlow()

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
    private var roundAdaptiveLevel: AdaptiveDifficultyLevel = _adaptiveLevel.value
    private var roundSpeed: Int = AdaptiveDifficultyParams.speed(roundAdaptiveLevel)
    private var roundMaxBugs: Int = AdaptiveDifficultyParams.maxBugs(roundAdaptiveLevel)
    private var roundBonusIntervalSec: Int =
        AdaptiveDifficultyParams.bonusIntervalSec(roundAdaptiveLevel)

    init {
        viewModelScope.launch {
            goldRepo.observeRate().collect { goldPrice = it?.priceRubPerGram }
        }
        viewModelScope.launch {
            refreshAdaptiveLevel(useStoredBaseline = true)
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
        roundAdaptiveLevel = _adaptiveLevel.value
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
        _state.value = GameUiState.Playing(0, 0, 0, (durationMs / 1000).toInt())
        _bugs.value = next.snapshotBugs()
        _bonus.value = null
    }

    private fun applyRoundParams(settings: SettingsSnapshot) {
        val preset = DifficultyPreset.fromIndex(settings.presetIndex)
        when (preset) {
            DifficultyPreset.CUSTOM -> {
                roundSpeed = settings.speed.coerceIn(1, 5)
                roundMaxBugs = settings.maxBugs.coerceIn(3, 20)
                roundBonusIntervalSec = settings.bonusIntervalSec.coerceIn(8, 30)
            }
            DifficultyPreset.ADAPTIVE -> {
                roundSpeed = AdaptiveDifficultyParams.speed(roundAdaptiveLevel)
                roundMaxBugs = AdaptiveDifficultyParams.maxBugs(roundAdaptiveLevel)
                roundBonusIntervalSec = AdaptiveDifficultyParams.bonusIntervalSec(roundAdaptiveLevel)
            }
            else -> {
                roundSpeed = preset.speed.coerceIn(1, 5)
                roundMaxBugs = preset.maxBugs.coerceIn(3, 20)
                roundBonusIntervalSec = settings.bonusIntervalSec.coerceIn(8, 30)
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
        val presetIndex = settingsRepo.snapshot().presetIndex
        val difficultyToStore = if (presetIndex == DifficultyPreset.ADAPTIVE.ordinal) {
            roundAdaptiveLevel.presetIndex
        } else {
            presetIndex
        }
        val settings = settingsRepo.snapshot().copy(
            speed = roundSpeed,
            maxBugs = roundMaxBugs,
            bonusIntervalSec = roundBonusIntervalSec,
            presetIndex = difficultyToStore
        )
        val saveJob = sessionRepo.enqueueSave(
            playerId, storedScore, hits, misses, durationSec, settings
        )
        _state.value = GameUiState.GameOver(storedScore, hits, misses, accuracy)
        adaptiveRefreshJob = viewModelScope.launch {
            try {
                saveJob.join()
                refreshAdaptiveLevel(useStoredBaseline = false)
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun refreshAdaptiveLevel(useStoredBaseline: Boolean) {
        if (playerId <= 0) {
            val fallback = settingsRepo.adaptiveLevel
            _adaptiveLevel.value = fallback
            return
        }
        val performance = sessionRepo.getPlayerPerformance(playerId)
        if (performance.roundsAnalyzed == 0) {
            val fallback = settingsRepo.adaptiveLevel
            _adaptiveLevel.value = fallback
            return
        }
        val current = if (useStoredBaseline) null else _adaptiveLevel.value
        val next = sessionRepo.resolveAdaptiveDifficulty(playerId, current)
        _adaptiveLevel.value = next
        val settings = settingsRepo.snapshot()
        if (settings.presetIndex == DifficultyPreset.ADAPTIVE.ordinal) {
            settingsRepo.applyAdaptiveLevel(next)
        } else {
            settingsRepo.adaptiveLevel = next
        }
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