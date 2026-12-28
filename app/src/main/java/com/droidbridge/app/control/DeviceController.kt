package com.droidbridge.app.control

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.droidbridge.app.R
import com.droidbridge.app.data.ConfigStore
import com.droidbridge.app.model.ExposedControl
import com.droidbridge.app.model.TransportMode
import com.droidbridge.app.net.CommandExecutionResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

class DeviceController(
    private val context: Context,
    private val configStore: ConfigStore,
    private val overlayController: BlackoutOverlayController,
    private val onReconnectRequested: () -> Unit,
    private val onStateRefreshRequested: () -> Unit,
) {
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val adminComponent = ComponentName(context, DroidBridgeAdminReceiver::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val routineNotifId = AtomicInteger(9100)

    @Volatile
    private var tts: TextToSpeech? = null
    private var ttsReadyDeferred: CompletableDeferred<Boolean>? = null
    private val ttsMutex = Mutex()

    suspend fun execute(action: String, params: Map<String, Any?>): CommandExecutionResult {
        val controlKey = controlKeyForAction(action)
        if (controlKey != null && controlKey !in configStore.current.exposedControls) {
            return CommandExecutionResult(false, "Control '$controlKey' is disabled on device")
        }
        return when (action) {
            "screen_wake" -> {
                val launchPinned = asBool(params["launch_pinned"], default = true)
                val pkg = configStore.current.pinnedAppPackage.trim()
                WakeTrampolineActivity.wakeAndOptionallyLaunch(
                    context = context,
                    launchPackage = if (launchPinned && pkg.isNotEmpty()) pkg else null,
                    launchHome = launchPinned && pkg.isEmpty(),
                )
                CommandExecutionResult(true)
            }

            "screen_sleep" -> {
                if (!dpm.isAdminActive(adminComponent)) {
                    CommandExecutionResult(false, "Enable Device Admin permission in Controls")
                } else {
                    overlayController.setBlackout(false)
                    dpm.lockNow()
                    CommandExecutionResult(true)
                }
            }

            "set_blackout" -> {
                val enabled = asBool(params["enabled"], default = true)
                val (ok, err) = overlayController.setBlackout(enabled)
                CommandExecutionResult(ok, err)
            }

            "set_keep_awake" -> {
                val enabled = asBool(params["enabled"], default = true)
                val (ok, err) = overlayController.setKeepAwake(enabled)
                CommandExecutionResult(ok, err)
            }

            "set_brightness" -> {
                if (!Settings.System.canWrite(context)) {
                    CommandExecutionResult(false, "Grant 'Modify system settings' in Controls")
                } else {
                    val pct = asInt(params["value"], default = 50).coerceIn(0, 100)
                    val sysVal = ((pct / 100.0) * 255.0).roundToInt().coerceIn(1, 255)
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                    )
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        sysVal,
                    )
                    CommandExecutionResult(true)
                }
            }

            "set_auto_brightness" -> {
                if (!Settings.System.canWrite(context)) {
                    CommandExecutionResult(false, "Grant 'Modify system settings' in Controls")
                } else {
                    val enabled = asBool(params["enabled"], default = true)
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        if (enabled) {
                            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                        } else {
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        },
                    )
                    CommandExecutionResult(true)
                }
            }

            "set_media_volume" -> {
                val pct = asInt(params["value"], default = 40).coerceIn(0, 100)
                setMediaVolumePct(pct)
                CommandExecutionResult(true)
            }

            "set_screen_timeout" -> {
                if (!Settings.System.canWrite(context)) {
                    CommandExecutionResult(false, "Grant 'Modify system settings' in Controls")
                } else {
                    val seconds = asInt(params["seconds"], default = 300).coerceIn(15, 1800)
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_OFF_TIMEOUT,
                        seconds * 1000,
                    )
                    CommandExecutionResult(true)
                }
            }

            "set_dnd" -> {
                if (!notificationManager.isNotificationPolicyAccessGranted) {
                    CommandExecutionResult(false, "Grant 'Do Not Disturb access' in Controls")
                } else {
                    val enabled = asBool(params["enabled"], default = true)
                    notificationManager.setInterruptionFilter(
                        if (enabled) {
                            NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        } else {
                            NotificationManager.INTERRUPTION_FILTER_ALL
                        },
                    )
                    CommandExecutionResult(true)
                }
            }

            "set_transport_mode" -> {
                val mode = TransportMode.fromWire(params["mode"] as? String)
                configStore.update { it.copy(transportMode = mode) }
                // Defer reconnect briefly so cmd_ack is sent before the socket closes.
                Handler(Looper.getMainLooper()).postDelayed({ onReconnectRequested() }, 250L)
                CommandExecutionResult(true)
            }

            "launch_app" -> launchAppOrUrl(
                packageName = params["package_name"] as? String,
                url = params["url"] as? String,
            )

            "speak_tts" -> {
                val msg = (params["message"] as? String)?.trim().orEmpty()
                if (msg.isEmpty()) {
                    CommandExecutionResult(false, "Missing TTS message")
                } else {
                    (params["volume"] as? Number)?.let { setMediaVolumePct(it.toInt().coerceIn(0, 100)) }
                    speakText(msg)
                }
            }

            "play_chime" -> {
                val tone = (params["tone"] as? String) ?: "alert"
                (params["volume"] as? Number)?.let { setMediaVolumePct(it.toInt().coerceIn(0, 100)) }
                playChimeTone(tone)
                CommandExecutionResult(true)
            }

            "trigger_routine" -> {
                val tag = (params["tag"] as? String)?.trim().orEmpty()
                if (tag.isEmpty()) {
                    CommandExecutionResult(false, "Missing routine tag")
                } else {
                    postRoutineNotification(
                        tag = tag,
                        title = params["title"] as? String,
                        body = params["body"] as? String,
                    )
                    CommandExecutionResult(true)
                }
            }

            "refresh" -> {
                onStateRefreshRequested()
                CommandExecutionResult(true)
            }

            else -> CommandExecutionResult(false, "Unsupported action: $action")
        }
    }

    fun shutdown() {
        disposeTts()
    }

    private fun setMediaVolumePct(pct: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val idx = ((pct / 100.0) * max).roundToInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
    }

    private fun launchAppOrUrl(packageName: String?, url: String?): CommandExecutionResult {
        val cleanUrl = url?.trim().orEmpty()
        if (cleanUrl.isNotEmpty()) {
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                CommandExecutionResult(true)
            }.getOrElse { err ->
                CommandExecutionResult(false, err.message ?: "Failed to open URL")
            }
        }

        val targetPkg = packageName?.trim().takeIf { !it.isNullOrEmpty() }
            ?: configStore.current.pinnedAppPackage.trim()
        if (targetPkg.isEmpty()) {
            return runCatching {
                context.startActivity(WakeTrampolineActivity.defaultLauncherIntent())
                CommandExecutionResult(true)
            }.getOrElse { err ->
                CommandExecutionResult(false, err.message ?: "Failed to launch default launcher")
            }
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)
            ?: return CommandExecutionResult(false, "App not installed: $targetPkg")

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
        return runCatching {
            context.startActivity(launchIntent)
            CommandExecutionResult(true)
        }.getOrElse { err ->
            CommandExecutionResult(false, err.message ?: "Failed to launch $targetPkg")
        }
    }

    private suspend fun speakText(message: String): CommandExecutionResult {
        val ready = ensureTtsReady()
        if (!ready) {
            return CommandExecutionResult(false, "Android TTS engine unavailable")
        }
        val engine = tts ?: return CommandExecutionResult(false, "TTS not initialized")
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        val code = engine.speak(message, TextToSpeech.QUEUE_ADD, null, "db_${System.currentTimeMillis()}")
        return if (code == TextToSpeech.SUCCESS) {
            CommandExecutionResult(true)
        } else {
            CommandExecutionResult(false, "TTS speak failed ($code)")
        }
    }

    private suspend fun ensureTtsReady(): Boolean {
        return ttsMutex.withLock {
            if (tts != null && ttsReadyDeferred?.await() == true) {
                return@withLock true
            }
            disposeTts()
            val deferred = CompletableDeferred<Boolean>()
            ttsReadyDeferred = deferred
            mainHandler.post {
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.language = Locale.getDefault()
                        deferred.complete(true)
                    } else {
                        deferred.complete(false)
                    }
                }
            }
            val ready = withTimeoutOrNull(4_000L) { deferred.await() } == true
            if (!ready) {
                disposeTts()
            }
            ready
        }
    }

    private fun disposeTts() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReadyDeferred = null
    }

    private fun playChimeTone(tone: String) {
        val generator = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 85) }.getOrNull() ?: return
        val toneType = when (tone.lowercase()) {
            "gentle" -> ToneGenerator.TONE_PROP_BEEP
            "double" -> ToneGenerator.TONE_PROP_BEEP2
            else -> ToneGenerator.TONE_PROP_ACK
        }
        generator.startTone(toneType, 350)
        mainHandler.postDelayed({ runCatching { generator.release() } }, 600L)
    }

    private fun postRoutineNotification(tag: String, title: String?, body: String?) {
        val channelId = "droidbridge_routine_triggers"
        val channel = NotificationChannel(
            channelId,
            "Routine Triggers",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)

        val id = routineNotifId.incrementAndGet()
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_bridge_notif)
            .setContentTitle(title?.takeIf { it.isNotBlank() } ?: "DroidBridge Trigger")
            .setContentText(body?.takeIf { it.isNotBlank() } ?: tag)
            .setSilent(true)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(id, notif)
        mainHandler.postDelayed({ notificationManager.cancel(id) }, 2_000L)
    }

    companion object {
        private fun controlKeyForAction(action: String): String? = when (action) {
            "screen_wake", "screen_sleep" -> ExposedControl.SCREEN
            "set_blackout" -> ExposedControl.BLACKOUT
            "set_keep_awake" -> ExposedControl.KEEP_AWAKE
            "set_auto_brightness" -> ExposedControl.AUTO_BRIGHTNESS
            "set_dnd" -> ExposedControl.DND
            "set_brightness" -> ExposedControl.BRIGHTNESS
            "set_media_volume" -> ExposedControl.MEDIA_VOLUME
            "set_screen_timeout" -> ExposedControl.SCREEN_TIMEOUT
            "launch_app" -> ExposedControl.APP_LAUNCH
            "set_transport_mode" -> ExposedControl.TRANSPORT_MODE
            else -> null
        }

        private fun asBool(value: Any?, default: Boolean): Boolean {
            return when (value) {
                is Boolean -> value
                is String -> value.equals("true", ignoreCase = true)
                is Number -> value.toInt() != 0
                else -> default
            }
        }

        private fun asInt(value: Any?, default: Int): Int {
            return when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull() ?: default
                else -> default
            }
        }
    }
}
