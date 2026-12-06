package com.xpanmode.app

import com.xpanmode.app.ai.AiJobQueueTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class AiQueueStateTest {

    @Test
    fun tracksEnqueuedAndCompletedJobsWithoutUnderflow() {
        val tracker = AiJobQueueTracker()
        assertEquals(0, tracker.current())

        assertEquals(1, tracker.onEnqueued())
        assertEquals(2, tracker.onEnqueued())
        assertEquals(3, tracker.onEnqueued())
        assertEquals(3, tracker.current())

        assertEquals(2, tracker.onCompleted())
        assertEquals(1, tracker.onCompleted())
        assertEquals(0, tracker.onCompleted())
        assertEquals(0, tracker.onCompleted())
        assertEquals(0, tracker.current())
    }
}
