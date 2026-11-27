package com.example.domain.model

data class Vehicle(
    val id: Long = 1L,
    val brand: String,
    val model: String,
    val year: Int,
    val plate: String,
    val vin: String = "",
    val fuelType: String = "FLEX",
    val tankCapacityLiters: Double = 50.0,
    val initialOdometer: Double = 0.0,
    val currentOdometer: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncUuid: String = "",
    val syncUuidStrategy: String = ""
) {
    val totalDrivenKm: Double
        get() = (currentOdometer - initialOdometer).coerceAtLeast(0.0)

    val displayName: String
        get() = "$brand $model ($year)"
}
