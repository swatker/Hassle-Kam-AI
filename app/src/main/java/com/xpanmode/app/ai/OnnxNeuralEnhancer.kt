package com.xpanmode.app.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer

/**
 * Offline 2x Neural Denoise + Super-Resolution enhancer powered by ONNX Runtime (2xNomosUni).
 * Enables XNNPACK ARM64 acceleration, reports live tile progress, and falls back safely to
 * HybridGpuEnhancer on unexpected runtime errors.
 */
class OnnxNeuralEnhancer(private val appContext: Context) : ImageEnhancer {
    override val name: String = "ONNX Neural Enhancer (2xNomosUni)"

    private val gpuFallback = HybridGpuEnhancer()
    private val sessionLock = Any()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var inputName: String = "image"

    @Volatile var lastBackend: String = "CPU"
        private set
    @Volatile var lastError: String? = null
        private set

    override fun enhance(
        source: Bitmap,
        level: AiEnhanceLevel,
        iso: Int,
        alreadyMerged: Boolean,
        onProgress: ((Int) -> Unit)?
    ): Bitmap {
        if (level == AiEnhanceLevel.OFF) return source
        if (level == AiEnhanceLevel.COLOROS_EXT) {
            lastBackend = "GPU"
            lastError = null
            return gpuFallback.enhance(source, level, iso, alreadyMerged, onProgress)
        }
        if (alreadyMerged && source.width.toLong() * source.height > 20_000_000L) {
            lastBackend = "GPU"
            lastError = null
            return gpuFallback.enhance(source, level, iso, alreadyMerged, onProgress)
        }

        return try {
            lastError = null
            runNeuralPipeline(source, level, onProgress)
        } catch (t: Throwable) {
            Log.e("HassleKamAI", "Neural AI failed, falling back to GPU", t)
            lastBackend = "GPU-Fallback"
            lastError = "${t.javaClass.simpleName}: ${t.message}"
            gpuFallback.enhance(source, level, iso, alreadyMerged, onProgress)
        }
    }

    private fun runNeuralPipeline(
        source: Bitmap,
        level: AiEnhanceLevel,
        onProgress: ((Int) -> Unit)?
    ): Bitmap {
        val (ortEnv, ortSession, inName) = getOrCreateSession()

        val (inW, inH) = TilePlanner.computeNeuralInputSize(source.width, source.height)
        val workInput = if (inW == source.width && inH == source.height) {
            if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createScaledBitmap(source, inW, inH, true)
        }

        val outW = inW * 2
        val outH = inH * 2
        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)

