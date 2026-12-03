package com.example.ui.components

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.VehicleEntity
import com.example.domain.model.Vehicle
import com.example.features.adx.AdxSyncScreen
import com.example.features.adx.AdxSyncUiState
import com.example.features.backup.BackupScreen
import com.example.features.backup.BackupUiState
import com.example.features.financial.FinancialExpensesScreen
import com.example.features.financial.FinancialUiState
import com.example.features.maintenance.MaintenanceScreen
import com.example.features.maintenance.MaintenanceUiState
import com.example.features.maintenance.MaintenanceViewModel
import com.example.features.revenue.RevenueScreen
import com.example.features.revenue.RevenueUiState
import com.example.features.vehicle.VehicleProfileScreen
import com.example.features.vehicle.VehicleProfileUiState
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.LocalFuelVisualTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase2ComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun autovexDialog_rendersHeaderScrollableBodyAndActions_at360dp() {
        var confirmClicks = 0
        var dismissClicks = 0
        var extraClicks = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexDialog(
                    onDismissRequest = { dismissClicks++ },
                    title = "Confirmar Operação",
                    subtitle = "Calibração técnica",
                    message = "Deseja aplicar os parâmetros industriais selecionados ao veículo ativo?",
                    icon = Icons.Filled.Build,
                    confirmText = "CONFIRMAR",
                    onConfirm = { confirmClicks++ },
                    dismissText = "CANCELAR",
                    onDismiss = { dismissClicks++ },
                    extraActionText = "VER DETALHES",
                    onExtraAction = { extraClicks++ },
                    testTag = "phase2_dialog"
                ) {
                    Text(text = "Conteúdo complementar do diálogo.")
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phase2_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("phase2_dialog_title")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithText("CONFIRM" + "AR OPERAÇÃO").assertIsDisplayed()
        composeRule.onNodeWithText("Calibração técnica").assertIsDisplayed()
        composeRule.onNodeWithTag("phase2_dialog_message").assertIsDisplayed()
        composeRule.onNodeWithText("Conteúdo complementar do diálogo.").assertIsDisplayed()

        val confirmBounds = composeRule.onNodeWithTag("phase2_dialog_confirm").getUnclippedBoundsInRoot()
        val dismissBounds = composeRule.onNodeWithTag("phase2_dialog_dismiss").getUnclippedBoundsInRoot()
        val extraBounds = composeRule.onNodeWithTag("phase2_dialog_extra").getUnclippedBoundsInRoot()

        assertTrue((confirmBounds.bottom - confirmBounds.top) >= 44.dp)
        assertTrue((dismissBounds.bottom - dismissBounds.top) >= 44.dp)
        assertTrue((extraBounds.bottom - extraBounds.top) >= 44.dp)

        composeRule.onNodeWithTag("phase2_dialog_extra").performClick()
        composeRule.onNodeWithTag("phase2_dialog_dismiss").performClick()
        composeRule.onNodeWithTag("phase2_dialog_confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(1, extraClicks)
        assertEquals(1, dismissClicks)
        assertEquals(1, confirmClicks)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun autovexDialog_rendersAndAdaptsCleanly_at412dp() {
        var confirmClicks = 0
        val longBody = (1..12).joinToString("\n") { idx -> "Linha informativa de diagnóstico #$idx" }

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexDialog(
                    onDismissRequest = {},
                    title = "Relatório de Diagnóstico",
                    message = longBody,
                    confirmText = "ENTENDIDO",
                    onConfirm = { confirmClicks++ },
                    dismissText = null,
                    testTag = "phase2_dialog_wide"
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phase2_dialog_wide").assertIsDisplayed()
        composeRule.onNodeWithTag("phase2_dialog_wide_title").assertIsDisplayed()
        composeRule.onNodeWithTag("phase2_dialog_wide_confirm").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirmClicks)
    }

    @Test
    fun autovexMachinedSwitch_controlledToggleSemanticsAnd48dpTouchTarget_at360dp() {
        var checked by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        var changes = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexMachinedSwitch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = {
                        checked = it
                        changes++
                    },
                    contentDescriptionText = "Backup automático",
                    testTag = "phase2_switch"
                )
            }
        }

        composeRule.waitForIdle()
        val switchNode = composeRule.onNodeWithTag("phase2_switch")
        switchNode.assertIsDisplayed()
            .assertIsEnabled()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Desativado"))

        val bounds = switchNode.getUnclippedBoundsInRoot()
        assertTrue((bounds.right - bounds.left) >= 48.dp)
        assertTrue((bounds.bottom - bounds.top) >= 48.dp)

        switchNode.performClick()
        composeRule.waitForIdle()

        assertEquals(1, changes)
        assertTrue(checked)
        switchNode.assertIsOn()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ativado"))

        enabled = false
        composeRule.waitForIdle()
        switchNode.assertIsNotEnabled()
        switchNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, changes)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun autovexMachinedSwitch_togglesCleanly_at412dp() {
        var checked by mutableStateOf(true)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexMachinedSwitch(
                    checked = checked,
                    onCheckedChange = { checked = it },
                    contentDescriptionText = "Alerta inteligente",
                    testTag = "phase2_switch_wide"
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phase2_switch_wide")
            .assertIsOn()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phase2_switch_wide").assertIsOff()
    }

    @Test
    fun sharedComponents_headerTopBarBannerEmptyAndLoading_renderAndRespondCorrectly() {
        var backClicks = 0
        var dismissClicks = 0
        var emptyActionClicks = 0
        var bannerMessage by mutableStateOf<String?>("Atenção: verifique o odômetro.")
        var bannerType by mutableStateOf(AutovexFeedbackType.WARNING)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutovexScreenHeader(
                        title = "Painel Técnico",
                        subtitle = "Subtítulo descritivo do módulo",
                        icon = Icons.Filled.DirectionsCar,
                        onNavigateBack = { backClicks++ },
                        backTestTag = "p2_header_back",
                        headerTestTag = "p2_header"
                    )
                    AutovexTopBar(
                        title = "Autovex Cockpit",
                        subtitle = "Telemetria Offline",
                        vehiclePlate = "AVX-2026"
                    )
                    AutovexFeedbackBanner(
                        message = bannerMessage,
                        type = bannerType,
                        onDismiss = {
                            dismissClicks++
                            bannerMessage = null
                        },
                        testTag = "p2_banner"
                    )
                    AutovexEmptyState(
                        title = "Nenhum registro ativo",
                        message = "Adicione um novo item para iniciar o monitoramento.",
                        icon = Icons.Filled.Info,
                        actionLabel = "ADICIONAR ITEM",
                        onAction = { emptyActionClicks++ },
                        testTag = "p2_empty"
                    )
                    AutovexStatusBadge(
                        label = "SINCRONIZADO",
                        accentColor = AutovexColors.SuccessGreen,
                        isPulsing = false,
                        testTag = "p2_badge"
                    )
                    AutovexLoadingState(
                        cardCount = 2,
                        message = "CARREGANDO DADOS",
                        subtitle = "Aguarde..."
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("p2_header").assertIsDisplayed()
        composeRule.onNodeWithTag("p2_header_back").performClick()
        assertEquals(1, backClicks)

        composeRule.onNodeWithTag("autovex_top_bar").assertIsDisplayed()
        composeRule.onNodeWithText("AVX-2026").assertIsDisplayed()
        composeRule.onNodeWithText("OFFLINE").assertIsDisplayed()

        composeRule.onNodeWithTag("p2_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("p2_banner_dismiss").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissClicks)
        composeRule.onNodeWithTag("p2_banner").assertDoesNotExist()

        bannerType = AutovexFeedbackType.SUCCESS
        bannerMessage = "Operação concluída com sucesso."
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("p2_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("p2_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("p2_empty_action").performClick()
        assertEquals(1, emptyActionClicks)
        composeRule.onNodeWithTag("p2_badge").assertIsDisplayed()
    }

    @Test
    fun activatedHeadersAndEmptyStates_renderWithPreservedTestTags() {
        var finBack = 0
        var vehBack = 0
        var maintBack = 0
        var activeScreen by mutableIntStateOf(0)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        runBlocking {
            db.vehicleDao().insertOrUpdate(
                VehicleEntity(id = 1L, brand = "Renault", model = "Sandero", year = 2024, plate = "AVX-2026", currentOdometer = 45000.0)
            )
        }
        val vm = MaintenanceViewModel(
            MaintenanceRepositoryImpl(db),
            VehicleRepositoryImpl(db, PreferencesManager(context))
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                when (activeScreen) {
                    0 -> FinancialExpensesScreen(
                        uiState = FinancialUiState(isLoading = false),
                        onSetPeriodFilter = {},
                        onSetCustomDateRange = { _, _ -> },
                        onSetFilterMode = {},
                        onSetCategoryFilter = {},
                        onSaveManualExpense = { _, _, _, _, _, _, _, _ -> },
                        onDeleteManualExpense = {},
                        onTogglePaidStatus = {},
                        onNavigateBack = { finBack++ },
                        onDismissMessage = {}
                    )
                    1 -> VehicleProfileScreen(
                        uiState = VehicleProfileUiState(
                            vehicle = Vehicle(id = 1L, brand = "Renault", model = "Sandero", year = 2024, plate = "AVX-2026")
                        ),
                        onSaveVehicle = { _, _, _, _, _, _, _, _, _, _ -> },
                        onConfirmOdometerUpdate = {},
                        onCancelOdometerUpdate = {},
                        onNavigateBack = { vehBack++ },
                        onDismissMessage = {}
                    )
                    2 -> BackupScreen(
                        uiState = BackupUiState(localBackupsList = emptyList()),
                        onTriggerBackup = {},
                        onToggleAutoBackup = {},
                        onRefreshList = {},
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onExecuteRestore = {},
                        onNavigateBack = {},
                        onDismissMessage = {}
                    )
                    3 -> RevenueScreen(
                        uiState = RevenueUiState(revenues = emptyList(), isLoading = false),
                        onSaveManualRevenue = { _, _, _, _, _, _, _ -> },
                        onRecordPayment = { _, _, _, _ -> },
                        onDeleteRevenue = {},
                        onNavigateBack = {}
                    )
                    4 -> AdxSyncScreen(
                        uiState = AdxSyncUiState(packages = emptyList()),
                        onGenerateFullPackage = {},
                        onGenerateIncrementalPackage = {},
                        onSharePackage = {},
                        onConsumePendingShare = {},
                        onImportReceiptUri = {},
                        onRegisterVexFinKey = { _, _ -> },
                        onConfirmReplaceVexFinKey = {},
                        onCancelReplaceVexFinKey = {},
                        onRevokeVexFinKey = {},
                        onRequeueProblematicItems = {},
                        onNotifyInfo = {},
                        onDismissMessage = {},
                        onNavigateBack = {}
                    )
                    else -> MaintenanceScreen(
                        uiState = MaintenanceUiState(
                            isLoading = false,
                            vehicle = Vehicle(id = 1L, brand = "Renault", model = "Sandero", year = 2024, plate = "AVX-2026", currentOdometer = 45000.0)
                        ),
                        viewModel = vm,
                        onNavigateBack = { maintBack++ }
                    )
                }
            }
        }

        // 0: Financial header
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("financial_header_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_back_financial").performClick()
        assertEquals(1, finBack)

        // 1: Vehicle profile header
        activeScreen = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vehicle_header_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_back_vehicle").performClick()
        assertEquals(1, vehBack)

        // 2: Backup empty state
        activeScreen = 2
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("backup_empty_local_list"))
        composeRule.onNodeWithTag("backup_empty_local_list").assertIsDisplayed()

        // 3: Revenue empty state
        activeScreen = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("revenue_screen_scroll").performScrollToNode(hasTestTag("revenue_empty_state"))
        composeRule.onNodeWithTag("revenue_empty_state").assertIsDisplayed()

        // 4: ADX Sync empty state
        activeScreen = 4
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("adx_empty_packages"))
        composeRule.onNodeWithTag("adx_empty_packages").assertIsDisplayed()

        // 5: Maintenance header
        activeScreen = 5
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("maintenance_header_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_back_maintenance").performClick()
        assertEquals(1, maintBack)

        runBlocking { db.close() }
    }

    @Test
    fun performanceCachedSurfacesAndHero_recomposeCleanlyWithMotionEnabled() {
        var tick by mutableIntStateOf(0)

        composeRule.setContent {
            AutovexTheme(
                motionEnabledOverride = true,
                cardBorderAnimationEnabled = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutovexVehicleHero(
                        vehicle = Vehicle(
                            id = 1L,
                            brand = "Renault",
                            model = "Sandero",
                            year = 2024,
                            plate = "AVX-2026",
                            currentOdometer = 45000.0 + tick
                        ),
                        onVehicleClick = {}
                    )
                    AutovexMetallicPanel(
                        hasRivets = true,
                        hasOrangeBottomGlow = true,
                        testTag = "p2_perf_panel"
                    ) {
                        Text(text = "Painel $tick")
                    }
                    Autovex3DTile(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AnimatedCrystalBorder(
                                fuelTheme = LocalFuelVisualTheme.current,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(text = "Tile $tick")
                        }
                    }
                    AutovexIndustrialButton(
                        text = "ATUALIZAR",
                        onClick = { tick++ },
                        testTag = "p2_perf_btn"
                    )
                    AutovexLoadingState(
                        cardCount = 1,
                        message = "VERIFICANDO"
                    )
                }
            }
        }

        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("p2_perf_btn").performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.onNodeWithTag("p2_perf_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Tile 1").assertIsDisplayed()
    }
}
