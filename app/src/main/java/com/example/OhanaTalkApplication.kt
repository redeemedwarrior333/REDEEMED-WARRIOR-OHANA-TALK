package com.example

import android.app.Application

class OhanaTalkApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
