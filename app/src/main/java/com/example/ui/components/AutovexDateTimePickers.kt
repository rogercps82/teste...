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
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutovexDatePickerDialog(
    initialTimestampMs: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialTimestampMs
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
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
                }
            ) {
                Text("CONFIRMAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        },
        colors = DatePickerDefaults.colors(containerColor = Color(0xFF141922))
    ) {
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(
                containerColor = Color(0xFF141922),
                titleContentColor = Color(0xFFFF9900),
                headlineContentColor = Color(0xFFF2F6FA),
                weekdayContentColor = Color(0xFF9EADBD),
                dayContentColor = Color(0xFFE2EAF4),
                selectedDayContainerColor = Color(0xFFFF6600),
                selectedDayContentColor = Color.White,
                todayDateBorderColor = Color(0xFF00E5FF),
                todayContentColor = Color(0xFF00E5FF),
                yearContentColor = Color(0xFFE2EAF4),
                selectedYearContainerColor = Color(0xFFFF6600)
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
    val initCal = Calendar.getInstance().apply { timeInMillis = initialTimestampMs }
    val timePickerState = rememberTimePickerState(
        initialHour = initCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initCal.get(Calendar.MINUTE),
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "HORÁRIO DO REGISTRO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
                )
            )
        },
        text = {
            TimePicker(
                state = timePickerState,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Color(0xFF1D2430),
                    clockDialSelectedContentColor = Color.White,
                    clockDialUnselectedContentColor = Color(0xFFD6E2EE),
                    selectorColor = Color(0xFFFF6600),
                    periodSelectorBorderColor = Color(0xFF384656),
                    timeSelectorSelectedContainerColor = Color(0xFF3B1D0E),
                    timeSelectorUnselectedContainerColor = Color(0xFF1D2430),
                    timeSelectorSelectedContentColor = Color(0xFFFF9900),
                    timeSelectorUnselectedContentColor = Color(0xFFD6E2EE)
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = initialTimestampMs
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onTimeSelected(cal.timeInMillis)
                }
            ) {
                Text("CONFIRMAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}
