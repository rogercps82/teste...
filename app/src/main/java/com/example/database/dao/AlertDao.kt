package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.AlertRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {

    @Query("SELECT * FROM alert_records WHERE vehicleId = 1 ORDER BY isResolved ASC, createdAt DESC")
    fun getAll(): Flow<List<AlertRecordEntity>>

    @Query("SELECT COUNT(*) FROM alert_records WHERE vehicleId = 1 AND isResolved = 0")
    fun getActiveCount(): Flow<Int>

    @Query("SELECT * FROM alert_records WHERE vehicleId = 1 ORDER BY isResolved ASC, createdAt DESC")
    suspend fun getAllListSync(): List<AlertRecordEntity>

    @Query("SELECT * FROM alert_records WHERE alertKey = :alertKey LIMIT 1")
    suspend fun getByAlertKey(alertKey: String): AlertRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alert: AlertRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(alerts: List<AlertRecordEntity>)

    @Update
    suspend fun update(alert: AlertRecordEntity)

    @Query("UPDATE alert_records SET isResolved = :resolved, resolvedAt = :resolvedAt WHERE id = :id")
    suspend fun updateResolvedState(id: Long, resolved: Boolean, resolvedAt: Long?)

    @Query("UPDATE alert_records SET lastNotifiedAt = :notifiedAt WHERE alertKey = :alertKey")
    suspend fun updateLastNotifiedAt(alertKey: String, notifiedAt: Long)

    @Query("DELETE FROM alert_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM alert_records WHERE vehicleId = 1")
    suspend fun clearAll()
}
