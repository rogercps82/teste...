package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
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
    )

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
