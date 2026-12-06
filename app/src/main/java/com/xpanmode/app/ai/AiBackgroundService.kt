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
import android.util.Log
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground service keeping photo processing + offline Neural AI enhancement alive when user
 * switches out of Hassle Kam, with direct executor fallback if OS restricts service start.
 */
class AiBackgroundService : Service() {

    private val worker = Executors.newSingleThreadExecutor()
    private val draining = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground(AiQueueState.currentCount().coerceAtLeast(1), AiQueueState.currentProgress())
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
                    AiQueueState.updateProgress(0)
                    val remaining = AiQueueState.currentCount().coerceAtLeast(1)
                    updateNotification(remaining, 0)
                    try {
                        task.run()
                    } catch (t: Throwable) {
                        Log.e("HassleKamAI", "Background task failed", t)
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

    private fun promoteToForeground(pending: Int, pct: Int) {
        val notification = buildNotification(pending, pct)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(pending: Int, pct: Int) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(pending, pct))
    }

    private fun buildNotification(pending: Int, pct: Int): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val text = if (pct > 0) {
            "Đang khử nhiễu & tối ưu đen sâu: $pct% (còn $pending ảnh)..."
        } else {
            "Còn $pending ảnh đang xử lý..."
        }
        return builder
            .setContentTitle("Hassle Kam đang xử lý ảnh ngầm")
            .setContentText(text)
            .setProgress(100, pct.coerceIn(0, 100), pct <= 0)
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
        private val fallbackExecutor = Executors.newSingleThreadExecutor()
        @Volatile private var lastNotifUpdateMs = 0L

        fun reportProgress(context: Context, pct: Int) {
            AiQueueState.updateProgress(pct)
            val now = android.os.SystemClock.uptimeMillis()
            if (pct < 100 && now - lastNotifUpdateMs < 350L) return
            lastNotifUpdateMs = now
            try {
                val nm = context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                val pending = AiQueueState.currentCount().coerceAtLeast(1)
                val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Notification.Builder(context, CHANNEL_ID)
                } else {
                    @Suppress("DEPRECATION")
                    Notification.Builder(context)
                }
                val notif = builder
                    .setContentTitle("Hassle Kam đang xử lý ảnh ngầm")
                    .setContentText("Đang khử nhiễu & tối ưu đen sâu: $pct% (còn $pending ảnh)...")
                    .setProgress(100, pct.coerceIn(0, 100), false)
                    .setSmallIcon(android.R.drawable.ic_menu_camera)
                    .setOngoing(true)
                    .build()
                nm.notify(NOTIFICATION_ID, notif)
            } catch (_: Throwable) {
            }
        }

        fun submit(context: Context, task: Runnable) {
            pendingTasks.add(task)
            AiQueueState.increment()
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, AiBackgroundService::class.java)
            val started = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
                true
            } catch (t: Throwable) {
                Log.w("HassleKamAI", "Service start blocked, running directly on fallbackExecutor", t)
                false
            }
            if (!started) {
                fallbackExecutor.execute {
                    val directTask = pendingTasks.poll() ?: return@execute
                    try {
                        directTask.run()
                    } catch (e: Throwable) {
                        Log.e("HassleKamAI", "Fallback task failed", e)
                    } finally {
                        AiQueueState.decrement()
                    }
                }
            }
        }
    }
}
