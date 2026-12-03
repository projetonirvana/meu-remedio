package com.projetonirvana.meuremedio.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Data de nascimento em dias desde 1970-01-01 (LocalDate.toEpochDay). */
    val birthEpochDay: Long,
    val relation: String? = null,
    val colorIndex: Int = 0,
)

@Entity(
    tableName = "medications",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId")],
)
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val name: String,
    /** Quantidade da dose como digitada (ex.: "5", "2,5"). */
    val doseAmount: String,
    /** Nome do [com.projetonirvana.meuremedio.domain.DoseUnit]. */
    val doseUnit: String,
    val timesPerDay: Int,
    val durationDays: Int,
    val startEpochDay: Long,
    /** Horários no formato "HH:mm", separados por vírgula, a partir da primeira dose do dia. */
    val times: String,
    val notes: String? = null,
    val alarmEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "doses",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("medicationId"), Index("scheduledAt")],
)
data class DoseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    /** Dia do tratamento (0 = primeiro dia). */
    val dayIndex: Int,
    val scheduledAt: Long,
    /** Depois deste instante, sem confirmação, a dose conta como não dada. */
    val deadlineAt: Long,
    val takenAt: Long? = null,
)
