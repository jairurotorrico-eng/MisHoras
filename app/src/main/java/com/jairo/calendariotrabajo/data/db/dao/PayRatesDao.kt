package com.jairo.calendariotrabajo.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jairo.calendariotrabajo.data.db.entity.PayRatesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PayRatesDao {

    @Query("SELECT * FROM pay_rates ORDER BY validFrom ASC")
    fun observeAll(): Flow<List<PayRatesEntity>>

    @Query("SELECT * FROM pay_rates ORDER BY validFrom ASC")
    suspend fun getAll(): List<PayRatesEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rates: PayRatesEntity)

    @Delete
    suspend fun delete(rates: PayRatesEntity)
}
