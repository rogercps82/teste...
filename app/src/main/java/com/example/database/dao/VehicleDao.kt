package com.example.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {

    @Query("SELECT * FROM vehicles WHERE id = 1 LIMIT 1")
    fun getVehicleFlow(): Flow<VehicleEntity?>

    @Query("SELECT * FROM vehicles WHERE id = 1 LIMIT 1")
    suspend fun getVehicle(): VehicleEntity?

    @Query("SELECT COUNT(*) FROM vehicles")
    suspend fun getVehicleCount(): Int

    @Upsert
    suspend fun insertOrUpdate(vehicle: VehicleEntity)

    @Update
    suspend fun update(vehicle: VehicleEntity)

    @Query("UPDATE vehicles SET currentOdometer = :newOdometer, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateOdometer(newOdometer: Double, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE vehicles SET tankCapacityLiters = :capacityLiters, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateTankCapacity(capacityLiters: Double, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM vehicles WHERE id = 1")
    suspend fun deleteVehicle()
}
