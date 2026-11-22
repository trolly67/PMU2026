package com.example.beatles.di

import com.example.beatles.ui.game.GameViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { params ->
        GameViewModel(
            savedState = get(),
            playerRepo = get(),
            settingsRepo = get(),
            sessionRepo = get(),
            goldRepo = get(),
            playerId = params.get()
        )
    }
}