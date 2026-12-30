package io.github.schooicodes.birthdays

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PersonTest {
    private val today = LocalDate.of(2026, 12, 29)
    private fun person(month: Int, day: Int, year: Int? = null, name: String = "A") = Person(name = name, month = month, day = day, year = year)

    @Test fun `birthday today counts as zero days`() {
        assertEquals(0, person(12, 29).daysUntil(today))
        assertEquals("Today", countdown(0))
    }

    @Test fun `birthday yesterday rolls to next year`() {
        assertEquals(LocalDate.of(2027, 12, 28), person(12, 28).nextBirthday(today))
        assertEquals(364, person(12, 28).daysUntil(today))
    }

    @Test fun `countdown and age cross the new year`() {
        val p = person(1, 2, 1997)
        assertEquals(4, p.daysUntil(today))
        assertEquals(30, p.ageIn(p.nextBirthday(today).year))
    }

    @Test fun `leap day falls on the 28th outside leap years`() {
        val p = person(2, 29, 2000)
        assertEquals(LocalDate.of(2027, 2, 28), p.nextBirthday(today))
        assertEquals(LocalDate.of(2028, 2, 29), p.nextBirthday(LocalDate.of(2027, 3, 1)))
        assertEquals(LocalDate.of(2028, 2, 29), p.nextBirthday(LocalDate.of(2028, 2, 28)))
    }

    @Test fun `sorted by who is next`() {
        val list = listOf(person(12, 28, name = "Last"), person(1, 5, name = "Second"), person(12, 30, name = "First"))
        assertEquals(listOf("First", "Second", "Last"), list.byNextBirthday(today).map { it.name })
    }

    @Test fun `calendar leaves out years before birth`() {
        val list = listOf(person(3, 9, 2020), person(3, 2, name = "B"))
        assertEquals(1, list.inMonth(YearMonth.of(2019, 3)).size)
        assertEquals(listOf("B", "A"), list.inMonth(YearMonth.of(2020, 3)).map { it.name })
        assertNull(person(3, 9, 2020).ageIn(2019))
    }

    @Test fun `form rejects impossible dates`() {
        assertNull(dateProblem("29", 2, "", today))
        assertNull(dateProblem("29", 2, "2000", today))
        assertNull(dateProblem("29", 12, "2026", today))
        assertNotNull(dateProblem("29", 2, "2001", today))
        assertNotNull(dateProblem("31", 4, "", today))
        assertNotNull(dateProblem("0", 4, "", today))
        assertNotNull(dateProblem("", 4, "", today))
        assertNotNull(dateProblem("3", null, "", today))
        assertNotNull(dateProblem("30", 12, "2026", today))
        assertNotNull(dateProblem("3", 4, "97", today))
    }

    @Test fun `widgets name today's people, or who is next`() {
        val a = person(12, 29, 1996, "Ana Diaz"); val b = person(12, 29, name = "Ben"); val c = person(1, 2, name = "Cy")
        fun day(vararg p: Person) = widgetDay(p.toList(), today)
        assertEquals(WidgetDay(listOf(WidgetDay.Line("Ana Diaz", 30)), null, ""), day(c, a))
        assertEquals(WidgetDay(emptyList(), WidgetDay.Line("Cy", null), "in 4 days"), day(c))
        assertEquals(listOf("Ana", "Ben", "2 today", "None", "None"), listOf(day(a), day(b), day(a, b), day(c), day()).map { it.tinyLabel() })
        assertEquals("Ana" to "Turns 30", day(a, c).smallLabels())
        assertEquals("Rose", day(person(12, 29, name = "Grandma Rose")).tinyLabel())
        assertEquals("Ben" to "Today", day(b).smallLabels())
        assertEquals("2 today" to "Ana, Ben", day(b, a).smallLabels())
        assertEquals("None today" to "Next: Cy", day(c).smallLabels())
        assertEquals("Birthdays" to "None yet", day().smallLabels())
    }
}
