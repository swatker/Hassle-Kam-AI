package com.xpanmode.app

import com.xpanmode.app.ai.AiEnhanceLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEnhanceModelsTest {

    @Test
    fun levelCyclesOffLightStrongColorOsExt() {
        assertEquals(AiEnhanceLevel.LIGHT, AiEnhanceLevel.OFF.next())
        assertEquals(AiEnhanceLevel.STRONG, AiEnhanceLevel.LIGHT.next())
        assertEquals(AiEnhanceLevel.COLOROS_EXT, AiEnhanceLevel.STRONG.next())
        assertEquals(AiEnhanceLevel.OFF, AiEnhanceLevel.COLOROS_EXT.next())
        assertEquals(AiEnhanceLevel.STRONG, AiEnhanceLevel.fromCode(99))
    }

    @Test
    fun parametersKeepLumaDenoiseAtZeroToPreventSoftening() {
        for (level in AiEnhanceLevel.values()) {
            for (iso in listOf(100, 800, 3200)) {
                val p = level.paramsFor(iso)
                assertEquals(0f, p.lumaDenoise, 0.0001f)
            }
        }
    }

    @Test
    fun parametersScaleChromaAndSharpenWithLevelAndIso() {
        val off = AiEnhanceLevel.OFF.paramsFor(800)
        assertEquals(0f, off.chromaDenoise, 0.0001f)
        assertEquals(0f, off.sharpenStrength, 0.0001f)

        val lightLowIso = AiEnhanceLevel.LIGHT.paramsFor(100)
        val lightHighIso = AiEnhanceLevel.LIGHT.paramsFor(1600)
        val strongHighIso = AiEnhanceLevel.STRONG.paramsFor(1600)

        assertTrue(lightHighIso.chromaDenoise > lightLowIso.chromaDenoise)
        assertTrue(strongHighIso.chromaDenoise > lightHighIso.chromaDenoise)
        assertTrue(strongHighIso.sharpenStrength > lightHighIso.sharpenStrength)

        val strongSingle = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = false)
        val strongMerged = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = true)
        assertTrue(strongMerged.sharpenStrength < strongSingle.sharpenStrength)
    }
}
