package com.example.ui.components.gauge

import android.app.Application
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.OpeningEfficiencyGaugeState
import com.example.domain.model.SmartOpeningTelemetry
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningUiState
import androidx.compose.ui.graphics.luminance
import com.example.ui.components.FuelEfficiencySpeedometerCard
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h840dp")
class SportPremiumConsumptionGaugeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun scaleGeometry_preservesStrict0To30RangeAndUniformAngles() {
        assertEquals(listOf(0, 5, 10, 15, 20, 25, 30), SportGaugeMath.majorScaleValues)
        assertFalse(SportGaugeMath.majorScaleValues.contains(35))
        assertFalse(SportGaugeMath.majorScaleValues.contains(40))

        // 0..30 em arco simétrico de 270° (135° -> 405°, 45° a cada 5 km/L)
        assertEquals(135f, SportGaugeMath.valueToAngleDeg(0.0), 0.001f)
        assertEquals(180f, SportGaugeMath.valueToAngleDeg(5.0), 0.001f)
        assertEquals(225f, SportGaugeMath.valueToAngleDeg(10.0), 0.001f)
        assertEquals(270f, SportGaugeMath.valueToAngleDeg(15.0), 0.001f)
        assertEquals(315f, SportGaugeMath.valueToAngleDeg(20.0), 0.001f)
        assertEquals(360f, SportGaugeMath.valueToAngleDeg(25.0), 0.001f)
        assertEquals(405f, SportGaugeMath.valueToAngleDeg(30.0), 0.001f)

