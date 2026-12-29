package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Termux-style foreground service holding an optional partial CPU WakeLock so Perisai tabs
 * and sessions remain alive in the background until explicitly stopped by the user.
 */
class KeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                releaseWakeLock()
                _isRunning.value = false
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_WAKELOCK -> {
                if (!_isRunning.value) {
                    promoteToForeground()
                }
                if (wakeLock?.isHeld == true) {
                    releaseWakeLock()
                } else {
                    acquireWakeLock()
                }
                updateNotification()
                return START_STICKY
            }
            ACTION_ACQUIRE_WAKELOCK -> {
                if (!_isRunning.value) {
                    promoteToForeground()
                }
                acquireWakeLock()
                updateNotification()
                return START_STICKY
            }
            ACTION_RELEASE_WAKELOCK -> {
                releaseWakeLock()
                if (_isRunning.value) {
                    updateNotification()
                }
                return START_STICKY
            }
            else -> {
                promoteToForeground()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        releaseWakeLock()
        _isRunning.value = false
        super.onDestroy()
    }

    private fun promoteToForeground() {
        _isRunning.value = true
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
            setReferenceCounted(false)
        }.also { wakeLock = it }
        runCatching {
            lock.acquire()
            _isWakeLockHeld.value = true
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        }
        _isWakeLockHeld.value = false
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.keep_alive_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val held = _isWakeLockHeld.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleWakeLockIntent = PendingIntent.getService(
            this,
            REQ_WAKELOCK,
            Intent(this, KeepAliveService::class.java).apply { action = ACTION_TOGGLE_WAKELOCK },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            REQ_STOP,
            Intent(this, KeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val statusText = if (held) "WakeLock aktif" else "Berjalan di latar belakang"
        val wakeLockActionLabel = if (held) "Lepas WL" else "WakeLock"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shortcut_incognito)
            .setContentTitle(getString(R.string.keep_alive_notif_title))
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(0, wakeLockActionLabel, toggleWakeLockIntent)
            .addAction(0, "Hentikan", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "perisai_keep_alive"
        private const val NOTIFICATION_ID = 4411
        private const val WAKELOCK_TAG = "Perisai::KeepAliveWakeLock"

        private const val REQ_OPEN = 101
        private const val REQ_WAKELOCK = 102
        private const val REQ_STOP = 103

        const val ACTION_START = "com.aistudio.perisaibrowser.service.KEEP_ALIVE_START"
        const val ACTION_STOP = "com.aistudio.perisaibrowser.service.KEEP_ALIVE_STOP"
        const val ACTION_TOGGLE_WAKELOCK = "com.aistudio.perisaibrowser.service.TOGGLE_WAKELOCK"
        const val ACTION_ACQUIRE_WAKELOCK = "com.aistudio.perisaibrowser.service.ACQUIRE_WAKELOCK"
        const val ACTION_RELEASE_WAKELOCK = "com.aistudio.perisaibrowser.service.RELEASE_WAKELOCK"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isWakeLockHeld = MutableStateFlow(false)
        val isWakeLockHeld: StateFlow<Boolean> = _isWakeLockHeld.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            if (!_isRunning.value && !_isWakeLockHeld.value) return
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun toggleWakeLock(context: Context) {
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_TOGGLE_WAKELOCK
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun setWakeLock(context: Context, acquire: Boolean) {
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = if (acquire) ACTION_ACQUIRE_WAKELOCK else ACTION_RELEASE_WAKELOCK
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
