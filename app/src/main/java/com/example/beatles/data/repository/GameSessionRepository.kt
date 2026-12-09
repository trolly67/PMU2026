package com.example.beatles.data.repository

import com.example.beatles.data.local.GameSessionDao
import com.example.beatles.data.local.GameSessionEntity
import com.example.beatles.data.local.RecordRow
import com.example.beatles.domain.AdaptiveDifficultyResolver
import com.example.beatles.domain.AdaptiveParams
import com.example.beatles.domain.RoundStats
import kotlinx.coroutines.flow.Flow

class GameSessionRepository(
    private val dao: GameSessionDao,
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

    suspend fun getRecentRoundStats(
        playerId: Long,
        limit: Int = 5
    ): List<RoundStats> {
        if (playerId <= 0) return emptyList()
        return dao.getRecentByPlayer(playerId, limit).map { it.toRoundStats() }
    }

    suspend fun resolveAdaptiveParams(
        playerId: Long,
        current: AdaptiveParams,
        limit: Int = 5
    ): AdaptiveParams {
        val rounds = getRecentRoundStats(playerId, limit)
        return AdaptiveDifficultyResolver.resolve(current, rounds)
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