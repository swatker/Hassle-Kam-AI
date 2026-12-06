package com.xpanmode.app

import com.xpanmode.app.ai.TilePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePlannerTest {

    @Test
    fun planTilesCoversOutputWithoutOverlapOrOutOfBounds() {
        val w = 1998
        val h = 1498
        val scale = 2
        val tiles = TilePlanner.planTiles(w, h, tileInner = 224, pad = 16, scale = scale)
        assertTrue(tiles.isNotEmpty())

        val outW = w * scale
        val outH = h * scale
        val coverage = IntArray(outW * outH)

        for (t in tiles) {
            assertTrue(t.srcLeft >= 0 && t.srcTop >= 0)
            assertTrue(t.srcLeft + t.srcW <= w)
            assertTrue(t.srcTop + t.srcH <= h)
            assertTrue(t.validLeft >= 0 && t.validTop >= 0)
            assertTrue(t.validLeft + t.dstW <= t.srcW * scale)
            assertTrue(t.validTop + t.dstH <= t.srcH * scale)
            assertTrue(t.dstLeft + t.dstW <= outW)
            assertTrue(t.dstTop + t.dstH <= outH)

            for (y in t.dstTop until t.dstTop + t.dstH) {
                val row = y * outW
                for (x in t.dstLeft until t.dstLeft + t.dstW) {
                    coverage[row + x]++
                }
            }
        }

        for (i in coverage.indices) {
            assertEquals("Pixel $i must be covered exactly once", 1, coverage[i])
        }
    }

    @Test
    fun computeNeuralInputSizePreservesZoomedInputsAndHalvesFull12Mp() {
        assertEquals(1998 to 1498, TilePlanner.computeNeuralInputSize(1998, 1498))
        assertEquals(2048 to 1536, TilePlanner.computeNeuralInputSize(4096, 3072))
        assertEquals(2048 to 756, TilePlanner.computeNeuralInputSize(4096, 1512))
    }
}
