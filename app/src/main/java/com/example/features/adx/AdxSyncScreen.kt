package com.example.features.adx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Icon
import com.example.ui.components.AutovexDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexEmptyState
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdxSyncScreen(
    uiState: AdxSyncUiState,
    onGenerateFullPackage: () -> Unit,
    onGenerateIncrementalPackage: () -> Unit,
    onGenerateIncrementalPackageWithErrors: () -> Unit = {},
    onSharePackage: (AdxPackageHistoryEntity) -> Unit,
    onConsumePendingShare: () -> Unit,
    onImportReceiptUri: (Uri) -> Unit,
    onRegisterVexFinKey: (spkiBase64: String, fingerprint: String) -> Unit,
    onConfirmReplaceVexFinKey: () -> Unit,
    onCancelReplaceVexFinKey: () -> Unit,
    onRevokeVexFinKey: () -> Unit,
    onRequeueProblematicItems: () -> Unit,
    onExportErrorReport: () -> Unit = {},
    onExportForensicAudit: () -> Unit = {},
    onOpenHistoricalImport: () -> Unit = {},
    onDismissHistoricalImport: () -> Unit = {},
    onSelectHistoricalBackupUri: (Uri, String) -> Unit = { _, _ -> },
    onResimulateHistoricalImport: () -> Unit = {},
    onConfirmHistoricalImport: () -> Unit = {},
    onOpenSelectiveRecovery: () -> Unit = {},
    onDismissSelectiveRecovery: () -> Unit = {},
    onSelectSelectiveRecoveryUri: (Uri, String) -> Unit = { _, _ -> },
    onReanalyzeSelectiveRecovery: () -> Unit = {},
    onConfirmSelectiveRecovery: () -> Unit = {},
    onNotifyInfo: (String) -> Unit,
    onDismissMessage: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val context = LocalContext.current
    val fuelTheme = LocalFuelVisualTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showRevokeConfirmDialog by remember { mutableStateOf(false) }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportReceiptUri(uri)
        }
    }

    val historicalBackupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "autovex_backup.json"
            onSelectHistoricalBackupUri(uri, label)
        }
    }

    val selectiveRecoveryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "pacote_adx_full.adx"
            onSelectSelectiveRecoveryUri(uri, label)
        }
    }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    LaunchedEffect(uiState.pendingSharePayload) {
        val payload = uiState.pendingSharePayload ?: return@LaunchedEffect
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, payload.uri)
                putExtra(Intent.EXTRA_SUBJECT, "Pacote ADX 1.0 - ${payload.fileName}")
                putExtra(Intent.EXTRA_TITLE, payload.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(sendIntent, "Compartilhar pacote .adx com VexFin")
            )
        }.onFailure { err ->
            onNotifyInfo("Não foi possível abrir o compartilhamento do sistema: ${err.message}")
        }
        onConsumePendingShare()
    }

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("adx_sync_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            AutovexGlassIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                onClick = onNavigateBack,
                                testTag = "btn_adx_back"
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "TRANSMISSOR ADX 1.0",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        letterSpacing = 1.sp
                                    )
                                )
                                Text(
                                    text = "AUTOVEX → VEXFIN • FINANCIAL_CORE (12 ENTIDADES)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = TextMuted
                                    )
                                )
                            }
                        }
                        Surface(
                            color = StatusGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Modo 100% offline",
                                    tint = StatusGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "OFFLINE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusGreen
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    AdxCursorStatusCard(
                        cursorState = uiState.cursorState,
                        pendingOutboxCount = uiState.pendingOutboxCount,
                        problematicCount = uiState.problematicOutboxItems.size
                    )
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "adx_actions_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "GERAÇÃO DE PACOTES & RECIBOS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                text = "Exporte um pacote FULL inicial ou INCREMENTAL das alterações pendentes, compartilhe o .adx com o VexFin e importe o recibo .adxreceipt.json assinado.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            )
                            AutovexButton(
                                text = "GERAR PACOTE FULL (.ADX)",
                                onClick = onGenerateFullPackage,
                                enabled = !uiState.isBusy,
                                icon = Icons.Filled.Inventory2,
                                isPrimary = true,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_generate_full"
                            )
                            AutovexButton(
                                text = "GERAR INCREMENTAL (${uiState.pendingOutboxCount})",
                                onClick = onGenerateIncrementalPackage,
                                enabled = !uiState.isBusy,
                                icon = Icons.Filled.Publish,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_generate_incremental"
                            )
                            AutovexButton(
                                text = "GERAR INCREMENTAL COM ERROS/CONFLITOS",
                                onClick = onGenerateIncrementalPackageWithErrors,
                                enabled = !uiState.isBusy,
                                icon = Icons.Filled.Publish,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_generate_incremental_errors"
                            )
                            AutovexButton(
                                text = "EXPORTAR PACOTE FORENSE ADX (ZIP)",
                                onClick = onExportForensicAudit,
                                enabled = !uiState.isBusy,
                                icon = Icons.Filled.History,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_export_forensic"
                            )
                            AutovexButton(
                                text = "IMPORTAR RECIBO (.ADXRECEIPT.JSON)",
                                onClick = {
                                    receiptPickerLauncher.launch(
                                        arrayOf("application/json", "application/octet-stream", "*/*")
                                    )
                                },
                                enabled = !uiState.isBusy,
                                icon = Icons.Filled.FileUpload,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_import_receipt"
                            )
                            AutovexButton(
                                text = "IMPORTAR BACKUP HISTÓRICO (SAF v9/v10)",
                                onClick = onOpenHistoricalImport,
                                enabled = !uiState.isBusy && !uiState.historicalImport.isWorking,
                                icon = Icons.Filled.History,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_import_historical_backup"
                            )
                            AutovexButton(
                                text = "RECUPERAÇÃO PONTUAL ADX (04/12/2026)",
                                onClick = onOpenSelectiveRecovery,
                                enabled = !uiState.isBusy && !uiState.selectiveRecovery.isWorking,
                                icon = Icons.Filled.RestorePage,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_adx_selective_recovery"
                            )
                        }
                    }
                }

                if (uiState.problematicOutboxItems.isNotEmpty()) {
                    item {
                        AdxProblematicItemsCard(
                            items = uiState.problematicOutboxItems,
                            isBusy = uiState.isBusy,
                            onRequeueAll = onRequeueProblematicItems,
                            onExportErrorReport = onExportErrorReport,
                            onExportForensicAudit = onExportForensicAudit
                        )
                    }
                }

                item {
                    AdxPairingCard(
                        localIdentity = uiState.localIdentity,
                        trustedVexFinKey = uiState.trustedVexFinKey,
                        isBusy = uiState.isBusy,
                        onCopyLocalPublicKey = { spki ->
                            copyToClipboard(context, "Chave Pública AUTOVEX ADX", spki)
                            onNotifyInfo("Chave pública SPKI Base64 do AUTOVEX copiada.")
                        },
                        onCopyLocalFingerprint = { fp ->
                            copyToClipboard(context, "Fingerprint SHA-256 AUTOVEX ADX", fp)
                            onNotifyInfo("Fingerprint SHA-256 do AUTOVEX copiado.")
                        },
                        onRegisterVexFinKey = onRegisterVexFinKey,
                        onRequestRevokeVexFin = { showRevokeConfirmDialog = true }
                    )
                }

                item {
                    Text(
                        text = "HISTÓRICO DE PACOTES GERADOS (${uiState.packages.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (uiState.packages.isEmpty()) {
                    item {
                        AutovexEmptyState(
                            title = "Nenhum pacote .adx gerado ainda.",
                            message = "Comece gerando um pacote FULL inicial para o VexFin.",
                            icon = Icons.Filled.SyncAlt,
                            accentColor = fuelTheme.primary,
                            testTag = "adx_empty_packages"
                        )
                    }
                } else {
                    items(uiState.packages, key = { it.packageId }) { pkg ->
                        AdxPackageHistoryCard(
                            pkg = pkg,
                            onShareClick = { onSharePackage(pkg) }
                        )
                    }
                }

                item {
                    Text(
                        text = "RECIBOS CONSUMIDOS (${uiState.receipts.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (uiState.receipts.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhum recibo .adxreceipt.json validado até o momento.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }
                } else {
                    items(uiState.receipts, key = { it.receiptId }) { receipt ->
                        AdxReceiptHistoryCard(receipt = receipt)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }

        if (uiState.pendingReplaceVexFinRequest != null) {
            AutovexDialog(
                onDismissRequest = onCancelReplaceVexFinKey,
                title = "SUBSTITUIR CHAVE CONFIÁVEL DO VEXFIN?",
                icon = Icons.Filled.SyncAlt,
                message = "Já existe uma chave confiável do VexFin pareada. Confirmar esta substituição irá revogar permanentemente a chave anterior e aceitar apenas recibos assinados pela nova chave.",
                confirmText = "CONFIRMAR SUBSTITUIÇÃO",
                onConfirm = onConfirmReplaceVexFinKey,
                dismissText = "CANCELAR",
                onDismiss = onCancelReplaceVexFinKey,
                accentColor = fuelTheme.primary,
                testTag = "dialog_adx_replace_vexfin_key",
                confirmButtonTestTag = "btn_adx_confirm_replace_vexfin"
            )
        }

        if (showRevokeConfirmDialog) {
            AutovexDialog(
                onDismissRequest = { showRevokeConfirmDialog = false },
                title = "REVOGAR CHAVE DO VEXFIN?",
                icon = Icons.Filled.CloudOff,
                message = "Após a revogação, nenhum recibo assinado pela chave atual do VexFin será aceito até que um novo pareamento seja concluído.",
                confirmText = "REVOGAR",
                onConfirm = {
                    showRevokeConfirmDialog = false
                    onRevokeVexFinKey()
                },
                dismissText = "CANCELAR",
                onDismiss = { showRevokeConfirmDialog = false },
                accentColor = fuelTheme.primary,
                confirmAccentColor = Color(0xFFFF5252),
                testTag = "dialog_adx_revoke_vexfin_key",
                confirmButtonTestTag = "btn_adx_confirm_revoke_vexfin"
            )
        }

        if (uiState.historicalImport.isDialogOpen) {
            HistoricalAdxImportDialog(
                state = uiState.historicalImport,
                onPickFile = {
                    historicalBackupPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onResimulate = onResimulateHistoricalImport,
                onConfirmImport = onConfirmHistoricalImport,
                onDismiss = onDismissHistoricalImport
            )
        }

        if (uiState.selectiveRecovery.isDialogOpen) {
            AdxSelectiveRecoveryDialog(
                state = uiState.selectiveRecovery,
                onPickAdxFile = {
                    selectiveRecoveryPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                },
                onReanalyze = onReanalyzeSelectiveRecovery,
                onConfirmRecovery = onConfirmSelectiveRecovery,
                onDismiss = onDismissSelectiveRecovery
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
