package com.droidbridge.app.control

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class BlackoutOverlayController(
    private val context: Context,
    private val onStateChanged: () -> Unit,
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var blackoutView: View? = null
    private var keepAwakeView: View? = null

    private val _blackoutActive = MutableStateFlow(false)
    val blackoutActive: StateFlow<Boolean> = _blackoutActive.asStateFlow()

    private val _keepAwakeActive = MutableStateFlow(false)
    val keepAwakeActive: StateFlow<Boolean> = _keepAwakeActive.asStateFlow()

    fun setBlackout(enabled: Boolean): Pair<Boolean, String?> {
        if (enabled && !Settings.canDrawOverlays(context)) {
            return false to "Grant 'Display over other apps' in Controls"
        }
        var ok = true
        var error: String? = null
        runOnMainSync {
            if (enabled) {
                if (blackoutView == null) {
                    val view = View(context).apply {
                        setBackgroundColor(Color.BLACK)
                        isClickable = true
                        setOnClickListener {
                            removeBlackoutInternal()
                            onStateChanged()
                        }
                    }
                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_FULLSCREEN or
                            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                        PixelFormat.OPAQUE,
                    ).apply {
                        screenBrightness = 0.01f
                    }
                    runCatching {
                        wm.addView(view, params)
                        blackoutView = view
                        _blackoutActive.value = true
                    }.onFailure { err ->
                        ok = false
                        error = err.message ?: "Failed to show blackout overlay"
                    }
                }
            } else {
                removeBlackoutInternal()
            }
        }
        onStateChanged()
        return ok to error
    }

    fun setKeepAwake(enabled: Boolean): Pair<Boolean, String?> {
        if (enabled && !Settings.canDrawOverlays(context)) {
            return false to "Grant 'Display over other apps' in Controls"
        }
        var ok = true
        var error: String? = null
        runOnMainSync {
            if (enabled) {
                if (keepAwakeView == null) {
                    val view = View(context)
                    val params = WindowManager.LayoutParams(
                        1,
                        1,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                        PixelFormat.TRANSLUCENT,
                    ).apply {
                        gravity = Gravity.TOP or Gravity.START
                        alpha = 0f
                    }
                    runCatching {
                        wm.addView(view, params)
                        keepAwakeView = view
                        _keepAwakeActive.value = true
                    }.onFailure { err ->
                        ok = false
                        error = err.message ?: "Failed to acquire keep-awake overlay"
                    }
                }
            } else {
                removeKeepAwakeInternal()
            }
        }
        onStateChanged()
        return ok to error
    }

    fun releaseAll() {
        runOnMainSync {
            removeBlackoutInternal()
            removeKeepAwakeInternal()
        }
    }

    private fun removeBlackoutInternal() {
        blackoutView?.let { runCatching { wm.removeView(it) } }
        blackoutView = null
        _blackoutActive.value = false
    }

    private fun removeKeepAwakeInternal() {
        keepAwakeView?.let { runCatching { wm.removeView(it) } }
        keepAwakeView = null
        _keepAwakeActive.value = false
    }

    private fun runOnMainSync(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post {
            try {
                block()
            } finally {
                latch.countDown()
            }
        }
        latch.await(2, TimeUnit.SECONDS)
    }
}
