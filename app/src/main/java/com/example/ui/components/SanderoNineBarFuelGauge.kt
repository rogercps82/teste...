package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSizeIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Cores oficiais do alerta visual de reserva (níveis 1/9 e 2/9) em acabamento metálico 3D.
 */
object SanderoGaugeColors {
    val ReserveRedPrimary = Color(0xFFE52222)
    val ReserveRedHighlight = Color(0xFFFF6E6E)
    val ReserveRedShadow = Color(0xFF700A0A)
}

private val BarFillEasing = CubicBezierEasing(0.18f, 0.92f, 0.28f, 1.0f)
private val BarEmptyEasing = CubicBezierEasing(0.34f, 0.0f, 0.18f, 1.0f)

/**
 * Medidor horizontal de 9 barras verticais inspirado no painel do Renault Sandero,
 * construído em dois níveis de baixo-relevo (Sport Dark Brushed Steel):
 *
 * - Nível externo: moldura horizontal em aço escovado grafite com chanfros discretos e
 *   cavidade usinada profunda com sombras direcionais.
 * - Nível interno: 9 pequenas cavidades verticais individuais rebaixadas, claramente
 *   distinguíveis da cavidade externa quando vazias, com preenchimento metálico 3D
 *   sequencial em cascata suave (esquerda → direita ao preencher; direita → esquerda ao esvaziar).
 * - Alerta de reserva: nos níveis 1/9 e 2/9, as barras acendem em vermelho intenso com
 *   transição suave; a partir de 3/9 retornam à paleta normal do combustível escolhido.
 */
