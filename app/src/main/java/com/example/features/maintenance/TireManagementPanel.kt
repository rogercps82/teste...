package com.example.features.maintenance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    currentOdometerKm: Double,
    isSaving: Boolean,
    onSave: (
        Set<TirePosition>,
        String,
        String,
        TireCondition,
        String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTires by remember { mutableStateOf(setOf(TirePosition.FRONT_LEFT)) }
    var pressurePsi by remember { mutableStateOf("") }
    var treadDepthMm by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf(TireCondition.GOOD) }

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
                "CONTROLE INDIVIDUAL DOS PNEUS",
                color = Color(0xFFFF781F),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(
                "Toque no pneu no desenho para consultar ou registrar os dados daquela posição. Use a seleção coletiva para aplicar a mesma inspeção aos quatro pneus.",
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
                "Quilometragem atual: ${Formatters.formatNumber(currentOdometerKm, 0)} km",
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
                    (pressurePsi.isNotBlank() || treadDepthMm.isNotBlank() || notes.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF781F),
                    contentColor = Color.Black
                )
            ) {
                Text(if (isSaving) "SALVANDO..." else "SALVAR INSPEÇÃO", fontWeight = FontWeight.Bold)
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
    }
}
