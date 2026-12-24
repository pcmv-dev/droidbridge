package com.droidbridge.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.droidbridge.app.R
import com.droidbridge.app.model.ConnectionStatus
import com.droidbridge.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class BridgeForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var runtime: BridgeRuntime
    private lateinit var nm: NotificationManager
    private lateinit var cm: ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var eventReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        runtime = BridgeRuntime.get(this)
        nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        ensureChannel()
        val initialNotif = buildNotification(runtime.connectionStatus.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIF_ID, initialNotif)
        }

        runtime.startServices()
        registerReceivers()
        scheduleWatchdog()

        scope.launch {
            runtime.connectionStatus.collectLatest { status ->
                nm.notify(NOTIF_ID, buildNotification(status))
            }
        }

        scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(30_000L)
                runtime.pushStateNow()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runtime.startServices()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceivers()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerReceivers() {
        val netCb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runtime.reconnectNow()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (!runtime.wsClient.isConnected) {
                    runtime.reconnectNow()
                }
            }

            override fun onLost(network: Network) {
                runtime.reconnectNow()
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(netCb)
            networkCallback = netCb
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                runtime.pushStateNow()
            }
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        eventReceiver = receiver
    }

    private fun unregisterReceivers() {
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
        eventReceiver?.let { runCatching { unregisterReceiver(it) } }
        eventReceiver = null
    }

    private fun scheduleWatchdog() {
        val work = PeriodicWorkRequestBuilder<BridgeWatchdogWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "droidbridge_watchdog",
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "DroidBridge Service",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(status: ConnectionStatus): Notification {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val subtitle = buildString {
            append(status.statusDetail)
            status.rttMs?.let { append(" (${it}ms)") }
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bridge_notif)
            .setContentTitle("DroidBridge · ${runtime.configStore.current.transportMode.label}")
            .setContentText(subtitle)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "droidbridge_service"
        private const val NOTIF_ID = 4101

        fun ensureStarted(context: Context) {
            val intent = Intent(context, BridgeForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
