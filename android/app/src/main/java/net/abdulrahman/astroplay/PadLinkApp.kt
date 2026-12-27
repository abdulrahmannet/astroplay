package net.abdulrahman.astroplay

import android.app.Application

class AstroPlayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Settings.init(this)
        LayoutStore.init(this)
    }

    companion object {
        lateinit var instance: AstroPlayApp
            private set
    }
}
