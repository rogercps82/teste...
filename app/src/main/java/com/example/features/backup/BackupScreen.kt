package com.example.features.backup

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.backup.BackupManager
import com.example.core.util.Formatters
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(
    uiState: BackupUiState,
    onTriggerBackup: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onRefreshList: () -> Unit,
    onConfirmRestore: (File) -> Unit,
    onCancelRestore: () -> Unit,
    onExecuteRestore: () -> Unit,
    onNavigateBack: () -> Unit,
    onDismissMessage: () -> Unit,
    onExportToUri: (Uri) -> Unit = {},
    onPrepareRestoreFromUri: (Uri, String) -> Unit = { _, _ -> },
    onToggleSafetyBackupBeforeRestore: (Boolean) -> Unit = {},
    onNavigateToDataIntegrity: () -> Unit = {},
    onNavigateToAdxSync: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val fuelTheme = LocalFuelVisualTheme.current
    val snackbarHostState = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportToUri(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Backup externo"
            onPrepareRestoreFromUri(uri, label)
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

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("backup_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AutovexMetallicPanel(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 0.dp,
                hasRivets = false,
                hasOrangeBottomGlow = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutovexGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        onClick = onNavigateBack,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 42.dp,
                        testTag = "btn_back_backup"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BACKUP & PORTABILIDADE OFFLINE",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Exportação, importação SAF e agendamento local",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        )
                    }
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Atualizar",
                        onClick = onRefreshList,
                        tint = TextPrimary,
                        accentColor = fuelTheme.highlight,
                        size = 42.dp,
                        testTag = "btn_refresh_backups"
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "backup_status_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Security,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "STATUS DE INTEGRIDADE",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            letterSpacing = 1.sp
                                        )
                                    )
                                }
                                Surface(
                                    color = StatusGreen.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, StatusGreen.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CloudOff,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "MODO LOCAL OFFLINE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }

                            BackupFreshnessDetailCard(
                                report = uiState.backupFreshness,
                                modifier = Modifier.fillMaxWidth()
                            )

                            AutovexButton(
                                text = if (uiState.isOperating) "PROCESSANDO..." else "CRIAR CÓPIA LOCAL AGORA",
                                onClick = onTriggerBackup,
                                icon = Icons.Filled.Save,
                                isPrimary = true,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_manual_backup"
                            )

                            AutovexButton(
                                text = "EXPORTAR TODOS OS DADOS (JSON)",
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    exportLauncher.launch("autovex_backup_${stamp}.json")
                                },
                                icon = Icons.Filled.FileUpload,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_export_saf_backup"
                            )

                            AutovexButton(
                                text = "IMPORTAR / RESTAURAR BACKUP (ARQUIVO)",
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                icon = Icons.Filled.Download,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_import_saf_backup"
                            )
                        }
                    }
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.secondary,
                        testTag = "auto_backup_card"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BACKUP AUTOMÁTICO EM SEGUNDO PLANO",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = "Executado via WorkManager local a cada 24 horas (esquema completo v${BackupManager.CURRENT_SCHEMA_VERSION})",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                )
                            }
                            Switch(
                                checked = uiState.isAutoBackupEnabled,
                                onCheckedChange = onToggleAutoBackup,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextPrimary,
                                    checkedTrackColor = fuelTheme.primary.copy(alpha = 0.72f),
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.65f)
                                ),
                                modifier = Modifier.testTag("switch_auto_backup")
                            )
                        }
                    }
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "backup_adx_sync_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "INTEGRAÇÃO FINANCEIRA ADX 1.0 (VEXFIN)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                text = "Importe backups históricos (PORTABLE_SAF v9/v10) para ADX, gere pacotes .adx assinados (FULL e INCREMENTAL), pareie chaves offline com o VexFin e valide recibos .adxreceipt.json.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            )
                            AutovexButton(
                                text = "CENTRAL DE SINCRONIZAÇÃO ADX 1.0",
                                onClick = onNavigateToAdxSync,
                                icon = Icons.Filled.SyncAlt,
                                isPrimary = true,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_open_adx_sync_backup"
                            )
                        }
                    }
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "backup_data_integrity_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "AUDITORIA & CONSISTÊNCIA DA BASE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                text = "Verifique possíveis duplicidades, sequência de odômetro, ciclos completos e separação de pedágios em modo 100% leitura.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            )
                            AutovexButton(
                                text = "CENTRAL DE INTEGRIDADE DOS DADOS",
                                onClick = onNavigateToDataIntegrity,
                                icon = Icons.Filled.VerifiedUser,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_open_data_integrity_backup"
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "CÓPIAS LOCAIS NO DISPOSITIVO (${uiState.localBackupsList.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (uiState.localBackupsList.isEmpty()) {
                    item {
                        Surface(
                            color = blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, fuelTheme.primary.copy(alpha = 0.36f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Nenhum arquivo de backup local gerado ainda.",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                                )
                                Text(
                                    text = "Crie uma cópia local ou exporte para outro diretório usando os botões acima.",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.localBackupsList, key = { it.absolutePath }) { file ->
                        BackupFileItem(
                            file = file,
                            onRestoreClick = { onConfirmRestore(file) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        uiState.pendingRestoreSource?.let { source ->
            val sourceName = when (source) {
                is RestoreSource.LocalFile -> source.file.name
                is RestoreSource.ExternalUri -> source.displayName
            }
            val preview = uiState.restorePreview
            AlertDialog(
                onDismissRequest = onCancelRestore,
                containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
                title = {
                    Text(
                        text = "CONFIRMAR RESTAURAÇÃO DE DADOS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = BackupManager.RESTORE_WARNING_MESSAGE,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "Origem: $sourceName",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = TextPrimary
                            )
                        )
                        if (preview != null) {
                            AutovexInsetField(
                                cutCornerSize = 0.dp,
                                cornerRadius = 6.dp,
                                accentColor = fuelTheme.primary,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Veículo: ${preview.vehicleLabel} (Esquema v${preview.schemaVersion})",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Registros: ${preview.fuelCount} abast. • ${preview.measurementsCount} medições • ${preview.maintenanceCount} manutenções • ${preview.plansCount} planos • ${preview.financialCount} financeiro • ${preview.tollEntriesCount} pedágios • ${preview.alertsCount} alertas",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = uiState.createSafetyBackupBeforeRestore,
                                onCheckedChange = onToggleSafetyBackupBeforeRestore,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = fuelTheme.primary,
                                    checkmarkColor = Color.White,
                                    uncheckedColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("checkbox_safety_backup")
                            )
                            Text(
                                text = "Criar backup de segurança dos dados atuais antes de restaurar",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                            )
                        }
                    }
                },
                confirmButton = {
                    AutovexGlassActionButton(
                        text = "RESTAURAR AGORA",
                        onClick = onExecuteRestore,
                        enabled = !uiState.isOperating,
                        accentColor = fuelTheme.primary,
                        isPrimary = true,
                        testTag = "btn_confirm_restore"
                    )
                },
                dismissButton = {
                    AutovexGlassActionButton(
                        text = "CANCELAR",
                        onClick = onCancelRestore,
                        accentColor = TextMuted,
                        testTag = "btn_cancel_restore"
                    )
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun BackupFileItem(
    file: File,
    onRestoreClick: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    Surface(
        color = blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.1.dp,
            androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(
                    fuelTheme.highlight.copy(alpha = 0.72f),
                    fuelTheme.primary.copy(alpha = 0.50f),
                    fuelTheme.secondary.copy(alpha = 0.46f)
                )
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 12.sp
                        )
                    )
                    Text(
                        text = "${Formatters.formatDate(file.lastModified())} • ${file.length()} bytes",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                onClick = onRestoreClick,
                color = fuelTheme.primary.copy(alpha = 0.24f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, fuelTheme.primary.copy(alpha = 0.70f)),
                modifier = Modifier.testTag("btn_restore_${file.name}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = "Restaurar",
                        tint = TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "RESTAURAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFamily = RajdhaniFontFamily
                        )
                    )
                }
            }
        }
    }
}
