package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.database.entity.FuelEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelDao {

    @Query("SELECT * FROM fuel_entries WHERE vehicleId = 1 ORDER BY timestamp DESC")
    fun getAllEntries(): Flow<List<FuelEntryEntity>>

    @Query("SELECT * FROM fuel_entries WHERE vehicleId = 1 ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentEntries(limit: Int = 5): Flow<List<FuelEntryEntity>>

    @Query("SELECT COUNT(*) FROM fuel_entries WHERE vehicleId = 1")
    fun getCount(): Flow<Int>

    @Query("SELECT SUM(liters) FROM fuel_entries WHERE vehicleId = 1")
    fun getTotalLiters(): Flow<Double?>

    @Query("SELECT SUM(totalPrice) FROM fuel_entries WHERE vehicleId = 1")
    fun getTotalSpent(): Flow<Double?>

    @Query("SELECT * FROM fuel_entries WHERE id = :id")
    suspend fun getById(id: Long): FuelEntryEntity?

    @Query("SELECT * FROM fuel_entries WHERE vehicleId = 1 ORDER BY odometer DESC, timestamp DESC, id DESC LIMIT 1")
    suspend fun getLatestEntry(): FuelEntryEntity?

    @Query("SELECT * FROM fuel_entries WHERE vehicleId = 1 ORDER BY odometer ASC, timestamp ASC, id ASC")
    suspend fun getAllEntriesListSync(): List<FuelEntryEntity>

    @Query("SELECT MAX(odometer) FROM fuel_entries WHERE vehicleId = 1")
    fun getMaxOdometer(): Flow<Double?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FuelEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<FuelEntryEntity>)

    @androidx.room.Update
    suspend fun update(entry: FuelEntryEntity)

    @Query(
        """
        SELECT * FROM fuel_entries
        WHERE vehicleId = 1
          AND ABS(odometer - :odometer) < 0.001
          AND ABS(liters - :liters) < 0.001
          AND ABS(pricePerLiter - :pricePerLiter) < 0.001
          AND ABS(totalPrice - :totalPrice) < 0.001
          AND fuelType = :fuelType
          AND isFullTank = :isFullTank
          AND ABS(timestamp - :timestamp) <= :windowMs
        LIMIT 1
        """
    )
    suspend fun findRecentDuplicate(
        odometer: Double,
        liters: Double,
        pricePerLiter: Double,
        totalPrice: Double,
        fuelType: String,
        isFullTank: Boolean,
        timestamp: Long,
        windowMs: Long = 5000L
    ): FuelEntryEntity?

    @Query("DELETE FROM fuel_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM fuel_entries WHERE vehicleId = 1")
    suspend fun clearAll()
}
