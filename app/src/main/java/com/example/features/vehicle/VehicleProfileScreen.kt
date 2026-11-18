package com.example.features.vehicle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import com.example.ui.theme.VehicleThemeColor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.GraphiteDark
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun VehicleProfileScreen(
    uiState: VehicleProfileUiState,
    onSaveVehicle: (
        brand: String,
        model: String,
        year: Int?,
        plate: String,
        vin: String,
        fuelType: String,
        tankCapacity: Double?,
        initialOdometer: Double?,
        currentOdometer: Double?,
        notes: String
    ) -> Unit,
    onConfirmOdometerUpdate: () -> Unit,
    onCancelOdometerUpdate: () -> Unit,
    onNavigateBack: () -> Unit,
    onDismissMessage: () -> Unit,
    onSelectThemeColor: (VehicleThemeColor) -> Unit = {},
    onToggleCardBorderAnimation: (Boolean) -> Unit = {},
    onNavigateToDataIntegrity: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val snackbarHostState = remember { SnackbarHostState() }

    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var vin by remember { mutableStateOf("") }
    var fuelType by remember { mutableStateOf("Flex") }
    var tankCapacityText by remember { mutableStateOf("") }
    var initialOdometerText by remember { mutableStateOf("") }
    var currentOdometerText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Atualiza os campos quando o veículo for carregado
    LaunchedEffect(uiState.vehicle) {
        uiState.vehicle?.let { v ->
            brand = v.brand
            model = v.model
            yearText = v.year.toString()
            plate = v.plate
            vin = v.vin
            fuelType = v.fuelType
            tankCapacityText = v.tankCapacityLiters.toString()
            initialOdometerText = v.initialOdometer.toString()
            currentOdometerText = v.currentOdometer.toString()
            notes = v.notes
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090B0E))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, BrushedMetalBorder.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_back_vehicle")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "CADASTRO DO VEÍCULO ÚNICO",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Apenas um veículo ativo gerenciado pelo AUTOVEX 2.0",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card Seletor de Cor de Destaque do Veículo (Laranja, Amarelo, Verde, Vermelho, Roxo, Azul)
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = uiState.selectedThemeColor.primaryColor,
                        testTag = "card_theme_color_picker"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "COR DE DESTAQUE DO VEÍCULO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = uiState.selectedThemeColor.primaryColor,
                                            letterSpacing = 1.sp
                                        )
                                    )
                                    Text(
                                        text = "Personalize os acentos esportivos",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextMuted,
                                            fontSize = 10.5.sp
                                        )
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = uiState.selectedThemeColor.primaryColor.copy(alpha = 0.2f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, uiState.selectedThemeColor.primaryColor)
                                ) {
                                    Text(
                                        text = uiState.selectedThemeColor.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = uiState.selectedThemeColor.primaryColor,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VehicleThemeColor.entries.forEach { colorOption ->
                                    val isSelected = uiState.selectedThemeColor == colorOption
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clickable { onSelectThemeColor(colorOption) }
                                            .padding(2.dp)
                                            .testTag("color_btn_${colorOption.id.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.radialGradient(
                                                        listOf(colorOption.glowColor, colorOption.primaryColor, colorOption.darkShade)
                                                    )
                                                )
                                                .border(
                                                    width = if (isSelected) 3.dp else 1.2.dp,
                                                    color = if (isSelected) Color.White else Color(0xFF3A4758),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = "Selecionado",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = colorOption.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) colorOption.primaryColor else TextMuted
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = uiState.selectedThemeColor.primaryColor,
                        testTag = "card_border_animation_toggle"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(uiState.selectedThemeColor.primaryColor.copy(alpha = 0.15f), CutCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = uiState.selectedThemeColor.primaryColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "ANIMAÇÃO DA BORDA",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = uiState.selectedThemeColor.primaryColor,
                                            fontSize = 11.sp
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Pulso luminoso global",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextMuted,
                                            fontSize = 10.5.sp
                                        )
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(true to "ATIVADA", false to "DESATIVADA").forEach { (enabledOpt, labelOpt) ->
                                    val isActiveOpt = uiState.isCardBorderAnimationEnabled == enabledOpt
                                    Surface(
                                        shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
                                        color = if (isActiveOpt) uiState.selectedThemeColor.primaryColor else Color(0xFF1D2430),
                                        modifier = Modifier
                                            .clickable { onToggleCardBorderAnimation(enabledOpt) }
                                            .testTag("toggle_card_border_$enabledOpt")
                                    ) {
                                        Text(
                                            text = labelOpt,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = if (isActiveOpt) Color.Black else TextMuted
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = NeonCyan,
                        testTag = "vehicle_info_card"
                    ) {
                        Column {
                            Text(
                                text = "IDENTIFICAÇÃO PRINCIPAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = NeonCyan,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = brand,
                                    onValueChange = { brand = it },
                                    label = { Text("Marca / Fabricante") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_brand"),
                                    colors = industrialTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = model,
                                    onValueChange = { model = it },
                                    label = { Text("Modelo") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_model"),
                                    colors = industrialTextFieldColors()
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = yearText,
                                    onValueChange = { yearText = it },
                                    label = { Text("Ano Fabricação") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_year"),
                                    colors = industrialTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = plate,
                                    onValueChange = { plate = it.uppercase() },
                                    label = { Text("Placa") },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_plate"),
                                    colors = industrialTextFieldColors()
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = vin,
                                onValueChange = { vin = it.uppercase() },
                                label = { Text("Chassi / VIN (Opcional)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_vehicle_vin"),
                                colors = industrialTextFieldColors()
                            )
                        }
                    }
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = IndustrialOrange,
                        testTag = "vehicle_technical_card"
                    ) {
                        Column {
                            Text(
                                text = "PARÂMETROS TÉCNICOS & CAPACIDADE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = IndustrialOrange,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = fuelType,
                                    onValueChange = { fuelType = it },
                                    label = { Text("Motorização (Flex, Diesel)") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_fuel_type"),
                                    colors = industrialTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = tankCapacityText,
                                    onValueChange = { tankCapacityText = it },
                                    label = { Text("Capacidade Tanque (L)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_tank"),
                                    colors = industrialTextFieldColors()
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "A capacidade do tanque é usada para validar o limite máximo de litros por abastecimento.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    color = TextMuted
                                )
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = initialOdometerText,
                                    onValueChange = { initialOdometerText = it },
                                    label = { Text("Odômetro Inicial (KM)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_initial_km"),
                                    colors = industrialTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = currentOdometerText,
                                    onValueChange = { currentOdometerText = it },
                                    label = { Text("Odômetro Atual (KM)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_vehicle_current_km"),
                                    colors = industrialTextFieldColors()
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Alterar o odômetro atual requer confirmação e preserva o histórico de abastecimentos e manutenções.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    color = TextMuted
                                )
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Observações Técnicas") },
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_vehicle_notes"),
                                colors = industrialTextFieldColors()
                            )
                        }
                    }
                }

                item {
                    AutovexButton(
                        text = "SALVAR REGISTRO DO VEÍCULO",
                        onClick = {
                            val year = yearText.trim().toIntOrNull()
                            val tank = tankCapacityText.trim().replace(",", ".").toDoubleOrNull()
                            val initialKm = initialOdometerText.trim().replace(",", ".").toDoubleOrNull()
                            val currentKm = currentOdometerText.trim().replace(",", ".").toDoubleOrNull()
                            onSaveVehicle(
                                brand,
                                model,
                                year,
                                plate,
                                vin,
                                fuelType,
                                tank,
                                initialKm,
                                currentKm,
                                notes
                            )
                        },
                        icon = Icons.Filled.Save,
                        isPrimary = true,
                        enabled = !uiState.isSaving,
                        isLoading = uiState.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "btn_save_vehicle_profile"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = NeonCyan,
                        testTag = "vehicle_data_integrity_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "INTEGRIDADE & AUDITORIA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = NeonCyan,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                text = "Verifique a consistência entre odômetro, abastecimentos, ciclos e registros financeiros sem alterar seus dados.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            )
                            AutovexButton(
                                text = "CENTRAL DE INTEGRIDADE DOS DADOS",
                                onClick = onNavigateToDataIntegrity,
                                icon = Icons.Filled.VerifiedUser,
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_open_data_integrity_vehicle"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    if (uiState.showOdometerConfirmation) {
        AlertDialog(
            onDismissRequest = onCancelOdometerUpdate,
            title = {
                Text(
                    text = "CONFIRMAR ALTERAÇÃO DO ODÔMETRO?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF881A)
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val currentKm = uiState.vehicle?.currentOdometer ?: 0.0
                    val newKm = uiState.pendingCurrentOdometer ?: 0.0
                    Text(
                        text = "Quilometragem atual: ${Formatters.formatNumber(currentKm, 0)} km",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                    )
                    Text(
                        text = "Nova quilometragem: ${Formatters.formatNumber(newKm, 0)} km",
                        style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFFF881A), fontWeight = FontWeight.Bold)
                    )
                    if (uiState.inconsistencyMessage != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.inconsistencyMessage!!,
                            color = Color(0xFFFF4444),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Deseja realmente alterar a quilometragem atual do veículo?",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmOdometerUpdate,
                    modifier = Modifier.testTag("btn_confirm_odometer_dialog")
                ) {
                    Text("CONFIRMAR", color = Color(0xFFFF881A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelOdometerUpdate,
                    modifier = Modifier.testTag("btn_cancel_odometer_dialog")
                ) {
                    Text("CANCELAR", color = Color(0xFF90A0B3))
                }
            },
            containerColor = Color(0xFF13171F),
            shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
        )
    }
}

@Composable
private fun industrialTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = IndustrialOrange,
    unfocusedBorderColor = BrushedMetalBorder,
    focusedLabelColor = IndustrialOrange,
    unfocusedLabelColor = TextMuted,
    cursorColor = IndustrialOrange
)
