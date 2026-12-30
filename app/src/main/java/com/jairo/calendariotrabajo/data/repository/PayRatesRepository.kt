package com.jairo.calendariotrabajo.data.repository

import com.jairo.calendariotrabajo.data.db.dao.PayRatesDao
import com.jairo.calendariotrabajo.data.db.entity.toDomain
import com.jairo.calendariotrabajo.data.db.entity.toEntity
import com.jairo.calendariotrabajo.domain.payroll.PayRates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Tarifas con fecha. Hacia fuera solo se ven PayRates: las pantallas no saben cómo se guardan.
//
// La lista vacía significa "todavía sin configurar". No hay tarifa por defecto, porque
// cualquier precio que inventáramos daría un sueldo falso.
class PayRatesRepository(private val payRatesDao: PayRatesDao) {

    fun observeAll(): Flow<List<PayRates>> =
        payRatesDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun getAll(): List<PayRates> = payRatesDao.getAll().map { it.toDomain() }

    // Si ya hay una tarifa con la misma fecha, la sustituye.
    suspend fun save(rates: PayRates) = payRatesDao.upsert(rates.toEntity())

    suspend fun delete(rates: PayRates) = payRatesDao.delete(rates.toEntity())
}
