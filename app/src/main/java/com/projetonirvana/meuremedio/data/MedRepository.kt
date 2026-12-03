package com.projetonirvana.meuremedio.data

import androidx.room.withTransaction
import com.projetonirvana.meuremedio.alarm.AlarmScheduler
import com.projetonirvana.meuremedio.alarm.Notifications
import com.projetonirvana.meuremedio.data.db.AppDatabase
import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.domain.Schedule
import kotlinx.coroutines.flow.Flow

class MedRepository(
    private val db: AppDatabase,
    private val scheduler: AlarmScheduler,
    private val notifications: Notifications,
    private val settings: SettingsRepository,
) {
    private val people = db.personDao()
    private val meds = db.medicationDao()
    private val doses = db.doseDao()

    // ---- Pessoas ----
    fun observePeople(): Flow<List<PersonEntity>> = people.observeAll()
    fun observePerson(id: Long): Flow<PersonEntity?> = people.observe(id)
    suspend fun getPerson(id: Long): PersonEntity? = people.get(id)

    suspend fun savePerson(person: PersonEntity): Long =
        if (person.id == 0L) people.insert(person) else person.id.also { people.update(person) }

    suspend fun deletePerson(person: PersonEntity) {
        doses.listByPerson(person.id).forEach { cancelDoseAlerts(it.id) }
        people.delete(person)
    }

    // ---- Remédios ----
    fun observeMedications(): Flow<List<MedicationEntity>> = meds.observeAll()
    fun observeMedicationsOf(personId: Long): Flow<List<MedicationEntity>> = meds.observeByPerson(personId)
    fun observeMedication(id: Long): Flow<MedicationEntity?> = meds.observe(id)
    suspend fun getMedication(id: Long): MedicationEntity? = meds.get(id)

    /**
     * Salva o remédio e (re)gera as doses futuras. Doses já passadas ficam como estão, para o relatório.
     * Num cadastro novo, doses cujo horário já passou não são criadas.
     */
    suspend fun saveMedication(medication: MedicationEntity, now: Long = System.currentTimeMillis()): Long {
        val id = db.withTransaction {
            val id = if (medication.id == 0L) {
                meds.insert(medication)
            } else {
                doses.listUntakenFrom(medication.id, now).forEach { cancelDoseAlerts(it.id) }
                doses.deleteUntakenFrom(medication.id, now)
                meds.update(medication)
                medication.id
            }
            val planned = Schedule.planFor(medication.copy(id = id)).filter { it.scheduledAt >= now }
            doses.insertAll(planned.map { DoseEntity(medicationId = id, dayIndex = it.dayIndex, scheduledAt = it.scheduledAt, deadlineAt = it.deadlineAt) })
            id
        }
        rescheduleAll(now)
        return id
    }

    suspend fun deleteMedication(medication: MedicationEntity) {
        doses.listByMedication(medication.id).forEach { cancelDoseAlerts(it.id) }
        meds.delete(medication)
    }

    // ---- Doses ----
    fun observeDosesOf(medicationId: Long): Flow<List<DoseEntity>> = doses.observeByMedication(medicationId)
    fun observeDosesOfPerson(personId: Long): Flow<List<DoseEntity>> = doses.observeByPerson(personId)
    fun observeDosesBetween(from: Long, to: Long): Flow<List<DoseEntity>> = doses.observeBetween(from, to)
    suspend fun getDose(id: Long): DoseEntity? = doses.get(id)
    suspend fun dosesOfPerson(personId: Long): List<DoseEntity> = doses.listByPerson(personId)

    /** Confirma a dose ("Dei a dose") e cancela os avisos que faltam. */
    suspend fun markTaken(doseId: Long, at: Long = System.currentTimeMillis()) {
        doses.markTaken(doseId, at)
        cancelDoseAlerts(doseId)
    }

    /** Para o som do alarme sem confirmar; os reavisos continuam agendados. */
    fun silence(doseId: Long) = notifications.cancel(doseId)

    private fun cancelDoseAlerts(doseId: Long) {
        scheduler.cancel(doseId)
        notifications.cancel(doseId)
    }

    /**
     * Agenda, para cada dose em aberto dos próximos dias, o próximo aviso que ainda vai acontecer
     * (no horário, +1º reaviso ou +2º reaviso). Chamado ao abrir o app, ao reiniciar o celular,
     * ao salvar remédios, ao mudar os ajustes e a cada aviso disparado.
     */
    suspend fun rescheduleAll(now: Long = System.currentTimeMillis()) {
        val s = settings.current()
        val open = doses.listOpen(now - 60 * 60_000L, now + SCHEDULE_WINDOW_MILLIS, MAX_ALARMS)
        for (dose in open) {
            scheduler.cancel(dose.id)
            val stages = Schedule.stageTimes(dose.scheduledAt, s.firstReminderMin, s.secondReminderMin)
            val next = stages.indexOfFirst { it > now }
            if (next >= 0) scheduler.schedule(dose.id, next, stages[next])
        }
    }

    companion object {
        private const val SCHEDULE_WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000
        private const val MAX_ALARMS = 150
    }
}
