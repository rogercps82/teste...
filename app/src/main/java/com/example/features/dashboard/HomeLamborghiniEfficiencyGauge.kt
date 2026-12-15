package com.example.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * Home efficiency instrument using the same machined supercar dial as Trip Performance.
 * The displayed value is the latest completed, real full-tank cycle; no estimated/live
 * value is substituted when a completed cycle is unavailable.
 */
@Composable
fun HomeLamborghiniEfficiencyGauge(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    val cycle = uiState.latestCompletedCycle?.takeIf {
        it.kmPerLiter.isFinite() && it.kmPerLiter >= 0.0 &&
            it.distanceKm.isFinite() && it.distanceKm > 0.0 &&
            it.totalLiters.isFinite() && it.totalLiters > 0.0
    }
    val target = cycle?.kmPerLiter?.coerceIn(0.0, 7.5)?.toFloat() ?: 0f
    val animatedValue by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "home_efficiency_gauge_value"
    )
    val display = cycle?.let { Formatters.formatNumber(it.kmPerLiter, 1) } ?: "--"

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 12.dp,
        testTag = "home_lamborghini_efficiency_gauge"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "AUTOVEX • PERFORMANCE",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.15.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = "CONSUMO MÉDIO REAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    color = TextSecondary
                )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 270.dp)
                    .aspectRatio(1f)
                    .testTag("home_lamborghini_efficiency_dial"),
                contentAlignment = Alignment.Center
            ) {
                LamborghiniCockpitEfficiencyDial(
                    value = if (cycle != null) animatedValue else null,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = display,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 39.sp,
                            letterSpacing = 1.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "KM/L",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                            color = TextSecondary
                        )
                    )
                    Text(
                        text = "CONSUMO MÉDIO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp,
                            color = TextMuted
                        )
                    )
                }
            }
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                hasAccentSeam = cycle != null,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 10.dp,
                    vertical = 8.dp
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (cycle != null) {
                            "CICLO REAL #${cycle.cycleNumber} • ${cycle.endEntry.fuelType.uppercase()}"
                        } else {
                            "AGUARDANDO PRIMEIRO CICLO COMPLETO"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 0.35.sp,
                            color = if (cycle != null) ClusterRedline else TextMuted
                        )
                    )
                    Text(
                        text = if (cycle != null) {
                            "${Formatters.formatNumber(cycle.distanceKm, 0)} km apurados • ${Formatters.formatNumber(cycle.totalLiters, 2)} L"
                        } else {
                            "A média aparecerá após concluir um ciclo entre tanques cheios."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = TextSecondary
                        )
                    )
                }
            }
        }
    }
}
