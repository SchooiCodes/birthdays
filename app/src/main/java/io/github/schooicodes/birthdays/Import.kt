package io.github.schooicodes.birthdays

import android.Manifest
import android.net.Uri
import java.io.IOException
import java.util.UUID
import org.json.JSONException
import android.content.ContentResolver
import android.provider.CalendarContract.Events
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Data
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

enum class Source(val label: String, val permission: String) {
    Contacts("contacts", Manifest.permission.READ_CONTACTS),
    Calendar("calendar", Manifest.permission.READ_CALENDAR),
}

/** [sure] is false for things that only might be birthdays, such as any yearly event. */
data class Found(val person: Person, val sure: Boolean = true)

/** [unreadable] names the contacts whose birthday is stored in a form we can't interpret. */
data class ImportResult(val found: List<Found>, val unreadable: List<String> = emptyList())

/** Reads a file made by [writeBackup]. */
@Throws(IOException::class, JSONException::class)
fun ContentResolver.readBackup(file: Uri): ImportResult {
    val text = openInputStream(file)?.use { it.readBytes().decodeToString() } ?: throw IOException("No file")
    return ImportResult(decodePeople(text).map { Found(it) })
}

@Throws(IOException::class)
fun ContentResolver.writeBackup(file: Uri, people: List<Person>) {
    // "wt" empties a file that's being replaced, so nothing is left over at its end.
    val out = openOutputStream(file, "wt") ?: throw IOException("No file")
    out.use { it.write(encodePeople(people).encodeToByteArray()) }
}

fun ContentResolver.findBirthdays(source: Source, today: LocalDate): ImportResult = when (source) {
    Source.Contacts -> contactBirthdays(today)
    Source.Calendar -> ImportResult(calendarBirthdays())
}

private fun ContentResolver.contactBirthdays(today: LocalDate): ImportResult {
    // A contact can hold several numbers: prefer the default one, then a mobile.
    val phones = mutableMapOf<Long, Pair<Int, String>>()
    query(Phone.CONTENT_URI, arrayOf(Phone.CONTACT_ID, Phone.NUMBER, Phone.TYPE, Phone.IS_SUPER_PRIMARY), null, null, null)?.use { c ->
        while (c.moveToNext()) {
            val number = c.getString(1) ?: continue
            val rank = if (c.getInt(3) != 0) 2 else if (c.getInt(2) == Phone.TYPE_MOBILE) 1 else 0
            if (rank > (phones[c.getLong(0)]?.first ?: -1)) phones[c.getLong(0)] = rank to number
        }
    }
    val found = mutableListOf<Found>()
    val unreadable = mutableListOf<String>()
    query(
        Data.CONTENT_URI, arrayOf(Data.CONTACT_ID, Data.DISPLAY_NAME_PRIMARY, Event.START_DATE),
        "${Data.MIMETYPE} = ? AND ${Event.TYPE} = ?", arrayOf(Event.CONTENT_ITEM_TYPE, "${Event.TYPE_BIRTHDAY}"), null,
    )?.use { c ->
        while (c.moveToNext()) {
            val name = c.getString(1)?.trim().orEmpty().ifEmpty { null } ?: continue
            val date = parseContactDate(c.getString(2).orEmpty(), today)
            if (date == null) unreadable += name
            else found += Found(Person(name = name, month = date.month, day = date.day, year = date.year, phone = phones[c.getLong(0)]?.second.orEmpty()))
        }
    }
    return ImportResult(found.distinctBy { it.person.key }, unreadable.distinct())
}

private fun ContentResolver.calendarBirthdays(): List<Found> {
    val columns = arrayOf(
        Events.TITLE, Events.DTSTART, Events.ALL_DAY, Events.EVENT_TIMEZONE, Events.RRULE,
        Events.CALENDAR_DISPLAY_NAME, Events.OWNER_ACCOUNT,
    )
    val found = mutableListOf<Found>()
    // Rows with an original ID are single changed occurrences of a series that is listed anyway.
    query(Events.CONTENT_URI, columns, "${Events.DELETED} = 0 AND ${Events.ORIGINAL_ID} IS NULL", null, null)?.use { c ->
        while (c.moveToNext()) {
            if (c.isNull(1)) continue
            calendarEvent(
                title = c.getString(0).orEmpty(), start = c.getLong(1), allDay = c.getInt(2) != 0, zone = c.getString(3),
                rule = c.getString(4).orEmpty(), calendar = c.getString(5).orEmpty(), owner = c.getString(6).orEmpty(),
            )?.let { found += it }
        }
    }
    return found.sortedByDescending { it.sure }.distinctBy { it.person.key }
}

/** Two entries with the same key are the same birthday. */
val Person.key get() = "${name.lowercase()}|$month|$day"

data class PartialDate(val year: Int?, val month: Int, val day: Int)

private val ContactDate = Regex("""^(?:(\d{4})-?|--)(\d{2})-?(\d{2})(?:[T ].*)?$""")

/** Contacts store birthdays as text: 1997-01-02, 19970102, --01-02 without a year, or with a time after it. */
fun parseContactDate(text: String, today: LocalDate): PartialDate? {
    val (y, m, d) = ContactDate.find(text.trim())?.destructured ?: return null
    // Some phones write a made-up year, such as 1604, when there isn't one.
    val year = y.toIntOrNull()?.takeIf { it in 1900..today.year }
    return try {
        LocalDate.of(year ?: 2000, m.toInt(), d.toInt())
        PartialDate(year, m.toInt(), d.toInt())
    } catch (_: DateTimeException) {
        null
    }
}

