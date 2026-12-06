package com.xpanmode.app.ai

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure-Kotlin FIFO job count tracker safe for JVM unit tests.
 */
class AiJobQueueTracker {
    private val count = AtomicInteger(0)

    fun onEnqueued(): Int = count.incrementAndGet()

    fun onCompleted(): Int {
        while (true) {
            val cur = count.get()
            if (cur <= 0) return 0
            if (count.compareAndSet(cur, cur - 1)) return cur - 1
        }
    }

    fun current(): Int = count.get()

    fun reset() {
        count.set(0)
    }
}

object AiQueueState {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<(Int, Int) -> Unit>()
    private val tracker = AiJobQueueTracker()

    @Volatile
    private var currentProgressPct = 0

    fun currentCount(): Int = tracker.current()

    fun currentProgress(): Int = currentProgressPct

    fun addListener(listener: (Int, Int) -> Unit) {
        listeners.add(listener)
        val c = tracker.current()
        val p = currentProgressPct
        mainHandler.post { listener(c, p) }
    }

    fun removeListener(listener: (Int, Int) -> Unit) {
        listeners.remove(listener)
    }

    internal fun increment(): Int {
        val c = tracker.onEnqueued()
        notifyListeners(c, currentProgressPct)
        return c
    }

    internal fun decrement(): Int {
        val c = tracker.onCompleted()
        if (c == 0) currentProgressPct = 0
        notifyListeners(c, currentProgressPct)
        return c
    }

    internal fun updateProgress(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        if (clamped == currentProgressPct) return
        currentProgressPct = clamped
        notifyListeners(tracker.current(), clamped)
    }

    private fun notifyListeners(count: Int, progress: Int) {
        mainHandler.post {
            for (listener in listeners) {
                listener(count, progress)
            }
        }
    }
}