        // Valores acima de 30 ficam clampados no limite superior da escala sem extrapolar o arco
        assertEquals(405f, SportGaugeMath.valueToAngleDeg(34.5), 0.001f)
        assertEquals(135f, SportGaugeMath.valueToAngleDeg(-2.0), 0.001f)
    }

    @Test
    fun consumptionClassification_coversAllFourBandsWithoutOverlap() {
        // Sem medição
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, SportGaugeMath.classifyConsumption(null))
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, SportGaugeMath.classifyConsumption(Double.NaN))

        // 0 a 5 km/L -> Consumo elevado (Vermelho)
        assertEquals(ConsumptionClassificationBand.HIGH_CONSUMPTION, SportGaugeMath.classifyConsumption(0.0))
        assertEquals(ConsumptionClassificationBand.HIGH_CONSUMPTION, SportGaugeMath.classifyConsumption(3.2))
        assertEquals(ConsumptionClassificationBand.HIGH_CONSUMPTION, SportGaugeMath.classifyConsumption(5.0))

        // Acima de 5 até 10 km/L -> Consumo médio (Laranja)
        assertEquals(ConsumptionClassificationBand.MEDIUM_CONSUMPTION, SportGaugeMath.classifyConsumption(5.1))
        assertEquals(ConsumptionClassificationBand.MEDIUM_CONSUMPTION, SportGaugeMath.classifyConsumption(8.4))
        assertEquals(ConsumptionClassificationBand.MEDIUM_CONSUMPTION, SportGaugeMath.classifyConsumption(10.0))

        // Acima de 10 até 15 km/L -> Consumo normal (Verde)
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(10.1))
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(12.7))
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(15.0))

        // Acima de 15 até 30 km/L -> Ótimo consumo (Azul)
        assertEquals(ConsumptionClassificationBand.OPTIMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(15.1))
        assertEquals(ConsumptionClassificationBand.OPTIMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(22.0))
        assertEquals(ConsumptionClassificationBand.OPTIMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(30.0))
        assertEquals(ConsumptionClassificationBand.OPTIMAL_CONSUMPTION, SportGaugeMath.classifyConsumption(32.5))
    }

    @Test
    fun scrollVisibilityHysteresis_handlesBothEntryDirectionsAndPreventsEdgeFlapping() {
        // Fora abaixo da viewport (0% visível)
        val fracOffBottom = ScrollVisibilityHysteresis.computeVisibleFraction(
            itemTopInScrollPx = 900f,
            itemHeightPx = 400f,
            scrollOffsetPx = 0f,
            viewportHeightPx = 800f
        )
        assertEquals(0f, fracOffBottom, 0.001f)
        assertFalse(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = false, visibleFraction = fracOffBottom))

        // Pequena aparição na borda (15% < 25%) ainda não dispara
        assertFalse(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = false, visibleFraction = 0.15f))

        // Entrada efetiva (>= 25%) dispara
        assertTrue(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = false, visibleFraction = 0.25f))

        // Pequeno recuo enquanto ainda parcialmente visível (12% > 1%) mantém visível sem reiniciar
        assertTrue(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = true, visibleFraction = 0.12f))

        // Saída completa (0% <= 1%) rearma o estado para futura reentrada
        assertFalse(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = true, visibleFraction = 0f))

        // Reentrada vinda da parte superior (card entrando por cima ao rolar para cima)
        val fracEnteringFromTop = ScrollVisibilityHysteresis.computeVisibleFraction(
            itemTopInScrollPx = -260f,
            itemHeightPx = 400f,
            scrollOffsetPx = 0f,
            viewportHeightPx = 800f
        )
        assertEquals(0.35f, fracEnteringFromTop, 0.001f)
        assertTrue(ScrollVisibilityHysteresis.nextVisibilityState(wasVisible = false, visibleFraction = fracEnteringFromTop))
    }

    @Test
    fun coordinatedAnimation_executesElectronicStartupAnd0To30To0ToTarget_andSyncsPointerDigitalAndFourMarkers() {
        composeRule.mainClock.autoAdvance = false

        var observedController: SportGaugeAnimationController? = null

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides true) {
                    val controller = rememberSportGaugeAnimationController(
                        realAverageKmL = 15.0,
                        isLoading = false,
                        isVisibleInViewport = true,
                        motionEnabled = true
                    )
                    observedController = controller
                }
            }
        }

        // ETAPA 0 — Electronic Startup (~2.200 ms): iluminação interna, HUD, pulso ciano e escala acendendo com ponteiro em 0
        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.waitForIdle()
        val ctrl = requireNotNull(observedController)
        assertEquals(SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)
        assertEquals("0,0", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)
        assertTrue("Elementos HUD deveriam estar acendendo suavemente no Electronic Startup", ctrl.hudWakeProgress > 0.25f)
        assertTrue("Pulso azul-ciano deveria estar ativo durante Electronic Startup", ctrl.ignitionPulseProgress > 0.05f && ctrl.ignitionPulseProgress < 0.98f)
        assertTrue("Pulso resolvido deveria estar ativo durante a partida", SportGaugeLighting.resolveIgnitionPulse(ctrl.ignitionPulseProgress).isActive)
        assertTrue("Iluminação progressiva da escala deveria estar em curso", ctrl.scaleWakeProgress > 0.05f)

        // Ainda dentro do Electronic Startup em t = 1.900 ms (ponteiro ainda não iniciou varredura)
        composeRule.mainClock.advanceTimeBy(950L) // t = 1.900 ms
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)

        // ETAPA 1 — Início da varredura 0 -> 30 (após 2.200 ms de Startup): pulso encerrado definitivamente
        composeRule.mainClock.advanceTimeBy(450L) // t = 2.350 ms
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX, ctrl.phase)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)
        assertEquals(1f, ctrl.hudWakeProgress, 0.001f)
        assertEquals(1f, ctrl.scaleWakeProgress, 0.001f)
        assertEquals(1f, ctrl.displayWakeProgress, 0.001f)
        assertEquals("0,0", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Pico da Etapa 1 (2.200 + 2.200 = 4.400 ms): ponteiro alcança 30 km/L
        composeRule.mainClock.advanceTimeBy(2100L) // t = 4.450 ms
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro perto do topo (30 km/L), mas estava em ${ctrl.needleKmL}",
            ctrl.needleKmL >= 29.0f
        )

        // Etapa 2 — Retorno suave 30 -> 0 (4.400 + 120 + 2.800 = 7.320 ms) + pausa de 350 ms em zero
        composeRule.mainClock.advanceTimeBy(2950L) // t = 7.400 ms (dentro da pausa de 350 ms em zero)
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro retornado ao zero durante a pausa de 350 ms, mas estava em ${ctrl.needleKmL}",
            ctrl.needleKmL <= 0.5f
        )

        // Meio da Etapa 3 — Subida sincronizada 1:1 de 1.600 ms (inicia em ~7.670 ms)
        composeRule.mainClock.advanceTimeBy(1050L) // t = 8.450 ms (~780 ms dentro dos 1.600 ms)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE, ctrl.phase)
        val midDigital = ctrl.currentDigitalKmL ?: 0.0
        assertTrue("Digital deveria estar contando progressivamente entre 0 e 15, atual=$midDigital", midDigital > 0.5 && midDigital < 15.0)
        assertEquals(midDigital, ctrl.needleKmL.toDouble(), 0.15)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)

        // Conclusão da animação (~9.270 ms): ponteiro e digital travam em 15,0 + classificação Verde (Normal), sem animações residuais
        composeRule.mainClock.advanceTimeBy(1200L) // t = 9.650 ms
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.SETTLED, ctrl.phase)
        assertEquals(15.0f, ctrl.needleKmL, 0.001f)
        assertEquals(15.0, ctrl.currentDigitalKmL ?: -1.0, 0.001)
        assertEquals("15,0", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION, ctrl.activeClassificationBand)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)
        assertEquals(1, ctrl.animationRunCount)
    }

    @Test
    fun speedometerCard_animatesRenderedDigitalTextNodeProgressivelyDuringStage3() {
        composeRule.mainClock.autoAdvance = false

        val validState = OpeningEfficiencyGaugeState.ValidMeasurement(
            kmPerLiter = 15.0,
            fuelName = "Gasolina Comum",
            cycleNumber = 4,
            distanceKm = 600.0,
            totalLiters = 40.0,
            scaleMaxKmL = 30.0
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides true) {
                    FuelEfficiencySpeedometerCard(
                        gaugeState = validState,
                        isVisibleInViewport = true
                    )
                }
            }
        }

        fun readDigitalText(): String = composeRule
            .onNodeWithTag("speedometer_efficiency_value")
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .joinToString("") { it.text }

        // Durante Startup (2.200 ms) + início da Etapa 1 (varredura 0 -> 30), o visor digital permanece em 0,0
        composeRule.mainClock.advanceTimeBy(2500L)
        composeRule.waitForIdle()
        assertEquals("0,0", readDigitalText())

        // Avança até o meio da Etapa 3 (Startup 2200 + 2200 + 120 + 2800 + 350 = 7670 ms; +750 ms = 8420 ms)
        composeRule.mainClock.advanceTimeBy(5920L)
        composeRule.waitForIdle()
        val midText = readDigitalText()
        assertTrue(
            "O texto digital renderizado deveria estar em contagem intermediária entre 0,0 e 15,0, mas estava em '$midText'",
            midText != "0,0" && midText != "15,0" && midText != "--,-"
        )

        // Avança até concluir a Etapa 3: trava exatamente em 15,0
        composeRule.mainClock.advanceTimeBy(1400L)
        composeRule.waitForIdle()
        assertEquals("15,0", readDigitalText())
    }

    @Test
    fun recompositionWhileVisible_doesNotRestartAnimation_andNoMeasurementNeverInventsValues() {
        var triggerRecomposition by mutableIntStateOf(0)
        var latestRunCount = 0
        var gaugeState: OpeningEfficiencyGaugeState by mutableStateOf(
            OpeningEfficiencyGaugeState.InsufficientData()
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    val recompositionNonce = triggerRecomposition
                    FuelEfficiencySpeedometerCard(
                        gaugeState = gaugeState,
                        isVisibleInViewport = true,
                        onAnimationRunCountChanged = { latestRunCount = it },
                        modifier = Modifier.height((420 + (recompositionNonce % 2)).dp)
                    )
                }
            }
        }

        // Estado sem medição: exibe --,- e NÃO exibe classificação de consumo nem contagem fictícia
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        assertTrue(
            "Sem medição válida não deve exibir classificação de consumo no mostrador",
            composeRule.onAllNodesWithTag("speedometer_classification_badge").fetchSemanticsNodes().isEmpty()
        )
        assertEquals(0, latestRunCount)

        // Entra medição real de 18,4 km/L -> Ótimo consumo (Azul)
        composeRule.runOnIdle {
            gaugeState = OpeningEfficiencyGaugeState.ValidMeasurement(
                kmPerLiter = 18.4,
                fuelName = "Gasolina Comum",
                cycleNumber = 5,
                distanceKm = 552.0,
                totalLiters = 30.0,
                scaleMaxKmL = 30.0
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("18,4")
        composeRule.onNodeWithTag("speedometer_efficiency_unit").assertTextContains("km/L")
        composeRule.onNodeWithTag("speedometer_classification_badge").assertTextContains("ÓTIMO")
        assertEquals(1, latestRunCount)

        // Recomposições não relacionadas enquanto permanece visível NÃO reiniciam a animação
        composeRule.runOnIdle { triggerRecomposition += 1 }
        composeRule.waitForIdle()
        composeRule.runOnIdle { triggerRecomposition += 1 }
        composeRule.waitForIdle()
        assertEquals(1, latestRunCount)
    }

    @Test
    fun scrollControlledVisibility_startsBelowFold_triggersOnDown_resetsOnExit_andTriggersFromOppositeDirection() {
        val scrollState = ScrollState(0)
        var runCount = 0

        val validState = OpeningEfficiencyGaugeState.ValidMeasurement(
            kmPerLiter = 12.6,
            fuelName = "Gasolina Comum",
            cycleNumber = 3,
            distanceKm = 504.0,
            totalLiters = 40.0,
            scaleMaxKmL = 30.0
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    var viewportTopPx by remember { mutableStateOf(0f) }
                    var viewportHeightPx by remember { mutableStateOf(0f) }
                    var isGaugeVisible by remember { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                viewportTopPx = coords.positionInRoot().y
                                viewportHeightPx = coords.size.height.toFloat()
                            }
                            .verticalScroll(scrollState)
                    ) {
                        // Primeira tela completa acima do velocímetro
                        Spacer(modifier = Modifier.height(1050.dp))

                        FuelEfficiencySpeedometerCard(
                            gaugeState = validState,
                            isVisibleInViewport = isGaugeVisible,
                            onAnimationRunCountChanged = { runCount = it },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                if (viewportHeightPx > 0f) {
                                    val frac = ScrollVisibilityHysteresis.computeVisibleFraction(
                                        itemTopInScrollPx = coords.positionInRoot().y,
                                        itemHeightPx = coords.size.height.toFloat(),
                                        scrollOffsetPx = viewportTopPx,
                                        viewportHeightPx = viewportHeightPx
                                    )
                                    val next = ScrollVisibilityHysteresis.nextVisibilityState(
                                        wasVisible = isGaugeVisible,
                                        visibleFraction = frac
                                    )
                                    if (next != isGaugeVisible) {
                                        isGaugeVisible = next
                                    }
                                }
                            }
                        )

                        // Área extra abaixo para testar entrada pela direção oposta (subindo o scroll)
                        Spacer(modifier = Modifier.height(1200.dp))
                    }
                }
            }
        }

        // 1. Ao abrir no topo: velocímetro está abaixo da área visível -> animação NÃO disparada
        composeRule.waitForIdle()
        assertEquals(0, runCount)

        // 2. Rola para baixo até o velocímetro entrar na área visível -> dispara 1ª execução
        runBlocking { scrollState.scrollTo(scrollState.maxValue / 2) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_efficiency_speedometer").assertIsDisplayed()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("12,6")
        composeRule.onNodeWithTag("speedometer_classification_badge").assertTextContains("NORMAL")
        assertEquals(1, runCount)

        // 3. Pequeno movimento de scroll mantendo-o visível -> NÃO reinicia
        runBlocking { scrollState.scrollTo((scrollState.maxValue / 2) + 40) }
        composeRule.waitForIdle()
        assertEquals(1, runCount)

        // 4. Rola para cima até o topo (card sai completamente da área visível) -> prepara para nova execução
        runBlocking { scrollState.scrollTo(0) }
        composeRule.waitForIdle()
        assertEquals(1, runCount)

        // 5. Rola novamente para baixo -> executa novamente a sequência completa (2ª execução)
        runBlocking { scrollState.scrollTo(scrollState.maxValue / 2) }
        composeRule.waitForIdle()
        assertEquals(2, runCount)

        // 6. Rola até o fim da tela abaixo do velocímetro (card sai completamente por cima)
        runBlocking { scrollState.scrollTo(scrollState.maxValue) }
        composeRule.waitForIdle()
        assertEquals(2, runCount)

        // 7. Rola para cima entrando pela direção oposta -> executa novamente a sequência completa (3ª execução)
        runBlocking { scrollState.scrollTo(scrollState.maxValue / 2) }
        composeRule.waitForIdle()
        assertEquals(3, runCount)
    }

    @Test
    @Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
    fun smartOpeningScreen_placesGaugeImmediatelyBelowHeroImageAndRetriggersOnScroll() {
        val scrollState = ScrollState(0)
        var runCount = 0

        val uiState = SmartOpeningUiState(
            isLoading = false,
            telemetry = SmartOpeningTelemetry(
                isMeasurementActive = true,
                activeFuelType = "Gasolina Comum",
                efficiencyGaugeState = OpeningEfficiencyGaugeState.ValidMeasurement(
                    kmPerLiter = 14.2,
                    fuelName = "Gasolina Comum",
                    cycleNumber = 7,
                    distanceKm = 568.0,
                    totalLiters = 40.0,
                    scaleMaxKmL = 30.0
                )
            )
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    SmartOpeningScreen(
                        uiState = uiState,
                        onEnterCockpit = {},
                        scrollState = scrollState,
                        onGaugeAnimationRunCountChanged = { runCount = it }
                    )
                }
            }
        }

        // Logo na abertura (scroll = 0), o velocímetro já aparece imediatamente abaixo da imagem do veículo
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_efficiency_speedometer").assertIsDisplayed()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("14,2")
        assertEquals(1, runCount)

        // Garante que o velocímetro está imediatamente abaixo da imagem do veículo e acima dos cards de telemetria
        val heroNode = composeRule.onNodeWithTag("smart_opening_hero_image").fetchSemanticsNode()
        val gaugeNode = composeRule.onNodeWithTag("smart_opening_efficiency_speedometer").fetchSemanticsNode()
        val fuelTileNode = composeRule.onNodeWithTag("smart_opening_card_fuel").fetchSemanticsNode()

        val heroBottom = heroNode.positionInRoot.y + heroNode.size.height
        val gaugeTop = gaugeNode.positionInRoot.y
        val gaugeBottom = gaugeTop + gaugeNode.size.height
        val fuelTileTop = fuelTileNode.positionInRoot.y

        assertTrue(
            "Velocímetro (top=$gaugeTop) deveria estar logo abaixo da imagem do veículo (bottom=$heroBottom)",
            gaugeTop >= heroBottom - 1f
        )
        assertTrue(
            "Velocímetro (bottom=$gaugeBottom) deveria estar posicionado acima dos cards de telemetria (top=$fuelTileTop)",
            gaugeBottom <= fuelTileTop + 1f
        )

        // Ao rolar até o final da tela (velocímetro sai por cima) e retornar ao topo, executa novamente
        runBlocking { scrollState.scrollTo(scrollState.maxValue) }
        composeRule.waitForIdle()
        runBlocking { scrollState.scrollTo(0) }
        composeRule.waitForIdle()
        assertEquals(2, runCount)
    }

    @Test
    fun fuelLightingAndRightSideShadow_resolveSubtlePerFuelPaletteAndConsistentRightOffset() {
        // Sombra do ponteiro sempre projetada para o lado direito (+X > 0)
        val positiveRight = SportGaugeLighting.rightSideShadowOffset(3.2f, 1.4f)
        val negativeInputRight = SportGaugeLighting.rightSideShadowOffset(-3.2f, 1.4f)
        assertTrue(positiveRight.x > 0f)
        assertTrue(negativeInputRight.x > 0f)
        assertEquals(3.2f, negativeInputRight.x, 0.001f)

        // Iluminação sutil distinta por combustível (Gasolina, Aditivada, Etanol, Diesel, GNV e Neutro)
        val gasolina = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.Gasolina.primary,
            highlight = FuelVisualTheme.Gasolina.highlight,
            isNeutralStandby = false
        )
        val aditivada = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.GasolinaAditivada.primary,
            highlight = FuelVisualTheme.GasolinaAditivada.highlight,
            isNeutralStandby = false
        )
        val etanol = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.Etanol.primary,
            highlight = FuelVisualTheme.Etanol.highlight,
            isNeutralStandby = false
        )
        val diesel = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.Diesel.primary,
            highlight = FuelVisualTheme.Diesel.highlight,
            isNeutralStandby = false
        )
        val gnv = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.Gnv.primary,
            highlight = FuelVisualTheme.Gnv.highlight,
            isNeutralStandby = false
        )
        val neutral = SportGaugeLighting.resolveFuelLighting(
            primary = FuelVisualTheme.Neutral.primary,
            highlight = FuelVisualTheme.Neutral.highlight,
            isNeutralStandby = true
        )

        assertTrue(gasolina.ambientColor != etanol.ambientColor)
        assertTrue(etanol.ambientColor != diesel.ambientColor)
        assertTrue(diesel.ambientColor != gnv.ambientColor)
        // Gasolina Aditivada tem cor base mais escura e deve ser suavemente elevada para visibilidade sobre grafite
        assertTrue(aditivada.ambientColor.luminance() > FuelVisualTheme.GasolinaAditivada.primary.luminance())
        // Standby neutro reduz a intensidade da iluminação ambiente
        assertTrue(neutral.intensityMultiplier < gasolina.intensityMultiplier)
    }

    @Test
    fun noMeasurement_executesElectronicStartupAndDiagnosticSweep0To30To0Only_andSettlesAtZeroWithoutFakeValues() {
        composeRule.mainClock.autoAdvance = false

        var observedController: SportGaugeAnimationController? = null

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides true) {
                    val controller = rememberSportGaugeAnimationController(
                        realAverageKmL = null,
                        isLoading = false,
                        isVisibleInViewport = true,
                        motionEnabled = true
                    )
                    observedController = controller
                }
            }
        }

        // Etapa 0 — Electronic Startup (~2.200 ms) sem medição: pulso ciano ativo, visor em "--,-" e 4 indicadores em NO_MEASUREMENT
        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.waitForIdle()
        val ctrl = requireNotNull(observedController)
        assertEquals(SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP, ctrl.phase)
        assertTrue("Pulso azul-ciano deveria estar ativo no Startup sem medição", ctrl.ignitionPulseProgress > 0.05f)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Etapa 1 diagnóstica: ponteiro sobe 0 -> 30 (após 2.200 ms de Startup), pulso encerrado, visor permanece em "--,-"
        composeRule.mainClock.advanceTimeBy(1400L) // t = 2.350 ms
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX, ctrl.phase)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Pico da varredura diagnóstica (2.200 + 2.200 = 4.400 ms): ponteiro alcança 30 km/L
        composeRule.mainClock.advanceTimeBy(2100L) // t = 4.450 ms
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro perto do topo (30 km/L) na varredura sem medição, mas estava em ${ctrl.needleKmL}",
            ctrl.needleKmL >= 29.0f
        )
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Etapa 2 diagnóstica (30 -> 0 em 2.800 ms): encerra diretamente em NO_MEASUREMENT em zero (sem Etapa 3)
        composeRule.mainClock.advanceTimeBy(3100L) // t = 7.550 ms
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.NO_MEASUREMENT, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)
        assertEquals(1, ctrl.animationRunCount)

        // Avança tempo extra para confirmar que NÃO há Etapa 3, contagem fictícia nem pulso residual
        composeRule.mainClock.advanceTimeBy(2500L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.NO_MEASUREMENT, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)
        assertEquals(0f, ctrl.ignitionPulseProgress, 0.001f)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)
        assertEquals(1, ctrl.animationRunCount)
    }

    @Test
    fun noMeasurementCard_staysInStandbyVisuallyDuringAndAfterDiagnosticSweep() {
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides true) {
                    FuelEfficiencySpeedometerCard(
                        gaugeState = OpeningEfficiencyGaugeState.InsufficientData(),
                        isVisibleInViewport = true
                    )
                }
            }
        }

        // Durante Electronic Startup (2.200 ms) + varredura diagnóstica (0 -> 30): --,- e sem classificação
        composeRule.mainClock.advanceTimeBy(3100L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("STANDBY")
        assertTrue(composeRule.onAllNodesWithTag("speedometer_classification_badge").fetchSemanticsNodes().isEmpty())

        // Após encerrar completamente Startup + varredura diagnóstica 0 -> 30 -> 0
        composeRule.mainClock.advanceTimeBy(5500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("STANDBY")
        assertTrue(composeRule.onAllNodesWithTag("speedometer_classification_badge").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun scaleTick3DReliefIgnitionPulseAndHybridLighting_validatePhysicalHierarchyAndSinglePassPulse() {
        val major = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.MAJOR)
        val unit = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.UNIT)
        val half = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.HALF_UNIT)

        // Diferenciação clara entre principal, secundária (1 km/L) e microdivisão (0,5 km/L) com relevo metálico 3D perceptível
        assertTrue(major.bodyWidthDp > unit.bodyWidthDp)
        assertTrue(unit.bodyWidthDp > half.bodyWidthDp)
        assertTrue(major.bodyWidthDp in 3.0f..3.6f)
        assertTrue(unit.bodyWidthDp in 1.9f..2.3f)
        assertTrue(half.bodyWidthDp in 1.2f..1.5f)
        assertTrue(major.bevelDepthDp > unit.bevelDepthDp)
        assertTrue(unit.bevelDepthDp > half.bevelDepthDp)

        // Sombra projetada complementar (+X, +Y), sulco de separação e iluminação direcional superior-esquerda (-X, -Y)
        listOf(major, unit, half).forEach { spec ->
            assertTrue(spec.shadowOffsetXDp > 0f && spec.shadowOffsetYDp > 0f)
            assertTrue(spec.highlightOffsetXDp < 0f && spec.highlightOffsetYDp < 0f)
            assertTrue(spec.highlightWidthDp > 0f && spec.highlightWidthDp < spec.bodyWidthDp)
            assertTrue(spec.grooveWidthDp > spec.bodyWidthDp)
            assertTrue(spec.bevelDepthDp > 0f)
        }
        assertTrue(major.shadowOffsetYDp > unit.shadowOffsetYDp)
        assertTrue(unit.shadowOffsetYDp > half.shadowOffsetYDp)

        // Pulso de ignição azul-ciano: inativo em 0 e 1 (sem loop permanente), ativo e suave no meio da partida
        val pulseStart = SportGaugeLighting.resolveIgnitionPulse(0f)
        val pulseMid = SportGaugeLighting.resolveIgnitionPulse(0.5f)
        val pulseEnd = SportGaugeLighting.resolveIgnitionPulse(1f)
        assertFalse(pulseStart.isActive)
        assertEquals(0f, pulseStart.alpha, 0.001f)
        assertTrue(pulseMid.isActive)
        assertTrue(pulseMid.alpha > 0.8f)
        assertEquals(SportGaugeConstants.START_ANGLE_DEG + 180f, pulseMid.headAngleDeg, 0.01f)
        assertFalse(pulseEnd.isActive)
        assertEquals(0f, pulseEnd.alpha, 0.001f)

        // Temporizações oficiais verificadas (Startup ~2.200 ms + varredura diagnóstica e subida)
        assertEquals(2200L, SportGaugeConstants.STARTUP_TOTAL_DURATION_MS)
        assertEquals(2200, SportGaugeConstants.SWEEP_TO_MAX_DURATION_MS)
        assertEquals(120L, SportGaugeConstants.APEX_HOLD_DURATION_MS)
        assertEquals(2800, SportGaugeConstants.RETURN_TO_ZERO_DURATION_MS)
        assertEquals(350L, SportGaugeConstants.ZERO_PAUSE_DURATION_MS)
        assertEquals(1600, SportGaugeConstants.FINAL_RISE_DURATION_MS)

        // Paleta híbrida Sport Hybrid Performance: varredura azul-ciano vs. medição classificada vs. ausência de medição
        val diagnostic = SportGaugeLighting.resolveHybridLighting(
            classificationPrimary = ConsumptionClassificationBand.NO_MEASUREMENT.primaryColor,
            classificationGlow = ConsumptionClassificationBand.NO_MEASUREMENT.glowColor,
            isDiagnosticSweep = true,
            hasActiveMeasurement = true
        )
        val settledGreen = SportGaugeLighting.resolveHybridLighting(
            classificationPrimary = ConsumptionClassificationBand.NORMAL_CONSUMPTION.primaryColor,
            classificationGlow = ConsumptionClassificationBand.NORMAL_CONSUMPTION.glowColor,
            isDiagnosticSweep = false,
            hasActiveMeasurement = true
        )
        val standby = SportGaugeLighting.resolveHybridLighting(
            classificationPrimary = ConsumptionClassificationBand.NO_MEASUREMENT.primaryColor,
            classificationGlow = ConsumptionClassificationBand.NO_MEASUREMENT.glowColor,
            isDiagnosticSweep = false,
            hasActiveMeasurement = false
        )

        assertEquals(SportGaugeLighting.HybridCyanCore, diagnostic.arcStartColor)
        assertEquals(SportGaugeLighting.HybridCyanBright, diagnostic.arcEndColor)
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION.primaryColor, settledGreen.arcEndColor)
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION.glowColor, settledGreen.arcCrestHighlight)
        assertTrue(standby.intensity < diagnostic.intensity)
        assertTrue(diagnostic.intensity < settledGreen.intensity)
    }

    @Test
    fun classificationPositionedInLowerOpeningBetween0And30_andCentralReadoutCleanAcrossAllBands() {
        var currentState: OpeningEfficiencyGaugeState by mutableStateOf(
            OpeningEfficiencyGaugeState.ValidMeasurement(
                kmPerLiter = 12.5,
                fuelName = "Gasolina Comum",
                cycleNumber = 6,
                distanceKm = 500.0,
                totalLiters = 40.0,
                scaleMaxKmL = 30.0
            )
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    FuelEfficiencySpeedometerCard(
                        gaugeState = currentState,
                        isVisibleInViewport = true
                    )
                }
            }
        }

        // Valida painel central limpo (consumo digital -> km/L logo abaixo) e classificação exclusiva na abertura inferior entre 0 e 30
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_classification_badge").assertIsDisplayed().assertTextContains("NORMAL")
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertIsDisplayed().assertTextContains("12,5")
        composeRule.onNodeWithTag("speedometer_efficiency_unit").assertIsDisplayed().assertTextContains("km/L")

        val dialNode = composeRule.onNodeWithTag("speedometer_dial_canvas").fetchSemanticsNode()
        val classNode = composeRule.onNodeWithTag("speedometer_classification_badge").fetchSemanticsNode()
        val valueNode = composeRule.onNodeWithTag("speedometer_efficiency_value").fetchSemanticsNode()
        val unitNode = composeRule.onNodeWithTag("speedometer_efficiency_unit").fetchSemanticsNode()

        val dialCenterX = dialNode.positionInRoot.x + dialNode.size.width * 0.5f
        val dialCenterY = dialNode.positionInRoot.y + dialNode.size.height * 0.5f
        val dialRadius = dialNode.size.height * 0.5f
        val bezelInnerBottomY = dialCenterY + dialRadius * 0.812f
        val bottomKmlBaselineY = dialCenterY + dialRadius * 0.548f

        val valueTop = valueNode.positionInRoot.y
        val valueBottom = valueTop + valueNode.size.height
        val unitTop = unitNode.positionInRoot.y
        val unitBottom = unitTop + unitNode.size.height

        val classCenterX = classNode.positionInRoot.x + classNode.size.width * 0.5f
        val classTop = classNode.positionInRoot.y
        val classBottom = classTop + classNode.size.height
        val classCenterY = (classTop + classBottom) * 0.5f
        val lowerOpeningMidY = (bottomKmlBaselineY + bezelInnerBottomY) * 0.5f

        assertTrue("Valor digital (top=$valueTop) deve ficar abaixo do centro do eixo ($dialCenterY)", valueTop > dialCenterY)
        assertTrue("Unidade km/L (top=$unitTop) deve ficar imediatamente abaixo do valor digital", unitTop >= valueBottom - 2f)
        assertTrue("Classificação (top=$classTop) deve sair da região central e ficar abaixo do texto KM/L ($bottomKmlBaselineY)", classTop > bottomKmlBaselineY)
        assertTrue("Classificação (bottom=$classBottom) deve ficar dentro do mostrador acima do aro externo ($bezelInnerBottomY)", classBottom < bezelInnerBottomY)
        assertTrue("Classificação deve ficar exatamente centralizada na largura entre 0 e 30 (cx=$classCenterX vs dialCx=$dialCenterX)", abs(classCenterX - dialCenterX) <= 3f)
        assertTrue("Classificação deve ficar centralizada na altura da abertura inferior (cy=$classCenterY vs midY=$lowerOpeningMidY)", abs(classCenterY - lowerOpeningMidY) <= 4f)
        assertTrue("Unidade central km/L (bottom=$unitBottom) deve ficar bem acima da classificação inferior (top=$classTop)", unitBottom < classTop)

        // Valida todas as categorias de consumo e posições do ponteiro (0, 3.2, 8.4, 12.5, 15.0, 18.4, 30.0 km/L)
        listOf(
            0.0 to ("0,0" to "ELEVADO"),
            3.2 to ("3,2" to "ELEVADO"),
            8.4 to ("8,4" to "MÉDIO"),
            12.5 to ("12,5" to "NORMAL"),
            15.0 to ("15,0" to "NORMAL"),
            18.4 to ("18,4" to "ÓTIMO"),
            30.0 to ("30,0" to "ÓTIMO")
        ).forEach { (kmL, expected) ->
            composeRule.runOnIdle {
                currentState = OpeningEfficiencyGaugeState.ValidMeasurement(
                    kmPerLiter = kmL,
                    fuelName = "Gasolina Comum",
                    cycleNumber = 7,
                    distanceKm = kmL * 40.0,
                    totalLiters = 40.0,
                    scaleMaxKmL = 30.0
                )
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("speedometer_efficiency_value").assertIsDisplayed().assertTextContains(expected.first)
            composeRule.onNodeWithTag("speedometer_classification_badge").assertIsDisplayed().assertTextContains(expected.second)
            composeRule.onNodeWithTag("speedometer_efficiency_unit").assertIsDisplayed().assertTextContains("km/L")
        }
    }

    @Test
    fun lifecycleBackgroundToForeground_replaysFullSequenceWithoutDuplicates_andIgnoresBriefPause() {
        composeRule.mainClock.autoAdvance = false

        val fakeLifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        var observedController: SportGaugeAnimationController? = null
        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalLifecycleOwner provides fakeLifecycleOwner,
                    LocalMotionEnabled provides true
                ) {
                    val controller = rememberSportGaugeAnimationController(
                        realAverageKmL = 13.8,
                        isLoading = false,
                        isVisibleInViewport = true,
                        motionEnabled = true
                    )
                    observedController = controller
                }
            }
        }

        // 1. Execução inicial completa (~9.270 ms)
        composeRule.mainClock.advanceTimeBy(9800L)
        composeRule.waitForIdle()
        val ctrl = requireNotNull(observedController)
        assertEquals(SportGaugeAnimationPhase.SETTLED, ctrl.phase)
        assertEquals(13.8f, ctrl.needleKmL, 0.05f)
        assertEquals(1, ctrl.animationRunCount)

        // 2. Breve ON_PAUSE -> ON_RESUME (sem ON_STOP, ex.: diálogo do sistema): NÃO deve reiniciar
        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.SETTLED, ctrl.phase)
        assertEquals(1, ctrl.animationRunCount)

        // 3. Saída real para segundo plano (ON_STOP) e retorno ao primeiro plano (ON_START -> ON_RESUME):
        //    deve reproduzir toda a sequência do início (Electronic Startup + 0->30->0->13,8)
        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        assertEquals(0f, ctrl.needleKmL, 0.001f)

        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP, ctrl.phase)
        assertEquals(2, ctrl.animationRunCount)

        // Avança até concluir a 2ª execução por completo
        composeRule.mainClock.advanceTimeBy(9000L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.SETTLED, ctrl.phase)
        assertEquals(13.8f, ctrl.needleKmL, 0.05f)
        assertEquals(2, ctrl.animationRunCount)

        // 4. Troca de app no meio da varredura (ON_STOP durante STAGE_1): cancela sem duplicar e reinicia limpa ao voltar
        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(2900L) // meio da varredura 0 -> 30
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX, ctrl.phase)
        assertEquals(3, ctrl.animationRunCount)

        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()
        assertEquals(0f, ctrl.needleKmL, 0.001f)

        composeRule.runOnUiThread {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(9800L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.SETTLED, ctrl.phase)
        assertEquals(13.8f, ctrl.needleKmL, 0.05f)
        assertEquals("13,8", ctrl.formattedDigitalValue)
        assertEquals(4, ctrl.animationRunCount)
    }

    @Test
    @Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h720dp")
    fun compactDial_centersElevatedClassificationWithinLowerOpeningWithoutOverflow() {
        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    FuelEfficiencySpeedometerCard(
                        gaugeState = OpeningEfficiencyGaugeState.ValidMeasurement(
                            kmPerLiter = 3.2,
                            fuelName = "Etanol",
                            cycleNumber = 2,
                            distanceKm = 128.0,
                            totalLiters = 40.0,
                            scaleMaxKmL = 30.0
                        ),
                        isVisibleInViewport = true
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_classification_badge").assertIsDisplayed().assertTextContains("ELEVADO")

        val dialNode = composeRule.onNodeWithTag("speedometer_dial_canvas").fetchSemanticsNode()
        val classNode = composeRule.onNodeWithTag("speedometer_classification_badge").fetchSemanticsNode()

        val dialCenterX = dialNode.positionInRoot.x + dialNode.size.width * 0.5f
        val dialCenterY = dialNode.positionInRoot.y + dialNode.size.height * 0.5f
        val dialRadius = dialNode.size.height * 0.5f
        val bottomKmlBaselineY = dialCenterY + dialRadius * 0.548f
        val bezelInnerBottomY = dialCenterY + dialRadius * 0.812f
        val lowerOpeningMidY = (bottomKmlBaselineY + bezelInnerBottomY) * 0.5f

        val classTop = classNode.positionInRoot.y
        val classBottom = classTop + classNode.size.height
        val classCenterX = classNode.positionInRoot.x + classNode.size.width * 0.5f
        val classCenterY = (classTop + classBottom) * 0.5f

        assertTrue(classTop > bottomKmlBaselineY)
        assertTrue(classBottom < bezelInnerBottomY)
        assertTrue(abs(classCenterX - dialCenterX) <= 3f)
        assertTrue(abs(classCenterY - lowerOpeningMidY) <= 4f)
        assertTrue(classNode.size.width < dialNode.size.width * 0.45f)
    }
}
