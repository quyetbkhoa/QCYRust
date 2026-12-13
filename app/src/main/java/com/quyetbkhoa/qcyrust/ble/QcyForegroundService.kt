package com.quyetbkhoa.qcyrust.ble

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
import androidx.core.app.NotificationCompat
import com.quyetbkhoa.qcyrust.MainActivity
import com.quyetbkhoa.qcyrust.QcyApp
import com.quyetbkhoa.qcyrust.R
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps the BLE GATT connection alive in the background so Long-Press Software Overrides
 * work seamlessly even while listening to music or with the screen locked.
 */
class QcyForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("QCYRust", "Maintaining BLE connection & overrides")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val app = application as QcyApp
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            combine(app.ble.status, app.ble.session) { st, sess -> st to sess }
                .collect { (st, sess) ->
                    if (st == ConnectionStatus.DISCONNECTED && sess == null) {
                        stopSelf()
                        return@collect
                    }
                    val title = sess?.name ?: "QCYRust"
                    val body = if (sess != null && st == ConnectionStatus.CONNECTED) {
                        val l = if (sess.leftBattery in 1..100) "L ${sess.leftBattery}%" else "L —"
                        val r = if (sess.rightBattery in 1..100) "R ${sess.rightBattery}%" else "R —"
                        "$l · $r · ${sess.ancMode.label}"
                    } else {
                        when (st) {
                            ConnectionStatus.CONNECTING -> "Connecting…"
                            ConnectionStatus.RECONNECTING -> "Reconnecting…"
                            else -> "Idle"
                        }
                    }
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(title, body))
                }
        }

        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QCY Earbuds Connection",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps BLE connection active for Long-Press Overrides & battery status"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "qcy_ble_keepalive"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_STOP = "com.quyetbkhoa.qcyrust.STOP_FGS"

        fun start(context: Context) {
            val intent = Intent(context, QcyForegroundService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, QcyForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
