package com.xpanmode.app.ai

import android.content.Context
import android.graphics.Bitmap

/**
 * Standard offline image enhancer contract so neural network backends
 * (e.g. ONNX Runtime / LiteRT) can be plugged into Hassle Kam without changing UI or capture flow.
 */
interface ImageEnhancer {
    val name: String
    fun enhance(
        source: Bitmap,
        level: AiEnhanceLevel,
        iso: Int,
        alreadyMerged: Boolean = false,
        onProgress: ((Int) -> Unit)? = null
    ): Bitmap

    fun release() {}
}

object AiEnhancerHolder {
    @Volatile
    private var neuralEnhancer: OnnxNeuralEnhancer? = null

    val lastBackend: String
        get() = neuralEnhancer?.lastBackend ?: "CPU"

    val lastError: String?
        get() = neuralEnhancer?.lastError

    fun enhance(
        context: Context,
        source: Bitmap,
        level: AiEnhanceLevel,
        iso: Int,
        alreadyMerged: Boolean = false,
        onProgress: ((Int) -> Unit)? = null
    ): Bitmap {
        if (level == AiEnhanceLevel.OFF) return source
        val engine = getOrCreateNeural(context)
        return engine.enhance(source, level, iso, alreadyMerged, onProgress)
    }

    private fun getOrCreateNeural(context: Context): OnnxNeuralEnhancer {
        neuralEnhancer?.let { return it }
        return synchronized(this) {
            neuralEnhancer ?: OnnxNeuralEnhancer(context.applicationContext).also { neuralEnhancer = it }
        }
    }
}
