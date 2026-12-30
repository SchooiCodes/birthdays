package io.github.schooicodes.birthdays

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import android.util.SizeF
import android.view.View
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.ui.test.onAllNodesWithText
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.activity.ComponentActivity
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Drives the real app on the JVM, and takes the pictures in app/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rGB-w411dp-h891dp-420dpi")
class AppTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()
    private val file by lazy { File(folder.root, "people.json") }
    private val today = LocalDate.of(2026, 12, 29)

    // Made-up people, for the pictures.
    private val sample = listOf(
        Person("a", "Maya Okafor", 1, 2, 1997, "Friend", "555 0134", "Pottery class voucher\nThat blue enamel teapot", "Allergic to hazelnuts. Prefers a quiet dinner."),
        Person("b", "Tom Lindqvist", 1, 14, 1961, "Family"),
        Person("c", "Priya Nair", 1, 14, null, "Work"),
        Person("d", "Leo", 1, 23, 2020, "Family"),
        Person("e", "Grandma Rose", 2, 29, 1940, "Family"),
        Person("f", "Daniel Costa", 3, 8, 1988, "Partner"),
        Person("g", "Hana Sato", 6, 17, 1995, "Friend"),
        Person("h", "Aunt Beatriz", 12, 3, 1970, "Family"),
    )

    @Before fun locale() = Locale.setDefault(Locale.UK)

    private fun start(people: List<Person>, on: LocalDate = today): PeopleModel {
        val store = PersonStore(file).apply { save(people) }
        val model = PeopleModel(store)
        compose.setContent { BirthdaysTheme { App(model, on) } }
        return model
    }
    private fun shot(name: String) = compose.onRoot().captureRoboImage("screenshots/$name.png")
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun tapIcon(label: String) = compose.onNodeWithContentDescription(label).performClick()
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    @Test fun `add the first birthday, and it survives a restart`() {
        val model = start(emptyList())
        shot("1-welcome")
        tap("Add a birthday")
        tap("Save")
        compose.onNodeWithText("Enter a name").assertIsDisplayed()
        compose.onNodeWithText("Enter the day").assertIsDisplayed()
        shot("2-errors")
        field("Name").performTextInput("Maya Okafor")
        field("Day").performTextInput("2")
        compose.onNodeWithText("Month").performClick()
        tap("January")
        field("Year").performTextInput("1997")
        tap("Friend")
        field("Gift ideas").performScrollTo().performTextInput("Teapot")
        shot("3-add")
        tap("Save")
        compose.onNodeWithText("Turns 30 in 4 days").assertIsDisplayed()
        val p = PersonStore(file).load().single()
        assertEquals(model.people.single(), p)
        assertEquals(listOf("Maya Okafor", 1, 2, 1997, "Friend", "Teapot"), listOf(p.name, p.month, p.day, p.year, p.relation, p.gifts))
    }

    @Test fun `browse, search, edit, delete and undo`() {
        val model = start(sample)
        shot("4-people")
        tapIcon("Search people")
        compose.onNode(hasSetTextAction()).performTextInput("teapot")
        compose.onNodeWithText("Tom Lindqvist").assertDoesNotExist()
        tap("Maya Okafor")
        shot("5-detail")
        tapIcon("Edit")
        field("Name").performTextReplacement("Maya O.")
        tapIcon("Close")
        compose.onNodeWithText("Discard your changes?").assertIsDisplayed()
        tap("Keep editing")
        tap("Save")
        assertEquals(sample.size, model.people.size)
        compose.onNodeWithText("Maya O.").assertIsDisplayed()
        tapIcon("Delete")
        compose.waitForIdle()
        assertTrue(model.people.none { it.id == "a" })
        tap("Undo")
        compose.waitForIdle()
        assertTrue(PersonStore(file).load().any { it.name == "Maya O." })
    }

    @Test fun `calendar shows birthdays and adds on a chosen day`() {
        start(sample)
        tap("Calendar")
        tapIcon("Next month")
        compose.waitForIdle()
        compose.onNodeWithText("January 2027").assertIsDisplayed()
        compose.onNodeWithText("4 birthdays").assertIsDisplayed()
        shot("6-calendar")
        tapIcon("Thursday 14 January, birthday: Priya Nair, Tom Lindqvist")
        compose.onNodeWithText("Leo").assertDoesNotExist()
        shot("7-calendar-day")
        tapIcon("Wednesday 20 January")
        tap("Add a birthday on this day")
        compose.onNodeWithText("20").assertIsDisplayed()
        compose.onNodeWithText("January").assertIsDisplayed()
    }

    @Test fun `birthday today`() {
        start(sample, LocalDate.of(2027, 1, 2))
        compose.onNodeWithText("Turns 30 today").assertIsDisplayed()
        shot("8-today")
    }

    @Test fun `shared birthday`() {
        start(sample, LocalDate.of(2027, 1, 10))
        compose.onNodeWithText("Priya Nair and Tom Lindqvist").assertIsDisplayed()
        shot("9-shared")
    }

    /** Stands in for the phone's contacts or calendar app. */
    class FakeProvider : ContentProvider() {
        override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?) = MatrixCursor(columns!!).apply {
            fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay() * 86_400_000
            when {
                "phones" in uri.path!! -> {
                    addRow(arrayOf<Any?>(1, "555 0100", 1, 0)); addRow(arrayOf<Any?>(1, "555 0134", 2, 0))
                }
                "events" in uri.path!! -> {
                    addRow(arrayOf<Any?>("Hana's birthday", day(2022, 6, 17), 1, "UTC", "FREQ=YEARLY", "Personal", "me"))
                    addRow(arrayOf<Any?>("Omar", day(2026, 5, 9), 1, "UTC", null, "Birthdays", "me"))
                    addRow(arrayOf<Any?>("Omar", day(2027, 5, 9), 1, "UTC", null, "Birthdays", "me"))
                    addRow(arrayOf<Any?>("Wedding anniversary", day(2015, 8, 1), 1, "UTC", "FREQ=YEARLY", "Personal", "me"))
                    addRow(arrayOf<Any?>("Dentist", day(2027, 1, 5), 1, "UTC", null, "Personal", "me"))
                }
                else -> {
                    addRow(arrayOf<Any?>(1, "Maya Okafor", "1997-01-02")); addRow(arrayOf<Any?>(2, "Ines Moreau", "--04-11"))
                    addRow(arrayOf<Any?>(3, "Tom Lindqvist", "1961-01-14")); addRow(arrayOf<Any?>(4, "Sam Reed", "sometime in May"))
                }
            }
        }
        override fun onCreate() = true
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
    }

    private fun allow(permission: String, authority: String) {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(permission)
        Robolectric.buildContentProvider(FakeProvider::class.java).create(authority)
    }
    private fun waitFor(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun openImport() { tapIcon("More"); tap("Import birthdays") }

    @Test fun `save a backup, and bring everything back from it`() {
        val backup = File(folder.root, "backup.json").apply { writeText("x".repeat(9_000)) }
        fun answerWith(file: File) {
            val shadow = shadowOf(compose.activity)
            shadow.receiveResult(shadow.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        }
        val model = start(sample)
        tapIcon("More")
        tap("Save a backup")
        compose.waitForIdle()
        answerWith(backup)
        waitFor("Backup saved")
        assertEquals(sample, decodePeople(backup.readText()))

        compose.runOnUiThread { sample.drop(1).forEach { model.delete(it) }; model.save(sample[0].copy(gifts = "", name = "Maya O.")) }
        openImport()
        tap("Backup file")
        compose.waitForIdle()
        answerWith(backup)
        waitFor("Add 7 birthdays")
        shot("14-import-backup")
        tap("Add 7 birthdays")
        compose.waitForIdle()
        assertEquals(sample.drop(1).toSet(), model.people.filter { it.id != "a" }.toSet())
        assertEquals("Maya O.", model.people.single { it.id == "a" }.name)

        openImport()
        tap("Backup file")
        compose.waitForIdle()
        answerWith(File(folder.root, "other.json").apply { writeText("""[{"id":"x","name":"X","month":13,"day":1}]""") })
        waitFor("Couldn't read your backup.")
    }

    @Test fun `import from contacts, and undo`() {
        allow(Manifest.permission.READ_CONTACTS, ContactsContract.AUTHORITY)
        val model = start(listOf(sample[1]))
        openImport()
        shot("10-import")
        tap("Contacts")
        waitFor("Add 2 birthdays")
        compose.onNodeWithText("1 birthday is already in your list.").assertIsDisplayed()
        compose.onNodeWithText("Couldn't read the date for Sam Reed. Add them yourself.").assertIsDisplayed()
        shot("11-import-contacts")
        tap("Add 2 birthdays")
        compose.waitForIdle()
        assertEquals(setOf("Tom Lindqvist", "Maya Okafor", "Ines Moreau"), PersonStore(file).load().map { it.name }.toSet())
        assertEquals("555 0134", model.people.single { it.name == "Maya Okafor" }.phone)
        tap("Undo")
        compose.waitForIdle()
        assertEquals(listOf(sample[1]), PersonStore(file).load())
    }

    @Test fun `import from calendar`() {
        allow(Manifest.permission.READ_CALENDAR, CalendarContract.AUTHORITY)
        val model = start(emptyList())
        tap("Import birthdays")
        tap("Calendar")
        waitFor("Add 2 birthdays")
        compose.onNodeWithText("Dentist").assertDoesNotExist()
        shot("12-import-calendar")
        tap("Omar")
        tap("Add 1 birthday")
        compose.waitForIdle()
        assertEquals(listOf("Hana"), model.people.map { it.name })
    }

    @Test fun `import without permission explains itself`() {
        start(sample)
        openImport()
        tap("Contacts")
        compose.onNodeWithText("Birthdays can't see your contacts").assertIsDisplayed()
        shot("13-import-no-access")
    }

    @Test @Config(qualifiers = "+night") fun `dark theme`() {
        start(sample)
        shot("dark-1-people")
        tap("Calendar")
        tapIcon("Next month")
        compose.waitForIdle()
        shot("dark-2-calendar")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f) fun `small phone with large text`() {
        start(sample)
        shot("small-1-people")
        tap("Calendar")
        tapIcon("Next month")
        compose.waitForIdle()
        shot("small-2-calendar")
        tapIcon("Add birthday")
        shot("small-3-add")
    }

    private fun widget(name: String, width: Int, height: Int, make: (Context) -> RemoteViews) {
        val context = compose.activity
        val px = context.resources.displayMetrics.density
        val view = make(context).apply(context, FrameLayout(context))
        view.measure(makeMeasureSpec((width * px).toInt(), EXACTLY), makeMeasureSpec((height * px).toInt(), EXACTLY))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        File("screenshots/widget-$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun home(name: String, day: WidgetDay, width: Int, height: Int) = widget("home-$name", width, height) { HomeWidget().sized(it, day, width, height) }

    private val birthday by lazy { widgetDay(sample, LocalDate.of(2027, 1, 2)) }
    private val nobody by lazy { widgetDay(sample, today) }
    private val two by lazy { widgetDay(sample, LocalDate.of(2027, 1, 14)) }

    @Test fun `widgets draw at every size`() {
        val eight = widgetDay(sample.map { it.copy(month = 1, day = 2) }, LocalDate.of(2027, 1, 2))
        for ((name, day) in listOf("one" to birthday, "none" to nobody, "two" to two, "eight" to eight, "empty" to widgetDay(emptyList(), today))) {
            home("$name-2x2", day, 160, 160)
            home("$name-4x2", day, 340, 160)
            home("$name-4x1", day, 340, 76)
            widget("lock-$name-1x1", 57, 57) { LockWidget().tiny(it, day) }
            widget("lock-$name-2x1", 128, 57) { LockWidget().small(it, day) }
        }
    }

    @Test fun `lock tile fits itself to the space it is given`() {
        val context = compose.activity
        val views = LockWidget().build(context, birthday, Bundle())
        // How Android's own widget view asks for the version that fits. It isn't public.
        val apply = RemoteViews::class.java.declaredMethods.first { m -> m.name == "apply" && m.parameterCount == 4 && m.parameterTypes[3] == SizeF::class.java }
        fun textAt(width: Int): List<String> {
            val view = apply.apply { isAccessible = true }.invoke(views, context, FrameLayout(context), null, SizeF(width.toFloat(), 57f)) as View
            return listOf(R.id.widget_name, R.id.widget_detail).mapNotNull { view.findViewById<TextView>(it)?.text?.toString() }
        }
        assertEquals(listOf("Maya"), textAt(57))
        assertEquals(listOf("Maya", "Turns 30"), textAt(128))
    }

    @Test @Config(qualifiers = "+night") fun `widgets in the dark`() {
        home("dark-one-2x2", birthday, 160, 160)
        home("dark-none-4x2", nobody, 340, 160)
        home("dark-two-4x2", two, 340, 160)
    }

    @Test fun `unreadable file is set aside, not destroyed`() {
        file.writeText("not json")
        assertTrue(PersonStore(file).load().isEmpty())
        assertEquals("not json", File(file.path + ".unreadable").readText())
    }
}
