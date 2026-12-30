package io.github.schooicodes.birthdays

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import java.time.LocalDate
import java.time.MonthDay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Keeps everyone in one small JSON file, replaced atomically so a crash can't leave half a file. */
class PersonStore(private val file: File) {

    fun load(): List<Person> {
        val atomic = AtomicFile(file)
        val text = try {
            atomic.readFully().decodeToString()
        } catch (_: IOException) {
            return emptyList() // first run
        }
        return try {
            decodePeople(text)
        } catch (_: JSONException) {
            // Set the unreadable file aside, so the next save doesn't destroy it.
            file.copyTo(File(file.path + ".unreadable"), overwrite = true)
            emptyList()
        }
    }

    @Throws(IOException::class)
    fun save(people: List<Person>) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(encodePeople(people).encodeToByteArray())
            atomic.finishWrite(out)
        } catch (e: IOException) {
            atomic.failWrite(out)
            throw e
        }
    }
}

fun encodePeople(people: List<Person>): String = JSONArray(people.map { it.toJson() }).toString()

@Throws(JSONException::class)
fun decodePeople(text: String): List<Person> {
    val array = JSONArray(text)
    return List(array.length()) { array.getJSONObject(it).toPerson() }
}

private fun Person.toJson() = JSONObject()
    .put("id", id).put("name", name).put("month", month).put("day", day).putOpt("year", year)
    .put("relation", relation).put("phone", phone).put("gifts", gifts).put("notes", notes)

private fun JSONObject.toPerson() = Person(
    id = getString("id"),
    name = getString("name"),
    month = getInt("month"),
    day = getInt("day"),
    year = if (has("year")) getInt("year") else null,
    relation = optString("relation"),
    phone = optString("phone"),
    gifts = optString("gifts"),
    notes = optString("notes"),
).also { if (it.name.isBlank() || !it.hasRealDate()) throw JSONException("Not a birthday") }

private fun Person.hasRealDate() = try {
    if (year == null) MonthDay.of(month, day) else LocalDate.of(year, month, day)
    true
} catch (_: DateTimeException) {
    false
}
