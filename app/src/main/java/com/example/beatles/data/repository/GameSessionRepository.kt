package com.example.beatles.data.repository

import com.example.beatles.data.local.GameSessionDao
import com.example.beatles.data.local.GameSessionEntity
import com.example.beatles.data.local.RecordRow
import com.example.beatles.domain.AdaptiveDifficultyLevel
import com.example.beatles.domain.AdaptiveDifficultyResolver
import com.example.beatles.domain.GameStatsCollector
import com.example.beatles.domain.PlayerPerformanceStats
import com.example.beatles.domain.RoundStats
import com.example.beatles.domain.SettingsSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class GameSessionRepository(
    private val dao: GameSessionDao,
    private val saveScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    suspend fun save(playerId: Long, round: RoundStats) {
        if (playerId <= 0) return
        dao.insert(
            GameSessionEntity(
                playerId = playerId,
                score = round.score,
                hits = round.hits,
                misses = round.misses,
                durationSeconds = round.durationSeconds,
                difficulty = round.difficultyPreset,
                speed = round.speed,
                maxBugs = round.maxBugs,
                bonusIntervalSec = round.bonusIntervalSec,
                finishedAtEpochMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveRound(
        playerId: Long,
        score: Int,
        hits: Int,
        misses: Int,
        durationSec: Int,
        settings: SettingsSnapshot
    ) {
        val round = GameStatsCollector.createRoundStats(
            score = score,
            hits = hits,
            misses = misses,
            durationSeconds = durationSec,
            settings = settings
        )
        save(playerId, round)
    }

    fun enqueueSave(
        playerId: Long,
        score: Int,
        hits: Int,
        misses: Int,
        durationSec: Int,
        settings: SettingsSnapshot
    ): Job = saveScope.launch {
        saveRound(playerId, score, hits, misses, durationSec, settings)
    }

    suspend fun getRecentRoundStats(
        playerId: Long,
        limit: Int = GameStatsCollector.DEFAULT_WINDOW
    ): List<RoundStats> {
        if (playerId <= 0) return emptyList()
        return dao.getRecentByPlayer(playerId, limit).map { it.toRoundStats() }
    }

    suspend fun getPlayerPerformance(
        playerId: Long,
        limit: Int = GameStatsCollector.DEFAULT_WINDOW
    ): PlayerPerformanceStats {
        return GameStatsCollector.aggregate(getRecentRoundStats(playerId, limit), limit)
    }

    suspend fun resolveAdaptiveDifficulty(
        playerId: Long,
        currentLevel: AdaptiveDifficultyLevel? = null,
        limit: Int = GameStatsCollector.DEFAULT_WINDOW
    ): AdaptiveDifficultyLevel {
        val rounds = getRecentRoundStats(playerId, limit)
        val stats = GameStatsCollector.aggregate(rounds, limit)
        val baseline = currentLevel ?: AdaptiveDifficultyLevel.fromPresetIndex(
            rounds.firstOrNull()?.difficultyPreset ?: AdaptiveDifficultyLevel.NORMAL.presetIndex
        )
        return AdaptiveDifficultyResolver.resolve(stats, baseline)
    }

    fun observeAll(): Flow<List<RecordRow>> = dao.observeAllRecords()
    fun observeByDifficulty(d: Int): Flow<List<RecordRow>> = dao.observeRecordsByDifficulty(d)

    private fun GameSessionEntity.toRoundStats() = RoundStats(
        score = score,
        hits = hits,
        misses = misses,
        durationSeconds = durationSeconds,
        speed = speed,
        maxBugs = maxBugs,
        bonusIntervalSec = bonusIntervalSec,
        difficultyPreset = difficulty
    )
}
