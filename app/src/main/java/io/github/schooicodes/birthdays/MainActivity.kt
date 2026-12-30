package io.github.schooicodes.birthdays

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PeopleModel(private val store: PersonStore, private val onChange: () -> Unit = {}) : ViewModel() {
    var people by mutableStateOf(store.load())
        private set

    /** Adds the person, or replaces the one with the same id. Returns false if it couldn't be written. */
    fun save(person: Person) = commit(people.filter { it.id != person.id } + person)
    fun delete(person: Person) = commit(people.filter { it.id != person.id })

    /** Adds everyone given, replacing those already here under the same id. */
    fun saveAll(changed: List<Person>) = commit(people.without(changed) + changed)
    /** Takes back a [saveAll], given how the list was [before] it. Anything edited since is kept. */
    fun undoSaveAll(changed: List<Person>, before: List<Person>): Boolean {
        val untouched = changed.filter { it in people }
        val ids = untouched.map { it.id }.toSet()
        return commit(people.without(untouched) + before.filter { it.id in ids })
    }
    private fun List<Person>.without(others: List<Person>): List<Person> {
        val ids = others.map { it.id }.toSet()
        return filter { it.id !in ids }
    }

    private fun commit(next: List<Person>): Boolean = try {
        store.save(next)
        people = next
        onChange()
        true
    } catch (_: IOException) {
        false
    }
}

class MainActivity : ComponentActivity() {
    private val model: PeopleModel by viewModels {
        viewModelFactory { initializer { PeopleModel(personStore(applicationContext)) { updateWidgets(applicationContext) } } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Coming back to the app on a later day must move the countdowns.
            var today by remember { mutableStateOf(LocalDate.now()) }
            LifecycleResumeEffect(Unit) {
                today = LocalDate.now()
                onPauseOrDispose { }
            }
            BirthdaysTheme { App(model, today) }
        }
    }
}

fun personStore(context: Context) = PersonStore(File(context.filesDir, "people.json"))

private const val NotSaved = "Couldn't save. Your phone may be out of storage."

@Composable
fun App(model: PeopleModel, today: LocalDate) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf(false) }
    // A date picked in the calendar, as month * 100 + day, to start the form with.
    var presetDate by rememberSaveable { mutableStateOf<Int?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saved = rememberSaveableStateHolder()
    val people = model.people
    val open = people.find { it.id == openId }
    val browsing = !editing && !importing && open == null
    fun say(message: String) { scope.launch { snackbar.showSnackbar(message) } }
    // A message from the last screen would cover this one's button.
    LaunchedEffect(editing, importing) { if (editing || importing) snackbar.currentSnackbarData?.dismiss() }

    val resolver = LocalContext.current.contentResolver
    val saveBackup = rememberLauncherForActivityResult(CreateDocument("application/json")) { file ->
        if (file != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    resolver.writeBackup(file, model.people)
                    true
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            snackbar.showSnackbar(if (saved) "Backup saved" else "Couldn't save the backup")
        }
    }
    fun add(date: Int? = null) { openId = null; presetDate = date; editing = true }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (browsing) NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Person, null) }, label = { Text("People") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.DateRange, null) }, label = { Text("Calendar") })
            }
        },
        floatingActionButton = {
            if (browsing && people.isNotEmpty()) ExtendedFloatingActionButton(
                onClick = { add() },
                icon = { Icon(Icons.Default.Add, "Add birthday") },
                text = { Text("Add birthday") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            importing -> ImportScreen(
                people, today, modifier,
                onClose = { importing = false },
                onImport = { chosen ->
                    val before = people
                    if (model.saveAll(chosen)) {
                        importing = false
                        tab = 0
                        scope.launch {
                            val message = if (chosen.size == 1) "1 birthday imported" else "${chosen.size} birthdays imported"
                            val result = snackbar.showSnackbar(message, "Undo", duration = SnackbarDuration.Long)
                            if (result == SnackbarResult.ActionPerformed && !model.undoSaveAll(chosen, before)) snackbar.showSnackbar(NotSaved)
                        }
                    } else say(NotSaved)
                },
            )
            editing -> EditScreen(
                person = open, presetDate = presetDate, today = today, modifier = modifier,
                onClose = { editing = false },
                onSave = {
                    if (model.save(it)) { editing = false; openId = it.id } else say(NotSaved)
                },
            )
            open != null -> {
                BackHandler { openId = null }
                DetailScreen(
                    open, today, modifier,
                    onBack = { openId = null },
                    onEdit = { editing = true },
                    onDelete = {
                        if (model.delete(open)) {
                            openId = null
                            scope.launch {
                                val result = snackbar.showSnackbar("${open.name} deleted", "Undo", duration = SnackbarDuration.Long)
                                if (result == SnackbarResult.ActionPerformed && !model.save(open)) snackbar.showSnackbar(NotSaved)
                            }
                        } else say(NotSaved)
                    },
                )
            }
            else -> saved.SaveableStateProvider(tab) {
                if (tab == 0) PeopleScreen(people, today, modifier, onOpen = { openId = it.id }, onAdd = { add() }, onImport = { importing = true }, onBackup = {
                    try {
                        saveBackup.launch("birthdays-backup-${LocalDate.now()}.json")
                    } catch (_: ActivityNotFoundException) {
                        say("No app on this phone can save files")
                    }
                })
                else {
                    BackHandler { tab = 0 }
                    CalendarScreen(people, today, modifier, onOpen = { openId = it.id }, onAdd = { add(it) })
                }
            }
        }
    }
}

/** Room for the floating button at the end of a list. */
val ListEndSpace = 96.dp
