package com.xpanmode.app.ai

import android.content.Context
import android.graphics.Bitmap

/**
 * Standard offline image enhancer contract preserving Hassle Kam's natural rendering.
 */
interface ImageEnhancer {
    val name: String
    fun enhance(
        source: Bitmap,
        level: AiEnhanceLevel,
        iso: Int,
        alreadyMerged: Boolean = false,
        isNight: Boolean = false,
        onProgress: ((Int) -> Unit)? = null
    ): Bitmap

    fun release() {}
}

object AiEnhancerHolder {
    private val gpuEnhancer = HybridGpuEnhancer()

    val lastBackend: String
        get() = if (gpuEnhancer.usedFallback) "CPU" else "GPU"

    val lastError: String?
        get() = null

    fun enhance(
        @Suppress("UNUSED_PARAMETER") context: Context,
        source: Bitmap,
        level: AiEnhanceLevel,
        iso: Int,
        alreadyMerged: Boolean = false,
        isNight: Boolean = false,
        onProgress: ((Int) -> Unit)? = null
    ): Bitmap {
        if (level == AiEnhanceLevel.OFF) return source
        return gpuEnhancer.enhance(source, level, iso, alreadyMerged, isNight, onProgress)
    }
}
