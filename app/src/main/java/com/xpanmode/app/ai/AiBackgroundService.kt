package com.xpanmode.app.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground service keeping photo processing + offline AI enhancement alive when user leaves
 * Hassle Kam immediately after shooting (Zero-Shutter-Wait background queue).
 */
class AiBackgroundService : Service() {

    private val worker = Executors.newSingleThreadExecutor()
    private val draining = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground(AiQueueState.currentCount().coerceAtLeast(1))
        drainQueue()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    private fun drainQueue() {
        if (!draining.compareAndSet(false, true)) return
        worker.execute {
            try {
                while (true) {
                    val task = pendingTasks.poll() ?: break
                    val remaining = AiQueueState.currentCount().coerceAtLeast(1)
                    updateNotification(remaining)
                    try {
                        task.run()
                    } catch (_: Throwable) {
                    } finally {
                        AiQueueState.decrement()
                    }
                }
            } finally {
                draining.set(false)
                if (pendingTasks.isNotEmpty()) {
                    drainQueue()
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } else {
                        @Suppress("DEPRECATION")
                        stopForeground(true)
                    }
                    stopSelf()
                }
            }
        }
    }

    private fun promoteToForeground(pending: Int) {
        val notification = buildNotification(pending)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(pending: Int) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(pending))
    }

    private fun buildNotification(pending: Int): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Hassle Kam AI đang xử lý ngầm")
            .setContentText("Còn $pending ảnh đang khử nhiễu & tăng nét...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hassle Kam AI Processing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Xử lý ảnh và AI khử nhiễu ngầm sau khi chụp"
                setShowBadge(false)
            }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "hassle_kam_ai_queue"
        private const val NOTIFICATION_ID = 6024
        private val pendingTasks = ConcurrentLinkedQueue<Runnable>()

        fun submit(context: Context, task: Runnable) {
            pendingTasks.add(task)
            AiQueueState.increment()
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, AiBackgroundService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            } catch (_: Throwable) {
                appCtx.startService(intent)
            }
        }
    }
}
