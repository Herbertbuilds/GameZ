package dev.herbert.gamez

import android.app.Application

class GameZApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BoostEngine.init(this)
    }
}
