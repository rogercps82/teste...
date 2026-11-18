package com.example.features.alerts

import com.example.core.util.Formatters
import com.example.database.entity.AlertRecordEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AlertSeverity
import java.util.Locale

enum class AlertLifecycleStatus(val id: String, val label: String) {
    ACTIVE("ACTIVE", "Ativo"),
    RESOLVED_MANUALLY("RESOLVED_MANUALLY", "Resolvido manualmente"),
    AUTO_NORMALIZED("AUTO_NORMALIZED", "Normalizado automaticamente")
}

enum class AlertStatusTab(val id: String, val label: String) {
    ACTIVE("ACTIVE", "Ativos"),
    RESOLVED("RESOLVED", "Resolvidos"),
    NORMALIZED("NORMALIZED", "Normalizados"),
    HISTORY("HISTORY", "Histórico")
}

data class AlertDetailUiModel(
    val entity: AlertRecordEntity,
    val title: String,
    val category: AlertCategory,
    val severity: AlertSeverity,
    val identificationDateMs: Long,
    val lifecycleStatus: AlertLifecycleStatus,
    val cleanDescription: String,
    val observedValue: String?,
    val referenceValue: String?,
    val differencePercent: Double?,
    val relatedFuel: String?,
    val relatedKm: Double?,
    val analyzedPeriod: String?,
    val recommendation: String,
    val targetModuleRoute: String?
)

object AlertMetadataCodec {
    const val AUTO_NORMALIZED_PREFIX = "Situação normalizada automaticamente"
    private const val META_TAG_START = "@@META|"
    private const val META_TAG_END = "@@"

    fun encodeDescription(
        description: String,
        observedValue: String? = null,
        referenceValue: String? = null,
        differencePercent: Double? = null,
        relatedFuel: String? = null,
        relatedKm: Double? = null,
        analyzedPeriod: String? = null,
        targetModuleRoute: String? = null
    ): String {
        val clean = cleanDescription(description)
        val parts = mutableListOf<String>()
        if (!observedValue.isNullOrBlank()) parts.add("obs=${sanitize(observedValue)}")
        if (!referenceValue.isNullOrBlank()) parts.add("ref=${sanitize(referenceValue)}")
        if (differencePercent != null && differencePercent.isFinite()) {
            parts.add("diff=${String.format(Locale.US, "%.2f", differencePercent)}")
        }
        if (!relatedFuel.isNullOrBlank()) parts.add("fuel=${sanitize(relatedFuel)}")
        if (relatedKm != null && relatedKm.isFinite()) {
            parts.add("km=${String.format(Locale.US, "%.1f", relatedKm)}")
        }
        if (!analyzedPeriod.isNullOrBlank()) parts.add("period=${sanitize(analyzedPeriod)}")
        if (!targetModuleRoute.isNullOrBlank()) parts.add("route=${sanitize(targetModuleRoute)}")

        return if (parts.isEmpty()) {
            clean
        } else {
            "$clean\n$META_TAG_START${parts.joinToString(";")}$META_TAG_END"
        }
    }

    fun cleanDescription(raw: String): String {
        val idx = raw.indexOf(META_TAG_START)
        return if (idx >= 0) {
            raw.substring(0, idx).trimEnd()
        } else {
            raw.trim()
        }
    }

    private fun sanitize(value: String): String = value.replace(";", ",").replace("\n", " ").trim()

    data class ParsedMetadata(
        val cleanDescription: String,
        val observedValue: String?,
        val referenceValue: String?,
        val differencePercent: Double?,
        val relatedFuel: String?,
        val relatedKm: Double?,
        val analyzedPeriod: String?,
        val targetModuleRoute: String?
    )

