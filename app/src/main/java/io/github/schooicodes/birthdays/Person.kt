package io.github.schooicodes.birthdays

import java.time.LocalDate
import java.time.MonthDay
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

data class Person(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val month: Int,
    val day: Int,
    /** Null when the birth year isn't known. */
    val year: Int? = null,
    val relation: String = "",
    val phone: String = "",
    val gifts: String = "",
    val notes: String = "",
)

/** The date celebrated in [year]. 29 February falls back to the 28th outside leap years. */
fun Person.birthdayIn(year: Int): LocalDate = MonthDay.of(month, day).atYear(year)

fun Person.nextBirthday(today: LocalDate): LocalDate =
    birthdayIn(today.year).takeIf { it >= today } ?: birthdayIn(today.year + 1)

fun Person.daysUntil(today: LocalDate): Int =
    ChronoUnit.DAYS.between(today, nextBirthday(today)).toInt()

/** Age reached in [year], or null if the birth year is unknown or [year] is before it. */
fun Person.ageIn(year: Int): Int? = this.year?.let { year - it }?.takeIf { it >= 0 }

fun List<Person>.byNextBirthday(today: LocalDate): List<Person> =
    sortedWith(compareBy({ it.daysUntil(today) }, { it.name.lowercase() }))

fun List<Person>.inMonth(month: YearMonth): List<Person> =
    filter { it.month == month.monthValue && (it.year == null || it.year <= month.year) }
        .sortedWith(compareBy({ it.birthdayIn(month.year) }, { it.name.lowercase() }))

fun List<Person>.matching(query: String): List<Person> {
    val q = query.trim()
    return filter { p -> listOf(p.name, p.relation, p.gifts, p.notes).any { it.contains(q, ignoreCase = true) } }
}

fun countdown(days: Int): String = when (days) {
    0 -> "Today"
    1 -> "Tomorrow"
    else -> "In $days days"
}

/** Returns what's wrong with the typed date, or null if it's fine. A blank [year] is allowed. */
fun dateProblem(day: String, month: Int?, year: String, today: LocalDate): String? {
    val d = day.toIntOrNull() ?: return "Enter the day"
    if (month == null) return "Choose the month"
    val y = if (year.isBlank()) null else year.toIntOrNull() ?: return "Enter the year as numbers"
    if (y != null && (y < 1900 || y > today.year)) return "Enter a year from 1900 to ${today.year}, or leave it empty"
    val lastDay = if (y == null) java.time.Month.of(month).maxLength() else YearMonth.of(y, month).lengthOfMonth()
    if (d !in 1..lastDay) {
        return if (month == 2 && d == 29) "$y wasn't a leap year, so it had no 29 February" else "That month has $lastDay days"
    }
    if (y != null && LocalDate.of(y, month, d) > today) return "That date hasn't happened yet"
    return null
}

val Person.isLeapDay get() = month == 2 && day == 29
fun Person.movesIn(year: Int) = isLeapDay && !Year.isLeap(year.toLong())