@Composable
fun SanderoNineBarFuelGauge(
    selectedBars: Int,
    fuelAccentColor: Color,
    fuelHighlightColor: Color,
    onSelectBars: (Int) -> Unit,
    modifier: Modifier = Modifier,
    calibratedBarLevels: Set<Int> = emptySet()
) {
    val clampedBars = selectedBars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
    val calibratedCount = remember(calibratedBarLevels) {
        calibratedBarLevels.count {
            it in BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MIN..BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MAX
        }
    }
    val isReserve = BarAutonomyCalibrationEngine.isReserveAlertLevel(clampedBars)
    val motionEnabled = LocalMotionEnabled.current

    // Preserva a paleta durante o esvaziamento para 0/9 (ex.: 2/9 -> 0/9 esvazia em vermelho sem piscar)
    var lastNonZeroReserve by remember { mutableStateOf(isReserve) }
    if (clampedBars > 0) {
        lastNonZeroReserve = isReserve
    }
    val paletteUsesReserveRed = if (clampedBars > 0) isReserve else lastNonZeroReserve

    // Animação em cascata individual por barra (lida somente na fase de desenho do Canvas,
    // sem recomposição por frame, garantindo 60fps lisos e reversão imediata em toques rápidos).
    val barFills = remember {
        List(BarAutonomyCalibrationEngine.TOTAL_BARS) { idx ->
            Animatable(if (idx < clampedBars) 1f else 0f)
        }
    }
    val outerBezelPath = remember { Path() }
    val outerCavityPath = remember { Path() }

    LaunchedEffect(clampedBars, motionEnabled) {
        if (!motionEnabled) {
            barFills.forEachIndexed { idx, anim ->
                anim.snapTo(if (idx < clampedBars) 1f else 0f)
            }
            return@LaunchedEffect
        }

        val risingIndices = barFills.indices.filter { idx ->
            idx < clampedBars && barFills[idx].value < 0.999f
        }
        val fallingIndices = barFills.indices.filter { idx ->
            idx >= clampedBars && barFills[idx].value > 0.001f
        }

        // Espaçamento adaptativo para cascata fluida tanto em 1 barra quanto em varredura 0 -> 9
        val fillStepDelayMs = when {
            risingIndices.size <= 2 -> 42L
            risingIndices.size <= 5 -> 38L
            else -> 34L
        }
        val emptyStepDelayMs = when {
            fallingIndices.size <= 2 -> 38L
            fallingIndices.size <= 5 -> 33L
            else -> 28L
        }

        coroutineScope {
            // Preenchimento sequencial da esquerda para a direita com sobreposição orgânica
            risingIndices.forEachIndexed { order, barIdx ->
                launch {
                    val stagger = order * fillStepDelayMs
                    if (stagger > 0L) delay(stagger)
                    val remaining = (1f - barFills[barIdx].value).coerceIn(0.18f, 1f)
                    val duration = (220f * remaining).toInt().coerceIn(95, 220)
                    barFills[barIdx].animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = duration,
                            easing = BarFillEasing
                        )
                    )
                }
            }

            // Esvaziamento sequencial da direita para a esquerda com desaceleração controlada
            fallingIndices.reversed().forEachIndexed { order, barIdx ->
                launch {
                    val stagger = order * emptyStepDelayMs
                    if (stagger > 0L) delay(stagger)
                    val remaining = barFills[barIdx].value.coerceIn(0.18f, 1f)
                    val duration = (185f * remaining).toInt().coerceIn(85, 185)
                    barFills[barIdx].animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = duration,
                            easing = BarEmptyEasing
                        )
                    )
                }
            }
        }
    }

    val targetPrimaryColor = if (paletteUsesReserveRed) SanderoGaugeColors.ReserveRedPrimary else fuelAccentColor
    val targetHighlightColor = if (paletteUsesReserveRed) SanderoGaugeColors.ReserveRedHighlight else fuelHighlightColor
    val targetShadowColor = if (paletteUsesReserveRed) {
        SanderoGaugeColors.ReserveRedShadow
    } else {
        lerp(fuelAccentColor, Color(0xFF0A0E14), 0.62f)
    }

    val activePrimary by animateColorAsState(
        targetValue = targetPrimaryColor,
        animationSpec = tween(durationMillis = if (motionEnabled) 250 else 0, easing = FastOutSlowInEasing),
        label = "sandero_gauge_primary"
    )
    val activeHighlight by animateColorAsState(
        targetValue = targetHighlightColor,
        animationSpec = tween(durationMillis = if (motionEnabled) 250 else 0, easing = FastOutSlowInEasing),
        label = "sandero_gauge_highlight"
    )
    val activeShadow by animateColorAsState(
        targetValue = targetShadowColor,
        animationSpec = tween(durationMillis = if (motionEnabled) 250 else 0, easing = FastOutSlowInEasing),
        label = "sandero_gauge_shadow"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sandero_nine_bar_gauge"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Cabeçalho de escala instrumental: E (0/9) ... 1/2 ... [X/8] F
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .padding(horizontal = 4.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "E",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = if (isReserve) SanderoGaugeColors.ReserveRedHighlight else TextSecondary
                    )
                )
                Box(
                    modifier = Modifier
                        .requiredSizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = { onSelectBars(0) }
                        )
                        .semantics {
                            contentDescription = "Zerar medidor para 0 de 9 barras"
                            stateDescription = if (clampedBars == 0) "Selecionado" else "Não selecionado"
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("gauge_bar_0"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "0/9",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = if (clampedBars == 0) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = if (clampedBars == 0) TextPrimary else TextMuted
                        )
                    )
                }
            }

            Text(
                text = "1/2",
                modifier = Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = TextMuted
                )
            )

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Indicador discreto de progresso de barras calibradas (1/9..8/9)
                val allDone = calibratedCount >= BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$calibratedCount de ${BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS} barras calibradas"
                        }
                        .testTag("txt_gauge_calibrated_summary")
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .background(
                                color = if (calibratedCount > 0) StatusGreen else Color(0xFF3A4858),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = "$calibratedCount/${BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = if (allDone) FontWeight.ExtraBold else FontWeight.Bold,
                            fontSize = 10.sp,
                            color = when {
                                allDone -> StatusGreen
                                calibratedCount > 0 -> StatusGreen.copy(alpha = 0.88f)
                                else -> TextMuted
                            }
                        )
                    )
                }

                Text(
                    text = "F",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = if (clampedBars == BarAutonomyCalibrationEngine.TOTAL_BARS) activeHighlight else TextSecondary
                    )
                )
            }
        }

        // Estrutura metálica horizontal de dois níveis de baixo-relevo + camada interativa das 9 barras
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .semantics {
                    stateDescription = if (isReserve) {
                        "RESERVE_RED:$clampedBars/9"
                    } else if (clampedBars == 0) {
                        "EMPTY:0/9"
                    } else {
                        "NORMAL:$clampedBars/9"
                    }
                }
                .testTag("sandero_nine_bar_canvas_container")
        ) {
            // Camada visual 3D: aço escovado grafite externo + leito rebaixado intermediário + 9 cavidades profundas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("sandero_nine_bar_canvas")
            ) {
                val w = size.width
                val h = size.height
                if (w <= 24f || h <= 24f) return@Canvas

                val totalBars = BarAutonomyCalibrationEngine.TOTAL_BARS
                var fillSum = 0f
                for (i in 0 until totalBars) {
                    fillSum += barFills[i].value.coerceIn(0f, 1f)
                }
                val totalFillRatio = (fillSum / totalBars.toFloat()).coerceIn(0f, 1f)
                val anyBarGlow = (fillSum.coerceIn(0f, 1f))

                val outerCut = 9.dp.toPx()
                val bezelInset = 5.dp.toPx()

                // 1. NÍVEL EXTERNO: placa metálica de aço escovado grafite chanfrada
                drawOuterBrushedSteelBezel(
                    w = w,
                    h = h,
                    cutPx = outerCut,
                    accentColor = lerp(Color(0xFF5A6B7D), activePrimary, anyBarGlow),
                    accentWeight = anyBarGlow,
                    reusablePath = outerBezelPath
                )

                // 2. CAVIDADE EXTERNA EM BAIXO-RELEVO (leito grafite usinado que destaca as 9 divisórias)
                val cavityLeft = bezelInset
                val cavityTop = bezelInset
                val cavityWidth = (w - bezelInset * 2f).coerceAtLeast(16f)
                val cavityHeight = (h - bezelInset * 2f).coerceAtLeast(16f)

                drawOuterGaugeRecessedBed(
                    left = cavityLeft,
                    top = cavityTop,
                    width = cavityWidth,
                    height = cavityHeight,
                    cutPx = 6.dp.toPx(),
                    accentColor = activePrimary,
                    accentIntensity = (0.08f * anyBarGlow) + (0.20f * totalFillRatio),
                    reusablePath = outerCavityPath
                )

                // 3. NÍVEL INTERNO: 9 cavidades verticais individuais profundamente escavadas no leito
                val innerPadH = 7.dp.toPx()
                val innerPadV = 7.5.dp.toPx()
                val gap = 5.5.dp.toPx()
                val usableWidth = (cavityWidth - innerPadH * 2f).coerceAtLeast(18f)
                val barWidth = ((usableWidth - gap * (totalBars - 1)) / totalBars).coerceAtLeast(6f)
                val barTop = cavityTop + innerPadV
                val barHeight = (cavityHeight - innerPadV * 2f).coerceAtLeast(18f)

                for (index in 1..totalBars) {
                    val barLeft = cavityLeft + innerPadH + (index - 1) * (barWidth + gap)
                    val fillFraction = barFills[index - 1].value.coerceIn(0f, 1f)
                    val isReserveZoneSlot = index <= BarAutonomyCalibrationEngine.RESERVE_MAX_BARS

                    drawIndividualBarSlot(
                        left = barLeft,
                        top = barTop,
                        width = barWidth,
                        height = barHeight,
                        fillFraction = fillFraction,
                        primaryColor = activePrimary,
                        highlightColor = activeHighlight,
                        shadowColor = activeShadow,
                        isReserveZoneSlot = isReserveZoneSlot,
                        isReserveActive = paletteUsesReserveRed
                    )
                }
            }

            // Camada de toque acessível (9 alvos verticais alinhados exatamente às 9 barras)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 11.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (barIndex in 1..BarAutonomyCalibrationEngine.TOTAL_BARS) {
                    val isFilled = barIndex <= clampedBars
                    val barPaletteState = when {
                        !isFilled -> "vazia"
                        isReserve -> "alerta_vermelho"
                        else -> "normal"
                    }
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = "Barra $barIndex de 9"
                                stateDescription = "$barPaletteState:$clampedBars/9"
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    // Tocar na barra 1 quando já está em 1/9 alterna para 0/9
                                    val nextValue = if (barIndex == 1 && clampedBars == 1) 0 else barIndex
                                    onSelectBars(nextValue)
                                }
                            )
                            .testTag("gauge_bar_$barIndex")
                    )
                }
            }
        }

        // Régua numérica 1..9 alinhada abaixo das barras + micro-LED discreto de barra calibrada (1..8)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            for (barIndex in 1..BarAutonomyCalibrationEngine.TOTAL_BARS) {
                val isFilled = barIndex <= clampedBars
                val isCalibratable = barIndex in BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MIN..BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MAX
                val isCalibrated = isCalibratable && barIndex in calibratedBarLevels
                val labelColor = when {
                    isFilled && isReserve -> SanderoGaugeColors.ReserveRedHighlight
                    isFilled -> activeHighlight
                    isCalibrated -> StatusGreen.copy(alpha = 0.90f)
                    else -> TextMuted
                }
                val ledStateDesc = when {
                    !isCalibratable -> "REFERENCE"
                    isCalibrated -> "CALIBRATED"
                    else -> "PENDING"
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "$barIndex",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = if (isFilled || isCalibrated) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 9.5.sp,
                            color = labelColor
                        )
                    )
                    // Micro-filete LED automotivo: verde aceso = barra concluída; grafite discreto = pendente; barra 9 = referência
                    Box(
                        modifier = Modifier
                            .width(if (isCalibratable) 12.dp else 6.dp)
                            .height(3.dp)
                            .background(
                                color = when {
                                    isCalibrated -> StatusGreen
                                    isCalibratable -> Color(0xFF283442)
                                    else -> Color(0xFF47576A)
                                },
                                shape = RoundedCornerShape(1.5.dp)
                            )
                            .then(
                                if (isCalibrated) {
                                    Modifier.border(
                                        width = 0.5.dp,
                                        color = Color(0xFFA7F3D0).copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(1.5.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .semantics {
                                contentDescription = when {
                                    !isCalibratable -> "Barra 9 de 9: referência de tanque cheio"
                                    isCalibrated -> "Barra $barIndex de 9: calibrada"
                                    else -> "Barra $barIndex de 9: pendente de calibração"
                                }
                                stateDescription = ledStateDesc
                            }
                            .testTag("gauge_calibrated_indicator_$barIndex")
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawOuterBrushedSteelBezel(
    w: Float,
    h: Float,
    cutPx: Float,
    accentColor: Color,
    accentWeight: Float,
    reusablePath: Path
) {
    populateChamferedRectPath(reusablePath, 0f, 0f, w, h, cutPx)

    // Base metálica grafite escovada com gradiente direcional
    drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF313B47),
                0.35f to Color(0xFF222A33),
                0.78f to Color(0xFF192028),
                1.00f to Color(0xFF26303B)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )

    // Micro-linhas horizontais de aço escovado
    clipPath(reusablePath) {
        val step = 2.4.dp.toPx().coerceAtLeast(2.4f)
        var y = step
        var idx = 0
        while (y < h - 1f) {
            drawLine(
                color = if (idx % 2 == 0) Color(0x0EE0ECF8) else Color(0x10020305),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 0.75f
            )
            y += step
            idx++
        }
    }

    // Contorno chanfrado superior iluminado e inferior com profundidade controlada
    val lowerAccentEdge = lerp(
        Color(0x55364352),
        accentColor.copy(alpha = 0.36f),
        accentWeight.coerceIn(0f, 1f)
    )
    drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xCC9CB0C4),
                0.42f to Color(0x664A5A6C),
                0.80f to lowerAccentEdge,
                1.00f to Color(0x995B6E82)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        style = Stroke(width = 1.25.dp.toPx())
    )
}

/**
 * Nível intermediário de baixo-relevo (leito metálico grafite escovado):
 * - Fica claramente rebaixado em relação à moldura externa (sombras nas paredes superior e esquerda).
 * - Mantém tonalidade grafite intermediária (#1C2430 -> #2C3847) para criar forte contraste
 *   estrutural com as 9 micro-cavidades individuais profundamente escavadas em preto/chumbo.
 */
private fun DrawScope.drawOuterGaugeRecessedBed(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cutPx: Float,
    accentColor: Color,
    accentIntensity: Float,
    reusablePath: Path
) {
    populateChamferedRectPath(reusablePath, left, top, width, height, cutPx)
    val r = left + width
    val b = top + height

    // Base grafite intermediária escavada (destaca as nervuras metálicas entre as 9 barras)
    drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF151C25),
                0.35f to Color(0xFF1E2733),
                0.78f to Color(0xFF25303E),
                1.00f to Color(0xFF2E3B4B)
            ),
            start = Offset(left, top),
            end = Offset(r, b)
        )
    )

    clipPath(reusablePath) {
        // Textura horizontal de aço usinado no leito intermediário
        val grainStep = 2.6.dp.toPx().coerceAtLeast(2.6f)
        var gy = top + grainStep
        var idx = 0
        while (gy < b - 1f) {
            drawLine(
                color = if (idx % 2 == 0) Color(0x11DCEBF8) else Color(0x14010204),
                start = Offset(left, gy),
                end = Offset(r, gy),
                strokeWidth = 0.8f
            )
            gy += grainStep
            idx++
        }

        // Oclusão concentrada apenas junto às paredes superior e esquerda (profundidade sem apagar as barras)
        val topShadowH = minOf(8.5.dp.toPx(), height * 0.24f)
        val leftShadowW = minOf(7.5.dp.toPx(), width * 0.12f)
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xEB000000),
                    0.45f to Color(0x88000000),
                    1.00f to Color.Transparent
                ),
                startY = top,
                endY = top + topShadowH
            ),
            topLeft = Offset(left, top),
            size = Size(width, topShadowH)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xD6000000),
                    0.50f to Color(0x66000000),
                    1.00f to Color.Transparent
                ),
                startX = left,
                endX = left + leftShadowW
            ),
            topLeft = Offset(left, top),
            size = Size(leftShadowW, height)
        )

        // Rebote luminoso na parede interna inferior e direita
        val slopeH = minOf(4.dp.toPx(), height * 0.16f)
        val slopeColor = lerp(
            Color(0x42A8BCD1),
            accentColor.copy(alpha = 0.34f),
            accentIntensity.coerceIn(0f, 1f)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, slopeColor),
                startY = b - slopeH,
                endY = b
            ),
            topLeft = Offset(left, b - slopeH),
            size = Size(width, slopeH)
        )
    }

    // Degrau chanfrado da cavidade externa: corte escuro topo/esquerda + reflexo metálico base/direita
    val bottomRightLip = lerp(
        Color(0xD093A8BE),
        accentColor.copy(alpha = 0.72f),
        accentIntensity.coerceIn(0f, 1f)
    )
    drawPath(
        path = reusablePath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xF0020305),
                0.42f to Color(0xAA0A0F16),
                0.70f to Color(0xCC697E94),
                1.00f to bottomRightLip
            ),
            start = Offset(left, top),
            end = Offset(r, b)
        ),
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun DrawScope.drawIndividualBarSlot(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    fillFraction: Float,
    primaryColor: Color,
    highlightColor: Color,
    shadowColor: Color,
    isReserveZoneSlot: Boolean,
    isReserveActive: Boolean
) {
    val clampedFill = fillFraction.coerceIn(0f, 1f)
    val slotRadius = minOf(2.6.dp.toPx(), width * 0.22f, height * 0.12f)
    val slotCorner = CornerRadius(slotRadius, slotRadius)

    // 1. Rebaixo externo (sombra de corte superior/esquerda + colar metálico da micro-cavidade)
    drawRoundRect(
        color = Color(0xFF010204),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = slotCorner
    )

    // 2. Fundo interno profundo da micro-cavidade (preto-chumbo bem mais fundo que o leito grafite)
    val pitInset = 1.35.dp.toPx()
    val pitLeft = left + pitInset
    val pitTop = top + pitInset
    val pitW = (width - pitInset * 2f).coerceAtLeast(3f)
    val pitH = (height - pitInset * 2f).coerceAtLeast(6f)
    val pitCorner = CornerRadius((slotRadius * 0.68f).coerceAtLeast(1f))

    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF010204),
                0.48f to Color(0xFF05080D),
                0.86f to Color(0xFF0A1019),
                1.00f to Color(0xFF121B27)
            ),
            start = Offset(pitLeft, pitTop),
            end = Offset(pitLeft + pitW, pitTop + pitH)
        ),
        topLeft = Offset(pitLeft, pitTop),
        size = Size(pitW, pitH),
        cornerRadius = pitCorner
    )

    // Sombra interna profunda projetada pelas paredes superior e esquerda da micro-cavidade
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xF5000000),
                0.42f to Color(0x96000000),
                1.00f to Color.Transparent
            ),
            startY = pitTop,
            endY = pitTop + pitH * 0.34f
        ),
        topLeft = Offset(pitLeft, pitTop),
        size = Size(pitW, pitH * 0.34f),
        cornerRadius = pitCorner
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xDE000000),
                0.55f to Color(0x52000000),
                1.00f to Color.Transparent
            ),
            startX = pitLeft,
            endX = pitLeft + pitW * 0.34f
        ),
        topLeft = Offset(pitLeft, pitTop),
        size = Size(pitW * 0.34f, pitH)
    )

    // Miolo discreto da barra apagada (efeito segmento inativo encaixado no fundo da cavidade)
    if (clampedFill < 0.96f) {
        val unlitAlpha = (1f - clampedFill).coerceIn(0f, 1f)
        val corePad = 1.6.dp.toPx()
        val coreW = (pitW - corePad * 2f).coerceAtLeast(2f)
        val coreH = (pitH - corePad * 2f).coerceAtLeast(4f)
        val coreLeft = pitLeft + corePad
        val coreTop = pitTop + corePad
        val coreCorner = CornerRadius(1.2.dp.toPx())

        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF16202C).copy(alpha = 0.68f * unlitAlpha),
                    0.50f to Color(0xFF0E1620).copy(alpha = 0.56f * unlitAlpha),
                    1.00f to Color(0xFF1B2736).copy(alpha = 0.62f * unlitAlpha)
                ),
                startY = coreTop,
                endY = coreTop + coreH
            ),
            topLeft = Offset(coreLeft, coreTop),
            size = Size(coreW, coreH),
            cornerRadius = coreCorner
        )
        drawRoundRect(
            color = Color(0xFF42556B).copy(alpha = 0.36f * unlitAlpha),
            topLeft = Offset(coreLeft, coreTop),
            size = Size(coreW, coreH),
            cornerRadius = coreCorner,
            style = Stroke(width = 0.75.dp.toPx())
        )
    }

    // Marcação sutil na base das 2 primeiras cavidades (zona baixa estimada quando vazia)
    if (isReserveZoneSlot && clampedFill < 0.25f) {
        val emptyMarkerAlpha = (1f - (clampedFill / 0.25f)).coerceIn(0f, 1f) * 0.38f
        drawRect(
            color = SanderoGaugeColors.ReserveRedPrimary.copy(alpha = emptyMarkerAlpha),
            topLeft = Offset(pitLeft + 1.2f, pitTop + pitH - 2.6.dp.toPx()),
            size = Size((pitW - 2.4f).coerceAtLeast(1f), 2.4.dp.toPx())
        )
    }

    // 3. Preenchimento metálico 3D da barra com surgimento/recolhimento contínuo e crista iluminada
    if (clampedFill > 0.004f) {
        // Fade suave no início/fim evita qualquer "salto" visual ao surgir ou desaparecer
        val fillAlpha = (clampedFill / 0.16f).coerceIn(0f, 1f)
        // Pulso cinético suave durante o movimento (0 nos extremos 0/1, máximo no meio do percurso)
        val motionPulse = sin(clampedFill * PI).toFloat().coerceIn(0f, 1f)

        val fillPad = 1.0.dp.toPx()
        val fillMaxH = (pitH - fillPad * 2f).coerceAtLeast(2f)
        val fillH = (fillMaxH * clampedFill).coerceAtLeast(1.5f)
        val fillLeft = pitLeft + fillPad
        val fillTop = pitTop + pitH - fillPad - fillH
        val fillW = (pitW - fillPad * 2f).coerceAtLeast(2f)
        val fillCorner = CornerRadius(1.2.dp.toPx())

        // Reflexo interno suave nas paredes escuras da cavidade acima da barra em ascensão/descida
        val emptyAboveH = (fillTop - pitTop).coerceAtLeast(0f)
        if (emptyAboveH > 2f) {
            val glowHeight = minOf(emptyAboveH, pitH * 0.34f)
            val wallGlowTop = fillTop - glowHeight
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        1.00f to highlightColor.copy(alpha = (0.14f + 0.14f * motionPulse) * fillAlpha)
                    ),
                    startY = wallGlowTop,
                    endY = fillTop
                ),
                topLeft = Offset(pitLeft + 0.5f, wallGlowTop),
                size = Size((pitW - 1f).coerceAtLeast(1f), glowHeight)
            )
        }

        // Corpo metálico 3D da barra
        val topTint = lerp(
            highlightColor,
            Color.White,
            (if (isReserveActive) 0.22f else 0.15f) + 0.16f * motionPulse
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to topTint.copy(alpha = fillAlpha),
                    0.18f to primaryColor.copy(alpha = fillAlpha),
                    0.76f to lerp(primaryColor, shadowColor, 0.32f).copy(alpha = fillAlpha),
                    1.00f to shadowColor.copy(alpha = fillAlpha)
                ),
                startY = fillTop,
                endY = fillTop + fillH
            ),
            topLeft = Offset(fillLeft, fillTop),
            size = Size(fillW, fillH),
            cornerRadius = fillCorner
        )

        // Faixa luminosa de menisco/crista logo abaixo da borda superior durante preenchimento/esvaziamento
        if (motionPulse > 0.04f && fillH > 3.5f) {
            val crestBandH = minOf(fillH * 0.35f, 5.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White.copy(alpha = 0.36f * motionPulse * fillAlpha),
                        1.00f to Color.Transparent
                    ),
                    startY = fillTop,
                    endY = fillTop + crestBandH
                ),
                topLeft = Offset(fillLeft, fillTop),
                size = Size(fillW, crestBandH),
                cornerRadius = fillCorner
            )
        }

        // Chanfro lateral metálico (reflexo esquerdo claro + profundidade direita moderada)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.28f * fillAlpha),
                    0.28f to Color.Transparent,
                    0.78f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.30f * fillAlpha)
                ),
                startX = fillLeft,
                endX = fillLeft + fillW
            ),
            topLeft = Offset(fillLeft, fillTop),
            size = Size(fillW, fillH),
            cornerRadius = fillCorner
        )

        // Filete especular superior (reforçado discretamente enquanto a barra desliza)
        val specularAlpha = ((0.58f + 0.30f * motionPulse) * fillAlpha).coerceIn(0f, 0.92f)
        drawLine(
            color = Color.White.copy(alpha = specularAlpha),
            start = Offset(fillLeft + 1f, fillTop + 0.9f),
            end = Offset(fillLeft + fillW - 1f, fillTop + 0.9f),
            strokeWidth = 1.15.dp.toPx()
        )
    }

    // 4. Relevo chanfrado nítido da cavidade individual:
    //    topo/esquerda em sombra de usinagem escura + base/direita em catchlight metálico bem definido
    val bottomRightRim = lerp(
        Color(0xE09AB0C7),
        highlightColor.copy(alpha = 0.88f),
        clampedFill
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xF5020406),
                0.42f to Color(0xC00B1119),
                0.68f to Color(0xD4687D93),
                1.00f to bottomRightRim
            ),
            start = Offset(left, top),
            end = Offset(left + width, top + height)
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = slotCorner,
        style = Stroke(width = 1.35.dp.toPx())
    )

    // Filete de luz explícito no chanfro inferior e direito (garante leitura imediata das 9 cavidades vazias)
    val bevelInset = slotRadius * 0.75f
    val lipStroke = 1.1.dp.toPx()
    val lipColor = lerp(
        Color(0xB89EB5CC),
        highlightColor.copy(alpha = 0.78f),
        clampedFill
    )
    if (width > bevelInset * 2f + 2f) {
        drawLine(
            color = lipColor,
            start = Offset(left + bevelInset, top + height + 0.35f),
            end = Offset(left + width - bevelInset * 0.5f, top + height + 0.35f),
            strokeWidth = lipStroke
        )
    }
    if (height > bevelInset * 2f + 2f) {
        drawLine(
            color = lipColor.copy(alpha = lipColor.alpha * 0.85f),
            start = Offset(left + width + 0.35f, top + bevelInset),
            end = Offset(left + width + 0.35f, top + height - bevelInset * 0.5f),
            strokeWidth = lipStroke
        )
    }
}

private fun populateChamferedRectPath(
    path: Path,
    l: Float,
    t: Float,
    w: Float,
    h: Float,
    cut: Float
) {
    val c = cut.coerceIn(0f, minOf(w, h) * 0.35f)
    val r = l + w
    val b = t + h
    path.reset()
    path.moveTo(l + c, t)
    path.lineTo(r - c, t)
    path.lineTo(r, t + c)
    path.lineTo(r, b - c)
    path.lineTo(r - c, b)
    path.lineTo(l + c, b)
    path.lineTo(l, b - c)
    path.lineTo(l, t + c)
    path.close()
}
