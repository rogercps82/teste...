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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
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
    fun coordinatedAnimation_executes0To30To0ToTarget_andSyncsPointerDigitalAndFourMarkers() {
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

        // Início da Etapa 1: ponteiro começa próximo de 0, digital em 0,0 e indicadores ainda em NO_MEASUREMENT
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        val startCtrl = requireNotNull(observedController)
        assertEquals(SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX, startCtrl.phase)
        assertEquals("0,0", startCtrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, startCtrl.activeClassificationBand)

        // Pico da Etapa 1 (~860ms): ponteiro alcança 30 km/L
        composeRule.mainClock.advanceTimeBy(840L)
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro perto do topo (30 km/L), mas estava em ${startCtrl.needleKmL}",
            startCtrl.needleKmL >= 29.0f
        )

        // Etapa 2 (~1760ms): ponteiro retorna ao 0
        composeRule.mainClock.advanceTimeBy(920L)
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro retornado próximo de 0 km/L, mas estava em ${startCtrl.needleKmL}",
            startCtrl.needleKmL <= 1.0f
        )

        // Meio da Etapa 3: ponteiro e digital sobem juntos em sincronia 1:1
        composeRule.mainClock.advanceTimeBy(620L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE, startCtrl.phase)
        val midDigital = startCtrl.currentDigitalKmL ?: 0.0
        assertTrue("Digital deveria estar contando progressivamente entre 0 e 15, atual=$midDigital", midDigital > 0.5 && midDigital < 15.0)
        assertEquals(midDigital, startCtrl.needleKmL.toDouble(), 0.15)

        // Conclusão da animação: ponteiro e digital travam exatamente em 15,0 km/L + classificação Verde (Normal)
        composeRule.mainClock.advanceTimeBy(1500L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.SETTLED, startCtrl.phase)
        assertEquals(15.0f, startCtrl.needleKmL, 0.001f)
        assertEquals(15.0, startCtrl.currentDigitalKmL ?: -1.0, 0.001)
        assertEquals("15,0", startCtrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NORMAL_CONSUMPTION, startCtrl.activeClassificationBand)
        assertEquals(1, startCtrl.animationRunCount)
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

        // Durante a Etapa 1 (varredura 0 -> 30), o visor digital inicia em 0,0
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        assertEquals("0,0", readDigitalText())

        // Avança até o meio da Etapa 3 (após 860 + 110 + 780 + 110 = 1860ms + ~500ms = 2360ms)
        composeRule.mainClock.advanceTimeBy(2300L)
        composeRule.waitForIdle()
        val midText = readDigitalText()
        assertTrue(
            "O texto digital renderizado deveria estar em contagem intermediária entre 0,0 e 15,0, mas estava em '$midText'",
            midText != "0,0" && midText != "15,0" && midText != "--,-"
        )

        // Avança até concluir a Etapa 3: trava exatamente em 15,0
        composeRule.mainClock.advanceTimeBy(1600L)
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

        // Estado sem medição: exibe --,- e STANDBY, sem inventar valor nem executar contagem
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_classification_badge").assertTextContains("STANDBY")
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
    fun noMeasurement_executesDiagnosticSweep0To30To0Only_andSettlesAtZeroWithoutFakeValues() {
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

        // Etapa 1 diagnóstica: ponteiro inicia varredura 0 -> 30, visor permanece em "--,-" e 4 indicadores em NO_MEASUREMENT
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        val ctrl = requireNotNull(observedController)
        assertEquals(SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX, ctrl.phase)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Pico da varredura diagnóstica (~860ms): ponteiro alcança 30 km/L, sem contagem digital nem classificação acesa
        composeRule.mainClock.advanceTimeBy(840L)
        composeRule.waitForIdle()
        assertTrue(
            "Esperava ponteiro perto do topo (30 km/L) na varredura sem medição, mas estava em ${ctrl.needleKmL}",
            ctrl.needleKmL >= 29.0f
        )
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)

        // Etapa 2 diagnóstica: retorna até 0 km/L e encerra diretamente em NO_MEASUREMENT (sem Etapa 3)
        composeRule.mainClock.advanceTimeBy(960L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.NO_MEASUREMENT, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)
        assertEquals(null, ctrl.currentDigitalKmL)
        assertEquals("--,-", ctrl.formattedDigitalValue)
        assertEquals(ConsumptionClassificationBand.NO_MEASUREMENT, ctrl.activeClassificationBand)
        assertEquals(1, ctrl.animationRunCount)

        // Avança tempo extra para confirmar que NÃO há Etapa 3 nem contagem fictícia posterior
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.waitForIdle()
        assertEquals(SportGaugeAnimationPhase.NO_MEASUREMENT, ctrl.phase)
        assertEquals(0f, ctrl.needleKmL, 0.001f)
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

        // Durante a varredura diagnóstica (meio da subida 0 -> 30)
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_classification_badge").assertTextContains("STANDBY")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("STANDBY")

        // Após encerrar a varredura diagnóstica 0 -> 30 -> 0
        composeRule.mainClock.advanceTimeBy(2000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_classification_badge").assertTextContains("STANDBY")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("STANDBY")
    }

    @Test
    fun scaleTick3DReliefAndHybridLighting_differentiateTiersWithDirectionalShadowHighlightAndCyanIntegration() {
        val major = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.MAJOR)
        val unit = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.UNIT)
        val half = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.HALF_UNIT)

        // Diferenciação clara entre principal, secundária (1 km/L) e subdivisão (0,5 km/L) sem engrossar demais
        assertTrue(major.bodyWidthDp > unit.bodyWidthDp)
        assertTrue(unit.bodyWidthDp > half.bodyWidthDp)
        assertTrue(major.bodyWidthDp <= 2.6f)
        assertTrue(unit.bodyWidthDp <= 1.6f)
        assertTrue(half.bodyWidthDp <= 1.05f)

        // Sombra projetada coerente para baixo/direita (+X, +Y) e iluminação direcional na borda superior (-X, -Y)
        listOf(major, unit, half).forEach { spec ->
            assertTrue(spec.shadowOffsetXDp > 0f && spec.shadowOffsetYDp > 0f)
            assertTrue(spec.highlightOffsetXDp < 0f && spec.highlightOffsetYDp < 0f)
            assertTrue(spec.highlightWidthDp > 0f && spec.highlightWidthDp < spec.bodyWidthDp)
        }
        assertTrue(major.shadowOffsetYDp > unit.shadowOffsetYDp)
        assertTrue(unit.shadowOffsetYDp > half.shadowOffsetYDp)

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
}
