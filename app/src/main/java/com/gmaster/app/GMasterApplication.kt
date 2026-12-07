package com.gmaster.app

import android.app.Application
import com.gmaster.app.di.AppContainer

class GMasterApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
