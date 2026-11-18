package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.TripEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {

    @Query("SELECT * FROM trip_entries WHERE vehicleId = 1 ORDER BY startTimestamp DESC")
    fun getAll(): Flow<List<TripEntryEntity>>

    @Query("SELECT * FROM trip_entries WHERE vehicleId = 1 AND endTimestamp IS NULL LIMIT 1")
    fun getActiveTrip(): Flow<TripEntryEntity?>

    @Query("SELECT * FROM trip_entries WHERE vehicleId = 1 AND endTimestamp IS NULL LIMIT 1")
    suspend fun getActiveTripSync(): TripEntryEntity?

    @Query("SELECT * FROM trip_entries WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: Long): TripEntryEntity?

    @Query("SELECT * FROM trip_entries WHERE vehicleId = 1 ORDER BY startTimestamp DESC LIMIT :limit")
    fun getRecent(limit: Int = 5): Flow<List<TripEntryEntity>>

    @Query("SELECT COUNT(*) FROM trip_entries WHERE vehicleId = 1")
    fun getCount(): Flow<Int>

    @Query("SELECT * FROM trip_entries WHERE vehicleId = 1")
    suspend fun getAllListSync(): List<TripEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TripEntryEntity): Long

    @Update
    suspend fun update(entry: TripEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TripEntryEntity>)

    @Query("DELETE FROM trip_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trip_entries WHERE vehicleId = 1")
    suspend fun clearAll()
}
