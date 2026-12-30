package io.github.schooicodes.birthdays

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

/** Who the widgets talk about: everyone celebrating [today], or else whoever is [next]. */
data class WidgetDay(val today: List<Line>, val next: Line?, val wait: String) {
    data class Line(val name: String, val age: Int?)
}

fun widgetDay(people: List<Person>, today: LocalDate): WidgetDay {
    val sorted = people.byNextBirthday(today)
    fun line(p: Person) = WidgetDay.Line(p.name, p.ageIn(p.nextBirthday(today).year)?.takeIf { it > 0 })
    val celebrating = sorted.filter { it.daysUntil(today) == 0 }.map(::line)
    val next = sorted.firstOrNull()?.takeIf { celebrating.isEmpty() }
    return WidgetDay(celebrating, next?.let(::line), next?.let { countdown(it.daysUntil(today)).lowercase() }.orEmpty())
}

private val Titles = setOf("aunt", "auntie", "uncle", "grandma", "granny", "grandpa", "dr", "dr.", "mr", "mr.", "mrs", "mrs.", "ms", "ms.")

/** What fits a small tile: "Maya" for Maya Okafor, and "Beatriz" for Aunt Beatriz. */
private val WidgetDay.Line.firstName: String
    get() {
        val words = name.trim().split(Regex("\\s+"))
        return if (words.size > 1 && words[0].lowercase() in Titles) words[1] else words[0]
    }

/** The one word that fits a 1x1 lock screen tile, like the "None" on Samsung's calendar tile. */
fun WidgetDay.tinyLabel() = when (today.size) {
    0 -> "None"
    1 -> today[0].firstName
    else -> "${today.size} today"
}

/** The two lines of a 2x1 lock screen tile. */
fun WidgetDay.smallLabels(): Pair<String, String> = when {
    today.size == 1 -> today[0].firstName to (today[0].age?.let { "Turns $it" } ?: "Today")
    today.isNotEmpty() -> "${today.size} today" to today.joinToString { it.firstName }
    next != null -> "None today" to "Next: ${next.firstName}"
    else -> "Birthdays" to "None yet"
}

/** Shared by both widgets: they differ only in how they're laid out. */
abstract class BirthdayWidget : AppWidgetProvider() {
    abstract fun build(context: Context, day: WidgetDay, options: Bundle): RemoteViews

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val day = widgetDay(personStore(context).load(), LocalDate.now())
        for (id in ids) manager.updateAppWidget(id, build(context, day, manager.getAppWidgetOptions(id)))
        scheduleDayChange(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        onUpdate(context, manager, intArrayOf(id))
}

private fun RemoteViews.openAppOnTap(context: Context) = apply {
    val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
}

private fun RemoteViews.showIf(id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

/** The home screen card. */
class HomeWidget : BirthdayWidget() {
    override fun build(context: Context, day: WidgetDay, options: Bundle): RemoteViews {
        // Some home screens never report a size, so assume the usual one.
        fun dp(key: String, usual: Int) = options.getInt(key).takeIf { it > 0 } ?: usual
        val landscape = sized(context, day, dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110))
        val portrait = sized(context, day, dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160), dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160))
        return RemoteViews(landscape, portrait)
    }

    fun sized(context: Context, day: WidgetDay, width: Int, height: Int): RemoteViews {
        val wide = width >= 220
        return (if (day.today.size > 1) list(context, day, wide, height) else single(context, day, wide, height)).openAppOnTap(context)
    }

    private fun single(context: Context, day: WidgetDay, wide: Boolean, height: Int): RemoteViews {
        val person = day.today.firstOrNull()
        val (title, name, detail) = when {
            person != null -> Triple("Birthday today", person.name, person.age?.let { "Turns $it" }.orEmpty())
            day.next != null -> Triple(if (wide) "No birthdays today" else "None today", day.next.name, "Next, ${day.wait}")
            else -> Triple("Birthdays", "No one yet", "Tap to add")
        }
        val short = height < 104
        return RemoteViews(context.packageName, R.layout.widget_home).apply {
            setTextViewText(R.id.widget_title, title)
            // One row high leaves space for two lines, so the detail joins the name.
            setTextViewText(R.id.widget_name, if (short && detail.isNotEmpty()) "$name, ${detail.replaceFirstChar(Char::lowercase)}" else name)
            setTextViewText(R.id.widget_detail, detail)
            setInt(R.id.widget_name, "setMaxLines", if (height >= 150) 2 else 1)
            showIf(R.id.widget_detail, !short && detail.isNotEmpty())
        }
    }

    private fun list(context: Context, day: WidgetDay, wide: Boolean, height: Int): RemoteViews {
        val people = day.today
        val room = ((height - 54) / 26).coerceIn(1, Rows.size)
        val shown = if (people.size <= room) people.size else room - 1
        return RemoteViews(context.packageName, R.layout.widget_home_list).apply {
            setTextViewText(R.id.widget_title, if (wide) "${people.size} birthdays today" else "${people.size} today")
            Rows.forEachIndexed { i, (row, name, age) ->
                showIf(row, i < room && i < people.size)
                val p = people.getOrNull(i)
                val more = i == shown
                val label = when {
                    p == null -> ""
                    more && i == 0 -> people.joinToString { it.name }
                    more -> "${people.size - shown} more"
                    else -> p.name
                }
                setTextViewText(name, label)
                setTextViewText(age, if (more || p?.age == null) "" else if (wide) "Turns ${p.age}" else "${p.age}")
            }
        }
    }

    private companion object {
        val Rows = listOf(
            Triple(R.id.widget_row_1, R.id.widget_name_1, R.id.widget_age_1),
            Triple(R.id.widget_row_2, R.id.widget_name_2, R.id.widget_age_2),
            Triple(R.id.widget_row_3, R.id.widget_name_3, R.id.widget_age_3),
            Triple(R.id.widget_row_4, R.id.widget_name_4, R.id.widget_age_4),
        )
    }
}

