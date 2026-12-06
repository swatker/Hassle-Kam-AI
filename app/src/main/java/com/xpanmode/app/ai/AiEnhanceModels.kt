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
    LIGHT(1, "Nhẹ (Tự nhiên)", "Nhẹ"),
    STRONG(2, "Mạnh (ColorOS)", "Mạnh");

    fun next(): AiEnhanceLevel = when (this) {
        OFF -> LIGHT
        LIGHT -> STRONG
        STRONG -> OFF
    }

    fun paramsFor(iso: Int, alreadyMerged: Boolean = false): AiGpuParams {
        if (this == OFF) {
            return AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val isoFactor = ((iso - 100f) / 1500f).coerceIn(0f, 1f)
        val mergedScale = if (alreadyMerged) 0.45f else 1.0f
        return when (this) {
            OFF -> AiGpuParams(0f, 0f, 0f, 0f, 0f, 0f, 0f)
            LIGHT -> AiGpuParams(
                chromaDenoise = 0.55f + 0.25f * isoFactor,
                lumaDenoise = (0.28f + 0.30f * isoFactor) * mergedScale,
                edgeThreshold = 0.065f + 0.035f * isoFactor,
                sharpenStrength = 0.48f - 0.10f * isoFactor,
                microContrast = 0.14f,
                shadowLift = 0.035f,
                highlightCompress = 0.04f
            )
            STRONG -> AiGpuParams(
                chromaDenoise = 0.85f + 0.15f * isoFactor,
                lumaDenoise = (0.58f + 0.35f * isoFactor) * mergedScale,
                edgeThreshold = 0.095f + 0.055f * isoFactor,
                sharpenStrength = 0.82f - 0.14f * isoFactor,
                microContrast = 0.24f,
                shadowLift = 0.07f,
                highlightCompress = 0.09f
            )
        }
    }

    companion object {
        fun fromCode(code: Int): AiEnhanceLevel =
            values().firstOrNull { it.code == code } ?: LIGHT
    }
}
