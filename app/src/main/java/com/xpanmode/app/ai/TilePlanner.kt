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
        tileInner: Int = 224,
        pad: Int = 16,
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
     * Computes input dimensions for the 2x neural SR/denoise model:
     * - Digital-zoom / cropped images (<= 4.5 MP, e.g. 1998x1498) stay at native pixels so 2x SR
     *   reconstructs a true 8-12 MP result.
     * - Full 12 MP+ images are scaled to 1/2 per side (capped by maxOutPixels/4) so 2x neural SR
     *   denoises and reconstructs back to full ~12-16 MP in seconds.
     */
    fun computeNeuralInputSize(
        width: Int,
        height: Int,
        maxOutPixels: Long = 16_000_000L
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width.coerceAtLeast(1) to height.coerceAtLeast(1)
        val pixels = width.toLong() * height
        val maxInPixels = (maxOutPixels / 4L).coerceAtLeast(1L)

        var targetW = if (pixels <= 4_500_000L) width else (width / 2).coerceAtLeast(1)
        var targetH = if (pixels <= 4_500_000L) height else (height / 2).coerceAtLeast(1)

        val curPixels = targetW.toLong() * targetH
        if (curPixels > maxInPixels) {
            val scale = sqrt(maxInPixels.toDouble() / curPixels.toDouble())
            targetW = (targetW * scale).toInt().coerceAtLeast(16)
            targetH = (targetH * scale).toInt().coerceAtLeast(16)
        }
        return targetW to targetH
    }
}
