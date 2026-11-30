package com.example.beatles.di

import com.example.beatles.data.local.AppDatabase
import com.example.beatles.data.local.GameSessionDao
import com.example.beatles.data.local.GoldRateDao
import com.example.beatles.data.local.PlayerDao
import com.example.beatles.data.remote.CbrClient
import com.example.beatles.data.remote.CbrMetalsApi
import com.example.beatles.data.repository.GameSessionRepository
import com.example.beatles.data.repository.GameSettingsRepository
import com.example.beatles.data.repository.GoldRateRepository
import com.example.beatles.data.repository.PlayerRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val appModule = module {
    single { AppDatabase.get(androidContext()) }
    single<PlayerDao> { get<AppDatabase>().playerDao() }
    single<GameSessionDao> { get<AppDatabase>().gameSessionDao() }
    single<GoldRateDao> { get<AppDatabase>().goldRateDao() }
    single<CbrMetalsApi> { CbrClient.api }

    single { GoldRateRepository(api = get(), dao = get()) }
    single { PlayerRepository(dao = get()) }
    single { GameSessionRepository(dao = get()) }
    single { GameSettingsRepository(context = androidContext()) }
}