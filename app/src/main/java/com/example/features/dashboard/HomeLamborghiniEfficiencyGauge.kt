package com.example.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.features.obd.Elm327ProtocolEngine
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.obd.ObdSensorFreshnessState
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OxaniumFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ClusterText = Color(0xFFE9EEF4)
private val ClusterMuted = Color(0xFF9AA8B7)
private val ClusterOrange = Color(0xFFFF781F)
private val ClusterDivider = Color(0xFF394653)

/**
 * Wide, integrated AUTOVEX instrument cluster.
 * Every displayed measurement is sourced from persisted vehicle/fuel data.
 */
@Composable
fun HomeLamborghiniEfficiencyGauge(
    uiState: DashboardUiState,
    obdState: ObdLiveSnapshot? = null,
    modifier: Modifier = Modifier
) {
    val cycle = uiState.latestCompletedCycle?.takeIf {
        it.kmPerLiter.isFinite() && it.kmPerLiter > 0.0 &&
            it.distanceKm.isFinite() && it.distanceKm > 0.0 &&
            it.totalLiters.isFinite() && it.totalLiters > 0.0 &&
            it.totalCost.isFinite() && it.totalCost >= 0.0 &&
            it.costPerKm.isFinite() && it.costPerKm >= 0.0
    }
    val target = cycle?.kmPerLiter?.coerceIn(0.0, 18.0)?.toFloat() ?: 0f
    val animatedValue by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        label = "cockpit_semicircle_consumption_needle"
    )
    val display = if (cycle != null) Formatters.formatNumber(animatedValue.toDouble(), 1) else "--"
    val currentOdometer = uiState.vehicle?.currentOdometer
        ?.takeIf { it.isFinite() && it > 0.0 }
    val overallAverage = uiState.telemetry.realKmL
        ?.takeIf { it.isFinite() && it > 0.0 }
    val nowMs = System.currentTimeMillis()
    val coolantTemp = obdState?.takeIf {
        it.getPidFreshnessState(Elm327ProtocolEngine.PID_COOLANT_TEMP, nowMs) == ObdSensorFreshnessState.UPDATED
    }?.coolantTempC
    val batteryVoltage = obdState?.takeIf { it.isVoltageFresh(nowMs) }?.batteryVoltageV

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CutCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
            .drawWithCache {
                val cut = 20.dp.toPx()
                fun chassisPath(inset: Float): Path = Path().apply {
                    val left = inset
                    val top = inset
                    val right = size.width - inset
                    val bottom = size.height - inset
                    val c = (cut - inset * 0.45f).coerceAtLeast(5.dp.toPx())
                    moveTo(left + c, top)
                    lineTo(right - c, top)
                    lineTo(right, top + c)
                    lineTo(right, bottom - c)
                    lineTo(right - c, bottom)
                    lineTo(left + c, bottom)
                    lineTo(left, bottom - c)
                    lineTo(left, top + c)
                    close()
                }
                val outerShadow = chassisPath(0f)
                val outerMetal = chassisPath(1.5.dp.toPx())
                val innerBevel = chassisPath(5.dp.toPx())
                val recessedFace = chassisPath(10.dp.toPx())
                val insetLip = chassisPath(12.dp.toPx())
                onDrawBehind {
                    // Physical chassis: dark cast shadow, thick machined alloy and recessed cavity.
                    drawPath(outerShadow, Color(0xFF020305))
                    drawPath(
                        outerMetal,
                        Brush.verticalGradient(
                            listOf(Color(0xFFE0E5E9), Color(0xFF65717D), Color(0xFF252E38), Color(0xFF9AA6B1))
                        )
                    )
                    drawPath(
                        outerMetal,
                        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFF65717D), Color(0xFF303944))),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawPath(
                        innerBevel,
                        Brush.verticalGradient(
                            listOf(Color(0xFF080B0F), Color(0xFF687582), Color(0xFF151C24), Color(0xFF030507))
                        )
                    )
                    drawPath(
                        recessedFace,
                        Brush.verticalGradient(
                            listOf(Color(0xFF020305), Color(0xFF0B1016), Color(0xFF05070A), Color(0xFF111820))
                        )
                    )
                    drawPath(
                        insetLip,
                        Brush.verticalGradient(listOf(Color(0xFF596674), Color(0xFF151C24), Color(0xFF070A0E))),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Top and lower bevel catchlights make the metal read as a solid part.
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFE8EDF2).copy(alpha = 0.85f), Color.Transparent)),
                        Offset(26.dp.toPx(), 3.dp.toPx()),
                        Offset(size.width - 26.dp.toPx(), 3.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFF781F).copy(alpha = 0.6f), Color.Transparent)),
                        Offset(32.dp.toPx(), size.height - 3.dp.toPx()),
                        Offset(size.width - 32.dp.toPx(), size.height - 3.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            .testTag("home_lamborghini_efficiency_gauge")
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AUTOVEX",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    letterSpacing = 1.8.sp,
                    color = ClusterText
                )
            )
            Text(
                text = "CONSUMO REAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 1.25.sp,
                    color = ClusterOrange
                )
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF8293A3), Color.Transparent)))
        )
        Text(
            text = if (cycle != null) {
                "CICLO #${cycle.cycleNumber}  •  ${cycle.endEntry.fuelType.uppercase()}"
            } else {
                "SEM CICLO COMPLETO VÁLIDO"
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                letterSpacing = 0.85.sp,
                color = if (cycle != null) ClusterMuted else Color(0xFFFF765E)
            )
        )

        // The two live auxiliary readouts flank the semicircle as integrated side wings.
        // They are deliberately narrow, with no separate card row below the dial.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SensorWing(
                label = "TEMP.\nÁGUA",
                value = coolantTemp?.let { "$it°" } ?: "--",
                modifier = Modifier.weight(0.235f)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 470.dp)
                    .aspectRatio(1.43f)
                    .testTag("home_lamborghini_efficiency_dial"),
                contentAlignment = Alignment.Center
            ) {
                LamborghiniCockpitEfficiencyDial(
                    value = if (cycle != null) animatedValue else null,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = 18.dp)
                        .clip(CutCornerShape(9.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF020305), Color(0xFF111820), Color(0xFF05070A))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(Color(0xFF71808E), Color(0xFF202832), Color(0xFF9AA6B1))),
                            CutCornerShape(9.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = display,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 39.sp,
                            letterSpacing = 0.2.sp,
                            color = ClusterText
                        )
                    )
                    Text(
                        text = "km/L",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 2.2.sp,
                            color = ClusterMuted
                        )
                    )
                }
            }
            SensorWing(
                label = "BATT.",
                value = batteryVoltage?.takeIf { it.isFinite() }?.let { Formatters.formatNumber(it, 1) + "V" } ?: "--",
                modifier = Modifier.weight(0.235f)
            )
        }

        // Integrated lower telemetry strip: actual cycle values only.
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, ClusterDivider, Color.Transparent)))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClusterMetric(
                label = "DISTÂNCIA",
                value = cycle?.let { "${Formatters.formatNumber(it.distanceKm, 1)} km" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            ClusterMetric(
                label = "VOLUME",
                value = cycle?.let { "${Formatters.formatNumber(it.totalLiters, 2)} L" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            ClusterMetric(
                label = "CUSTO",
                value = cycle?.let { Formatters.formatCurrency(it.totalCost) } ?: "--",
                modifier = Modifier.weight(1f)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ClusterDivider.copy(alpha = 0.65f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClusterMetric(
                label = "CUSTO POR KM",
                value = cycle?.let { Formatters.formatCurrency(it.costPerKm) + "/km" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            ClusterMetric(
                label = "ODÔMETRO",
                value = currentOdometer?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            ClusterMetric(
                label = "MÉDIA GERAL",
                value = overallAverage?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "--",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CHK", style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = OxaniumFontFamily, fontSize = 8.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = ClusterMuted
            ))
            Text(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OxaniumFontFamily, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, color = ClusterText
                )
            )
            Text("-- °C", style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = OxaniumFontFamily, fontSize = 9.sp,
                fontWeight = FontWeight.Bold, color = ClusterMuted
            ))
            Text("0.0", style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = OxaniumFontFamily, fontSize = 8.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = ClusterMuted
            ))
        }
    }
}

@Composable
private fun ClusterMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.45.sp,
                color = ClusterMuted
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = OxaniumFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = ClusterText
            )
        )
    }
}


