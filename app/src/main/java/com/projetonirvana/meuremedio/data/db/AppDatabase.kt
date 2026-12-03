package com.projetonirvana.meuremedio.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE id = :id")
    fun observe(id: Long): Flow<PersonEntity?>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun get(id: Long): PersonEntity?

    @Insert
    suspend fun insert(person: PersonEntity): Long

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun delete(person: PersonEntity)
}

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY startEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE personId = :personId ORDER BY startEpochDay DESC, id DESC")
    fun observeByPerson(personId: Long): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE id = :id")
    fun observe(id: Long): Flow<MedicationEntity?>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun get(id: Long): MedicationEntity?

    @Insert
    suspend fun insert(medication: MedicationEntity): Long

    @Update
    suspend fun update(medication: MedicationEntity)

    @Delete
    suspend fun delete(medication: MedicationEntity)
}

@Dao
interface DoseDao {
    @Insert
    suspend fun insertAll(doses: List<DoseEntity>)

    @Query("SELECT * FROM doses WHERE id = :id")
    suspend fun get(id: Long): DoseEntity?

    @Query("SELECT * FROM doses WHERE medicationId = :medicationId ORDER BY scheduledAt")
    fun observeByMedication(medicationId: Long): Flow<List<DoseEntity>>

    @Query(
        "SELECT doses.* FROM doses INNER JOIN medications ON medications.id = doses.medicationId " +
            "WHERE medications.personId = :personId ORDER BY doses.scheduledAt",
    )
    fun observeByPerson(personId: Long): Flow<List<DoseEntity>>

    @Query("SELECT * FROM doses WHERE scheduledAt >= :from AND scheduledAt < :to ORDER BY scheduledAt")
    fun observeBetween(from: Long, to: Long): Flow<List<DoseEntity>>

    @Query("SELECT * FROM doses WHERE medicationId = :medicationId")
    suspend fun listByMedication(medicationId: Long): List<DoseEntity>

    @Query(
        "SELECT doses.* FROM doses INNER JOIN medications ON medications.id = doses.medicationId " +
            "WHERE medications.personId = :personId",
    )
    suspend fun listByPerson(personId: Long): List<DoseEntity>

    @Query(
        "SELECT * FROM doses WHERE takenAt IS NULL AND deadlineAt > :now AND scheduledAt < :until " +
            "ORDER BY scheduledAt LIMIT :limit",
    )
    suspend fun listOpen(now: Long, until: Long, limit: Int): List<DoseEntity>

    @Query("SELECT * FROM doses WHERE medicationId = :medicationId AND takenAt IS NULL AND scheduledAt >= :from")
    suspend fun listUntakenFrom(medicationId: Long, from: Long): List<DoseEntity>

    @Query("DELETE FROM doses WHERE medicationId = :medicationId AND takenAt IS NULL AND scheduledAt >= :from")
    suspend fun deleteUntakenFrom(medicationId: Long, from: Long)

    @Query("UPDATE doses SET takenAt = :takenAt WHERE id = :id AND takenAt IS NULL")
    suspend fun markTaken(id: Long, takenAt: Long): Int
}

@Database(
    entities = [PersonEntity::class, MedicationEntity::class, DoseEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun medicationDao(): MedicationDao
    abstract fun doseDao(): DoseDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "meu-remedio.db").build()
    }
}
