package com.example.beatles.data.repository

import com.example.beatles.data.local.PlayerDao
import com.example.beatles.data.local.PlayerEntity

class PlayerRepository(private val dao: PlayerDao) {
    suspend fun findByName(name: String) = dao.findByName(name)
    suspend fun getById(id: Long) = dao.getById(id)
    suspend fun insert(player: PlayerEntity): Long = dao.insert(player)

    suspend fun findOrInsert(player: PlayerEntity): Long {
        val id = dao.insert(player)
        return if (id > 0) id else dao.findByName(player.name)?.id ?: -1L
    }
}