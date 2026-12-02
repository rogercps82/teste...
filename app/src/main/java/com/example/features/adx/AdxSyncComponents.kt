package com.example.features.adx

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adx.AdxCryptoManager
import com.example.adx.AdxLocalIdentity
import com.example.adx.AdxProtocol
import com.example.database.entity.AdxConsumedReceiptEntity
import com.example.database.entity.AdxCursorStateEntity
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.database.entity.AdxPairingKeyEntity
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StatusAmber = Color(0xFFFFB74D)
private val StatusRed = Color(0xFFEF5350)
private val StatusCyan = Color(0xFF29B6F6)

internal fun formatAdxTimestamp(millis: Long?): String {
    if (millis == null || millis <= 0L) return "—"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}

@Composable
internal fun AdxStatusChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                letterSpacing = 0.6.sp
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun AdxCursorStatusCard(
    cursorState: AdxCursorStateEntity?,
    pendingOutboxCount: Int,
    problematicCount: Int
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicCard(
        modifier = Modifier.fillMaxWidth(),
        glowAccent = fuelTheme.primary,
        testTag = "adx_cursor_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ESTADO DO CURSOR & OUTBOX",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )
                AdxStatusChip(
                    label = if (problematicCount > 0) "ATENÇÃO" else "CONTÍNUO",
                    accent = if (problematicCount > 0) StatusAmber else StatusGreen
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CursorMetricBox(
                    label = "CURSOR CONFIRMADO",
                    value = "#${cursorState?.lastConfirmedChangeSeq ?: 0L}",
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
                CursorMetricBox(
                    label = "ÚLTIMO EXPORTADO",
                    value = "#${cursorState?.lastExportedChangeSeq ?: 0L}",
                    accent = StatusCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CursorMetricBox(
                    label = "PENDENTES OUTBOX",
                    value = pendingOutboxCount.toString(),
                    accent = if (pendingOutboxCount > 0) fuelTheme.primary else TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                CursorMetricBox(
                    label = "REJEITADOS / CONFLITO",
                    value = problematicCount.toString(),
                    accent = if (problematicCount > 0) StatusRed else StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Último FULL: ${formatAdxTimestamp(cursorState?.lastFullExportAt)} • Último Recibo: ${formatAdxTimestamp(cursorState?.lastReceiptAt)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.sp,
                    color = TextMuted
                )
            )
            Text(
                text = "O cursor confirmado avança somente após validação criptográfica do .adxreceipt.json assinado pelo VexFin, sem lacunas.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun CursorMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = accent,
        hasAccentSeam = false,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}

@Composable
internal fun AdxPairingCard(
    localIdentity: AdxLocalIdentity?,
    trustedVexFinKey: AdxPairingKeyEntity?,
    isBusy: Boolean,
    onCopyLocalPublicKey: (String) -> Unit,
    onCopyLocalFingerprint: (String) -> Unit,
    onRegisterVexFinKey: (spkiBase64: String, fingerprint: String) -> Unit,
    onRequestRevokeVexFin: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var showPairForm by rememberSaveable { mutableStateOf(false) }
    var spkiInput by rememberSaveable { mutableStateOf("") }
    var fingerprintInput by rememberSaveable { mutableStateOf("") }

    AutovexMetallicCard(
        modifier = Modifier.fillMaxWidth(),
        glowAccent = if (trustedVexFinKey != null) StatusGreen else StatusAmber,
        testTag = "adx_pairing_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = fuelTheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PAREAMENTO OFFLINE (ECDSA P-256)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
                AdxStatusChip(
                    label = if (trustedVexFinKey != null) "PAREADO" else "NÃO PAREADO",
                    accent = if (trustedVexFinKey != null) StatusGreen else StatusAmber
                )
            }

            // Identidade local AUTOVEX
            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CHAVE PÚBLICA LOCAL DO AUTOVEX (ANDROIDKEYSTORE)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = TextMuted
                        )
                    )
                    Text(
                        text = localIdentity?.formattedFingerprint ?: "Inicializando chave ECDSA P-256...",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = TextPrimary
                        )
                    )
                    if (localIdentity != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutovexButton(
                                text = "COPIAR CHAVE",
                                onClick = { onCopyLocalPublicKey(localIdentity.publicKeySpkiBase64) },
                                icon = Icons.Filled.ContentCopy,
                                isPrimary = false,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_adx_copy_local_key"
                            )
                            AutovexButton(
                                text = "COPIAR FINGERPRINT",
                                onClick = { onCopyLocalFingerprint(localIdentity.fingerprintSha256) },
                                icon = Icons.Filled.VerifiedUser,
                                isPrimary = false,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_adx_copy_local_fp"
                            )
                        }
                    }
                }
            }

            // Status da chave confiável do VexFin
            if (trustedVexFinKey != null) {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = StatusGreen,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = StatusGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "VEXFIN CONFIÁVEL PAREADO (${trustedVexFinKey.peerAppName})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = StatusGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Text(
                            text = AdxCryptoManager.formatFingerprintGrouped(trustedVexFinKey.fingerprintSha256),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Pareado em: ${formatAdxTimestamp(trustedVexFinKey.pairedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutovexButton(
                        text = if (showPairForm) "OCULTAR SUBSTITUIÇÃO" else "SUBSTITUIR CHAVE",
                        onClick = { showPairForm = !showPairForm },
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "btn_adx_toggle_replace_vexfin"
                    )
                    AutovexButton(
                        text = "REVOGAR",
                        onClick = onRequestRevokeVexFin,
                        icon = Icons.Filled.DeleteForever,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                        testTag = "btn_adx_revoke_vexfin"
                    )
                }
            } else {
                Text(
                    text = "Cadastre a chave pública SPKI Base64 do VexFin e confirme manualmente o fingerprint SHA-256 para validar recibos assinados.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                )
            }

            if (trustedVexFinKey == null || showPairForm) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = fuelTheme.primary,
                    unfocusedBorderColor = fuelTheme.primary.copy(alpha = 0.4f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = fuelTheme.primary,
                    unfocusedLabelColor = TextMuted,
                    cursorColor = fuelTheme.primary
                )

                OutlinedTextField(
                    value = spkiInput,
                    onValueChange = { spkiInput = it },
                    label = { Text("Chave Pública VexFin (SPKI Base64)") },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_adx_vexfin_spki")
                )

                OutlinedTextField(
                    value = fingerprintInput,
                    onValueChange = { fingerprintInput = it },
                    label = { Text("Fingerprint SHA-256 do VexFin (64 hex)") },
                    singleLine = true,
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_adx_vexfin_fingerprint")
                )

                AutovexButton(
                    text = if (trustedVexFinKey != null) "VALIDAR E SUBSTITUIR CHAVE VEXFIN" else "VALIDAR E PAREAR VEXFIN",
                    onClick = {
                        onRegisterVexFinKey(spkiInput, fingerprintInput)
                    },
                    enabled = !isBusy && spkiInput.isNotBlank() && fingerprintInput.isNotBlank(),
                    icon = Icons.Filled.VerifiedUser,
                    isPrimary = true,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_adx_register_vexfin"
                )
            }
        }
    }
}

