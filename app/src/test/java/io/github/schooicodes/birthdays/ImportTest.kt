package io.github.schooicodes.birthdays

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportTest {
    private val today = LocalDate.of(2026, 12, 29)

    @Test fun `reads the ways contacts store dates`() {
        val full = PartialDate(1997, 1, 2)
        for (text in listOf("1997-01-02", "19970102", "1997-01-02T00:00:00.000Z", " 1997-01-02 ")) assertEquals(text, full, parseContactDate(text, today))
        for (text in listOf("--01-02", "--0102", "1604-01-02")) assertEquals(text, PartialDate(null, 1, 2), parseContactDate(text, today))
        assertEquals(PartialDate(null, 2, 29), parseContactDate("--02-29", today))
        for (text in listOf("", "2 Jan 1997", "1997-13-02", "2001-02-29")) assertNull(text, parseContactDate(text, today))
    }

    @Test fun `finds the name in an event title`() {
        val titles = mapOf(
            "Maya's birthday" to "Maya", "Maya Okafor’s 30th Birthday 🎂" to "Maya Okafor", "James' birthday" to "James",
            "Birthday: Tom" to "Tom", "Happy birthday Tom!" to "Tom", "Tom (birthday)" to "Tom", "Tom - bday" to "Tom",
            "Geburtstag von Anna" to "Anna", "Cumpleaños de Ana" to "Ana", "Anniversaire d'Élodie" to "Élodie",
            "花子さんの誕生日" to "花子", "Mum" to "Mum", "Birthday" to "Birthday", "🎂" to "",
        )
        titles.forEach { (title, name) -> assertEquals(title, name, nameFromTitle(title)) }
    }

    private fun event(title: String, rule: String = "", calendar: String = "Personal", allDay: Boolean = true, owner: String = "", zone: String = "UTC", hour: Int = 0) =
        calendarEvent(title, LocalDate.of(2024, 1, 2).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), allDay, zone, rule, calendar, owner)

    @Test fun `tells birthdays from other events`() {
        val sure = event("Maya's birthday", "FREQ=YEARLY")!!
        assertTrue(sure.sure)
        assertEquals(listOf("Maya", 1, 2, null), sure.person.run { listOf(name, month, day, year) })
        assertTrue(event("Maya", calendar = "Birthdays")!!.sure)
        assertTrue(event("Maya", owner = "#contacts@group.v.calendar.google.com")!!.sure)
        assertFalse(event("Mum", "FREQ=YEARLY;INTERVAL=1")!!.sure)
        assertFalse(event("Buy Tom a birthday gift")!!.sure)
        assertNull(event("Dentist"))
        assertNull(event("Boiler service", "FREQ=YEARLY;INTERVAL=2"))
        assertNull(event("Renew passport", "FREQ=YEARLY", allDay = false))
        // Late evening in UTC is already the next day in Tokyo.
        assertEquals(3, event("Hana's birthday", allDay = false, zone = "Asia/Tokyo", hour = 20)!!.person.day)
    }

    @Test fun `skips known people, fills gaps, and flags clashes`() {
        val people = listOf(
            Person("a", "Maya Okafor", 1, 2, 1997, phone = "1"),
            Person("b", "Tom", 1, 14),
            Person("c", "Leo", 1, 23),
        )
        fun one(p: Person) = choices(listOf(Found(p)), people).singleOrNull()
        assertNull(one(Person(name = "maya okafor", month = 1, day = 2)))
        assertNull(one(Person(name = "Maya", month = 1, day = 2)))
        val tom = one(Person(name = "Tom Lindqvist", month = 1, day = 14, year = 1961, phone = "555"))!!
        assertEquals(people[1].copy(year = 1961, phone = "555"), tom.person)
        val twice = listOf("Tom", "Tom Lindqvist").map { Found(Person(name = it, month = 1, day = 14, year = 1961)) }
        assertEquals(1, choices(twice, people).size)
        assertFalse(one(Person(name = "Leo", month = 3, day = 1))!!.ticked)
        // Same first name and day, different surname: someone else.
        assertTrue(one(Person(name = "Maya Smith", month = 1, day = 2))!!.let { it.ticked && it.note == null })
    }
}
