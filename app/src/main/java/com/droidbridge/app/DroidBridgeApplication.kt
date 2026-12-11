package com.droidbridge.app

import android.app.Application
import com.droidbridge.app.service.BridgeRuntime

class DroidBridgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BridgeRuntime.init(this)
    }
}
