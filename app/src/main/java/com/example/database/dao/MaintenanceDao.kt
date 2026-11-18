package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.database.entity.MaintenanceEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenanceDao {

    @Query("SELECT * FROM maintenance_entries WHERE vehicleId = 1 ORDER BY timestamp DESC")
    fun getAll(): Flow<List<MaintenanceEntryEntity>>

    @Query("SELECT * FROM maintenance_entries WHERE vehicleId = 1 ORDER BY timestamp DESC LIMIT :limit")
    fun getRecent(limit: Int = 5): Flow<List<MaintenanceEntryEntity>>

    @Query("SELECT COUNT(*) FROM maintenance_entries WHERE vehicleId = 1")
    fun getCount(): Flow<Int>

    @Query("SELECT * FROM maintenance_entries WHERE vehicleId = 1 AND isCompleted = 0 ORDER BY nextDueDate ASC")
    fun getPendingMaintenance(): Flow<List<MaintenanceEntryEntity>>

    @Query("SELECT * FROM maintenance_entries WHERE vehicleId = 1 ORDER BY timestamp DESC, id DESC")
    suspend fun getAllListSync(): List<MaintenanceEntryEntity>

    @Query("SELECT * FROM maintenance_entries WHERE id = :id")
    suspend fun getById(id: Long): MaintenanceEntryEntity?

    @Query("SELECT * FROM maintenance_entries WHERE vehicleId = 1 AND planId = :planId AND isCompleted = 1 ORDER BY timestamp DESC, odometer DESC, id DESC")
    suspend fun getCompletedByPlanId(planId: Long): List<MaintenanceEntryEntity>

    @Query(
        """
        SELECT * FROM maintenance_entries
        WHERE vehicleId = 1
          AND title = :title
          AND ABS(odometer - :odometer) < 0.001
          AND ABS(cost - :cost) < 0.001
          AND ABS(timestamp - :timestamp) <= :windowMs
        LIMIT 1
        """
    )
    suspend fun findRecentDuplicate(
        title: String,
        odometer: Double,
        cost: Double,
        timestamp: Long,
        windowMs: Long = 5000L
    ): MaintenanceEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MaintenanceEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MaintenanceEntryEntity>)

    @androidx.room.Update
    suspend fun update(entry: MaintenanceEntryEntity)

    @Query("DELETE FROM maintenance_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM maintenance_entries WHERE vehicleId = 1")
    suspend fun clearAll()
}
