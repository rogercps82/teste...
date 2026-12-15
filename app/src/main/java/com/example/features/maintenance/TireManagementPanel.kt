package com.example.features.maintenance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters

@Composable
fun TireManagementPanel(
    history: List<TireInspectionRecord>,
    serviceHistory: List<TireServiceRecord>,
    batteryHistory: List<BatteryInspectionRecord>,
    currentOdometerKm: Double?,
    isSaving: Boolean,
    onSave: (
        Set<TirePosition>,
        String,
        String,
        TireCondition,
        String
    ) -> Unit,
    onSaveService: (TireServiceType, String, String) -> Unit,
    onSaveBattery: (String, BatteryCondition, String, String) -> Unit,
    preTripChecked: Set<PreTripCheck>,
    onPreTripChecklistChanged: (Set<PreTripCheck>) -> Unit,
    onResetPreTripChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTires by remember { mutableStateOf(setOf(TirePosition.FRONT_LEFT)) }
    var pressurePsi by remember { mutableStateOf("") }
    var treadDepthMm by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf(TireCondition.GOOD) }
    var serviceType by remember { mutableStateOf(TireServiceType.ROTATION) }
    var serviceWorkshop by remember { mutableStateOf("") }
    var serviceNotes by remember { mutableStateOf("") }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "MAPA HOLOGRÁFICO DE PNEUS — SANDERO",
                color = Color(0xFFFF781F),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(
                "Diagrama holográfico técnico do Sandero. Selecione cada posição para consultar pressão, sulcos e condição; a seleção coletiva aplica a inspeção aos quatro pneus.",
                color = Color(0xFFD0D6DA),
                fontSize = 12.sp
            )
        }

        TireVehicleDiagram(
            selectedTires = selectedTires,
            onTireClick = { selectedTires = setOf(it) },
            onSelectAll = { selectedTires = TirePosition.all }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (selectedTires.size == 4) "INSPEÇÃO DOS QUATRO PNEUS"
                else "INSPEÇÃO — ${selectedTires.first().label.uppercase()}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                currentOdometerKm?.let { "Quilometragem atual: ${Formatters.formatNumber(it, 0)} km" } ?: "Quilometragem atual não informada",
                color = Color(0xFFB7C0C7),
                fontSize = 12.sp
            )
            OutlinedTextField(
                value = pressurePsi,
                onValueChange = { pressurePsi = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                label = { Text("Pressão (PSI)") },
                placeholder = { Text("Ex.: 32") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = treadDepthMm,
                onValueChange = { treadDepthMm = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                label = { Text("Profundidade dos sulcos (mm)") },
                placeholder = { Text("Opcional") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("CONDIÇÃO DO PNEU", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TireCondition.entries.forEach { option ->
                    Button(
                        onClick = { condition = option },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (condition == option) Color(0xFF8B421C) else Color(0xFF303940),
                            contentColor = Color.White
                        )
                    ) {
                        Text(option.label)
                    }
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações") },
                placeholder = { Text("Desgaste, danos, calibragem, rodízio...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Button(
                onClick = { onSave(selectedTires, pressurePsi, treadDepthMm, condition, notes) },
                enabled = !isSaving && selectedTires.isNotEmpty() &&
                    currentOdometerKm != null && (pressurePsi.isNotBlank() || treadDepthMm.isNotBlank() || notes.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF781F),
                    contentColor = Color.Black
                )
            ) {
                Text(if (isSaving) "SALVANDO..." else if (currentOdometerKm == null) "ATUALIZE A QUILOMETRAGEM" else "SALVAR INSPEÇÃO", fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("RODÍZIO, ALINHAMENTO E BALANCEAMENTO", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold)
            Text("Registre os serviços na quilometragem atual. Eles ficam no histórico de pneus e não geram despesa financeira automaticamente.", color = Color(0xFFB7C0C7), fontSize = 12.sp)
            TireServiceType.entries.forEach { option ->
                Button(
                    onClick = { serviceType = option },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (serviceType == option) Color(0xFF8B421C) else Color(0xFF303940),
                        contentColor = Color.White
                    )
                ) { Text(option.label.uppercase()) }
            }
            OutlinedTextField(
                value = serviceWorkshop,
                onValueChange = { serviceWorkshop = it.take(120) },
                label = { Text("Oficina / local (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = serviceNotes,
                onValueChange = { serviceNotes = it.take(1200) },
                label = { Text("Observações / padrão de rodízio") },
                placeholder = { Text("Ex.: cruzado, dianteira para traseira, pneus direcionais...") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSaveService(serviceType, serviceWorkshop, serviceNotes) },
                enabled = !isSaving && currentOdometerKm != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF781F), contentColor = Color.Black)
            ) { Text(if (isSaving) "SALVANDO..." else if (currentOdometerKm == null) "ATUALIZE A QUILOMETRAGEM" else "REGISTRAR SERVIÇO") }
            Text("HISTÓRICO DE SERVIÇOS DE PNEUS", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold)
            if (serviceHistory.isEmpty()) {
                Text("Nenhum serviço de pneus registrado.", color = Color(0xFFB7C0C7), fontSize = 11.sp)
            } else {
                serviceHistory.sortedByDescending { it.completedAt }.take(8).forEach { record ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${record.serviceType.label.uppercase()} • ${Formatters.formatNumber(record.odometerKm, 0)} km", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(listOf(record.workshop, record.notes).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Sem observações" }, color = Color(0xFFB7C0C7), fontSize = 11.sp)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("ÚLTIMAS INSPEÇÕES POR PNEU", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold)
            TirePosition.entries.forEach { position ->
                val latest = history.filter { it.position == position }.maxByOrNull { it.inspectedAt }
                Text(
                    position.label.uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    latest?.let {
                        buildString {
                            append(it.pressurePsi?.let { value -> "${Formatters.formatNumber(value, 1)} PSI" } ?: "Pressão não registrada")
                            append("  •  ")
                            append(it.treadDepthMm?.let { value -> "${Formatters.formatNumber(value, 1)} mm" } ?: "Sulcos não registrados")
                            append("  •  ")
                            append(it.condition.label)
                        }
                    } ?: "Nenhuma inspeção registrada",
                    color = Color(0xFFB7C0C7),
                    fontSize = 11.sp
                )
                if (position != TirePosition.REAR_RIGHT) {
                    Spacer(Modifier.padding(top = 1.dp))
                }
            }
        }
        var batteryVoltage by remember { mutableStateOf("") }
        var batteryCondition by remember { mutableStateOf(BatteryCondition.ATTENTION) }
        var batteryWorkshop by remember { mutableStateOf("") }
        var batteryNotes by remember { mutableStateOf("") }

        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("HISTÓRICO DA BATERIA", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold)
            Text("Registre a tensão medida, a condição observada e o local da verificação. O AUTOVEX não presume diagnóstico apenas pela tensão.", color = Color(0xFFB7C0C7), fontSize = 11.sp)
            OutlinedTextField(
                value = batteryVoltage,
                onValueChange = { batteryVoltage = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                label = { Text("Tensão medida (V)") }, placeholder = { Text("Ex.: 12,6") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            BatteryCondition.entries.forEach { option ->
                Button(
                    onClick = { batteryCondition = option }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (batteryCondition == option) Color(0xFF8B421C) else Color(0xFF303940),
                        contentColor = Color.White
                    )
                ) { Text(option.label) }
            }
            OutlinedTextField(value = batteryWorkshop, onValueChange = { batteryWorkshop = it.take(120) },
                label = { Text("Oficina / local (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = batteryNotes, onValueChange = { batteryNotes = it.take(1200) },
                label = { Text("Observações") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSaveBattery(batteryVoltage, batteryCondition, batteryWorkshop, batteryNotes) },
                enabled = !isSaving && batteryVoltage.isNotBlank() && currentOdometerKm != null, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF781F), contentColor = Color.Black)
            ) { Text(if (isSaving) "SALVANDO..." else if (currentOdometerKm == null) "ATUALIZE A QUILOMETRAGEM PARA REGISTRAR" else "REGISTRAR INSPEÇÃO DA BATERIA") }
            if (batteryHistory.isEmpty()) {
                Text("Nenhuma inspeção de bateria registrada.", color = Color(0xFFB7C0C7), fontSize = 11.sp)
            } else {
                batteryHistory.sortedByDescending { it.inspectedAt }.take(8).forEach { record ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${Formatters.formatNumber(record.voltage, 2)} V • ${record.condition.label} • ${Formatters.formatNumber(record.odometerKm, 0)} km", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(listOf(record.workshop, record.notes).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Sem observações" }, color = Color(0xFFB7C0C7), fontSize = 11.sp)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF171D22), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF56616A), RoundedCornerShape(14.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("CHECKLIST INTELIGENTE PRÉ-VIAGEM", color = Color(0xFFFF781F), fontWeight = FontWeight.Bold)
            Text("As marcações ficam salvas durante o dia atual. Antes de uma nova viagem, reinicie o checklist e faça as conferências novamente.", color = Color(0xFFB7C0C7), fontSize = 11.sp)
            Text("${preTripChecked.size}/${PreTripCheck.entries.size} verificações concluídas", color = Color.White, fontWeight = FontWeight.Bold)
            PreTripCheck.entries.forEach { check ->
                val checked = check in preTripChecked
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(if (checked) Color(0xFF26352F) else Color(0xFF222A30), RoundedCornerShape(8.dp))
                        .clickable { onPreTripChecklistChanged(if (checked) preTripChecked - check else preTripChecked + check) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("${if (checked) "✓" else "○"}  ${check.label}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(check.guidance, color = Color(0xFFB7C0C7), fontSize = 10.sp)
                }
            }
            Text(
                if (preTripChecked.size == PreTripCheck.entries.size) "Checklist concluído. Isso não substitui a inspeção física nem garante que o veículo esteja seguro."
                else "Marque cada item somente depois de verificar fisicamente. Itens não verificados permanecem pendentes.",
                color = Color(0xFFFFC08A), fontSize = 11.sp
            )
            Button(onClick = onResetPreTripChecklist, enabled = preTripChecked.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303940), contentColor = Color.White)
            ) { Text("REINICIAR CHECKLIST") }
        }

    }
}
