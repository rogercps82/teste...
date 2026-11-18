package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RevenueDao {
    @Query("SELECT * FROM revenue_entries ORDER BY referenceDate DESC")
    fun getAllRevenues(): Flow<List<RevenueEntryEntity>>

    @Query("SELECT * FROM revenue_entries ORDER BY referenceDate DESC")
    suspend fun getAllRevenuesListSync(): List<RevenueEntryEntity>

    @Query("SELECT * FROM revenue_entries WHERE id = :id")
    suspend fun getRevenueById(id: Long): RevenueEntryEntity?

    @Query("SELECT * FROM revenue_entries WHERE tripId = :tripId")
    suspend fun getRevenuesForTrip(tripId: Long): List<RevenueEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevenue(entry: RevenueEntryEntity): Long

    @Update
    suspend fun updateRevenue(entry: RevenueEntryEntity)

    @Query("DELETE FROM revenue_entries WHERE id = :id")
    suspend fun deleteRevenue(id: Long)

    @Query("DELETE FROM revenue_entries WHERE tripId = :tripId")
    suspend fun deleteRevenuesForTrip(tripId: Long)

    @Query("SELECT * FROM revenue_payments ORDER BY paymentDate DESC, id DESC")
    fun getAllPayments(): Flow<List<RevenuePaymentEntity>>

    @Query("SELECT * FROM revenue_payments ORDER BY paymentDate DESC, id DESC")
    suspend fun getAllPaymentsSync(): List<RevenuePaymentEntity>

    @Query("SELECT * FROM revenue_payments WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: Long): RevenuePaymentEntity?

    @Query("SELECT * FROM revenue_payments WHERE revenueId = :revenueId ORDER BY paymentDate DESC")
    fun getPaymentsForRevenue(revenueId: Long): Flow<List<RevenuePaymentEntity>>

    @Query("SELECT * FROM revenue_payments WHERE revenueId = :revenueId ORDER BY paymentDate DESC")
    suspend fun getPaymentsForRevenueSync(revenueId: Long): List<RevenuePaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: RevenuePaymentEntity): Long

    @Query("DELETE FROM revenue_payments WHERE id = :id")
    suspend fun deletePayment(id: Long)

    @Query("DELETE FROM revenue_payments WHERE revenueId = :revenueId")
    suspend fun deletePaymentsForRevenue(revenueId: Long)

    @Query("DELETE FROM revenue_entries")
    suspend fun clearAllRevenues()

    @Query("DELETE FROM revenue_payments")
    suspend fun clearAllPayments()
}
