package com.example.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidModalSurface
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutovexDatePickerDialog(
    initialTimestampMs: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val modalBg = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f)
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialTimestampMs
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            AutovexGlassActionButton(
                text = "CONFIRMAR",
                onClick = {
                    val selectedUtc = datePickerState.selectedDateMillis ?: initialTimestampMs
                    // Converte a data UTC do Material3 DatePicker preservando dia/mês/ano no calendário local
                    val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                        timeInMillis = selectedUtc
                    }
                    val localCal = Calendar.getInstance().apply {
                        timeInMillis = initialTimestampMs
                        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    }
                    onDateSelected(localCal.timeInMillis)
                },
                accentColor = fuelTheme.primary,
                isPrimary = true
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary
            )
        },
        colors = DatePickerDefaults.colors(containerColor = modalBg)
    ) {
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(
                containerColor = modalBg,
                titleContentColor = Color.White,
                headlineContentColor = TextPrimary,
                weekdayContentColor = TextSecondary,
                dayContentColor = TextPrimary,
                selectedDayContainerColor = fuelTheme.primary.copy(alpha = 0.45f),
                selectedDayContentColor = Color.White,
                todayDateBorderColor = fuelTheme.highlight,
                todayContentColor = Color.White,
                yearContentColor = TextPrimary,
                selectedYearContainerColor = fuelTheme.primary.copy(alpha = 0.45f),
                selectedYearContentColor = Color.White
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutovexTimePickerDialog(
    initialTimestampMs: Long,
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val modalBg = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f)
    val initCal = Calendar.getInstance().apply { timeInMillis = initialTimestampMs }
    val timePickerState = rememberTimePickerState(
        initialHour = initCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initCal.get(Calendar.MINUTE),
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = modalBg,
        title = {
            Text(
                text = "HORÁRIO DO REGISTRO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
        },
        text = {
            TimePicker(
                state = timePickerState,
                colors = TimePickerDefaults.colors(
                    clockDialColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.22f, alpha = 0.92f),
                    clockDialSelectedContentColor = Color.White,
                    clockDialUnselectedContentColor = TextPrimary,
                    selectorColor = fuelTheme.primary.copy(alpha = 0.58f),
                    periodSelectorBorderColor = fuelTheme.highlight.copy(alpha = 0.65f),
                    timeSelectorSelectedContainerColor = fuelTheme.primary.copy(alpha = 0.42f),
                    timeSelectorUnselectedContainerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.16f, alpha = 0.88f),
                    timeSelectorSelectedContentColor = Color.White,
                    timeSelectorUnselectedContentColor = TextPrimary
                )
            )
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "CONFIRMAR",
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = initialTimestampMs
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onTimeSelected(cal.timeInMillis)
                },
                accentColor = fuelTheme.primary,
                isPrimary = true
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary
            )
        }
    )
}
