package com.example.beatles.di

import androidx.room.Room
import com.example.beatles.data.local.AppDatabase
import com.example.beatles.data.local.GameSessionDao
import com.example.beatles.data.local.GoldRateDao
import com.example.beatles.data.local.PlayerDao
import com.example.beatles.data.remote.CbrClient
import com.example.beatles.data.remote.CbrMetalsApi
import com.example.beatles.data.repository.*
import com.example.beatles.sync.GoldRateSyncWorker
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val appModule = module {
    single {
        Room.databaseBuilder(androidContext(), AppDatabase::class.java, "beatles.db")
            .fallbackToDestructiveMigration()
            .build()
    }
    single<PlayerDao> { get<AppDatabase>().playerDao() }
    single<GameSessionDao> { get<AppDatabase>().gameSessionDao() }
    single<GoldRateDao> { get<AppDatabase>().goldRateDao() }
    single<CbrMetalsApi> { CbrClient.api }

    single { GoldRateRepository(api = get(), dao = get()) }
    single { PlayerRepository(dao = get()) }
    single { GameSessionRepository(dao = get()) }
    single { GameSettingsRepository(context = androidContext()) }
}