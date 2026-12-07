package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Moldura metálica chanfrada em aço escovado para a identidade Sport Dark:
 * - Recebe as cores animadas (`AnimatedFuelVisualTheme`) diretamente sem depender de valores fixos.
 * - Moldura dupla metálica alinhada ao contorno da imagem
 *   (sem nenhum quadrado ou retângulo girando sobre o conteúdo).
 * - Pulso luminoso contínuo com ponto de luz concentrado e rastro progressivamente transparente
 *   calculado via `Path` + `PathMeasure` sobre o perímetro real (4 bordas + cantos arredondados).
 */
@Composable
fun AnimatedCrystalBorder(
    fuelTheme: AnimatedFuelVisualTheme,
    cornerRadius: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val motionActive = LocalMotionEnabled.current && rememberLifecycleActive()
    val staticProgress = remember { mutableFloatStateOf(0.18f) }
    val progressState: State<Float> = if (motionActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "animated_crystal_border")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "crystal_border_progress"
        )
    } else {
        staticProgress
    }

    val perimeterPath = remember { Path() }
    val innerBevelPath = remember { Path() }
    val segmentPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    val currentTheme by rememberUpdatedState(fuelTheme)
    val currentCornerRadius by rememberUpdatedState(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val theme = currentTheme
                val cutDp = currentCornerRadius

                if (w <= 8f || h <= 8f) {
                    return@drawWithCache onDrawBehind { }
                }

                val strokePx = 1.65.dp.toPx()
                val inset = strokePx * 0.5f
                val cutPx = cutDp.toPx().coerceAtMost(minOf(w, h) * 0.28f)
                val innerInset = 2.8.dp.toPx()
                val hasInnerBevel = w > innerInset * 4f && h > innerInset * 4f

                buildOctagonalChamferPath(
                    left = inset,
                    top = inset,
                    width = w - strokePx,
                    height = h - strokePx,
                    cutPx = cutPx,
                    outPath = perimeterPath
                )
                val outerBorderBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFFD6E3F0),
                        0.26f to theme.borderStart.copy(alpha = 0.85f),
                        0.55f to theme.primary.copy(alpha = 0.72f),
                        0.82f to theme.borderEnd.copy(alpha = 0.56f),
                        1.00f to Color(0xFF1D242E)
                    ),
                    start = Offset(inset, inset),
                    end = Offset(w - inset, h - inset)
                )

                val innerBevelBrush = if (hasInnerBevel) {
                    buildOctagonalChamferPath(
                        left = innerInset,
                        top = innerInset,
                        width = w - innerInset * 2f,
                        height = h - innerInset * 2f,
                        cutPx = (cutPx - innerInset * 0.7f).coerceAtLeast(2f),
                        outPath = innerBevelPath
                    )
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0x88DCE6F2),
                            theme.highlight.copy(alpha = 0.28f),
                            theme.primary.copy(alpha = 0.36f),
                            Color(0x3805070B)
                        ),
                        start = Offset(innerInset, innerInset),
                        end = Offset(w - innerInset, h - innerInset)
                    )
                } else {
                    null
                }

                pathMeasure.setPath(perimeterPath, true)
                val totalLen = pathMeasure.length
                val innerStrokePx = 0.85.dp.toPx()
                val outerTrailBaseW = 8.2.dp.toPx()
                val midTrailBaseW = 3.6.dp.toPx()
                val coreTrailBaseW = 1.65.dp.toPx()
                val headHaloR = 14.dp.toPx()
                val glintR = 10.dp.toPx()

                onDrawBehind {
                    // 1. Moldura externa estática octogonal chanfrada em aço escuro usinado
                    drawPath(
                        path = perimeterPath,
                        brush = outerBorderBrush,
                        style = Stroke(width = strokePx)
                    )

                    // 2. Bisel interno fino chanfrado em aço acetinado
                    if (innerBevelBrush != null) {
                        drawPath(
                            path = innerBevelPath,
                            brush = innerBevelBrush,
                            style = Stroke(width = innerStrokePx)
                        )
                    }

                    // 3. Perímetro octogonal real cacheado para pulso contínuo sem alocações por slice
                    if (totalLen > 0f) {
                        val p = progressState.value
                        val headDist = ((p % 1f) + 1f) % 1f * totalLen
                        val tailLen = totalLen * 0.32f

                        fun drawContourTriad(startD: Float, endD: Float, fade: Float, widthScale: Float) {
                            val cs = startD.coerceIn(0f, totalLen)
                            val ce = endD.coerceIn(0f, totalLen)
                            if (ce - cs <= 0.25f) return
                            segmentPath.reset()
                            pathMeasure.getSegment(cs, ce, segmentPath, true)
                            drawPath(
                                path = segmentPath,
                                color = theme.primary.copy(alpha = 0.22f * fade),
                                style = Stroke(width = outerTrailBaseW * widthScale, cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = segmentPath,
                                color = theme.highlight.copy(alpha = 0.78f * fade),
                                style = Stroke(width = midTrailBaseW * widthScale, cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = segmentPath,
                                color = Color.White.copy(alpha = 0.94f * fade),
                                style = Stroke(width = coreTrailBaseW * widthScale, cap = StrokeCap.Round)
                            )
                        }

                        val slices = 20
                        val overlap = (tailLen / slices) * 0.22f
                        for (i in 0 until slices) {
                            val t0 = i / slices.toFloat()
                            val t1 = (i + 1) / slices.toFloat()
                            val raw0 = headDist - tailLen * (1f - t0)
                            val raw1 = headDist - tailLen * (1f - t1) + if (i < slices - 1) overlap else 0f

                            val fade = t1 * t1 * (0.35f + 0.65f * t1)
                            val widthScale = 0.32f + 0.68f * t1

                            when {
                                raw0 < 0f && raw1 < 0f -> {
                                    drawContourTriad(raw0 + totalLen, raw1 + totalLen, fade, widthScale)
                                }
                                raw0 < 0f && raw1 >= 0f -> {
                                    drawContourTriad(raw0 + totalLen, totalLen, fade, widthScale)
                                    drawContourTriad(0f, raw1, fade, widthScale)
                                }
                                raw1 > totalLen && raw0 < totalLen -> {
                                    drawContourTriad(raw0, totalLen, fade, widthScale)
                                    drawContourTriad(0f, raw1 - totalLen, fade, widthScale)
                                }
                                raw0 >= totalLen -> {
                                    drawContourTriad(raw0 - totalLen, raw1 - totalLen, fade, widthScale)
                                }
                                else -> {
                                    drawContourTriad(raw0, raw1, fade, widthScale)
                                }
                            }
                        }

                        val headPos = pathMeasure.getPosition(headDist.coerceIn(0f, totalLen))
                        if (headPos != Offset.Unspecified) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.White,
                                        0.24f to theme.highlight.copy(alpha = 0.96f),
                                        0.55f to theme.primary.copy(alpha = 0.52f),
                                        1.00f to Color.Transparent
                                    ),
                                    center = headPos,
                                    radius = headHaloR
                                ),
                                radius = headHaloR,
                                center = headPos
                            )
                            drawCrystalSpecularGlint(
                                center = headPos,
                                radius = glintR,
                                intensity = 0.92f,
                                tint = theme.highlight
                            )
                        }
                    }
                }
            }
    )
}

