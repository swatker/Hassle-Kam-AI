package com.xpanmode.app.ai

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class TileSpec(
    val srcLeft: Int,
    val srcTop: Int,
    val srcW: Int,
    val srcH: Int,
    val validLeft: Int,
    val validTop: Int,
    val dstLeft: Int,
    val dstTop: Int,
    val dstW: Int,
    val dstH: Int
)

object TilePlanner {

    fun planTiles(
        width: Int,
        height: Int,
        tileInner: Int = 256,
        pad: Int = 12,
        scale: Int = 2
    ): List<TileSpec> {
        if (width <= 0 || height <= 0) return emptyList()
        val tiles = ArrayList<TileSpec>()
        var top = 0
        while (top < height) {
            val innerH = min(tileInner, height - top)
            val srcTop = max(0, top - pad)
            val srcBottom = min(height, top + innerH + pad)
            val srcH = srcBottom - srcTop

            var left = 0
            while (left < width) {
                val innerW = min(tileInner, width - left)
                val srcLeft = max(0, left - pad)
                val srcRight = min(width, left + innerW + pad)
                val srcW = srcRight - srcLeft

                tiles.add(
                    TileSpec(
                        srcLeft = srcLeft,
                        srcTop = srcTop,
                        srcW = srcW,
                        srcH = srcH,
                        validLeft = (left - srcLeft) * scale,
                        validTop = (top - srcTop) * scale,
                        dstLeft = left * scale,
                        dstTop = top * scale,
                        dstW = innerW * scale,
                        dstH = innerH * scale
                    )
                )
                left += innerW
            }
            top += innerH
        }
        return tiles
    }

    /**
     * Computes input dimensions for the 2x neural SR/denoise model targeting ~7-8 MP crisp output
     * (~25-30 tiles total) so each photo completes quickly in a few seconds with XNNPACK.
     */
    fun computeNeuralInputSize(
        width: Int,
        height: Int,
        maxOutPixels: Long = 8_000_000L
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width.coerceAtLeast(1) to height.coerceAtLeast(1)
        val pixels = width.toLong() * height
        val maxInPixels = (maxOutPixels / 4L).coerceAtLeast(1L)

        if (pixels <= maxInPixels) {
            return width to height
        }
        val scale = sqrt(maxInPixels.toDouble() / pixels.toDouble())
        val targetW = (width * scale).toInt().coerceAtLeast(16)
        val targetH = (height * scale).toInt().coerceAtLeast(16)
        return targetW to targetH
    }
}