        try {
            val tiles = TilePlanner.planTiles(inW, inH, tileInner = 256, pad = 12, scale = 2)
            val totalTiles = tiles.size.coerceAtLeast(1)
            onProgress?.invoke(1)
            for ((idx, tile) in tiles.withIndex()) {
                val sw = tile.srcW
                val sh = tile.srcH
                val plane = sw * sh
                val srcPixels = IntArray(plane)
                workInput.getPixels(srcPixels, 0, sw, tile.srcLeft, tile.srcTop, sw, sh)

                val inputData = FloatArray(3 * plane)
                for (i in 0 until plane) {
                    val px = srcPixels[i]
                    inputData[i] = ((px ushr 16) and 0xFF) / 255f
                    inputData[plane + i] = ((px ushr 8) and 0xFF) / 255f
                    inputData[2 * plane + i] = (px and 0xFF) / 255f
                }

                val shape = longArrayOf(1L, 3L, sh.toLong(), sw.toLong())
                val tensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(inputData), shape)
                val outArr: FloatArray = tensor.use { t ->
                    ortSession.run(mapOf(inName to t)).use { res ->
                        val outTensor = res[0] as OnnxTensor
                        val buf = outTensor.floatBuffer
                        buf.rewind()
                        FloatArray(buf.remaining()).also { buf.get(it) }
                    }
                }

                val tileOutW = sw * 2
                val tileOutH = sh * 2
                val outPlane = tileOutW * tileOutH
                val validPixels = IntArray(tile.dstW * tile.dstH)
                var dstIdx = 0
                for (row in 0 until tile.dstH) {
                    val srcRowStart = (tile.validTop + row) * tileOutW + tile.validLeft
                    for (col in 0 until tile.dstW) {
                        val pIdx = srcRowStart + col
                        val r = (outArr[pIdx] * 255f + 0.5f).toInt().coerceIn(0, 255)
                        val g = (outArr[outPlane + pIdx] * 255f + 0.5f).toInt().coerceIn(0, 255)
                        val b = (outArr[2 * outPlane + pIdx] * 255f + 0.5f).toInt().coerceIn(0, 255)
                        validPixels[dstIdx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
                outBitmap.setPixels(validPixels, 0, tile.dstW, tile.dstLeft, tile.dstTop, tile.dstW, tile.dstH)
                onProgress?.invoke((((idx + 1) * 100) / totalTiles).coerceIn(1, 100))
            }

            if (level == AiEnhanceLevel.LIGHT) {
                return blendWithOriginal(source, outBitmap, neuralWeight = 0.65f)
            }
            return outBitmap
        } finally {
            if (workInput !== source && !workInput.isRecycled) workInput.recycle()
        }
    }

    private fun blendWithOriginal(source: Bitmap, neural: Bitmap, neuralWeight: Float): Bitmap {
        val w = neural.width
        val h = neural.height
        val scaledSrc = if (source.width == w && source.height == h) {
            source
        } else {
            Bitmap.createScaledBitmap(source, w, h, true)
        }
        return try {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawBitmap(scaledSrc, 0f, 0f, null)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (neuralWeight.coerceIn(0f, 1f) * 255f).toInt()
            }
            canvas.drawBitmap(neural, 0f, 0f, paint)
            neural.recycle()
            out
        } finally {
            if (scaledSrc !== source && !scaledSrc.isRecycled) scaledSrc.recycle()
        }
    }

    private fun getOrCreateSession(): Triple<OrtEnvironment, OrtSession, String> = synchronized(sessionLock) {
        val existingEnv = env
        val existingSession = session
        if (existingEnv != null && existingSession != null) {
            return Triple(existingEnv, existingSession, inputName)
        }

        val modelFile = ensureModelFile()
        val ortEnv = OrtEnvironment.getEnvironment()
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(4, 8)
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            try {
                addXnnpack(mapOf("intra_op_num_threads" to threads.toString()))
                lastBackend = "XNNPACK"
            } catch (_: Throwable) {
                lastBackend = "CPU"
            }
        }
        val ortSession = ortEnv.createSession(modelFile.absolutePath, opts)
        inputName = ortSession.inputNames.firstOrNull() ?: "image"
        env = ortEnv
        session = ortSession
        return Triple(ortEnv, ortSession, inputName)
    }

    private fun ensureModelFile(): File {
        val dir = File(appContext.filesDir, "models").apply { if (!exists()) mkdirs() }
        val dst = File(dir, MODEL_FILE_NAME)
        val assetLen = try {
            appContext.assets.openFd(ASSET_MODEL_PATH).use { it.length }
        } catch (_: Throwable) {
            -1L
        }
        if (dst.exists() && dst.length() > 100_000L && (assetLen <= 0L || dst.length() == assetLen)) {
            return dst
        }
        val tmp = File(dir, "$MODEL_FILE_NAME.tmp")
        appContext.assets.open(ASSET_MODEL_PATH).use { input ->
            FileOutputStream(tmp).use { output ->
                input.copyTo(output)
                output.flush()
            }
        }
        if (dst.exists()) dst.delete()
        if (!tmp.renameTo(dst)) {
            tmp.copyTo(dst, overwrite = true)
            tmp.delete()
        }
        return dst
    }

    override fun release() = synchronized(sessionLock) {
        try { session?.close() } catch (_: Throwable) {}
        session = null
    }

    companion object {
        private const val MODEL_FILE_NAME = "nomos_uni_2x.onnx"
        private const val ASSET_MODEL_PATH = "models/nomos_uni_2x.onnx"
    }
}