/**
 * Componente temático dinâmico da arte principal do combustível (Tela de Abertura):
 * - Alterna suavemente (Crossfade) entre artes independentes por combustível com cores nativas distintas.
 * - Aplica aura externa luminosa, camadas de iluminação cromática controlada, reflexos cristalinos
 *   polidos, gradiente de profundidade e borda animada `AnimatedCrystalBorder` sincronizada.
 */
@Composable
fun DynamicFuelArtwork(
    fuelTheme: AnimatedFuelVisualTheme,
    isMeasurementActive: Boolean,
    activeFuelTitle: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val cutDp = cornerRadius.coerceIn(8.dp, 14.dp)
    val shape = CutCornerShape(cutDp)
    val motionEnabled = LocalMotionEnabled.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dynamic_fuel_artwork_container")
            .drawBehind {
                val cutPx = cutDp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.28f)
                val ambientShadow = buildOctagonalChamferPath(
                    left = 3.dp.toPx(),
                    top = 6.dp.toPx(),
                    width = size.width,
                    height = size.height,
                    cutPx = cutPx
                )
                drawPath(path = ambientShadow, color = Color(0x42000000))
                val contactShadow = buildOctagonalChamferPath(
                    left = 1.6.dp.toPx(),
                    top = 3.2.dp.toPx(),
                    width = size.width,
                    height = size.height,
                    cutPx = cutPx
                )
                drawPath(path = contactShadow, color = Color(0x78000000))
            }
            .clip(shape)
            .background(Color(0xFF0A0D12))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            // 1. Arte temática independente por combustível integrada por difusão suave ao fundo grafite
            Crossfade(
                targetState = fuelTheme.source,
                animationSpec = tween(durationMillis = if (motionEnabled) 420 else 0),
                label = "fuel_hero_artwork_crossfade",
                modifier = Modifier
                    .fillMaxSize()
                    .autovexEdgeOpacityFeatherMask(
                        fadeTopEdge = true,
                        topOpaqueStart = 0.14f,
                        bottomFadeStart = 0.60f,
                        leftFadeWidth = 0.14f,
                        rightFadeWidth = 0.14f
                    )
            ) { currentSource ->
                Image(
                    painter = painterResource(id = currentSource.imageRes),
                    contentDescription = stringResource(id = currentSource.imageCdRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("smart_opening_hero_image")
                )
            }

            // 2. Gradação seletiva (ex.: marrom #79502F para Gasolina Aditivada, lilás #A879D6 para Outros)
            if (fuelTheme.imageTintOverlay.alpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fuelTheme.imageTintOverlay)
                )
            }

            // 3. Gradiente escuro industrial na base para legibilidade nítida dos dados sobre a arte
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0x28080A0D),
                                0.45f to Color(0x47080A0D),
                                1.00f to Color(0xE80A0D12)
                            )
                        )
                    )
            )

            // 4. Moldura fixa em aço escovado: acabamento metálico sem efeito de vidro ou cristal
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        BorderStroke(
                            width = 1.35.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFD5DEE8),
                                    Color(0xFF657181),
                                    Color(0xFF252D38),
                                    fuelTheme.primary.copy(alpha = 0.48f),
                                    Color(0xFF7F8B99)
                                )
                            )
                        ),
                        shape
                    )
                    .testTag("smart_opening_animated_border")
            )

            // 5. Etiqueta temática superior esquerda em cavidade chanfrada industrial
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CutCornerShape(5.dp))
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            cutPx = 5.dp.toPx(),
                            accentColor = fuelTheme.primary,
                            isFocused = true,
                            accentIntensity = 0.78f
                        )
                    }
                    .semantics(mergeDescendants = true) {}
                    .testTag("smart_opening_fuel_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(fuelTheme.highlight)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = fuelTheme.source.badgeLabel.uppercase(Locale("pt", "BR")),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.7.sp,
                            color = TextPrimary
                        )
                    )
                }
            }

            // 6. Resumo imediato na base do banner
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMeasurementActive) {
                            "CICLO DE CONSUMO ATIVO"
                        } else {
                            "CICLO AGUARDANDO REFERÊNCIA"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.75.sp,
                            color = fuelTheme.highlight.copy(alpha = 0.92f)
                        )
                    )
                    Text(
                        text = activeFuelTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 21.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Camada de cabeçalho integrada ao background para abas e sub-abas (Abastecer, Gráficos, Desempenho).
 * Reutiliza exatamente a mesma fonte dinâmica de artes (`FuelVisualTheme.imageRes` com `Crossfade`),
 * ocupando 100% da largura do cabeçalho sem aparência de card, sem bordas, sem elevação e sem molduras,
 * com dissolução suave por transparência real nas extremidades para fundir-se naturalmente ao HUD escuro.
 */
@Composable
fun DynamicFuelThemeStrip(
    fuelTheme: AnimatedFuelVisualTheme,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    height: Dp = 104.dp,
    testTag: String = "dynamic_fuel_theme_strip",
    fadeTopEdge: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val motionEnabled = LocalMotionEnabled.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag(testTag)
    ) {
        // Camada da imagem incorporada ao background com transparência real nas bordas (sem card/moldura)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .autovexEdgeOpacityFeatherMask(
                    fadeTopEdge = fadeTopEdge,
                    topOpaqueStart = 0.18f,
                    bottomFadeStart = 0.58f,
                    leftFadeWidth = 0.12f,
                    rightFadeWidth = 0.12f
                )
        ) {
            Crossfade(
                targetState = fuelTheme.source,
                animationSpec = if (motionEnabled) {
                    tween(durationMillis = 480, easing = FastOutSlowInEasing)
                } else {
                    snap()
                },
                label = "fuel_strip_artwork_crossfade"
            ) { currentSource ->
                Image(
                    painter = painterResource(id = currentSource.imageRes),
                    contentDescription = stringResource(id = currentSource.imageCdRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (fuelTheme.imageTintOverlay.alpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fuelTheme.imageTintOverlay)
                )
            }

            // Gradiente direcional escuro industrial garantindo contraste em todas as paletas de combustível
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xE80A0C0F),
                                0.48f to Color(0xB30D1116),
                                0.84f to Color(0x4D0D1116),
                                1.00f to Color(0x660A0C0F)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0x4D0A0C0F),
                                0.50f to Color.Transparent,
                                1.00f to Color(0xBF0A0C0F)
                            )
                        )
                    )
            )
        }

        // Conteúdo textual e controles do cabeçalho com hierarquia limpa sobre a camada integrada
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leadingContent?.invoke()

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 4.dp.toPx(),
                                accentColor = fuelTheme.primary,
                                isFocused = true,
                                accentIntensity = 0.70f
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(fuelTheme.highlight)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = fuelTheme.source.badgeLabel.uppercase(Locale("pt", "BR")),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.45.sp,
                                color = Color.White
                            ),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        letterSpacing = 0.45.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 11.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            trailingContent?.invoke()
        }
    }
}


