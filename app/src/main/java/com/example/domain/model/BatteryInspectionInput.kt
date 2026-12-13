package com.example.domain.model

data class BatteryInspectionInput(
    val voltage: Double,
    val conditionId: String,
    val workshop: String,
    val notes: String
)
