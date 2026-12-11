package com.droidbridge.app.service

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class BridgeWatchdogWorker(
    appContext: Context,
    params: WorkerParameters,
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val runtime = BridgeRuntime.get(applicationContext)
        if (runtime.configStore.current.autoStartOnBoot) {
            runCatching { BridgeForegroundService.ensureStarted(applicationContext) }
            runtime.pushStateNow()
        }
        return Result.success()
    }
}
