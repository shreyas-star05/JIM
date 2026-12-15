package com.shreyas.jim

import android.app.Application
import com.shreyas.jim.core.Templates
import com.shreyas.jim.data.Store
import com.shreyas.jim.health.Health
import com.shreyas.jim.service.WorkoutService
import java.io.File

class JimApp : Application() {

    lateinit var store: Store
        private set
    lateinit var health: Health
        private set
    lateinit var controller: Controller
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(File(filesDir, "jim.json"))
        // First launch: the 5-day split on Mon-Fri, ready to train.
        store.update { Templates.firstRun(it) }
        health = Health(this)
        controller = Controller(this, store, health)
        WorkoutService.createChannels(this)
    }

    companion object {
        lateinit var instance: JimApp
            private set
    }
}
