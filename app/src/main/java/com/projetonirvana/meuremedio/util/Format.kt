package com.projetonirvana.meuremedio.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    val ptBR: Locale = Locale.forLanguageTag("pt-BR")
    val date: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBR)
    val dateShortYear: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yy", ptBR)
    val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", ptBR)
    val time: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", ptBR)
    private val longDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR)

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun dateTime(millis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone())
    fun localDate(millis: Long): LocalDate = dateTime(millis).toLocalDate()
    fun time(millis: Long): String = dateTime(millis).format(time)

    fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone()).toInstant().toEpochMilli()

    /** "Quinta, 3 de dezembro" */
    fun longDay(date: LocalDate): String =
        date.format(longDay).replaceFirstChar { it.titlecase(ptBR) }.replace("-feira", "")

    /** "6 anos", "3 anos e 4 meses", "8 meses", "12 dias" na data [at]. */
    fun age(birth: LocalDate, at: LocalDate = LocalDate.now(), withMonths: Boolean = false): String {
        if (at.isBefore(birth)) return "—"
        val p = Period.between(birth, at)
        val years = p.years
        val months = p.months
        return when {
            years == 0 && months == 0 -> plural(p.days, "dia", "dias")
            years == 0 -> plural(months, "mês", "meses")
            withMonths && years < 6 && months > 0 -> "${plural(years, "ano", "anos")} e ${plural(months, "mês", "meses")}"
            else -> plural(years, "ano", "anos")
        }
    }

    fun ageYears(birth: LocalDate, at: LocalDate): Int =
        if (at.isBefore(birth)) 0 else Period.between(birth, at).years

    fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

    /** "em 25 min", "em 2h10", "agora" */
    fun relative(target: Long, now: Long): String {
        val minutes = ((target - now) / 60_000L).toInt()
        return when {
            minutes <= 0 -> "agora"
            minutes < 60 -> "em $minutes min"
            minutes % 60 == 0 -> "em ${minutes / 60}h"
            else -> "em ${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}"
        }
    }

    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "HOJE · ${date.format(dayMonth)}"
        today.minusDays(1) -> "ONTEM · ${date.format(dayMonth)}"
        today.plusDays(1) -> "AMANHÃ · ${date.format(dayMonth)}"
        else -> date.format(this.date)
    }
}
