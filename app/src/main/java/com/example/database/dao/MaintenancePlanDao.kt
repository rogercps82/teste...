package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.MaintenancePlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenancePlanDao {

    @Query("SELECT * FROM maintenance_plans WHERE vehicleId = 1 ORDER BY isCustom ASC, id ASC")
    fun getAll(): Flow<List<MaintenancePlanEntity>>

    @Query("SELECT * FROM maintenance_plans WHERE vehicleId = 1 ORDER BY isCustom ASC, id ASC")
    suspend fun getAllListSync(): List<MaintenancePlanEntity>

    @Query("SELECT COUNT(*) FROM maintenance_plans WHERE vehicleId = 1")
    suspend fun getCountSync(): Int

    @Query("SELECT * FROM maintenance_plans WHERE id = :id")
    suspend fun getById(id: Long): MaintenancePlanEntity?

    @Query("SELECT * FROM maintenance_plans WHERE itemKey = :itemKey LIMIT 1")
    suspend fun getByItemKey(itemKey: String): MaintenancePlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: MaintenancePlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<MaintenancePlanEntity>)

    @Update
    suspend fun update(plan: MaintenancePlanEntity)

    @Query("UPDATE maintenance_plans SET lastNotifiedAlertKey = :alertKey, updatedAt = :updatedAt WHERE id = :planId")
    suspend fun updateLastNotifiedAlertKey(planId: Long, alertKey: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM maintenance_plans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM maintenance_plans WHERE vehicleId = 1")
    suspend fun clearAll()
}