/**
 * The lock screen tile, 1x1 or 2x1. It is white on nothing: One UI draws the tile behind it, in the
 * colour and transparency chosen for the lock screen.
 */
class LockWidget : BirthdayWidget() {
    override fun build(context: Context, day: WidgetDay, options: Bundle): RemoteViews = when {
        options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= 100 -> small(context, day)
        // Not every lock screen reports the size. Newer Android versions can pick the version that fits.
        Build.VERSION.SDK_INT >= 31 -> RemoteViews(mapOf(SizeF(36f, 36f) to tiny(context, day), SizeF(100f, 36f) to small(context, day)))
        else -> tiny(context, day)
    }

    fun tiny(context: Context, day: WidgetDay) = RemoteViews(context.packageName, R.layout.widget_lock_tiny).apply {
        setTextViewText(R.id.widget_name, day.tinyLabel())
        openAppOnTap(context)
    }

    fun small(context: Context, day: WidgetDay) = RemoteViews(context.packageName, R.layout.widget_lock_small).apply {
        val (name, detail) = day.smallLabels()
        setTextViewText(R.id.widget_name, name)
        setTextViewText(R.id.widget_detail, detail)
        openAppOnTap(context)
    }
}

private val Widgets = listOf(HomeWidget::class.java, LockWidget::class.java)

/** Redraws every widget that has been placed. */
fun updateWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    for (type in Widgets) {
        val ids = manager.getAppWidgetIds(ComponentName(context, type))
        if (ids.isNotEmpty()) context.sendBroadcast(
            Intent(context, type).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
        )
    }
}

class DayChangeReceiver : BroadcastReceiver() {
    // Updating a widget schedules the next midnight, so this carries on for as long as there is one.
    override fun onReceive(context: Context, intent: Intent) = updateWidgets(context)
}

/** Asks to be called just after midnight, or when the phone next wakes. It never wakes the phone itself. */
private fun scheduleDayChange(context: Context) {
    val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val intent = PendingIntent.getBroadcast(context, 0, Intent(context, DayChangeReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
    context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, midnight + 1_000, 10 * 60_000L, intent)
}
