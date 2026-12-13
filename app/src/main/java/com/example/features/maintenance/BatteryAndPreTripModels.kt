package com.example.features.maintenance

import com.example.database.entity.MaintenanceEntryEntity
import org.json.JSONObject

enum class BatteryCondition(val label: String) {
    GOOD("Em boas condições"),
    ATTENTION("Atenção"),
    REPLACE("Substituição recomendada");

    companion object {
        fun fromId(id: String?): BatteryCondition =
            entries.firstOrNull { it.name == id } ?: ATTENTION
    }
}

data class BatteryInspectionRecord(
    val voltage: Double,
    val condition: BatteryCondition,
    val workshop: String,
    val notes: String,
    val inspectedAt: Long,
    val odometerKm: Double
)

object BatteryInspectionCodec {
    const val PLAN_KEY = "AUTOVEX_BATTERY_INSPECTION"

    fun encode(voltage: Double, condition: BatteryCondition, notes: String): String {
        require(voltage.isFinite() && voltage in 0.0..30.0)
        return JSONObject()
            .put("schemaVersion", 1)
            .put("voltage", voltage)
            .put("condition", condition.name)
            .put("notes", notes.trim())
            .toString()
    }

    fun isBatteryEntry(entry: MaintenanceEntryEntity): Boolean = entry.planItemKey == PLAN_KEY

    fun decode(entry: MaintenanceEntryEntity): BatteryInspectionRecord? {
        if (entry.planItemKey != PLAN_KEY) return null
        return runCatching {
            val json = JSONObject(entry.notes)
            if (json.optInt("schemaVersion") != 1) return null
            val voltage = json.optDouble("voltage", Double.NaN)
            if (!voltage.isFinite() || voltage !in 0.0..30.0) return null
            BatteryInspectionRecord(
                voltage = voltage,
                condition = BatteryCondition.fromId(json.optString("condition")),
                workshop = entry.workshop,
                notes = json.optString("notes"),
                inspectedAt = entry.timestamp,
                odometerKm = entry.odometer
            )
        }.getOrNull()
    }
}

enum class PreTripCheck(val label: String, val guidance: String) {
    TIRES("Pneus e estepe", "Confira pressão, desgaste, danos e estepe."),
    LIGHTS("Iluminação", "Teste faróis, lanternas, setas e luz de freio."),
    BRAKES("Freios", "Observe resposta do pedal e ruídos anormais."),
    FLUIDS("Fluidos", "Confira óleo, arrefecimento e lavador conforme o manual."),
    WIPERS("Palhetas e para-brisa", "Verifique visibilidade, palhetas e trincas."),
    SAFETY("Itens de segurança", "Confira triângulo, macaco, chave de roda e documentação."),
    BATTERY("Bateria e partida", "Observe partida, terminais e alertas elétricos.")
}

data class PreTripChecklistResult(
    val checked: Set<PreTripCheck>,
    val total: Int = PreTripCheck.entries.size
) {
    val completed: Int get() = checked.size
    val isComplete: Boolean get() = completed == total
    val progress: Float get() = if (total == 0) 0f else completed.toFloat() / total
}
