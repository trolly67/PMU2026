package com.example.beatles.data.repository

import com.example.beatles.data.local.GameSessionDao
import com.example.beatles.data.local.GameSessionEntity
import com.example.beatles.data.local.RecordRow
import kotlinx.coroutines.flow.Flow

class GameSessionRepository(private val dao: GameSessionDao) {
    suspend fun save(playerId: Long, score: Int, hits: Int, misses: Int, durationSec: Int, difficulty: Int) {
        if (playerId <= 0) return
        dao.insert(
            GameSessionEntity(
                playerId = playerId,
                score = score,
                hits = hits,
                misses = misses,
                durationSeconds = durationSec,
                difficulty = difficulty,
                finishedAtEpochMillis = System.currentTimeMillis()
            )
        )
    }
    fun observeAll(): Flow<List<RecordRow>> = dao.observeAllRecords()
    fun observeByDifficulty(d: Int): Flow<List<RecordRow>> = dao.observeRecordsByDifficulty(d)
}