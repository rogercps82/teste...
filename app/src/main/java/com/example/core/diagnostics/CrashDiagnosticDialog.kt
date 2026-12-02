package com.example.core.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Faixa discreta e temporária exibida na Tela de Abertura quando há um relatório de crash salvo,
 * permitindo exportar ou copiar a stack trace antes de acessar o Cockpit.
 */
@Composable
fun CrashDiagnosticAvailableBanner(
    metadata: CrashReportMetadata,
    accentColor: Color,
    onOpenDiagnostic: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xCC1C1216),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("crash_diagnostic_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = "Diagnóstico de crash disponível",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "DIAGNÓSTICO DE CRASH CAPTURADO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metadata.exceptionSummary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.5.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onOpenDiagnostic,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_open_crash_diagnostic_banner")
            ) {
                Text(
                    text = "Exportar",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        }
    }
}

/**
 * Link discreto temporário no rodapé da Tela de Abertura para abrir o diagnóstico de crash.
 */
@Composable
fun CrashDiagnosticDiscreetFooterAction(
    hasReport: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        TextButton(
            onClick = onClick,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_open_crash_diagnostic")
        ) {
            Icon(
                imageVector = Icons.Filled.BugReport,
                contentDescription = "Diagnóstico interno de crash",
                tint = if (hasReport) MaterialTheme.colorScheme.error else TextMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasReport) {
                    "Diagnóstico de crash (relatório disponível)"
                } else {
                    "Diagnóstico interno de crash (temporário)"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = if (hasReport) TextPrimary else TextMuted
                )
            )
        }
    }
}

@Composable
fun CrashDiagnosticDialog(
    onDismiss: () -> Unit,
    onReportsChanged: () -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    var reportText by remember { mutableStateOf(CrashDiagnosticManager.readLatestReport(context)) }
    var metadata by remember { mutableStateOf(CrashDiagnosticManager.getLatestReportMetadata(context)) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val result = CrashDiagnosticManager.writeReportToUri(context, uri)
            feedbackMessage = result.fold(
                onSuccess = { "Relatório exportado com sucesso." },
                onFailure = { err -> err.message ?: "Falha ao salvar o arquivo." }
            )
        }
    }

    val dateFormatted = remember(metadata?.lastModifiedMs) {
        metadata?.lastModifiedMs?.let { ts ->
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("pt-BR")).format(Date(ts))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A1020),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Diagnóstico Interno de Crash",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("crash_diagnostic_dialog_content"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reportText == null) {
                    Text(
                        text = "Nenhum encerramento inesperado foi registrado até o momento.\n\n" +
                            "O monitor global de exceções está ativo em todas as threads (tag Logcat: AUTOVEX_CRASH_DIAGNOSTIC). " +
                            "Se ocorrer um crash, reabra o aplicativo e use esta opção para exportar a stack trace completa.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier.testTag("crash_diagnostic_empty_state")
                    )
                } else {
                    if (dateFormatted != null && metadata != null) {
                        Text(
                            text = "Última captura: $dateFormatted (${metadata!!.sizeBytes} bytes)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = accentColor,
                                fontSize = 10.5.sp
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp)
                            .background(Color(0xFF050914), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = reportText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                lineHeight = 13.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier.testTag("crash_diagnostic_report_preview")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                saveDocumentLauncher.launch(CrashDiagnosticManager.suggestExportFileName())
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_crash_export_saf")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Salvar relatório em arquivo",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Salvar .txt",
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val shareIntent = CrashDiagnosticManager.createShareIntent(context)
                                if (shareIntent != null) {
                                    runCatching { context.startActivity(shareIntent) }
                                        .onFailure {
                                            feedbackMessage = "Nenhum aplicativo disponível para compartilhamento."
                                        }
                                } else {
                                    feedbackMessage = "Não foi possível preparar o arquivo para compartilhamento."
                                }
                            },
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_crash_export_share")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartilhar relatório",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Enviar",
                                color = TextPrimary,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val fullText = CrashDiagnosticManager.readFullExportText(context) ?: reportText.orEmpty()
                                val copied = copyTextToClipboard(context, fullText)
                                feedbackMessage = if (copied) {
                                    "Relatório copiado para a área de transferência."
                                } else {
                                    "Não foi possível copiar o relatório."
                                }
                            },
                            border = BorderStroke(1.dp, TextMuted.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_crash_export_copy")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copiar relatório",
                                tint = TextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Copiar",
                                color = TextPrimary,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                CrashDiagnosticManager.clearReports(context)
                                reportText = null
                                metadata = null
                                feedbackMessage = "Relatórios internos removidos."
                                onReportsChanged()
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_crash_clear_reports")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Limpar relatórios",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Limpar",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = feedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accentColor,
                            fontSize = 11.sp
                        ),
                        modifier = Modifier.testTag("crash_diagnostic_feedback")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_crash_dialog_close")
            ) {
                Text(
                    text = "Fechar",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

private fun copyTextToClipboard(context: Context, text: String): Boolean {
    return runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return@runCatching false
        val clip = ClipData.newPlainText("AUTOVEX Crash Diagnostic", text)
        clipboard.setPrimaryClip(clip)
        true
    }.getOrDefault(false)
}