@Composable
private fun SensorWing(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(CutCornerShape(topStart = 3.dp, topEnd = 10.dp, bottomStart = 3.dp, bottomEnd = 10.dp))
            .drawWithCache {
                onDrawBehind {
                    val bevel = 2.dp.toPx()
                    drawRoundRect(
                        color = Color(0xFF000000),
                        topLeft = Offset(1.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 1.dp.toPx(), size.height - 2.dp.toPx()),
                        cornerRadius = CornerRadius(9.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF9AA6B1), Color(0xFF252E38), Color(0xFF05080C), Color(0xFF687582))
                        ),
                        cornerRadius = CornerRadius(9.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF080C11),
                        topLeft = Offset(bevel, bevel),
                        size = Size(size.width - bevel * 2, size.height - bevel * 2),
                        cornerRadius = CornerRadius(7.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF1D2731), Color(0xFF070A0E), Color(0xFF111820))
                        ),
                        topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                    drawLine(
                        Color(0xFFCFD7DE).copy(alpha = 0.68f),
                        Offset(8.dp.toPx(), 3.dp.toPx()),
                        Offset(size.width - 13.dp.toPx(), 3.dp.toPx()),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
            .padding(horizontal = 3.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 7.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.35.sp,
                color = ClusterMuted
            )
        )
        Box(
            Modifier
                .fillMaxWidth(0.72f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, ClusterOrange.copy(alpha = 0.9f), Color.Transparent)))
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = OxaniumFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (value == "--") ClusterMuted else ClusterText
            )
        )
    }
}