    fun decode(raw: String): ParsedMetadata {
        val clean = cleanDescription(raw)
        val startIdx = raw.indexOf(META_TAG_START)
        val endIdx = if (startIdx >= 0) raw.indexOf(META_TAG_END, startIndex = startIdx + META_TAG_START.length) else -1

        if (startIdx >= 0 && endIdx > startIdx) {
            val content = raw.substring(startIdx + META_TAG_START.length, endIdx)
            val map = content.split(";")
                .mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq > 0) part.substring(0, eq).trim() to part.substring(eq + 1).trim() else null
                }
                .toMap()

            return ParsedMetadata(
                cleanDescription = clean,
                observedValue = map["obs"],
                referenceValue = map["ref"],
                differencePercent = map["diff"]?.toDoubleOrNull(),
                relatedFuel = map["fuel"],
                relatedKm = map["km"]?.toDoubleOrNull(),
                analyzedPeriod = map["period"],
                targetModuleRoute = map["route"]
            )
        }

        return ParsedMetadata(
            cleanDescription = clean,
            observedValue = null,
            referenceValue = null,
            differencePercent = null,
            relatedFuel = null,
            relatedKm = null,
            analyzedPeriod = null,
            targetModuleRoute = null
        )
    }

    fun toUiModel(entity: AlertRecordEntity): AlertDetailUiModel {
        val parsed = decode(entity.description)
        val category = AlertCategory.entries.firstOrNull {
            it.id.equals(entity.category, ignoreCase = true)
        } ?: AlertCategory.MAINTENANCE

        val severity = AlertSeverity.entries.firstOrNull {
            it.id.equals(entity.severity, ignoreCase = true)
        } ?: AlertSeverity.INFO

        val lifecycleStatus = when {
            !entity.isResolved -> AlertLifecycleStatus.ACTIVE
            entity.recommendation.startsWith(AUTO_NORMALIZED_PREFIX) -> AlertLifecycleStatus.AUTO_NORMALIZED
            else -> AlertLifecycleStatus.RESOLVED_MANUALLY
        }

        // Infer fallback target routes and metrics if not explicit in metadata
        val targetRoute = parsed.targetModuleRoute ?: when (category) {
            AlertCategory.MAINTENANCE -> "manutencao"
            AlertCategory.CONSUMPTION -> "inteligencia"
            AlertCategory.COST -> "financeiro"
            AlertCategory.AUTONOMY -> "vehicle_profile"
        }

        val observed = parsed.observedValue ?: when {
            category == AlertCategory.CONSUMPTION && parsed.cleanDescription.contains("km/L") -> {
                extractFirstKmL(parsed.cleanDescription)
            }
            category == AlertCategory.COST && parsed.cleanDescription.contains("R$") -> {
                extractFirstCurrency(parsed.cleanDescription)
            }
            else -> null
        }

        val reference = parsed.referenceValue ?: when {
            category == AlertCategory.MAINTENANCE -> "Cronograma preventivo"
            category == AlertCategory.CONSUMPTION -> "Média histórica do combustível"
            category == AlertCategory.COST -> "Média dos meses anteriores"
            else -> null
        }

        return AlertDetailUiModel(
            entity = entity,
            title = entity.title,
            category = category,
            severity = severity,
            identificationDateMs = entity.createdAt,
            lifecycleStatus = lifecycleStatus,
            cleanDescription = parsed.cleanDescription,
            observedValue = observed,
            referenceValue = reference,
            differencePercent = parsed.differencePercent,
            relatedFuel = parsed.relatedFuel,
            relatedKm = parsed.relatedKm,
            analyzedPeriod = parsed.analyzedPeriod,
            recommendation = entity.recommendation,
            targetModuleRoute = targetRoute
        )
    }

    private fun extractFirstKmL(text: String): String? {
        val regex = Regex("""(\d+[,.]\d+)\s*km/L""")
        return regex.find(text)?.value
    }

    private fun extractFirstCurrency(text: String): String? {
        val regex = Regex("""R\$\s*[\d.,]+""")
        return regex.find(text)?.value
    }
}
