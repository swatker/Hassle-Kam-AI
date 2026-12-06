package com.xpanmode.app

import com.xpanmode.app.ai.AiEnhanceLevel
import com.xpanmode.app.ai.DeepBlackCurve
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
    fun parametersScaleChromaBlackDepthAndDarkDesatWithLevelIsoAndNight() {
        val off = AiEnhanceLevel.OFF.paramsFor(800)
        assertEquals(0f, off.chromaDenoise, 0.0001f)
        assertEquals(0f, off.sharpenStrength, 0.0001f)
        assertEquals(0f, off.blackDepth, 0.0001f)
        assertEquals(0f, off.darkDesat, 0.0001f)

        val lightLowIso = AiEnhanceLevel.LIGHT.paramsFor(100)
        val lightHighIso = AiEnhanceLevel.LIGHT.paramsFor(1600)
        val strongHighIso = AiEnhanceLevel.STRONG.paramsFor(1600)
        val strongNight = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = true, isNight = true)
        val strongDay = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = true, isNight = false)

        assertTrue(lightHighIso.chromaDenoise > lightLowIso.chromaDenoise)
        assertTrue(strongHighIso.chromaDenoise > lightHighIso.chromaDenoise)
        assertTrue(strongHighIso.blackDepth > lightHighIso.blackDepth)
        assertTrue(lightHighIso.blackDepth > lightLowIso.blackDepth)
        assertTrue(strongHighIso.darkDesat > lightHighIso.darkDesat)
        assertTrue(strongNight.blackDepth > strongDay.blackDepth)

        val strongSingle = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = false)
        val strongMerged = AiEnhanceLevel.STRONG.paramsFor(800, alreadyMerged = true)
        assertTrue(strongMerged.sharpenStrength < strongSingle.sharpenStrength)
    }

    @Test
    fun deepBlackCurveDeepensShadowsAndPreservesMidtonesMonotonically() {
        assertEquals(0f, DeepBlackCurve.applyBlackToe(0f, 0.45f), 0.0001f)
        assertEquals(0.30f, DeepBlackCurve.applyBlackToe(0.30f, 0.45f), 0.0001f)
        assertEquals(0.60f, DeepBlackCurve.applyBlackToe(0.60f, 0.45f), 0.0001f)
        assertEquals(1.0f, DeepBlackCurve.applyBlackToe(1.0f, 0.45f), 0.0001f)

        val y05Light = DeepBlackCurve.applyBlackToe(0.05f, 0.20f)
        val y05Deep = DeepBlackCurve.applyBlackToe(0.05f, 0.50f)
        assertTrue(y05Light in 0.0f..0.05f && y05Light < 0.05f)
        assertTrue(y05Deep < y05Light)

        val y12 = DeepBlackCurve.applyBlackToe(0.12f, 0.40f)
        assertTrue(y12 < 0.12f)

        var prev = -1f
        for (i in 0..100) {
            val y = i / 100f
            val mapped = DeepBlackCurve.applyBlackToe(y, 0.50f)
            assertTrue("Non-monotonic at y=$y: mapped=$mapped prev=$prev", mapped >= prev)
            assertTrue(mapped <= y + 0.0001f)
            prev = mapped
        }
    }
}
