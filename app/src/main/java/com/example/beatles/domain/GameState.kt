package com.example.beatles.domain

sealed interface GameUiState {
    data object Loading : GameUiState
    data class Playing(
        val score: Int,
        val hits: Int,
        val misses: Int,
        val timeLeftSec: Int
    ) : GameUiState
    data class GameOver(
        val score: Int,
        val hits: Int,
        val misses: Int,
        val accuracy: Int
    ) : GameUiState
    data class Error(val message: String) : GameUiState
}