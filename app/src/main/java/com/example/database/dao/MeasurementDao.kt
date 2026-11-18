package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.MeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {

    @Query("SELECT * FROM measurement_entries WHERE vehicleId = 1 ORDER BY timestamp DESC, id DESC")
    fun getAll(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurement_entries WHERE vehicleId = 1 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun getRecent(limit: Int = 5): Flow<List<MeasurementEntity>>

    @Query("SELECT COUNT(*) FROM measurement_entries WHERE vehicleId = 1")
    fun getCount(): Flow<Int>

    @Query("SELECT * FROM measurement_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MeasurementEntity?

    @Query("SELECT * FROM measurement_entries WHERE vehicleId = 1 ORDER BY timestamp DESC, id DESC")
    suspend fun getAllListSync(): List<MeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MeasurementEntity): Long

    @Update
    suspend fun update(entry: MeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MeasurementEntity>)

    @Query("DELETE FROM measurement_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM measurement_entries WHERE vehicleId = 1")
    suspend fun clearAll()
}
