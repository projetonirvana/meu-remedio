package com.projetonirvana.meuremedio.domain

import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

enum class DoseUnit(val singular: String, val plural: String, val short: String) {
    ML("ml", "ml", "ml"),
    GOTAS("gota", "gotas", "gotas"),
    COMPRIMIDO("comprimido", "comprimidos", "comp."),
    MG("mg", "mg", "mg");

    companion object {
        fun from(name: String): DoseUnit = entries.firstOrNull { it.name == name } ?: ML
    }
}

enum class DoseStatus { TAKEN, MISSED, DUE, SCHEDULED }

/** Uma dose planejada, antes de ser gravada no banco. */
data class PlannedDose(val dayIndex: Int, val scheduledAt: Long, val deadlineAt: Long)

object Schedule {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    /** Antecedência máxima para confirmar uma dose antes do horário. */
    const val EARLY_CONFIRM_MILLIS = 60 * 60 * 1000L

    /** Fim da janela "acordado" usada quando o usuário pede para evitar a madrugada. */
    val NIGHT_START: LocalTime = LocalTime.of(22, 0)
    val NIGHT_END: LocalTime = LocalTime.of(6, 0)

    /**
     * Sugere [timesPerDay] horários a partir de [first].
     * Sem [avoidNight], divide as 24 horas em intervalos iguais (4x a partir das 06:00 → 06, 12, 18, 00).
     * Com [avoidNight], distribui as doses entre a primeira e as 22:00.
     */
    fun suggestTimes(timesPerDay: Int, first: LocalTime, avoidNight: Boolean): List<LocalTime> {
        val n = timesPerDay.coerceAtLeast(1)
        if (n == 1) return listOf(first)
        val firstMinutes = first.toSecondOfDay() / 60
        val nightStart = NIGHT_START.toSecondOfDay() / 60
        val usableWindow = nightStart - firstMinutes
        val canAvoid = avoidNight && first >= NIGHT_END && usableWindow >= (n - 1) * 60
        val step = if (canAvoid) usableWindow.toDouble() / (n - 1) else 24 * 60.0 / n
        return (0 until n).map { i ->
            val minutes = (firstMinutes + roundTo5(step * i)) % (24 * 60)
            LocalTime.of(minutes / 60, minutes % 60)
        }
    }

    private fun roundTo5(value: Double): Int = ((value / 5.0).roundToInt()) * 5

    /** Ordena os horários a partir do primeiro (o primeiro da lista define o início do "dia" da dose). */
    fun orderFromFirst(times: List<LocalTime>): List<LocalTime> {
        if (times.isEmpty()) return times
        val first = times.first().toSecondOfDay()
        return times.distinct().sortedBy { (it.toSecondOfDay() - first + 86_400) % 86_400 }
    }

    fun intervalLabel(timesPerDay: Int): String {
        if (timesPerDay <= 1) return "1 vez ao dia"
        val minutes = 24 * 60 / timesPerDay
        val h = minutes / 60
        val m = minutes % 60
        return when {
            m == 0 -> "a cada $h horas"
            h == 0 -> "a cada $m min"
            else -> "a cada ${h}h${m.toString().padStart(2, '0')}"
        }
    }

    fun formatTimes(times: List<LocalTime>): String = times.joinToString(",") { it.format(timeFormat) }

    fun parseTimes(value: String): List<LocalTime> =
        value.split(',').mapNotNull { runCatching { LocalTime.parse(it.trim(), timeFormat) }.getOrNull() }

    /**
     * Gera todas as doses do tratamento. Um horário anterior ao primeiro do dia (ex.: 00:00 depois de 18:00)
     * cai no dia seguinte do calendário, mas pertence ao mesmo dia de tratamento.
     * O prazo de cada dose é o horário da próxima; a última ganha um intervalo médio.
     */
    fun planDoses(
        startDate: LocalDate,
        durationDays: Int,
        times: List<LocalTime>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<PlannedDose> {
        val ordered = orderFromFirst(times)
        if (ordered.isEmpty() || durationDays <= 0) return emptyList()
        val first = ordered.first()
        val scheduled = (0 until durationDays).flatMap { day ->
            ordered.map { time ->
                val date = startDate.plusDays(day.toLong() + if (time < first) 1 else 0)
                day to ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
            }
        }.sortedBy { it.second }
        val lastGap = Duration.ofHours(24).toMillis() / ordered.size
        return scheduled.mapIndexed { i, (day, at) ->
            PlannedDose(day, at, scheduled.getOrNull(i + 1)?.second ?: (at + lastGap))
        }
    }

    fun planFor(med: MedicationEntity, zone: ZoneId = ZoneId.systemDefault()): List<PlannedDose> =
        planDoses(LocalDate.ofEpochDay(med.startEpochDay), med.durationDays, parseTimes(med.times), zone)

    /** Instante em que o tratamento termina (prazo da última dose). */
    fun treatmentEnd(med: MedicationEntity, zone: ZoneId = ZoneId.systemDefault()): Long =
        planFor(med, zone).lastOrNull()?.deadlineAt ?: 0L

    fun endDate(med: MedicationEntity): LocalDate =
        LocalDate.ofEpochDay(med.startEpochDay).plusDays((med.durationDays - 1).coerceAtLeast(0).toLong())

    fun isActive(med: MedicationEntity, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val start = LocalDate.ofEpochDay(med.startEpochDay).atStartOfDay(zone).toInstant().toEpochMilli()
        return now >= start && now < treatmentEnd(med, zone)
    }

    /** Dia atual do tratamento, começando em 1 e limitado à duração. */
    fun currentDay(med: MedicationEntity, today: LocalDate): Int {
        val days = today.toEpochDay() - med.startEpochDay + 1
        return days.toInt().coerceIn(0, med.durationDays)
    }

    /** Horários dos reavisos de uma dose: o aviso no horário e os dois seguintes. */
    fun stageTimes(scheduledAt: Long, firstDelayMin: Int, secondDelayMin: Int): List<Long> {
        val s1 = scheduledAt + firstDelayMin * 60_000L
        return listOf(scheduledAt, s1, s1 + secondDelayMin * 60_000L)
    }
}

fun DoseEntity.status(now: Long): DoseStatus = when {
    takenAt != null -> DoseStatus.TAKEN
    now >= deadlineAt -> DoseStatus.MISSED
    now >= scheduledAt -> DoseStatus.DUE
    else -> DoseStatus.SCHEDULED
}

fun DoseEntity.canConfirm(now: Long): Boolean = when (status(now)) {
    DoseStatus.DUE -> true
    DoseStatus.SCHEDULED -> scheduledAt - now <= Schedule.EARLY_CONFIRM_MILLIS
    else -> false
}

fun MedicationEntity.unit(): DoseUnit = DoseUnit.from(doseUnit)

/** "5 ml", "8 gotas", "1 comprimido". */
fun MedicationEntity.doseText(): String {
    val unit = unit()
    val one = doseAmount.trim() == "1"
    return "${doseAmount.trim()} ${if (one) unit.singular else unit.plural}"
}

fun MedicationEntity.timeList(): List<LocalTime> = Schedule.parseTimes(times)
