package io.github.schooicodes.birthdays

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException

private fun Context.allows(source: Source) = checkSelfPermission(source.permission) == PackageManager.PERMISSION_GRANTED

@Composable
fun ImportScreen(
    people: List<Person>, today: LocalDate, modifier: Modifier = Modifier,
    onClose: () -> Unit, onImport: (List<Person>) -> Unit,
) {
    val context = LocalContext.current
    var source by rememberSaveable { mutableStateOf<Source?>(null) }
    var backup by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pickBackup = rememberLauncherForActivityResult(OpenDocument()) { backup = it }
    var allowed by remember { mutableStateOf(source?.let(context::allows) ?: false) }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { allowed = it }
    // The person may have changed the permission in Settings while away.
    LifecycleResumeEffect(source) {
        source?.let { allowed = context.allows(it) }
        onPauseOrDispose { }
    }
    BackHandler { if (backup != null) backup = null else if (source != null) source = null else onClose() }

    Column(modifier.fillMaxSize()) {
        val s = source
        val file = backup
        when {
            file != null -> {
                FormHeader("From a backup") { backup = null }
                Review("backup", null, people, { it.readBackup(file) }, Modifier.weight(1f), onImport)
            }
            s == null -> {
                FormHeader("Import birthdays", onClose)
                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                    Text(
                        "You choose who to add before anything is saved.", Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
                    )
                    fun choose(it: Source) {
                        source = it
                        allowed = context.allows(it)
                        if (!allowed) ask.launch(it.permission)
                    }
                    SourceRow(rememberVectorPainter(Icons.Default.Person), Color(0xFF9CD3FF), "Contacts", "Names, birthdays and phone numbers") { choose(Source.Contacts) }
                    SourceRow(rememberVectorPainter(Icons.Default.DateRange), Butter, "Calendar", "Birthdays and other yearly events") { choose(Source.Calendar) }
                    SourceRow(painterResource(R.drawable.ic_file), Color(0xFF9BE3C4), "Backup file", "Everything you saved from this app") {
                        try {
                            pickBackup.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No app on this phone can open files", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            else -> {
                FormHeader("From your ${s.label}") { source = null }
                if (allowed) Review(
                    s.label, "Calendars don't hold birth years. Add one later to see someone's age.".takeIf { s == Source.Calendar },
                    people, { it.findBirthdays(s, today) }, Modifier.weight(1f), onImport,
                )
                else NoAccess(s) { ask.launch(s.permission) }
            }
        }
    }
}

@Composable
private fun SourceRow(icon: Painter, color: Color, title: String, text: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.background(color, RoundedCornerShape(16.dp)).padding(16.dp).size(24.dp), tint = Plum)
    Column(Modifier.padding(start = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NoAccess(source: Source, onAsk: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Birthdays can't see your ${source.label}", style = MaterialTheme.typography.titleLarge)
        Text(
            "Allow access to look for birthdays. If your phone doesn't ask again, turn it on under Permissions in the app's settings.",
            Modifier.padding(top = 6.dp, bottom = 20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
        )
        Button(onAsk, Modifier.fillMaxWidth().height(52.dp)) { Text("Allow access") }
        OutlinedButton({
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        }, Modifier.padding(top = 12.dp).fillMaxWidth().height(52.dp)) { Text("Open settings") }
    }
}

@Composable
private fun Review(
    from: String, hint: String?, people: List<Person>, load: (ContentResolver) -> ImportResult,
    modifier: Modifier, onImport: (List<Person>) -> Unit,
) {
    val resolver = LocalContext.current.contentResolver
    var result by remember { mutableStateOf<ImportResult?>(null) }
    var failed by remember { mutableStateOf(false) }
    // Rows whose tick the person has changed. Kept by key, since the list is read again after a rotation.
    var flipped by rememberSaveable { mutableStateOf(listOf<String>()) }
    LaunchedEffect(from) {
        try {
            result = withContext(Dispatchers.IO) { load(resolver) }
        } catch (_: SecurityException) {
            failed = true
        } catch (_: IOException) {
            failed = true
        } catch (_: JSONException) {
            failed = true
        }
    }
    val colors = MaterialTheme.colorScheme
    if (failed) return Text("Couldn't read your $from.", modifier.padding(20.dp), color = colors.error)
    val r = result ?: return Column(modifier.padding(20.dp)) {
        Text("Looking for birthdays")
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
    }

    val choices = remember(r) { choices(r.found, people) }
    fun ticked(c: Choice) = c.ticked != (c.person.key in flipped)
    fun toggle(c: Choice) { flipped = if (c.person.key in flipped) flipped - c.person.key else flipped + c.person.key }
    val chosen = choices.filter(::ticked)
    val known = r.found.size - choices.size
    val (sure, maybe) = choices.partition { it.sure }

    fun LazyListScope.section(title: String, text: String?, list: List<Choice>) {
        if (list.isEmpty()) return
        item(key = title) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    if (text != null) Text(text, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                val all = list.all(::ticked)
                TextButton({ list.filter { ticked(it) == all }.forEach(::toggle) }) { Text(if (all) "Untick all" else "Tick all") }
            }
        }
        items(list, key = { it.person.key }) { ChoiceRow(it, ticked(it)) { toggle(it) } }
    }

    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
        section(if (sure.size == 1) "1 birthday" else "${sure.size} birthdays", null, sure)
        section("Maybe birthdays", "Tick the ones you want to add.", maybe)
        item(key = "footnotes") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                val notes = listOfNotNull(
                    "No birthdays found in your $from.".takeIf { r.found.isEmpty() && r.unreadable.isEmpty() },
                    if (known == 1) "1 birthday is already in your list." else "$known birthdays are already in your list.".takeIf { known > 0 },
                    hint.takeIf { choices.isNotEmpty() },
                    "Couldn't read the date for ${r.unreadable.joinToString()}. Add them yourself.".takeIf { r.unreadable.isNotEmpty() },
                )
                notes.forEach { Text(it, Modifier.padding(bottom = 8.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
    if (choices.isNotEmpty()) Button(
        { onImport(chosen.map { it.person }) },
        Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().height(56.dp),
        enabled = chosen.isNotEmpty(),
    ) { Text(if (chosen.size == 1) "Add 1 birthday" else "Add ${chosen.size} birthdays") }
}

@Composable
private fun ChoiceRow(choice: Choice, ticked: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(ticked, role = Role.Checkbox) { onToggle() }.padding(horizontal = 20.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val p = choice.person
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(p.name, style = MaterialTheme.typography.titleMedium)
        Text(p.birthDate(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        choice.note?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
    }
    Checkbox(ticked, onCheckedChange = null)
}

/** The icing strip across the top of the add, edit and import screens. */
@Composable
fun FormHeader(title: String, onClose: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(DripShape(28.dp)).background(MaterialTheme.colorScheme.primaryContainer).statusBarsPadding()
        .padding(start = 4.dp, end = 20.dp, top = 4.dp, bottom = 34.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    IconButton(onClose) { Icon(Icons.Default.Close, "Close", tint = MaterialTheme.colorScheme.onPrimaryContainer) }
    Text(
        title, Modifier.padding(start = 4.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineSmall,
    )
}
