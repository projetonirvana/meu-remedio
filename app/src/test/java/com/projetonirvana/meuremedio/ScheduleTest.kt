package com.projetonirvana.meuremedio

import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.domain.DoseUnit
import com.projetonirvana.meuremedio.ui.history.TreatmentRow
import com.projetonirvana.meuremedio.ui.history.TreatmentStatus
import com.projetonirvana.meuremedio.domain.DoseStatus
import com.projetonirvana.meuremedio.domain.Schedule
import com.projetonirvana.meuremedio.domain.canConfirm
import com.projetonirvana.meuremedio.domain.status
import com.projetonirvana.meuremedio.ui.history.HistoryFilters
import com.projetonirvana.meuremedio.util.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class ScheduleTest {
    private val utc = ZoneOffset.UTC
    private fun t(s: String) = LocalTime.parse(s)
    private fun at(s: String) = LocalDateTime.parse(s).toInstant(utc).toEpochMilli()

    @Test
    fun `sugere intervalos iguais nas 24 horas`() {
        assertEquals(listOf(t("06:00"), t("12:00"), t("18:00"), t("00:00")), Schedule.suggestTimes(4, t("06:00"), false))
        assertEquals(listOf(t("08:00"), t("16:00"), t("00:00")), Schedule.suggestTimes(3, t("08:00"), false))
        assertEquals(listOf(t("09:30")), Schedule.suggestTimes(1, t("09:30"), false))
    }

    @Test
    fun `evitando a madrugada distribui as doses ate 22h`() {
        assertEquals(listOf(t("08:00"), t("15:00"), t("22:00")), Schedule.suggestTimes(3, t("08:00"), true))
        assertEquals(listOf(t("06:00"), t("22:00")), Schedule.suggestTimes(2, t("06:00"), true))
    }

    @Test
    fun `horario depois da meia noite pertence ao mesmo dia de tratamento`() {
        val doses = Schedule.planDoses(LocalDate.of(2026, 11, 30), 2, listOf(t("08:00"), t("16:00"), t("00:00")), utc)
        assertEquals(6, doses.size)
        assertEquals(at("2026-12-01T00:00"), doses[2].scheduledAt)
        assertEquals(0, doses[2].dayIndex)
        assertEquals(1, doses[3].dayIndex)
        assertEquals(at("2026-12-01T08:00"), doses[3].scheduledAt)
    }

    @Test
    fun `prazo de cada dose e o horario da proxima`() {
        val doses = Schedule.planDoses(LocalDate.of(2026, 12, 3), 1, listOf(t("06:00"), t("18:00")), utc)
        assertEquals(doses[1].scheduledAt, doses[0].deadlineAt)
        assertEquals(doses[1].scheduledAt + 12 * 3_600_000L, doses[1].deadlineAt)
    }

    @Test
    fun `reavisos com 3 e depois 5 minutos`() {
        val s = at("2026-12-03T14:00")
        assertEquals(listOf(s, at("2026-12-03T14:03"), at("2026-12-03T14:08")), Schedule.stageTimes(s, 3, 5))
    }

    @Test
    fun `status da dose`() {
        val d = DoseEntity(id = 1, medicationId = 1, dayIndex = 0, scheduledAt = at("2026-12-03T14:00"), deadlineAt = at("2026-12-03T22:00"))
        assertEquals(DoseStatus.SCHEDULED, d.status(at("2026-12-03T12:00")))
        assertFalse(d.canConfirm(at("2026-12-03T12:00")))
        assertTrue(d.canConfirm(at("2026-12-03T13:35")))
        assertEquals(DoseStatus.DUE, d.status(at("2026-12-03T14:08")))
        assertEquals(DoseStatus.MISSED, d.status(at("2026-12-03T22:00")))
        assertEquals(DoseStatus.TAKEN, d.copy(takenAt = at("2026-12-03T14:04")).status(at("2026-12-04T00:00")))
    }

    @Test
    fun `ordena horarios personalizados a partir do primeiro`() {
        assertEquals(listOf(t("20:00"), t("02:00"), t("08:00")), Schedule.orderFromFirst(listOf(t("20:00"), t("08:00"), t("02:00"))))
    }

    @Test
    fun `idade e intervalo em texto`() {
        val birth = LocalDate.of(2020, 3, 12)
        assertEquals("6 anos", Fmt.age(birth, LocalDate.of(2026, 12, 3)))
        assertEquals("3 anos e 4 meses", Fmt.age(LocalDate.of(2023, 7, 21), LocalDate.of(2026, 12, 3), withMonths = true))
        assertEquals("8 meses", Fmt.age(LocalDate.of(2026, 3, 20), LocalDate.of(2026, 12, 3)))
        assertEquals("a cada 8 horas", Schedule.intervalLabel(3))
        assertEquals("a cada 6 horas", Schedule.intervalLabel(4))
    }

    private fun row(name: String, start: String, days: Int, age: Int, unit: DoseUnit, perDay: Int) = TreatmentRow(
        med = MedicationEntity(
            id = 1, personId = 1, name = name, doseAmount = "5", doseUnit = unit.name, timesPerDay = perDay,
            durationDays = days, startEpochDay = LocalDate.parse(start).toEpochDay(), times = "08:00",
        ),
        start = LocalDate.parse(start),
        end = LocalDate.parse(start).plusDays(days - 1L),
        ageAtStart = age, ageText = "$age anos", dose = "", status = TreatmentStatus.COMPLETE, missed = 0,
    )

    @Test
    fun `filtros do historico`() {
        val amox = row("Amoxicilina 250 mg/5 ml", "2026-11-30", 7, 6, DoseUnit.ML, 3)
        val para = row("Paracetamol 200 mg/ml", "2025-08-10", 4, 5, DoseUnit.GOTAS, 4)

        val period = HistoryFilters(from = LocalDate.of(2026, 12, 5), to = LocalDate.of(2026, 12, 31))
        assertTrue("tratamento que cruza o início do período entra", period.matches(amox))
        assertFalse(period.matches(para))
        assertEquals(1, period.activeCount)

        assertTrue(HistoryFilters(names = setOf("Amoxicilina")).matches(amox))
        assertFalse(HistoryFilters(names = setOf("Amoxicilina")).matches(para))
        assertTrue(HistoryFilters(ageMin = 4, ageMax = 5).matches(para))
        assertFalse(HistoryFilters(ageMin = 4, ageMax = 5).matches(amox))
        assertTrue(HistoryFilters(units = setOf(DoseUnit.GOTAS), frequencies = setOf(4)).matches(para))
        assertFalse(HistoryFilters(frequencies = setOf(1, 2)).matches(amox))
        assertTrue(HistoryFilters(query = "paraceta").matches(para))
    }
}
