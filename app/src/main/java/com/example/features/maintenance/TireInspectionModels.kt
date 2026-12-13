package com.example.features.maintenance

import com.example.database.entity.MaintenanceEntryEntity
import org.json.JSONObject

data class TireInspectionRecord(
    val position: TirePosition,
    val pressurePsi: Double?,
    val treadDepthMm: Double?,
    val condition: TireCondition,
    val notes: String,
    val inspectedAt: Long,
    val odometerKm: Double
)

enum class TireCondition(val label: String) {
    GOOD("Em boas condições"),
    ATTENTION("Atenção"),
    REPLACE("Substituição recomendada");

    companion object {
        fun fromId(id: String?): TireCondition =
            entries.firstOrNull { it.name == id } ?: GOOD
    }
}

/**
 * Serialização versionada dentro do histórico de manutenção existente.
 * Assim os registros de pneus continuam incluídos no ADX e nos backups atuais,
 * sem criar uma tabela paralela ou uma migração de Room apenas para esta função.
 */
object TireInspectionCodec {
    const val PLAN_KEY_PREFIX = "AUTOVEX_TIRE_"

    fun planKey(position: TirePosition): String = PLAN_KEY_PREFIX + position.name

    fun encode(
        pressurePsi: Double?,
        treadDepthMm: Double?,
        condition: TireCondition,
        notes: String
    ): String {
        require(pressurePsi == null || pressurePsi.isFinite() && pressurePsi > 0.0)
        require(treadDepthMm == null || treadDepthMm.isFinite() && treadDepthMm >= 0.0)
        return JSONObject()
            .put("schemaVersion", 1)
            .put("pressurePsi", pressurePsi ?: JSONObject.NULL)
            .put("treadDepthMm", treadDepthMm ?: JSONObject.NULL)
            .put("condition", condition.name)
            .put("notes", notes.trim())
            .toString()
    }

    fun decode(entry: MaintenanceEntryEntity): TireInspectionRecord? {
        val key = entry.planItemKey ?: return null
        if (!key.startsWith(PLAN_KEY_PREFIX)) return null
        val position = TirePosition.entries.firstOrNull {
            key == planKey(it)
        } ?: return null
        return runCatching {
            val json = JSONObject(entry.notes)
            if (json.optInt("schemaVersion") != 1) return null
            val pressure = json.optDouble("pressurePsi").takeIf {
                !json.isNull("pressurePsi") && it.isFinite() && it > 0.0
            }
            val tread = json.optDouble("treadDepthMm").takeIf {
                !json.isNull("treadDepthMm") && it.isFinite() && it >= 0.0
            }
            TireInspectionRecord(
                position = position,
                pressurePsi = pressure,
                treadDepthMm = tread,
                condition = TireCondition.fromId(json.optString("condition")),
                notes = json.optString("notes"),
                inspectedAt = entry.timestamp,
                odometerKm = entry.odometer
            )
        }.getOrNull()
    }

    fun isTireEntry(entry: MaintenanceEntryEntity): Boolean =
        entry.planItemKey?.startsWith(PLAN_KEY_PREFIX) == true
}

enum class TireServiceType(val label: String) {
    ROTATION("Rodízio"),
    ALIGNMENT("Alinhamento"),
    BALANCING("Balanceamento");

    companion object {
        fun fromId(id: String?): TireServiceType? = entries.firstOrNull { it.name == id }
    }
}

data class TireServiceRecord(
    val serviceType: TireServiceType,
    val workshop: String,
    val notes: String,
    val completedAt: Long,
    val odometerKm: Double
)

object TireServiceCodec {
    const val PLAN_KEY_PREFIX = "AUTOVEX_TIRE_SERVICE_"

    fun decode(entry: MaintenanceEntryEntity): TireServiceRecord? {
        val key = entry.planItemKey ?: return null
        if (!key.startsWith(PLAN_KEY_PREFIX)) return null
        return runCatching {
            val json = JSONObject(entry.notes)
            if (json.optInt("schemaVersion") != 1) return null
            val type = TireServiceType.fromId(json.optString("serviceType")) ?: return null
            if (key != PLAN_KEY_PREFIX + type.name) return null
            TireServiceRecord(type, entry.workshop, json.optString("notes"), entry.timestamp, entry.odometer)
        }.getOrNull()
    }

    fun isServiceEntry(entry: MaintenanceEntryEntity): Boolean =
        entry.planItemKey?.startsWith(PLAN_KEY_PREFIX) == true
}
