package com.example.beatles.ui.game

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.beatles.data.repository.GameSessionRepository
import com.example.beatles.data.repository.GameSettingsRepository
import com.example.beatles.data.repository.GoldRateRepository
import com.example.beatles.data.repository.PlayerRepository
import com.example.beatles.domain.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal

class GameViewModel(
    private val savedState: SavedStateHandle,
    private val playerRepo: PlayerRepository,
    private val settingsRepo: GameSettingsRepository,
    private val sessionRepo: GameSessionRepository,
    private val goldRepo: GoldRateRepository,
    private val playerId: Long
) : ViewModel() {

    private val _state = MutableStateFlow<GameUiState>(GameUiState.Loading)
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _bugs = MutableStateFlow<List<Bug>>(emptyList())
    val bugs: StateFlow<List<Bug>> = _bugs.asStateFlow()

    private val _bonus = MutableStateFlow<Bonus?>(null)
    val bonus: StateFlow<Bonus?> = _bonus.asStateFlow()

    private val _bonusActivated = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val _bonusEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val bonusEnded: SharedFlow<Unit> = _bonusEnded.asSharedFlow()

    private var wasTiltActive = false
    val bonusActivated: SharedFlow<Unit> = _bonusActivated.asSharedFlow()

    private var engine: GameEngine? = null
    private var tickJob: Job? = null
    private var scoreJob: Job? = null
    private var goldPrice: BigDecimal? = null
    private var roundStartMs: Long = 0L

    init {
        restoreOrStart()
    }

    private fun restoreOrStart() {
        val settings = settingsRepo.snapshot()
        val cfg = EngineConfig(
            baseSpeed = 0.05f * settings.speed,
            maxBugs = settings.maxBugs,
            bonusIntervalMs = settings.bonusIntervalSec * 1000L
        )
        engine = GameEngine(cfg)

        val savedTime = savedState.get<Long>(KEY_TIME_LEFT) ?: (settings.roundDurationMin * 60_000L)
        val savedScore = savedState.get<Int>(KEY_SCORE) ?: 0
        val savedHits = savedState.get<Int>(KEY_HITS) ?: 0
        val savedMisses = savedState.get<Int>(KEY_MISSES) ?: 0
        roundStartMs = savedState.get<Long>(KEY_ROUND_START) ?: System.currentTimeMillis()

        engine!!.start(savedTime, savedScore, savedHits, savedMisses)
        savedState[KEY_PLAYER_ID] = playerId

        _state.value = GameUiState.Playing(savedScore, savedHits, savedMisses, (savedTime / 1000).toInt())
        observeGold()
        startTicking()
    }

    private fun observeGold() {
        scoreJob = viewModelScope.launch {
            goldRepo.observeRate().collect { goldPrice = it?.priceRubPerGram }
        }
    }

    private fun startTicking() {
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
                    endBonusEffect()
                }
                wasTiltActive = t.isTiltModeActive

                _bugs.value = e.snapshotBugs()
                _bonus.value = e.bonus

                savedState[KEY_TIME_LEFT] = t.timeLeftMs
                savedState[KEY_SCORE] = t.score
                savedState[KEY_HITS] = t.hits
                savedState[KEY_MISSES] = t.misses

                if (t.timeLeftMs <= 0L) {
                    endBonusEffect()
                    finishGame(t.score, t.hits, t.misses)
                } else {
                    val sec = (t.timeLeftMs / 1000).toInt()
                    val current = _state.value
                    if (sec != lastSec || current !is GameUiState.Playing ||
                        current.score != t.score || current.hits != t.hits || current.misses != t.misses) {
                        lastSec = sec
                        _state.value = GameUiState.Playing(t.score, t.hits, t.misses, sec)
                    }
                }
            }
        }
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
            viewModelScope.launch { _bonusActivated.emit(Unit) }
        }

        _bugs.value = e.snapshotBugs()
        _bonus.value = e.bonus
    }

    private fun finishGame(score: Int, hits: Int, misses: Int) {
        tickJob?.cancel()
        val total = hits + misses
        val accuracy = if (total > 0) hits * 100 / total else 0
        _state.value = GameUiState.GameOver(score, hits, misses, accuracy)

        val durationSec = ((System.currentTimeMillis() - roundStartMs) / 1000).toInt()
        val difficulty = settingsRepo.snapshot().presetIndex
        viewModelScope.launch {
            sessionRepo.save(playerId, score, hits, misses, durationSec, difficulty)
        }
    }

    private fun endBonusEffect() {
        if (!wasTiltActive) return
        wasTiltActive = false
        _bonusEnded.tryEmit(Unit)
    }

    fun restart() {
        endBonusEffect()
        savedState[KEY_SCORE] = 0
        savedState[KEY_HITS] = 0
        savedState[KEY_MISSES] = 0
        savedState[KEY_TIME_LEFT] = 0L
        savedState[KEY_ROUND_START] = System.currentTimeMillis()
        restoreOrStart()
    }

    override fun onCleared() {
        scoreJob?.cancel()
        tickJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val KEY_SCORE = "score"
        const val KEY_HITS = "hits"
        const val KEY_MISSES = "misses"
        const val KEY_TIME_LEFT = "time_left"
        const val KEY_PLAYER_ID = "player_id"
        const val KEY_ROUND_START = "round_start"
        private const val FRAME_MS = 16L
        private const val MAX_DT = 0.05f
    }
}