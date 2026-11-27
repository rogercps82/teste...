package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutovexInsetFieldGeometryTest {

    private fun assertGeometryInvariants(geometry: RecessedCavityGeometry) {
        assertTrue(geometry.width.isFinite() && geometry.width > 4f)
        assertTrue(geometry.height.isFinite() && geometry.height > 4f)
        assertTrue(geometry.cornerRadius.isFinite() && geometry.cornerRadius >= 0f)
        assertTrue(geometry.cornerRadius <= minOf(geometry.width, geometry.height) * 0.44f + 1e-4f)
        assertTrue(geometry.topGrooveHeight.isFinite() && geometry.topGrooveHeight >= 0f)
        assertTrue(geometry.topShadowHeight.isFinite() && geometry.topShadowHeight >= 0f)
        assertTrue(geometry.leftGrooveWidth.isFinite() && geometry.leftGrooveWidth >= 0f)
        assertTrue(geometry.leftShadowWidth.isFinite() && geometry.leftShadowWidth >= 0f)
        assertTrue(geometry.focusGlowFraction.isFinite() && geometry.focusGlowFraction in 0f..1f)
        assertTrue(geometry.focusGlowRadius.isFinite() && geometry.focusGlowRadius >= 0f)
        assertTrue(geometry.insetX.isFinite() && geometry.insetX in 0f..(geometry.width * 0.28f + 1e-4f))
        assertTrue(geometry.insetY.isFinite() && geometry.insetY in 0f..(geometry.height * 0.28f + 1e-4f))

        if (geometry.drawBottomCatchlight) {
            assertTrue(geometry.bottomCatchStartX >= 0f)
            assertTrue(geometry.bottomCatchEndX <= geometry.width)
            assertTrue(geometry.bottomCatchEndX > geometry.bottomCatchStartX)
            assertTrue(geometry.bottomCatchY in 0f..geometry.height)
        }
        if (geometry.drawRightCatchlight) {
            assertTrue(geometry.rightCatchStartY >= 0f)
            assertTrue(geometry.rightCatchEndY <= geometry.height)
            assertTrue(geometry.rightCatchEndY > geometry.rightCatchStartY)
            assertTrue(geometry.rightCatchX in 0f..geometry.width)
        }
        if (geometry.drawBorder) {
            assertTrue(geometry.borderWidth > 0f)
            assertTrue(geometry.borderHeight > 0f)
            assertTrue(geometry.borderCornerRadius >= 0f)
            assertTrue(
                geometry.borderCornerRadius <= minOf(geometry.borderWidth, geometry.borderHeight) * 0.5f + 1e-4f
            )
        }
    }

    @Test
    fun reproducesExactMotoE20CrashCondition_max728LessThanMin875_withoutThrowing() {
        // Moto E20 (280 dpi -> density = 1.75f):
        // min = 5.dp = 5 * 1.75 = 8.75f
        // max = h * 0.28f = 26.0f * 0.28f = 7.28f (< 8.75f -> antes lançava IllegalArgumentException na linha 495)
        val density = 1.75f
        val widthPx = 180f
        val heightPx = 26f
        assertEquals(8.75f, 5f * density, 1e-5f)
        assertEquals(7.28f, heightPx * 0.28f, 1e-5f)

        val geometry = computeRecessedCavityGeometry(
            width = widthPx,
            height = heightPx,
            cornerPx = 6f * density,
            insetTokenCornerPx = 10f * density,
            density = density,
            focusGlowFraction = 0.55f
        )

        assertNotNull(geometry)
        geometry!!
        assertGeometryInvariants(geometry)
        assertEquals(7.28f, geometry.insetY, 1e-4f)
        assertEquals(11.44f, geometry.cornerRadius, 1e-4f)
        assertTrue(geometry.drawBottomCatchlight)
        assertTrue(geometry.drawRightCatchlight)
        assertTrue(geometry.drawBorder)
    }

    @Test
    fun normalInterval_preservesExactOriginalVisualDimensions() {
        val density = 2.0f
        val widthPx = 600f // 300dp
        val heightPx = 96f // 48dp
        val tokenCornerPx = 10f * density // 20px

        val geometry = computeRecessedCavityGeometry(
            width = widthPx,
            height = heightPx,
            cornerPx = 6f * density,
            insetTokenCornerPx = tokenCornerPx,
            density = density,
            focusGlowFraction = 0.55f
        )!!

        assertGeometryInvariants(geometry)
        assertEquals(20f, geometry.cornerRadius, 1e-4f)
        assertEquals(20f, geometry.insetX, 1e-4f)
        assertEquals(20f, geometry.insetY, 1e-4f)
        assertEquals(6f, geometry.topGrooveHeight, 1e-4f)
        assertEquals(24f, geometry.topShadowHeight, 1e-4f)
        assertEquals(5f, geometry.leftGrooveWidth, 1e-4f)
        assertEquals(19f, geometry.leftShadowWidth, 1e-4f)
        assertTrue(geometry.drawBottomCatchlight)
        assertTrue(geometry.drawRightCatchlight)
        assertTrue(geometry.drawBorder)
    }

    @Test
    fun reducedWidth_handlesNarrowFieldWithoutInversionOrCrash() {
        val density = 2.0f
        listOf(5f, 10f, 18f, 25f, 35f).forEach { w ->
            val geometry = computeRecessedCavityGeometry(
                width = w,
                height = 96f,
                cornerPx = 6f * density,
                insetTokenCornerPx = 10f * density,
                density = density,
                focusGlowFraction = 0.55f
            )
            assertNotNull("Expected valid geometry for width=$w", geometry)
            assertGeometryInvariants(geometry!!)
        }
    }

    @Test
    fun reducedHeight_handlesCompactHeightWithControlledDegradation() {
        val density = 1.75f
        listOf(4.5f, 8f, 14f, 20f, 26f, 31f).forEach { h ->
            val geometry = computeRecessedCavityGeometry(
                width = 240f,
                height = h,
                cornerPx = 6f * density,
                insetTokenCornerPx = 10f * density,
                density = density,
                focusGlowFraction = 0f
            )
            assertNotNull("Expected valid geometry for height=$h", geometry)
            assertGeometryInvariants(geometry!!)
        }

        // Altura muito reduzida (5px com density=3f) degrada catchlights sem falhar
        val tiny = computeRecessedCavityGeometry(
            width = 120f,
            height = 5f,
            cornerPx = 18f,
            insetTokenCornerPx = 30f,
            density = 3.0f,
            focusGlowFraction = 1f
        )!!
        assertGeometryInvariants(tiny)
        assertFalse(tiny.drawBottomCatchlight)
        assertFalse(tiny.drawRightCatchlight)
    }

    @Test
    fun differentAspectRatios_maintainValidGeometry() {
        val cases = listOf(
            800f to 12f,   // faixa ultra-larga
            12f to 400f,   // coluna estreita alta
            16f to 16f,    // quadrado compacto
            360f to 48f,   // campo padrão
            1200f to 420f  // card grande tablet
        )
        cases.forEach { (w, h) ->
            val geometry = computeRecessedCavityGeometry(
                width = w,
                height = h,
                cornerPx = 12f,
                insetTokenCornerPx = 20f,
                density = 2.0f,
                focusGlowFraction = 0.8f
            )
            assertNotNull(geometry)
            assertGeometryInvariants(geometry!!)
        }
    }

    @Test
    fun coincidentMinAndMaxBounds_resolveCleanlyWithoutEmptyRangeError() {
        val density = 1.75f
        // Exatamente onde maxInset == minInset (w * 0.28f == 5 * density => w = 31.25f)
        val exactInsetDim = (5f * density) / 0.28f
        // Exatamente onde maxCornerRadius == minCornerRadius (dim * 0.44f == 6 * density)
        val exactCornerDim = (6f * density) / 0.44f

        listOf(
            exactInsetDim to exactInsetDim,
            exactCornerDim to exactCornerDim,
            exactInsetDim to exactCornerDim,
            exactCornerDim to exactInsetDim
        ).forEach { (w, h) ->
            val geometry = computeRecessedCavityGeometry(
                width = w,
                height = h,
                cornerPx = 6f * density,
                insetTokenCornerPx = 10f * density,
                density = density,
                focusGlowFraction = 0.5f
            )
            assertNotNull(geometry)
            assertGeometryInvariants(geometry!!)
        }
    }

    @Test
    fun insufficientAndNonFiniteDimensions_returnNullOrSanitizeSafely() {
        assertNull(computeRecessedCavityGeometry(0f, 48f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(100f, 0f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(-10f, 48f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(4f, 48f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(100f, 4f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(Float.NaN, 48f, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(100f, Float.POSITIVE_INFINITY, 12f, 20f, 2f, 0f))
        assertNull(computeRecessedCavityGeometry(100f, 48f, 12f, 20f, 0f, 0f))
        assertNull(computeRecessedCavityGeometry(100f, 48f, 12f, 20f, Float.NaN, 0f))

        // Parâmetros secundários NaN/negativos não devem causar exceção
        val sanitized = computeRecessedCavityGeometry(
            width = 120f,
            height = 48f,
            cornerPx = Float.NaN,
            insetTokenCornerPx = -10f,
            density = 1.75f,
            focusGlowFraction = Float.NaN
        )!!
        assertGeometryInvariants(sanitized)
        assertEquals(0f, sanitized.focusGlowFraction, 1e-5f)
    }

    @Test
    fun safeCoerceIn_neverThrowsAcrossInvertedAndNonFiniteRanges() {
        assertEquals(7.28f, safeCoerceIn(11.44f, 8.75f, 7.28f), 1e-5f)
        assertEquals(0f, safeCoerceIn(5f, 10f, -2f), 1e-5f)
        assertEquals(0f, safeCoerceIn(Float.NaN, Float.NaN, Float.NaN), 1e-5f)
        assertEquals(5f, safeCoerceIn(Float.POSITIVE_INFINITY, 2f, 5f), 1e-5f)
        assertEquals(2f, safeCoerceIn(Float.NEGATIVE_INFINITY, 2f, 5f), 1e-5f)
    }

    @Test
    fun allScreenDensitiesAndCompactDimensions_passAllGeometricInvariants() {
        val densities = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.625f, 3.0f, 3.5f, 4.0f)
        val dimensions = listOf(4.1f, 6f, 10f, 15f, 20f, 26f, 32f, 48f, 96f, 320f)

        for (density in densities) {
            for (w in dimensions) {
                for (h in dimensions) {
                    val geometry = computeRecessedCavityGeometry(
                        width = w,
                        height = h,
                        cornerPx = 6f * density,
                        insetTokenCornerPx = 10f * density,
                        density = density,
                        focusGlowFraction = 0.55f
                    )
                    assertNotNull("density=$density w=$w h=$h", geometry)
                    assertGeometryInvariants(geometry!!)
                }
            }
        }
    }
}
