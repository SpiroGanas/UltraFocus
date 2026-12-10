package com.spiroganas.whattoignore

import android.app.Application
import androidx.work.Configuration

class WhatToIgnoreApp :
    Application(),
    Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
