package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.KmRateConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KmRateConfigDao {

    @Query("SELECT * FROM km_rate_configs WHERE deletedAt IS NULL ORDER BY effectiveFrom DESC, id DESC")
    fun getAllActive(): Flow<List<KmRateConfigEntity>>

    @Query("SELECT * FROM km_rate_configs ORDER BY effectiveFrom ASC, id ASC")
    suspend fun getAllListSync(): List<KmRateConfigEntity>

    @Query("SELECT * FROM km_rate_configs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KmRateConfigEntity?

    @Query(
        """
        SELECT * FROM km_rate_configs
        WHERE vehicleId = :vehicleId
          AND deletedAt IS NULL
          AND effectiveFrom <= :timestamp
          AND (effectiveTo IS NULL OR effectiveTo >= :timestamp)
        ORDER BY effectiveFrom DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun getEffectiveRateForTimestamp(vehicleId: Long, timestamp: Long): KmRateConfigEntity?

    @Query("SELECT COUNT(*) FROM km_rate_configs")
    suspend fun getCountSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: KmRateConfigEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(configs: List<KmRateConfigEntity>)

    @Update
    suspend fun update(config: KmRateConfigEntity)

    @Query("DELETE FROM km_rate_configs")
    suspend fun clearAll()
}
