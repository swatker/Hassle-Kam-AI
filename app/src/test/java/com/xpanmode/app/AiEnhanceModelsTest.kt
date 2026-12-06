package com.xpanmode.app

import com.xpanmode.app.ai.AiEnhanceLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEnhanceModelsTest {

    @Test
    fun levelCyclesOffLightStrong() {
        assertEquals(AiEnhanceLevel.LIGHT, AiEnhanceLevel.OFF.next())
        assertEquals(AiEnhanceLevel.STRONG, AiEnhanceLevel.LIGHT.next())
        assertEquals(AiEnhanceLevel.OFF, AiEnhanceLevel.STRONG.next())
    }

    @Test
    fun parametersScaleWithLevelAndIsoAndRespectMergedFrames() {
        val off = AiEnhanceLevel.OFF.paramsFor(800)
        assertEquals(0f, off.chromaDenoise, 0.0001f)
        assertEquals(0f, off.lumaDenoise, 0.0001f)
        assertEquals(0f, off.sharpenStrength, 0.0001f)

        val lightLowIso = AiEnhanceLevel.LIGHT.paramsFor(100)
        val lightHighIso = AiEnhanceLevel.LIGHT.paramsFor(1600)
        val strongHighIso = AiEnhanceLevel.STRONG.paramsFor(1600)

        assertTrue(lightHighIso.chromaDenoise > lightLowIso.chromaDenoise)
        assertTrue(lightHighIso.lumaDenoise > lightLowIso.lumaDenoise)
        assertTrue(strongHighIso.chromaDenoise > lightHighIso.chromaDenoise)
        assertTrue(strongHighIso.lumaDenoise > lightHighIso.lumaDenoise)
        assertTrue(strongHighIso.sharpenStrength > lightHighIso.sharpenStrength)

        val strongSingle = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = false)
        val strongMerged = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = true)
        assertTrue(strongMerged.lumaDenoise < strongSingle.lumaDenoise)
    }
}
