package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.domain.model.FuelFamily
import com.example.domain.model.FuelSubtype
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes direcionados da Restauração Visual Industrial + Paleta Seletiva por Combustível:
 * - Valida os 7 códigos hexadecimais oficiais de combustível em [FuelVisualTheme] e [AutovexFuelPalette].
 * - Garante preservação das 5 imagens existentes por combustível (`img_splash_*`).
 * - Garante distinção visual da Gasolina Aditivada (#79502F) sem alterar a família estatística GASOLINA.
 * - Garante que os tokens de superfície industrial sejam opacos (sem vidro translúcido verde).
 */
class IndustrialVisualAndFuelPaletteTest {

    @Test
    fun fuelVisualTheme_exposesExactSelectiveHexColorsForAllSevenCategories() {
        assertEquals(Color(0xFFFF7900), FuelVisualTheme.fromFuelName("Gasolina Comum").primary)
        assertEquals(Color(0xFFFF7900), FuelVisualTheme.fromFuelName("Gasolina").primary)
        assertEquals(Color(0xFF79502F), FuelVisualTheme.fromFuelName("Gasolina Aditivada").primary)
        assertEquals(Color(0xFF35A86B), FuelVisualTheme.fromFuelName("Etanol").primary)
        assertEquals(Color(0xFF35A86B), FuelVisualTheme.fromFuelName("Álcool").primary)
        assertEquals(Color(0xFF3688C9), FuelVisualTheme.fromFuelName("Diesel S10").primary)
        assertEquals(Color(0xFF20BFCB), FuelVisualTheme.fromFuelName("GNV").primary)
        assertEquals(Color(0xFFA879D6), FuelVisualTheme.fromFuelName("Hidrogênio").primary)
        assertEquals(Color(0xFFA879D6), FuelVisualTheme.fromFuelName("Podium Especial").primary)
        assertEquals(Color(0xFFAEB5BA), FuelVisualTheme.fromFuelName(null).primary)
        assertEquals(Color(0xFFAEB5BA), FuelVisualTheme.fromFuelName("Misto").primary)
    }

    @Test
    fun autovexFuelPalette_matchesFuelVisualThemeExactHexColors() {
        assertEquals(Color(0xFFFF7900), AutovexFuelPalette.forFuelName("Gasolina Comum").accent)
        assertEquals(Color(0xFF79502F), AutovexFuelPalette.forFuelName("Gasolina Aditivada").accent)
        assertEquals(Color(0xFF35A86B), AutovexFuelPalette.forFuelName("Etanol").accent)
        assertEquals(Color(0xFF3688C9), AutovexFuelPalette.forFuelName("Diesel").accent)
        assertEquals(Color(0xFF20BFCB), AutovexFuelPalette.forFuelName("GNV").accent)
        assertEquals(Color(0xFFA879D6), AutovexFuelPalette.forFuelName("Elétrico").accent)
        assertEquals(Color(0xFFAEB5BA), AutovexFuelPalette.forFuelName("").accent)
    }

    @Test
    fun fuelVisualTheme_preservesAllExistingFuelDrawables_andDistinguishesAditivadaAndOutros() {
        val gasolinaComum = FuelVisualTheme.fromFuelName("Gasolina Comum")
        val gasolinaAditivada = FuelVisualTheme.fromFuelName("Gasolina Aditivada")
        val etanol = FuelVisualTheme.fromFuelName("Etanol")
        val diesel = FuelVisualTheme.fromFuelName("Diesel")
        val gnv = FuelVisualTheme.fromFuelName("GNV")
        val outros = FuelVisualTheme.fromFuelName("Hidrogênio")
        val neutro = FuelVisualTheme.fromFuelName(null)

        assertEquals(R.drawable.img_splash_gasolina, gasolinaComum.imageRes)
        assertEquals(R.drawable.img_splash_gasolina, gasolinaAditivada.imageRes)
        assertEquals(R.drawable.img_splash_etanol, etanol.imageRes)
        assertEquals(R.drawable.img_splash_diesel, diesel.imageRes)
        assertEquals(R.drawable.img_splash_gnv, gnv.imageRes)
        assertEquals(R.drawable.img_splash_autovex_neutral, outros.imageRes)
        assertEquals(R.drawable.img_splash_autovex_neutral, neutro.imageRes)

        assertEquals(Color.Transparent, gasolinaComum.imageTintOverlay)
        assertTrue(gasolinaAditivada.imageTintOverlay.alpha > 0f)
        assertTrue(outros.imageTintOverlay.alpha > 0f)
        assertNotEquals(gasolinaComum.primary, gasolinaAditivada.primary)
    }

    @Test
    fun gasolinaAditivada_keepsSameStatisticalFamilyAsGasolinaComum() {
        assertEquals(FuelFamily.GASOLINA, FuelSubtype.GASOLINA_COMUM.family)
        assertEquals(FuelFamily.GASOLINA, FuelSubtype.GASOLINA_ADITIVADA.family)
    }

    @Test
    fun industrialSurfaceTokens_areOpaqueWithoutGlassmorphism() {
        assertEquals(1f, AutovexColors.BackgroundPrimary.alpha, 0.001f)
        assertEquals(1f, AutovexColors.SurfaceCard.alpha, 0.001f)
        assertEquals(1f, AutovexColors.SurfaceInset.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.GlassSurfaceTop.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.GlassSurfaceMid.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.GlassSurfaceBottom.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.InsetBedTop.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.InsetBedMid.alpha, 0.001f)
        assertEquals(1f, AutovexLiquidGlassTokens.InsetBedBottom.alpha, 0.001f)
    }
}