private const val Words = "birthday|b-day|bday|geburtstag|anniversaire|cumpleaños|cumple|compleanno|aniversário|" +
    "verjaardag|födelsedag|fødselsdag|bursdag|syntymäpäivä|urodziny|narozeniny|день рождения|誕生日|生日|생일"
private val BirthdayWord = Regex(Words, RegexOption.IGNORE_CASE)
private val WordFirst = Regex("""^(?:happy\s+)?(?:$Words)[\s:,–-]*(?:(?:of|for|von|van|de|di|da|do)\s+|d['’])?""", RegexOption.IGNORE_CASE)
private val WordLast = Regex("""(?:['’]s?|さんの|の|의|的)?\s*[(–:-]?\s*(?:$Words)\W*$""", RegexOption.IGNORE_CASE)
private val Clutter = Regex("""[\p{So}\p{Sk}\uFE0F\u200D]|\b\d+(?:st|nd|rd|th)\b|\(\d+\)""", RegexOption.IGNORE_CASE)

/** "Maya's 30th birthday 🎂" becomes "Maya". */
fun nameFromTitle(title: String): String {
    fun String.tidy() = replace(Regex("""\s+"""), " ").trim(' ', ':', '-', '–', ',', '!')
    val plain = title.replace(Clutter, "").tidy()
    // Taking out "30th" leaves "Maya's birthday", so the possessive still sits next to the word.
    return plain.replace(WordFirst, "").replace(WordLast, "").tidy().ifEmpty { plain }
}

/**
 * Turns a calendar event into a birthday, or null if nothing suggests it is one. The birth year is left
 * out, because a repeating event starts on whatever date it was created for, not when the person was born.
 */
fun calendarEvent(title: String, start: Long, allDay: Boolean, zone: String?, rule: String, calendar: String, owner: String): Found? {
    val name = nameFromTitle(title).ifEmpty { return null }
    val yearly = "FREQ=YEARLY" in rule && !Regex("INTERVAL=(?!1(;|$))").containsMatchIn(rule)
    val named = BirthdayWord.containsMatchIn(title)
    val birthdayCalendar = BirthdayWord.containsMatchIn(calendar) || owner.startsWith("#contacts@")
    if (!named && !birthdayCalendar && !(yearly && allDay)) return null
    val zoneId = if (allDay) ZoneOffset.UTC else try { ZoneId.of(zone.orEmpty()) } catch (_: DateTimeException) { ZoneId.systemDefault() }
    val date = Instant.ofEpochMilli(start).atZone(zoneId).toLocalDate()
    return Found(Person(name = name, month = date.monthValue, day = date.dayOfMonth), sure = birthdayCalendar || (named && yearly))
}

/** One line on the review screen. [person] is what gets saved, which may complete someone already in the list. */
data class Choice(val person: Person, val note: String?, val sure: Boolean, val ticked: Boolean)

/** Compares what was found with the current list. Anything that would change nothing is left out, and nobody appears twice. */
fun choices(found: List<Found>, people: List<Person>): List<Choice> = found.mapNotNull { (new, sure) ->
    fun String.first() = trim().substringBefore(' ').lowercase()
    val sameDay = people.filter { it.month == new.month && it.day == new.day }
    val match = sameDay.find { it.name.equals(new.name, ignoreCase = true) }
        ?: sameDay.singleOrNull { it.name.first() == new.name.first() && (' ' !in it.name.trim() || ' ' !in new.name) }
    if (match != null) {
        val fuller = match.copy(
            year = match.year ?: new.year, relation = match.relation.ifBlank { new.relation }, phone = match.phone.ifBlank { new.phone },
            gifts = match.gifts.ifBlank { new.gifts }, notes = match.notes.ifBlank { new.notes },
        )
        val gains = listOfNotNull(
            "birth year".takeIf { fuller.year != match.year }, "relationship".takeIf { fuller.relation != match.relation },
            "phone number".takeIf { fuller.phone != match.phone }, "gift ideas".takeIf { fuller.gifts != match.gifts },
            "notes".takeIf { fuller.notes != match.notes },
        )
        return@mapNotNull if (gains.isEmpty()) null
        else Choice(fuller, "Already in your list. Adds the ${gains.inWords()}.", sure = true, ticked = true)
    }
    // Someone from this same backup who has been changed since: never overwrite them.
    val changed = people.find { it.id == new.id }
    if (changed != null) {
        val copy = new.copy(id = UUID.randomUUID().toString())
        return@mapNotNull Choice(copy, "You've since changed this to ${changed.name}, ${changed.birthDate()}.", sure, ticked = false)
    }
    val other = people.find { it.name.equals(new.name, ignoreCase = true) }
    Choice(new, other?.let { "You already have ${it.name} on a different date." }, sure, ticked = sure && other == null)
}.distinctBy { it.person.key }.sortedWith(compareBy({ it.person.month }, { it.person.day }, { it.person.name.lowercase() }))

private fun List<String>.inWords() = if (size < 2) joinToString() else dropLast(1).joinToString() + " and " + last()
