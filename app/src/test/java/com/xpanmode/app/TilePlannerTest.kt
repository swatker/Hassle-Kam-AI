package com.xpanmode.app

import com.xpanmode.app.ai.TilePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePlannerTest {

    @Test
    fun planTilesCoversOutputWithoutOverlapOrOutOfBounds() {
        val w = 1632
        val h = 1224
        val scale = 2
        val tiles = TilePlanner.planTiles(w, h, tileInner = 256, pad = 12, scale = scale)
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
    fun computeNeuralInputSizeTargets8MpOutputAndPreservesSmallInputs() {
        assertEquals(1280 to 960, TilePlanner.computeNeuralInputSize(1280, 960))

        val (inW, inH) = TilePlanner.computeNeuralInputSize(1998, 1498)
        val outPixels = (inW * 2L) * (inH * 2L)
        assertTrue("Expected ~8MP output, got $outPixels", outPixels in 7_500_000L..8_100_000L)

        val (inW12, inH12) = TilePlanner.computeNeuralInputSize(4096, 3072)
        val out12 = (inW12 * 2L) * (inH12 * 2L)
        assertTrue("Expected ~8MP output for 12MP input, got $out12", out12 in 7_500_000L..8_100_000L)
    }
}
