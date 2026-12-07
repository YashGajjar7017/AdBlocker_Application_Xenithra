package com.prismshield.adblocker

import android.app.Application
import com.prismshield.adblocker.data.PreferencesRepository

class PrismShieldApp : Application() {
    lateinit var repository: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = PreferencesRepository(this)
    }

    companion object {
        @Volatile
        lateinit var instance: PrismShieldApp
            private set
    }
}
