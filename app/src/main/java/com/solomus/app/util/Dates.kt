package com.solomus.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Formatação de datas em português do Brasil. */
object Dates {
    val ptBR: Locale = Locale.forLanguageTag("pt-BR")
    private val longDate = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ptBR)
    private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", ptBR)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBR)
    private val shortMonth = DateTimeFormatter.ofPattern("MMM yy", ptBR)

    fun toLocalDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    fun long(millis: Long): String = longDate.format(toLocalDate(millis))
    fun long(date: LocalDate): String = longDate.format(date)
    fun short(millis: Long): String = shortDate.format(toLocalDate(millis)).replace(".", "")
    fun short(date: LocalDate): String = shortDate.format(date).replace(".", "")
    fun monthYear(millis: Long): String = monthYear.format(toLocalDate(millis))
    fun shortMonth(date: LocalDate): String = shortMonth.format(date).replace(".", "")

    fun weekday(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() }
}
