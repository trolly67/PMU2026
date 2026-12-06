package com.example.beatles.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameSessionDao {
    @Insert
    suspend fun insert(session: GameSessionEntity): Long

    @Query(
        "SELECT * FROM game_sessions WHERE playerId = :playerId " +
                "ORDER BY finishedAtEpochMillis DESC LIMIT :limit"
    )
    suspend fun getRecentByPlayer(playerId: Long, limit: Int): List<GameSessionEntity>

    @Query(
        "SELECT p.name AS playerName, gs.score, gs.difficulty, " +
                "gs.hits, gs.misses " +
                "FROM game_sessions gs JOIN players p ON gs.playerId = p.id " +
                "ORDER BY gs.score DESC, gs.difficulty DESC, gs.finishedAtEpochMillis DESC"
    )
    fun observeAllRecords(): Flow<List<RecordRow>>

    @Query(
        "SELECT p.name AS playerName, gs.score, gs.difficulty, " +
                "gs.hits, gs.misses " +
                "FROM game_sessions gs JOIN players p ON gs.playerId = p.id " +
                "WHERE gs.difficulty = :difficulty " +
                "ORDER BY gs.score DESC, gs.finishedAtEpochMillis DESC"
    )
    fun observeRecordsByDifficulty(difficulty: Int): Flow<List<RecordRow>>
}