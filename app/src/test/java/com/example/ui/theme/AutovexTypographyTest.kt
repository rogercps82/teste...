package com.example.ui.theme

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Validação da Identidade Tipográfica Automotiva Premium do AUTOVEX 2.0 (Fase 1 — P0-01):
 * (Oxanium + Rajdhani + Inter para textos globais e cavidades + Orbitron tabular aprovado):
 * - Confirma empacotamento 100% offline dos 20 arquivos .ttf em res/font com cabeçalho TrueType válido.
 * - Confirma cobertura integral dos 15 slots Material 3 em [AutovexTypography] sem fallback para Roboto.
 * - Confirma Inter em bodyLarge, bodyMedium, bodySmall, labelMedium e labelSmall.
 * - Confirma mapeamento exato de pesos em Oxanium, Rajdhani, Orbitron e Inter (400/500/600).
 * - Confirma escalas refinadas de leitura, estilos numéricos e tipografia de cavidades [AutovexCavityTypography].
 * - Valida renderização no Compose sob [AutovexTheme] em perfil compacto 360dp (Android 11 / API 30).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexTypographyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allTwentyBundledFontResources_existOfflineAndHaveValidTrueTypeHeaders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bundledFonts = listOf(
            "oxanium_extralight" to R.font.oxanium_extralight,
            "oxanium_regular" to R.font.oxanium_regular,
            "oxanium_medium" to R.font.oxanium_medium,
            "oxanium_semibold" to R.font.oxanium_semibold,
            "oxanium_bold" to R.font.oxanium_bold,
            "oxanium_extrabold" to R.font.oxanium_extrabold,
            "rajdhani_light" to R.font.rajdhani_light,
            "rajdhani_regular" to R.font.rajdhani_regular,
            "rajdhani_medium" to R.font.rajdhani_medium,
            "rajdhani_semibold" to R.font.rajdhani_semibold,
            "rajdhani_bold" to R.font.rajdhani_bold,
            "orbitron_regular" to R.font.orbitron_regular,
            "orbitron_medium" to R.font.orbitron_medium,
            "orbitron_semibold" to R.font.orbitron_semibold,
            "orbitron_bold" to R.font.orbitron_bold,
            "orbitron_extrabold" to R.font.orbitron_extrabold,
            "orbitron_black" to R.font.orbitron_black,
            "inter_regular" to R.font.inter_regular,
            "inter_medium" to R.font.inter_medium,
            "inter_semibold" to R.font.inter_semibold
        )

        assertEquals(20, bundledFonts.size)

        bundledFonts.forEach { (name, resId) ->
            assertNotEquals("Resource ID inválido para $name", 0, resId)
            val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
            assertTrue("Arquivo de fonte $name está vazio ou corrompido (${bytes.size} bytes)", bytes.size > 10_000)

            val isTrueType = bytes[0] == 0x00.toByte() &&
                bytes[1] == 0x01.toByte() &&
                bytes[2] == 0x00.toByte() &&
                bytes[3] == 0x00.toByte()
            val isOpenType = bytes[0] == 'O'.code.toByte() &&
                bytes[1] == 'T'.code.toByte() &&
                bytes[2] == 'T'.code.toByte() &&
                bytes[3] == 'O'.code.toByte()
            assertTrue("Assinatura SFNT/TTF inválida em $name", isTrueType || isOpenType)
        }
    }

    @Test
    fun autovexTypography_bindsAllFifteenMaterial3SlotsWithoutDefaultFallback() {
        val slots = listOf(
            "displayLarge" to (AutovexTypography.displayLarge to OxaniumFontFamily),
            "displayMedium" to (AutovexTypography.displayMedium to OxaniumFontFamily),
            "displaySmall" to (AutovexTypography.displaySmall to OxaniumFontFamily),
            "headlineLarge" to (AutovexTypography.headlineLarge to RajdhaniFontFamily),
            "headlineMedium" to (AutovexTypography.headlineMedium to RajdhaniFontFamily),
            "headlineSmall" to (AutovexTypography.headlineSmall to RajdhaniFontFamily),
            "titleLarge" to (AutovexTypography.titleLarge to RajdhaniFontFamily),
            "titleMedium" to (AutovexTypography.titleMedium to RajdhaniFontFamily),
            "titleSmall" to (AutovexTypography.titleSmall to RajdhaniFontFamily),
            "bodyLarge" to (AutovexTypography.bodyLarge to InterFontFamily),
            "bodyMedium" to (AutovexTypography.bodyMedium to InterFontFamily),
            "bodySmall" to (AutovexTypography.bodySmall to InterFontFamily),
            "labelLarge" to (AutovexTypography.labelLarge to RajdhaniFontFamily),
            "labelMedium" to (AutovexTypography.labelMedium to InterFontFamily),
            "labelSmall" to (AutovexTypography.labelSmall to InterFontFamily)
        )

        assertEquals(15, slots.size)
        slots.forEach { (slotName, pair) ->
            val (style, expectedFamily) = pair
            assertNotNull("Slot $slotName sem fontFamily", style.fontFamily)
            assertNotEquals("Slot $slotName usa FontFamily.Default", FontFamily.Default, style.fontFamily)
            assertEquals("Família inesperada no slot $slotName", expectedFamily, style.fontFamily)
        }
    }

    @Test
    fun fontFamilies_mapHeavyWeightsWithoutFauxBold() {
        val oxaniumFonts = (OxaniumFontFamily as FontListFontFamily).fonts.filterIsInstance<ResourceFont>()
        val rajdhaniFonts = (RajdhaniFontFamily as FontListFontFamily).fonts.filterIsInstance<ResourceFont>()
        val orbitronFonts = (OrbitronFontFamily as FontListFontFamily).fonts.filterIsInstance<ResourceFont>()
        val interFonts = (InterFontFamily as FontListFontFamily).fonts.filterIsInstance<ResourceFont>()

        assertEquals(
            R.font.oxanium_extrabold,
            oxaniumFonts.first { it.weight == FontWeight.Black }.resId
        )
        assertEquals(
            R.font.oxanium_extralight,
            oxaniumFonts.first { it.weight == FontWeight.ExtraLight }.resId
        )
        assertEquals(
            R.font.rajdhani_bold,
            rajdhaniFonts.first { it.weight == FontWeight.ExtraBold }.resId
        )
        assertEquals(
            R.font.rajdhani_bold,
            rajdhaniFonts.first { it.weight == FontWeight.Black }.resId
        )
        assertEquals(R.font.orbitron_regular, orbitronFonts.first { it.weight == FontWeight.Normal }.resId)
        assertEquals(R.font.orbitron_medium, orbitronFonts.first { it.weight == FontWeight.Medium }.resId)
        assertEquals(R.font.orbitron_semibold, orbitronFonts.first { it.weight == FontWeight.SemiBold }.resId)
        assertEquals(R.font.orbitron_bold, orbitronFonts.first { it.weight == FontWeight.Bold }.resId)
        assertEquals(R.font.orbitron_extrabold, orbitronFonts.first { it.weight == FontWeight.ExtraBold }.resId)
        assertEquals(R.font.orbitron_black, orbitronFonts.first { it.weight == FontWeight.Black }.resId)

        assertEquals(R.font.inter_regular, interFonts.first { it.weight == FontWeight.Normal }.resId)
        assertEquals(R.font.inter_medium, interFonts.first { it.weight == FontWeight.Medium }.resId)
        assertEquals(R.font.inter_semibold, interFonts.first { it.weight == FontWeight.SemiBold }.resId)
        assertEquals(R.font.inter_semibold, interFonts.first { it.weight == FontWeight.Bold }.resId)
    }

    @Test
    fun autovexTypography_appliesRefinedReadableScaleAndLineHeights() {
        assertTrue(AutovexTypography.bodyLarge.fontSize >= 15.sp)
        assertTrue(AutovexTypography.bodyMedium.fontSize >= 14.sp)
        assertTrue(AutovexTypography.bodySmall.fontSize >= 12.5.sp)
        assertTrue(AutovexTypography.labelMedium.fontSize >= 12.5.sp)
        assertTrue(AutovexTypography.labelSmall.fontSize >= 11.5.sp)
        assertTrue(AutovexTypography.bodyMedium.lineHeight >= 21.sp)
        assertTrue(AutovexTypography.bodySmall.lineHeight >= 18.5.sp)
    }

    @Test
    fun autovexNumericTypography_exposesAutomotiveDigitalAndTabularStyles() {
        assertEquals(OxaniumFontFamily, AutovexNumericTypography.odometerHero.fontFamily)
        assertEquals(OxaniumFontFamily, AutovexNumericTypography.kpiValue.fontFamily)
        assertEquals(OxaniumFontFamily, AutovexNumericTypography.autonomyValue.fontFamily)
        assertEquals(OxaniumFontFamily, AutovexNumericTypography.plateCode.fontFamily)
        assertEquals(OrbitronFontFamily, AutovexNumericTypography.tabularAmount.fontFamily)
        assertEquals("tnum", AutovexNumericTypography.tabularAmount.fontFeatureSettings)

        assertEquals(InterFontFamily, AutovexCavityTypography.infoSecondary.fontFamily)
        assertEquals(FontWeight.Normal, AutovexCavityTypography.infoSecondary.fontWeight)
        assertEquals(InterFontFamily, AutovexCavityTypography.infoPrimary.fontFamily)
        assertEquals(FontWeight.Medium, AutovexCavityTypography.infoPrimary.fontWeight)
        assertEquals(InterFontFamily, AutovexCavityTypography.infoLabel.fontFamily)
        assertEquals(FontWeight.SemiBold, AutovexCavityTypography.infoLabel.fontWeight)
    }

    @Test
    fun autovexTheme_providesCustomAutomotiveTypographyInComposeHierarchy() {
        var resolvedDisplayFamily: FontFamily? = null
        var resolvedTitleFamily: FontFamily? = null
        var resolvedBodyFamily: FontFamily? = null
        var resolvedLabelLargeFamily: FontFamily? = null

        composeRule.setContent {
            AutovexTheme {
                resolvedDisplayFamily = MaterialTheme.typography.displayLarge.fontFamily
                resolvedTitleFamily = MaterialTheme.typography.titleMedium.fontFamily
                resolvedBodyFamily = MaterialTheme.typography.bodyMedium.fontFamily
                resolvedLabelLargeFamily = MaterialTheme.typography.labelLarge.fontFamily

                Column {
                    Text(
                        text = "128.450 KM",
                        style = AutovexNumericTypography.odometerHero,
                        modifier = Modifier.testTag("typo_odometer_sample")
                    )
                    Text(
                        text = "PAINEL AUTOVEX 2.0",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag("typo_title_sample")
                    )
                    Text(
                        text = "Calibração concluída • Autonomia urbana",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("typo_info_sample")
                    )
                    Text(
                        text = "R$ 245,80",
                        style = AutovexNumericTypography.tabularAmount,
                        modifier = Modifier.testTag("typo_amount_sample")
                    )
                }
            }
        }

        composeRule.waitForIdle()

        assertEquals(OxaniumFontFamily, resolvedDisplayFamily)
        assertEquals(RajdhaniFontFamily, resolvedTitleFamily)
        assertEquals(InterFontFamily, resolvedBodyFamily)
        assertEquals(RajdhaniFontFamily, resolvedLabelLargeFamily)

        composeRule.onNodeWithTag("typo_odometer_sample").assertIsDisplayed()
        composeRule.onNodeWithTag("typo_title_sample").assertIsDisplayed()
        composeRule.onNodeWithTag("typo_info_sample").assertIsDisplayed()
        composeRule.onNodeWithTag("typo_amount_sample").assertIsDisplayed()
    }
}
