package com.pluskey.app

import android.app.Application
import com.pluskey.app.action.ActionExecutor
import com.pluskey.app.data.ConfigRepository

class PlusKeyApplication : Application() {

    lateinit var configRepository: ConfigRepository
        private set

    lateinit var actionExecutor: ActionExecutor
        private set

    override fun onCreate() {
        super.onCreate()
        configRepository = ConfigRepository(this)
        actionExecutor = ActionExecutor(this)
    }
}
