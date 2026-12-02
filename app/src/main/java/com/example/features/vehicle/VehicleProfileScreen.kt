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
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetFormTextField
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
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
    onNavigateToDataIntegrity: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val fuelTheme = LocalFuelVisualTheme.current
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

    AutovexHudBackground(
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header em Liquid Glass 3D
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
                        testTag = "btn_back_vehicle"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CADASTRO DO VEÍCULO ÚNICO",
                            style = MaterialTheme.typography.titleMedium.copy(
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
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "vehicle_info_card"
                    ) {
                        Column {
                            Text(
                                text = "IDENTIFICAÇÃO PRINCIPAL",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    letterSpacing = 0.9.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutovexInsetFormTextField(
                                    value = brand,
                                    onValueChange = { brand = it },
                                    label = "Marca / Fabricante",
                                    placeholder = "Ex: Ford, VW...",
                                    testTag = "input_vehicle_brand",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                AutovexInsetFormTextField(
                                    value = model,
                                    onValueChange = { model = it },
                                    label = "Modelo",
                                    placeholder = "Ex: Ranger, Polo...",
                                    testTag = "input_vehicle_model",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutovexInsetFormTextField(
                                    value = yearText,
                                    onValueChange = { yearText = it },
                                    label = "Ano Fabricação",
                                    placeholder = "2026",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    testTag = "input_vehicle_year",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                AutovexInsetFormTextField(
                                    value = plate,
                                    onValueChange = { plate = it.uppercase() },
                                    label = "Placa",
                                    placeholder = "ABC1D23",
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    testTag = "input_vehicle_plate",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            AutovexInsetFormTextField(
                                value = vin,
                                onValueChange = { vin = it.uppercase() },
                                label = "Chassi / VIN (Opcional)",
                                placeholder = "9BW...",
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                testTag = "input_vehicle_vin",
                                accentColor = fuelTheme.primary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    AutovexMetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowAccent = fuelTheme.primary,
                        testTag = "vehicle_technical_card"
                    ) {
                        Column {
                            Text(
                                text = "PARÂMETROS TÉCNICOS & CAPACIDADE",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    letterSpacing = 0.9.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutovexInsetFormTextField(
                                    value = fuelType,
                                    onValueChange = { fuelType = it },
                                    label = "Motorização",
                                    placeholder = "Flex, Diesel...",
                                    testTag = "input_vehicle_fuel_type",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                AutovexInsetFormTextField(
                                    value = tankCapacityText,
                                    onValueChange = { tankCapacityText = it },
                                    label = "Capacidade Tanque (L)",
                                    placeholder = "55.0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    testTag = "input_vehicle_tank",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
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
                                AutovexInsetFormTextField(
                                    value = initialOdometerText,
                                    onValueChange = { initialOdometerText = it },
                                    label = "Odômetro Inicial (KM)",
                                    placeholder = "0.0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    testTag = "input_vehicle_initial_km",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                AutovexInsetFormTextField(
                                    value = currentOdometerText,
                                    onValueChange = { currentOdometerText = it },
                                    label = "Odômetro Atual (KM)",
                                    placeholder = "0.0",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    testTag = "input_vehicle_current_km",
                                    accentColor = fuelTheme.primary,
                                    modifier = Modifier.weight(1f)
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

                            AutovexInsetFormTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = "Observações Técnicas",
                                placeholder = "Notas sobre revisões...",
                                singleLine = false,
                                maxLines = 3,
                                testTag = "input_vehicle_notes",
                                accentColor = fuelTheme.primary,
                                modifier = Modifier.fillMaxWidth()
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
                        glowAccent = fuelTheme.primary,
                        testTag = "vehicle_data_integrity_card"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "INTEGRIDADE & AUDITORIA",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    letterSpacing = 0.9.sp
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
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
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
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                    )
                    if (uiState.inconsistencyMessage != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.inconsistencyMessage!!,
                            color = TextPrimary,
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
                AutovexGlassActionButton(
                    text = "CONFIRMAR",
                    onClick = onConfirmOdometerUpdate,
                    accentColor = fuelTheme.primary,
                    isPrimary = true,
                    testTag = "btn_confirm_odometer_dialog"
                )
            },
            dismissButton = {
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = onCancelOdometerUpdate,
                    accentColor = fuelTheme.highlight,
                    testTag = "btn_cancel_odometer_dialog"
                )
            },
            containerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f),
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
private fun industrialTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = LocalFuelVisualTheme.current.primary,
    unfocusedBorderColor = BrushedMetalBorder,
    focusedLabelColor = TextPrimary,
    unfocusedLabelColor = TextMuted,
    cursorColor = TextPrimary
)