@Composable
internal fun AdxProblematicItemsCard(
    items: List<AdxOutboxItemEntity>,
    isBusy: Boolean,
    onRequeueAll: () -> Unit,
    onExportErrorReport: () -> Unit,
    onExportForensicAudit: () -> Unit
) {
    AutovexMetallicCard(
        modifier = Modifier.fillMaxWidth(),
        glowAccent = StatusRed,
        testTag = "adx_problematic_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = StatusAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PENDÊNCIAS / CONFLITOS (${items.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        color = StatusAmber,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Text(
                text = "O cursor confirmado foi pausado antes destes itens. Revise os diagnósticos retornados pelo VexFin, exporte o relatório para análise ou reenfileire após correção.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
            )
            items.take(8).forEach { item ->
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 6.dp,
                    accentColor = if (item.ackStatus == AdxProtocol.ACK_CONFLICT) StatusAmber else StatusRed,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "#${item.changeSeq} • ${item.entityType} (${item.operation}) — ${item.ackStatus}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        val detail = listOfNotNull(item.ackCode, item.ackMessage).joinToString(": ")
                        if (detail.isNotBlank()) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = StatusAmber
                                )
                            )
                        }
                    }
                }
            }
            AutovexButton(
                text = "EXPORTAR RELATÓRIO DE ERROS PARA ANÁLISE",
                onClick = onExportErrorReport,
                enabled = !isBusy,
                icon = Icons.Filled.Share,
                isPrimary = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_adx_export_error_report"
            )
            AutovexButton(
                text = "EXPORTAR PACOTE FORENSE ADX (ZIP)",
                onClick = onExportForensicAudit,
                enabled = !isBusy,
                icon = Icons.Filled.Share,
                isPrimary = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_adx_export_forensic"
            )
            AutovexButton(
                text = "REENFILEIRAR ITENS PARA REENVIO",
                onClick = onRequeueAll,
                enabled = !isBusy,
                isPrimary = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_adx_requeue_problematic"
            )
        }
    }
}

