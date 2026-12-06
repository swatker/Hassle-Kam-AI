package com.xpanmode.app.ai

import android.graphics.Bitmap

/**
 * Standard offline image enhancer contract so neural network backends
 * (e.g. LiteRT / ONNX Runtime) can be plugged into Hassle Kam without changing UI or capture flow.
 */
interface ImageEnhancer {
    val name: String
    fun enhance(source: Bitmap, level: AiEnhanceLevel, iso: Int, alreadyMerged: Boolean = false): Bitmap
    fun release() {}
}

object AiEnhancerHolder {
    private val defaultEnhancer: ImageEnhancer = HybridGpuEnhancer()

    fun enhance(source: Bitmap, level: AiEnhanceLevel, iso: Int, alreadyMerged: Boolean = false): Bitmap {
        if (level == AiEnhanceLevel.OFF) return source
        return defaultEnhancer.enhance(source, level, iso, alreadyMerged)
    }
}
