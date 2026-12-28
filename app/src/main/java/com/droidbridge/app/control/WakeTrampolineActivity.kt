package com.droidbridge.app.control

import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.WindowManager

class WakeTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        km?.requestDismissKeyguard(this, null)

        val pkg = intent.getStringExtra(EXTRA_LAUNCH_PACKAGE).orEmpty().trim()
        val launchHome = intent.getBooleanExtra(EXTRA_LAUNCH_HOME, false)
        if (pkg.isNotEmpty()) {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                runCatching { startActivity(launchIntent) }
            }
        } else if (launchHome) {
            runCatching { startActivity(defaultLauncherIntent()) }
        }

        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_LAUNCH_PACKAGE = "launch_package"
        const val EXTRA_LAUNCH_HOME = "launch_home"

        fun defaultLauncherIntent(): Intent {
            return Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
                )
            }
        }

        fun wakeAndOptionallyLaunch(
            context: Context,
            launchPackage: String?,
            launchHome: Boolean = false,
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val previousFilter = if (nm != null &&
                nm.isNotificationPolicyAccessGranted &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            ) {
                val prev = nm.currentInterruptionFilter
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
                prev
            } else {
                null
            }

            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            @Suppress("DEPRECATION")
            val wl = pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "droidbridge:wake_trampoline",
            )
            wl?.acquire(2500L)

            if (previousFilter != null && nm != null) {
                Handler(Looper.getMainLooper()).postDelayed(
                    {
                        if (nm.isNotificationPolicyAccessGranted &&
                            nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
                        ) {
                            runCatching { nm.setInterruptionFilter(previousFilter) }
                        }
                    },
                    1200L,
                )
            }

            val intent = Intent(context, WakeTrampolineActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                if (!launchPackage.isNullOrBlank()) {
                    putExtra(EXTRA_LAUNCH_PACKAGE, launchPackage.trim())
                } else if (launchHome) {
                    putExtra(EXTRA_LAUNCH_HOME, true)
                }
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
