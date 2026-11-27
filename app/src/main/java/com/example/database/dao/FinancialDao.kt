package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.database.entity.FinancialEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialDao {

    @Query("SELECT * FROM financial_entries WHERE vehicleId = 1 ORDER BY timestamp DESC")
    fun getAll(): Flow<List<FinancialEntryEntity>>

    @Query("SELECT * FROM financial_entries WHERE vehicleId = 1 ORDER BY timestamp DESC LIMIT :limit")
    fun getRecent(limit: Int = 5): Flow<List<FinancialEntryEntity>>

    @Query("SELECT COUNT(*) FROM financial_entries WHERE vehicleId = 1")
    fun getCount(): Flow<Int>

    @Query("SELECT SUM(amount) FROM financial_entries WHERE vehicleId = 1 AND isPaid = 1 AND UPPER(category) NOT IN ('TOLL', 'PEDAGIO') AND deletedAt IS NULL")
    fun getTotalExpenses(): Flow<Double?>

    @Query("SELECT * FROM financial_entries WHERE vehicleId = 1 AND linkedMaintenanceId IS NULL ORDER BY timestamp DESC")
    fun getManualEntries(): Flow<List<FinancialEntryEntity>>

    @Query("SELECT * FROM financial_entries WHERE vehicleId = 1")
    suspend fun getAllListSync(): List<FinancialEntryEntity>

    @Query("SELECT * FROM financial_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FinancialEntryEntity?

    @Query("SELECT * FROM financial_entries WHERE linkedMaintenanceId = :maintenanceId LIMIT 1")
    suspend fun getByLinkedMaintenanceId(maintenanceId: Long): FinancialEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FinancialEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<FinancialEntryEntity>)

    @androidx.room.Update
    suspend fun update(entry: FinancialEntryEntity)

    @Query("DELETE FROM financial_entries WHERE linkedMaintenanceId = :maintenanceId")
    suspend fun deleteByLinkedMaintenanceId(maintenanceId: Long)

    @Query("DELETE FROM financial_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM financial_entries WHERE vehicleId = 1")
    suspend fun clearAll()
}
