package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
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
    val modalBg = Color(0xFF141920)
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
    val initCal = Calendar.getInstance().apply { timeInMillis = initialTimestampMs }
    val timePickerState = rememberTimePickerState(
        initialHour = initCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initCal.get(Calendar.MINUTE),
        is24Hour = true
    )

    // Mantém Dialog especializado com AutovexMetallicPanel para preservar o mostrador radial
    // e os gestos nativos do TimePicker M3 sem restringir altura dentro de verticalScroll.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AutovexMetallicPanel(
                cutCornerSize = 12.dp,
                hasRivets = true,
                hasOrangeBottomGlow = true,
                accentColor = fuelTheme.primary,
                testTag = "dialog_time_picker",
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { paneTitle = "HORÁRIO DO REGISTRO" }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "HORÁRIO DO REGISTRO",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            letterSpacing = 0.5.sp,
                            color = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { heading() }
                    )

                    AutovexGlassDivider(accentColor = fuelTheme.primary)

                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = AutovexColors.SurfaceInset,
                            clockDialSelectedContentColor = Color.White,
                            clockDialUnselectedContentColor = TextPrimary,
                            selectorColor = fuelTheme.primary.copy(alpha = 0.68f),
                            periodSelectorBorderColor = fuelTheme.highlight.copy(alpha = 0.65f),
                            timeSelectorSelectedContainerColor = fuelTheme.primary.copy(alpha = 0.38f),
                            timeSelectorUnselectedContainerColor = AutovexColors.SurfaceTitanium,
                            timeSelectorSelectedContentColor = Color.White,
                            timeSelectorUnselectedContentColor = TextPrimary
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutovexIndustrialButton(
                            text = "CANCELAR",
                            onClick = onDismiss,
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            accentColor = fuelTheme.primary,
                            height = 44.dp,
                            testTag = "btn_time_picker_cancel",
                            modifier = Modifier.weight(1f)
                        )
                        AutovexIndustrialButton(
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
                            type = IndustrialButtonType.ORANGE_PRIMARY,
                            accentColor = fuelTheme.primary,
                            height = 44.dp,
                            testTag = "btn_time_picker_confirm",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
