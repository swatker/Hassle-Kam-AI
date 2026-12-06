package com.xpanmode.app.ai

data class AiGpuParams(
    val chromaDenoise: Float,
    val lumaDenoise: Float,
    val edgeThreshold: Float,
    val sharpenStrength: Float,
    val microContrast: Float,
    val blackDepth: Float,
    val darkDesat: Float,
    val highlightCompress: Float
)

/**
 * Pure black-toe tone curve helper shared between CPU fallback and unit tests,
 * mirroring the GPU shader deep-black curve without lifting shadows or altering midtones.
 */
object DeepBlackCurve {
    private const val TOE_CUTOFF = 0.28f

    fun applyBlackToe(y: Float, blackDepth: Float): Float {
        if (blackDepth <= 0f || y <= 0f || y >= TOE_CUTOFF) return y.coerceIn(0f, 1f)
        val t = (1f - y / TOE_CUTOFF).coerceIn(0f, 1f)
        val w = t * t * (3f - 2f * t)
        val scale = (1f - blackDepth * 0.72f * w).coerceIn(0.15f, 1f)
        return (y * scale).coerceIn(0f, 1f)
    }

    fun darkDesatKeep(y: Float, darkDesat: Float): Float {
        if (darkDesat <= 0f || y >= 0.10f) return 1f
        val dt = (1f - y / 0.10f).coerceIn(0f, 1f)
        return (1f - darkDesat * dt * dt).coerceIn(0f, 1f)
    }
}

enum class AiEnhanceLevel(val code: Int, val titleVi: String, val shortVi: String) {
    OFF(0, "Tắt", "Tắt"),
    LIGHT(1, "Khử nhiễu Nhẹ", "Nhẹ"),
    STRONG(2, "Khử nhiễu & Đen sâu", "Sâu"),
    COLOROS_EXT(3, "ColorOS (AI gốc máy)", "ColorOS");

    fun next(): AiEnhanceLevel = when (this) {
        OFF -> LIGHT
        LIGHT -> STRONG
        STRONG -> COLOROS_EXT
        COLOROS_EXT -> OFF
    }

    fun paramsFor(iso: Int, alreadyMerged: Boolean = false, isNight: Boolean = false): AiGpuParams {
        if (this == OFF) {
            return AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val isoFactor = ((iso - 100f) / 1400f).coerceIn(0f, 1f)
        val nightBoost = if (isNight) 1.35f else 1.0f
        // lumaDenoise is always 0f on GPU: multi-frame alignment + shadow-only CPU denoise
        // clean dark noise without softening bright scene textures.
        return when (this) {
            OFF -> AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
            LIGHT -> AiGpuParams(
                chromaDenoise = 0.65f + 0.25f * isoFactor,
                lumaDenoise = 0f,
                edgeThreshold = 0.06f,
                sharpenStrength = 0.16f * (if (alreadyMerged) 0.5f else 1.0f),
                microContrast = 0.08f,
                blackDepth = ((0.18f + 0.14f * isoFactor) * nightBoost).coerceAtMost(0.45f),
                darkDesat = (0.35f + 0.30f * isoFactor).coerceAtMost(0.75f),
                highlightCompress = 0.02f
            )
            STRONG -> AiGpuParams(
                chromaDenoise = 0.80f + 0.18f * isoFactor,
                lumaDenoise = 0f,
                edgeThreshold = 0.08f,
                sharpenStrength = 0.24f * (if (alreadyMerged) 0.55f else 1.0f),
                microContrast = 0.12f,
                blackDepth = ((0.28f + 0.20f * isoFactor) * nightBoost).coerceAtMost(0.60f),
                darkDesat = (0.50f + 0.35f * isoFactor).coerceAtMost(0.85f),
                highlightCompress = 0.04f
            )
            COLOROS_EXT -> AiGpuParams(
                chromaDenoise = 0.45f,
                lumaDenoise = 0f,
                edgeThreshold = 0.06f,
                sharpenStrength = 0.10f * (if (alreadyMerged) 0.5f else 1.0f),
                microContrast = 0.06f,
                blackDepth = (0.12f * nightBoost).coerceAtMost(0.30f),
                darkDesat = 0.25f,
                highlightCompress = 0.02f
            )
        }
    }

    companion object {
        fun fromCode(code: Int): AiEnhanceLevel =
            values().firstOrNull { it.code == code } ?: STRONG
    }
}
