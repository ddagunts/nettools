package com.dima.nettools

import android.app.Application
import timber.log.Timber

class NetToolsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        AppContainer.init(this)
    }
}
