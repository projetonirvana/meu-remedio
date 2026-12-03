package com.projetonirvana.meuremedio.ui.history

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.projetonirvana.meuremedio.data.MedRepository
import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.domain.DoseStatus
import com.projetonirvana.meuremedio.domain.DoseUnit
import com.projetonirvana.meuremedio.domain.Schedule
import com.projetonirvana.meuremedio.domain.doseText
import com.projetonirvana.meuremedio.domain.status
import com.projetonirvana.meuremedio.domain.unit
import com.projetonirvana.meuremedio.ui.appViewModelFactory
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

enum class TreatmentStatus { IN_PROGRESS, COMPLETE, WITH_MISSED, NOT_STARTED }

data class TreatmentRow(
    val med: MedicationEntity,
    val start: LocalDate,
    val end: LocalDate,
    val ageAtStart: Int,
    val ageText: String,
    val dose: String,
    val status: TreatmentStatus,
    val missed: Int,
)

/** Frequências do filtro "vezes ao dia"; 4 representa "4 ou mais". */
val FREQUENCY_OPTIONS = listOf(1, 2, 3, 4)

data class HistoryFilters(
    val query: String = "",
    val names: Set<String> = emptySet(),
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val ageMin: Int? = null,
    val ageMax: Int? = null,
    val units: Set<DoseUnit> = emptySet(),
    val frequencies: Set<Int> = emptySet(),
) {
    /** Quantos grupos de filtro estão ativos (a busca por texto não conta). */
    val activeCount: Int
        get() = listOf(
            names.isNotEmpty(),
            from != null || to != null,
            ageMin != null || ageMax != null,
            units.isNotEmpty() || frequencies.isNotEmpty(),
        ).count { it }

    fun matches(row: TreatmentRow): Boolean {
        val q = query.trim()
        if (q.isNotEmpty() && !row.med.name.contains(q, ignoreCase = true)) return false
        if (names.isNotEmpty() && baseName(row.med.name) !in names) return false
        // Período: o tratamento precisa ter ao menos um dia dentro do intervalo.
        if (from != null && row.end.isBefore(from)) return false
        if (to != null && row.start.isAfter(to)) return false
        if (ageMin != null && row.ageAtStart < ageMin) return false
        if (ageMax != null && row.ageAtStart > ageMax) return false
        if (units.isNotEmpty() && row.med.unit() !in units) return false
        if (frequencies.isNotEmpty() && row.med.timesPerDay.coerceAtMost(4) !in frequencies) return false
        return true
    }

    fun describe(): String = buildList {
        if (names.isNotEmpty()) add("Remédio: ${names.joinToString()}")
        if (from != null || to != null) add("Período: ${from?.format(Fmt.date) ?: "início"} a ${to?.format(Fmt.date) ?: "hoje"}")
        if (ageMin != null || ageMax != null) add("Idade: ${ageMin ?: 0} a ${ageMax?.toString() ?: "+"} anos")
        if (units.isNotEmpty()) add("Unidade: ${units.joinToString { it.plural }}")
        if (frequencies.isNotEmpty()) add("Vezes ao dia: ${frequencies.sorted().joinToString { if (it == 4) "4+" else "$it" }}")
        if (query.isNotBlank()) add("Busca: \"${query.trim()}\"")
    }.joinToString(" · ")
}

/** Primeira palavra do nome, para agrupar "Amoxicilina 250 mg/5 ml" e "Amoxicilina 500 mg" no filtro. */
fun baseName(name: String): String = name.trim().split(' ').first().replaceFirstChar { it.titlecase() }

data class HistoryState(
    val people: List<PersonEntity> = emptyList(),
    val person: PersonEntity? = null,
    val rows: List<TreatmentRow> = emptyList(),
    val allRows: List<TreatmentRow> = emptyList(),
    val total: Int = 0,
    val availableNames: List<String> = emptyList(),
    val filters: HistoryFilters = HistoryFilters(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val repo: MedRepository, initialPersonId: Long?) : ViewModel() {
    private val selected = MutableStateFlow(initialPersonId)
    private val filters = MutableStateFlow(HistoryFilters())

    val state: StateFlow<HistoryState> = combine(repo.observePeople(), selected) { people, sel ->
        people to (people.firstOrNull { it.id == sel } ?: people.firstOrNull())
    }.flatMapLatest { (people, person) ->
        if (person == null) return@flatMapLatest flowOf(HistoryState(people = people))
        combine(
            repo.observeMedicationsOf(person.id),
            repo.observeDosesOfPerson(person.id),
            filters,
        ) { meds, doses, f ->
            val all = buildRows(person, meds, doses, System.currentTimeMillis())
            HistoryState(
                people = people,
                person = person,
                rows = all.filter { f.matches(it) },
                allRows = all,
                total = all.size,
                availableNames = all.map { baseName(it.med.name) }.distinct().sorted(),
                filters = f,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    fun selectPerson(id: Long) {
        selected.value = id
        filters.value = HistoryFilters()
    }

    fun setFilters(f: HistoryFilters) = filters.update { f }
    fun updateFilters(block: (HistoryFilters) -> HistoryFilters) = filters.update(block)

    fun exportPdf(context: Context): Intent? {
        val s = state.value
        val person = s.person ?: return null
        return PdfExporter.export(context, person, s.rows, s.filters)
    }

    companion object {
        fun factory(personId: Long?) = appViewModelFactory { HistoryViewModel(it.repository, personId) }

        fun buildRows(person: PersonEntity, meds: List<MedicationEntity>, doses: List<DoseEntity>, now: Long): List<TreatmentRow> {
            val birth = LocalDate.ofEpochDay(person.birthEpochDay)
            val byMed = doses.groupBy { it.medicationId }
            return meds.map { med ->
                val start = LocalDate.ofEpochDay(med.startEpochDay)
                val statuses = byMed[med.id].orEmpty().map { it.status(now) }
                val missed = statuses.count { it == DoseStatus.MISSED }
                val status = when {
                    now < Fmt.startOfDay(start) -> TreatmentStatus.NOT_STARTED
                    Schedule.isActive(med, now) -> TreatmentStatus.IN_PROGRESS
                    missed > 0 -> TreatmentStatus.WITH_MISSED
                    else -> TreatmentStatus.COMPLETE
                }
                TreatmentRow(
                    med = med,
                    start = start,
                    end = Schedule.endDate(med),
                    ageAtStart = Fmt.ageYears(birth, start),
                    ageText = Fmt.age(birth, start),
                    dose = "${med.doseText()} · ${med.timesPerDay}x/dia",
                    status = status,
                    missed = missed,
                )
            }.sortedWith(compareByDescending<TreatmentRow> { it.start }.thenByDescending { it.med.id })
        }
    }
}

fun TreatmentRow.statusLabel(): String = when (status) {
    TreatmentStatus.IN_PROGRESS -> "Em andamento"
    TreatmentStatus.NOT_STARTED -> "Agendado"
    TreatmentStatus.COMPLETE -> "Completo"
    TreatmentStatus.WITH_MISSED -> if (missed == 1) "1 não dada" else "$missed não dadas"
}