@Composable
internal fun AdxPackageHistoryCard(
    pkg: AdxPackageHistoryEntity,
    onShareClick: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (statusLabel, statusColor) = when (pkg.status) {
        AdxProtocol.PKG_STATUS_GENERATED -> "GERADO" to StatusCyan
        AdxProtocol.PKG_STATUS_SHARED -> "COMPARTILHADO" to fuelTheme.primary
        AdxProtocol.PKG_STATUS_RECEIPT_RECEIVED -> "RECIBO RECEBIDO" to StatusCyan
        AdxProtocol.PKG_STATUS_CONFIRMED -> "CONFIRMADO" to StatusGreen
        AdxProtocol.PKG_STATUS_PARTIAL_ACK -> "PARCIAL / PENDÊNCIAS" to StatusAmber
        AdxProtocol.PKG_STATUS_REJECTED -> "REJEITADO" to StatusRed
        else -> pkg.status to TextSecondary
    }

    Surface(
        color = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adx_package_item_${pkg.packageId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pkg.syncType} • ${pkg.fileName}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AdxStatusChip(label = statusLabel, accent = statusColor)
            }

            Text(
                text = "Cursor: #${pkg.cursorStart} → #${pkg.cursorEnd} • Registros: ${pkg.itemCount} • Tombstones: ${pkg.tombstoneCount}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            )
            Text(
                text = "Criado: ${formatAdxTimestamp(pkg.createdAt)} • Digest: ${pkg.rootDigest.take(16)}...",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = TextMuted
                )
            )
            val diag = pkg.diagnosticMessage
            if (!diag.isNullOrBlank()) {
                Text(
                    text = diag,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        color = statusColor
                    )
                )
            }

            AutovexButton(
                text = "COMPARTILHAR .ADX",
                onClick = onShareClick,
                icon = Icons.Filled.Share,
                isPrimary = pkg.status == AdxProtocol.PKG_STATUS_GENERATED,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_adx_share_${pkg.packageId}"
            )
        }
    }
}

@Composable
internal fun AdxReceiptHistoryCard(receipt: AdxConsumedReceiptEntity) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = when (receipt.overallStatus) {
        AdxProtocol.PKG_STATUS_CONFIRMED -> StatusGreen
        AdxProtocol.PKG_STATUS_PARTIAL_ACK -> StatusAmber
        else -> StatusRed
    }

    Surface(
        color = blendDarkCrystalTint(fuelTheme.primary, 0.12f, alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adx_receipt_item_${receipt.receiptId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (receipt.overallStatus == AdxProtocol.PKG_STATUS_REJECTED) {
                            Icons.Filled.ErrorOutline
                        } else {
                            Icons.Filled.ReceiptLong
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Recibo ${receipt.receiptId.take(12)}...",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                AdxStatusChip(label = receipt.overallStatus, accent = accent)
            }
            Text(
                text = "Pacote: ${receipt.packageId.take(12)}... • Cursor confirmado: #${receipt.confirmedCursor}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
            Text(
                text = "Aceitos: ${receipt.acceptedCount} • Dup: ${receipt.duplicateCount} • Subst: ${receipt.supersededCount} • Rej: ${receipt.rejectedCount} • Conf: ${receipt.conflictCount}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.sp,
                    color = TextMuted
                )
            )
            if (!receipt.diagnosticSummary.isNullOrBlank()) {
                Text(
                    text = receipt.diagnosticSummary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = accent)
                )
            }
            Text(
                text = "Consumido em: ${formatAdxTimestamp(receipt.consumedAt)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
            )
        }
    }
}
