package com.example.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.OxaniumFontFamily

/**
 * Cockpit semicircular consumption cluster.
 * All displayed measurements come from the latest valid completed fuel cycle
 * or the persisted vehicle telemetry; missing measurements remain unavailable.
 */
@Composable
fun HomeLamborghiniEfficiencyGauge(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    val cycle = uiState.latestCompletedCycle?.takeIf {
        it.kmPerLiter.isFinite() && it.kmPerLiter > 0.0 &&
            it.distanceKm.isFinite() && it.distanceKm > 0.0 &&
            it.totalLiters.isFinite() && it.totalLiters > 0.0 &&
            it.totalCost.isFinite() && it.totalCost >= 0.0 &&
            it.costPerKm.isFinite() && it.costPerKm >= 0.0
    }
    val target = cycle?.kmPerLiter?.coerceIn(0.0, 35.0)?.toFloat() ?: 0f
    val animatedValue by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
        label = "cockpit_semicircle_consumption_needle"
    )
    val display = cycle?.let { Formatters.formatNumber(it.kmPerLiter, 1) } ?: "--"
    val currentOdometer = uiState.vehicle?.currentOdometer
        ?.takeIf { it.isFinite() && it > 0.0 }
    val overallAverage = uiState.telemetry.realKmL
        ?.takeIf { it.isFinite() && it > 0.0 }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        hasRivets = false,
        cutCornerSize = 10.dp,
        testTag = "home_lamborghini_efficiency_gauge"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "AUTOVEX • CONSUMO REAL",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.15.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = if (cycle != null) {
                    "CICLO REAL #${cycle.cycleNumber} • ${cycle.endEntry.fuelType.uppercase()}"
                } else {
                    "AGUARDANDO CICLO COMPLETO VÁLIDO"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    letterSpacing = 0.65.sp,
                    color = if (cycle != null) Color(0xFFFF781F) else TextMuted
                )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 430.dp)
                    .aspectRatio(1.52f)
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
                        .offset(y = 17.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = display,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 35.sp,
                            letterSpacing = 0.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "km/L",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.8.sp,
                            color = TextSecondary
                        )
                    )
                }
            }

            // Real cycle telemetry: no placeholder or sample values.
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                hasAccentSeam = cycle != null,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryValue(
                            label = "DISTÂNCIA DO CICLO",
                            value = cycle?.let { "${Formatters.formatNumber(it.distanceKm, 1)} km" } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryValue(
                            label = "LITROS DO CICLO",
                            value = cycle?.let { "${Formatters.formatNumber(it.totalLiters, 2)} L" } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryValue(
                            label = "CUSTO DO CICLO",
                            value = cycle?.let { Formatters.formatCurrency(it.totalCost) } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryValue(
                            label = "CUSTO POR KM",
                            value = cycle?.let { Formatters.formatCurrency(it.costPerKm) + "/km" } ?: "--",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(1.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ODÔMETRO ATUAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextMuted
                                )
                            )
                            Text(
                                text = currentOdometer?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "MÉDIA GERAL REAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextMuted
                                )
                            )
                            Text(
                                text = overallAverage?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "--",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.25.sp,
                color = TextMuted
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = OxaniumFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )
    }
}
