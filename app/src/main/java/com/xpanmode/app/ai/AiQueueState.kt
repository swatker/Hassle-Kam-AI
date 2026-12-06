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
    private val listeners = CopyOnWriteArraySet<(Int) -> Unit>()
    private val tracker = AiJobQueueTracker()

    fun currentCount(): Int = tracker.current()

    fun addListener(listener: (Int) -> Unit) {
        listeners.add(listener)
        val c = tracker.current()
        mainHandler.post { listener(c) }
    }

    fun removeListener(listener: (Int) -> Unit) {
        listeners.remove(listener)
    }

    internal fun increment(): Int {
        val c = tracker.onEnqueued()
        notifyListeners(c)
        return c
    }

    internal fun decrement(): Int {
        val c = tracker.onCompleted()
        notifyListeners(c)
        return c
    }

    private fun notifyListeners(count: Int) {
        mainHandler.post {
            for (listener in listeners) {
                listener(count)
            }
        }
    }
}
