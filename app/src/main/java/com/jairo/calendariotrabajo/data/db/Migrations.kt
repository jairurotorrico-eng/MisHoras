package com.jairo.calendariotrabajo.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room necesita saber cómo pasar de una versión de la base de datos a la siguiente
// SIN borrar los datos que el usuario ya tiene guardados.
//
// v1 -> v2: la tabla shift_pattern gana la columna activeShifts, para poder
// elegir qué turnos hace la persona (solo mañanas, mañana+tarde, los tres...).
// A quien ya tuviera datos se le asigna la rotación completa, que es como
// funcionaba la app hasta ahora: así nada cambia para él.
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE shift_pattern ADD COLUMN activeShifts TEXT NOT NULL DEFAULT 'MANANA,TARDE,NOCHE'"
        )
    }
}

// v2 -> v3: tabla nueva para las tarifas con fecha. Solo añade: los días apuntados y las
// tarifas antiguas (salary_rates) se quedan como estaban.
// El texto tiene que ser idéntico al que genera Room; lo comprueba PayRatesStorageTest.
internal const val CREATE_PAY_RATES =
    "CREATE TABLE IF NOT EXISTS `pay_rates` (" +
        "`validFrom` TEXT NOT NULL, " +
        "`payMode` TEXT NOT NULL, " +
        "`hourPrice` INTEGER, " +
        "`monthlySalaryCents` INTEGER, " +
        "`extraHourPrice` INTEGER NOT NULL, " +
        "`nightPlusMode` TEXT NOT NULL, " +
        "`nightPlusAmount` INTEGER, " +
        "`weeklyMinutes` INTEGER NOT NULL, " +
        "`dailyMinutes` INTEGER NOT NULL, " +
        "`holidaysPaidAsExtra` INTEGER NOT NULL, " +
        "PRIMARY KEY(`validFrom`))"

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(CREATE_PAY_RATES)
    }
}
