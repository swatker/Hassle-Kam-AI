package com.xpanmode.app.ai

data class AiGpuParams(
    val chromaDenoise: Float,
    val lumaDenoise: Float,
    val edgeThreshold: Float,
    val sharpenStrength: Float,
    val microContrast: Float,
    val shadowLift: Float,
    val highlightCompress: Float
)

enum class AiEnhanceLevel(val code: Int, val titleVi: String, val shortVi: String) {
    OFF(0, "Tắt", "Tắt"),
    LIGHT(1, "AI Nhẹ (Tự nhiên)", "Nhẹ"),
    STRONG(2, "AI Mạnh (Neural 12MP)", "Mạnh"),
    COLOROS_EXT(3, "ColorOS (AI gốc máy)", "ColorOS");

    fun next(): AiEnhanceLevel = when (this) {
        OFF -> LIGHT
        LIGHT -> STRONG
        STRONG -> COLOROS_EXT
        COLOROS_EXT -> OFF
    }

    fun paramsFor(iso: Int, alreadyMerged: Boolean = false): AiGpuParams {
        if (this == OFF) {
            return AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val isoFactor = ((iso - 100f) / 1500f).coerceIn(0f, 1f)
        val sharpenScale = if (alreadyMerged) 0.55f else 1.0f
        // lumaDenoise is intentionally 0f on GPU: multi-frame alignment and shadow-only CPU denoise
        // remove noise without blurring high-frequency scene details.
        return when (this) {
            OFF -> AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f)
            LIGHT -> AiGpuParams(
                chromaDenoise = 0.60f + 0.25f * isoFactor,
                lumaDenoise = 0f,
                edgeThreshold = 0.06f,
                sharpenStrength = 0.22f * sharpenScale,
                microContrast = 0.10f,
                shadowLift = 0.025f,
                highlightCompress = 0.03f
            )
            STRONG -> AiGpuParams(
                chromaDenoise = 0.78f + 0.12f * isoFactor,
                lumaDenoise = 0f,
                edgeThreshold = 0.08f,
                sharpenStrength = 0.36f * sharpenScale,
                microContrast = 0.18f,
                shadowLift = 0.045f,
                highlightCompress = 0.06f
            )
            COLOROS_EXT -> AiGpuParams(
                chromaDenoise = 0.45f,
                lumaDenoise = 0f,
                edgeThreshold = 0.06f,
                sharpenStrength = 0.15f * sharpenScale,
                microContrast = 0.08f,
                shadowLift = 0.02f,
                highlightCompress = 0.02f
            )
        }
    }

    companion object {
        fun fromCode(code: Int): AiEnhanceLevel =
            values().firstOrNull { it.code == code } ?: STRONG
    }
}
