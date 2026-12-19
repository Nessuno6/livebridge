package com.appsfolder.livebridge.ui.oneui

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowBlurMathTest {

    @Test
    fun choosesBlurTierInPriorityOrder() {
        assertEquals(
            WindowBlurTier.Android,
            WindowBlurMath.chooseTier(crossWindowEnabled = true, samsungAvailable = true)
        )
        assertEquals(
            WindowBlurTier.Samsung,
            WindowBlurMath.chooseTier(crossWindowEnabled = false, samsungAvailable = true)
        )
        assertEquals(
            WindowBlurTier.Solid,
            WindowBlurMath.chooseTier(crossWindowEnabled = false, samsungAvailable = false)
        )
        assertEquals(
            WindowBlurTier.Solid,
            WindowBlurMath.chooseTier(
                crossWindowEnabled = true,
                samsungAvailable = true,
                forced = WindowBlurTier.Solid
            )
        )
    }

    @Test
    fun mapsSamsungRadiusAndNeverReturnsZeroWhileVisible() {
        assertEquals(300, WindowBlurMath.samsungRadius(androidPx = 100f, androidMaxPx = 100f, fade = 1f))
        assertEquals(150, WindowBlurMath.samsungRadius(androidPx = 50f, androidMaxPx = 100f, fade = 1f))
        assertEquals(1, WindowBlurMath.samsungRadius(androidPx = 0f, androidMaxPx = 100f, fade = 1f))
        assertEquals(1, WindowBlurMath.samsungRadius(androidPx = 50f, androidMaxPx = 100f, fade = 0f))
        assertEquals(1, WindowBlurMath.samsungRadius(androidPx = 50f, androidMaxPx = 0f, fade = 1f))
    }

    @Test
    fun computesHeightFadeCurve() {
        assertEquals(0f, WindowBlurMath.heightFade(0.20f), 0.001f)
        assertEquals(0f, WindowBlurMath.heightFade(0.30f), 0.001f)
        assertEquals(0.5f, WindowBlurMath.heightFade(0.45f), 0.001f)
        assertEquals(1f, WindowBlurMath.heightFade(0.60f), 0.001f)
        assertEquals(1f, WindowBlurMath.heightFade(0.95f), 0.001f)
    }
}
