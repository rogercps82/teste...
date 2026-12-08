package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.ui.graphics.vector.ImageVector

sealed class AutovexDestination(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Dashboard : AutovexDestination(
        route = "dashboard",
        title = "Cockpit",
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed
    )

    object VehicleProfile : AutovexDestination(
        route = "vehicle_profile",
        title = "Veículo",
        selectedIcon = Icons.Filled.DirectionsCar,
        unselectedIcon = Icons.Outlined.DirectionsCar
    )

    object ChartsModule : AutovexDestination(
        route = "graficos",
        title = "Gráficos",
        selectedIcon = Icons.Filled.InsertChart,
        unselectedIcon = Icons.Outlined.InsertChart
    )

    object FuelModule : AutovexDestination(
        route = "abastecer",
        title = "Abastecer",
        selectedIcon = Icons.Filled.LocalGasStation,
        unselectedIcon = Icons.Outlined.LocalGasStation
    ) {
        const val ARG_TAB = "tab"
        const val ARG_FUEL_FILTER = "fuelFilter"
        const val ARG_PERIOD_FILTER = "periodFilter"
        const val ARG_CUSTOM_START_MS = "customStartMs"
        const val ARG_CUSTOM_END_MS = "customEndMs"
        const val ARG_PERIOD_LABEL = "periodLabel"

        const val ROUTE_PATTERN =
            "abastecer?tab={$ARG_TAB}&fuelFilter={$ARG_FUEL_FILTER}&periodFilter={$ARG_PERIOD_FILTER}&customStartMs={$ARG_CUSTOM_START_MS}&customEndMs={$ARG_CUSTOM_END_MS}&periodLabel={$ARG_PERIOD_LABEL}"

        fun createFilteredHistoryRoute(
            fuelFilter: String,
            periodFilter: com.example.domain.model.FuelPeriodFilter = com.example.domain.model.FuelPeriodFilter.ALL,
            customStartMs: Long? = null,
            customEndMs: Long? = null,
            periodLabel: String? = null
        ): String {
            val encodedFuel = encodeNavArg(fuelFilter)
            val encodedPeriod = encodeNavArg(periodFilter.name)
            val encodedLabel = encodeNavArg(periodLabel.orEmpty())
            val startVal = customStartMs ?: -1L
            val endVal = customEndMs ?: -1L
            return "abastecer?tab=1&fuelFilter=$encodedFuel&periodFilter=$encodedPeriod&customStartMs=$startVal&customEndMs=$endVal&periodLabel=$encodedLabel"
        }

        private fun encodeNavArg(value: String): String {
            if (value.isEmpty()) return ""
            return java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
        }

        fun decodeNavArg(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            return if (raw.contains('%')) {
                runCatching {
                    java.net.URLDecoder.decode(raw, Charsets.UTF_8.name())
                }.getOrDefault(raw)
            } else {
                raw
            }
        }
    }

    object MaintenanceModule : AutovexDestination(
        route = "manutencao",
        title = "Manutenção",
        selectedIcon = Icons.Filled.Engineering,
        unselectedIcon = Icons.Outlined.Engineering
    )

    object FinancialModule : AutovexDestination(
        route = "financeiro",
        title = "Financeiro",
        selectedIcon = Icons.Filled.MonetizationOn,
        unselectedIcon = Icons.Outlined.MonetizationOn
    )

    object PerformanceModule : AutovexDestination(
        route = "desempenho",
        title = "Desempenho",
        selectedIcon = Icons.Filled.TrendingUp,
        unselectedIcon = Icons.Outlined.TrendingUp
    )

    object IntelligenceModule : AutovexDestination(
        route = "inteligencia",
        title = "Diagnóstico",
        selectedIcon = Icons.Filled.Analytics,
        unselectedIcon = Icons.Outlined.Analytics
    )

    object AlertsCenter : AutovexDestination(
        route = "central_alertas",
        title = "Alertas",
        selectedIcon = Icons.Filled.Notifications,
        unselectedIcon = Icons.Outlined.Notifications
    )

    object BackupSystem : AutovexDestination(
        route = "backup_system",
        title = "Backup",
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build
    )

    object TollManagement : AutovexDestination(
        route = "gestao_pedagios",
        title = "Pedágios",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong
    )

    object DataIntegrity : AutovexDestination(
        route = "central_integridade_dados",
        title = "Integridade",
        selectedIcon = Icons.Filled.VerifiedUser,
        unselectedIcon = Icons.Outlined.VerifiedUser
    )

    object SmartTimeline : AutovexDestination(
        route = "linha_do_tempo_inteligente",
        title = "Linha do Tempo",
        selectedIcon = Icons.Filled.Timeline,
        unselectedIcon = Icons.Outlined.Timeline
    )

    object GeneralPerformanceReport : AutovexDestination(
        route = "relatorio_geral_desempenho",
        title = "Relatório Geral",
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    )

    object TripManagement : AutovexDestination(
        route = "modulo_viagens",
        title = "Viagens",
        selectedIcon = Icons.Filled.DirectionsCar,
        unselectedIcon = Icons.Outlined.DirectionsCar
    )

    object RevenueModule : AutovexDestination(
        route = "modulo_receitas",
        title = "Receitas",
        selectedIcon = Icons.Filled.MonetizationOn,
        unselectedIcon = Icons.Outlined.MonetizationOn
    )

    object AdxSync : AutovexDestination(
        route = "sincronizacao_adx",
        title = "ADX 1.0",
        selectedIcon = Icons.Filled.SyncAlt,
        unselectedIcon = Icons.Outlined.SyncAlt
    )

    object ObdConnect : AutovexDestination(
        route = "autovex_obd_connect",
        title = "OBD Connect",
        selectedIcon = Icons.Filled.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth
    )

    object TripPerformanceSummary : AutovexDestination(
        route = "resumo_trip_performance",
        title = "Resumo da Viagem",
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    )

    companion object {
        val bottomNavItems = listOf(
            Dashboard,
            FuelModule,
            MaintenanceModule,
            ChartsModule,
            VehicleProfile
        )
    }
}
