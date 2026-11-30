package com.example.beatles

import android.app.Application
import com.example.beatles.sync.GoldRateSyncWorker
import com.example.beatles.di.appModule
import com.example.beatles.di.viewModelModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class BeatlesApp : Application() {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@BeatlesApp)
            modules(listOf(appModule, viewModelModule))
        }

        GoldRateSyncWorker.schedulePeriodic(this)
        GoldRateSyncWorker.syncNow(this)
    }
}