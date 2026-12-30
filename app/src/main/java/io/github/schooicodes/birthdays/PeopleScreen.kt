package io.github.schooicodes.birthdays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun PeopleScreen(
    people: List<Person>, today: LocalDate, modifier: Modifier = Modifier,
    onOpen: (Person) -> Unit, onAdd: () -> Unit, onImport: () -> Unit, onBackup: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    if (people.isEmpty()) return Welcome(modifier, onAdd, onImport)
    query?.let { q ->
        BackHandler { query = null }
        return SearchPeople(people, today, q, { query = it }, { query = null }, modifier, onOpen)
    }

    val sorted = remember(people, today) { people.byNextBirthday(today) }
    val months = remember(sorted, today) { sorted.groupBy { YearMonth.from(it.nextBirthday(today)) } }
    LazyColumn(modifier.fillMaxSize(), listState, PaddingValues(bottom = ListEndSpace)) {
        item(key = "next") { NextUp(sorted, today, onOpen, onImport, onBackup) { query = "" } }
        months.forEach { (month, group) ->
            item(key = month.toString()) {
                Text(
                    month.atDay(1).format(if (month.year == today.year) "LLLL" else "LLLLy"),
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(group, key = { it.id }) { p ->
                PersonRow(p, p.nextBirthday(today), countdown(p.daysUntil(today)), Modifier.animateItem()) { onOpen(p) }
            }
        }
    }
}

@Composable
private fun NextUp(sorted: List<Person>, today: LocalDate, onOpen: (Person) -> Unit, onImport: () -> Unit, onBackup: () -> Unit, onSearch: () -> Unit) {
    val first = sorted.first()
    val date = first.nextBirthday(today)
    val sharing = sorted.takeWhile { it.nextBirthday(today) == date }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(DripShape(40.dp)).background(colors.primaryContainer).statusBarsPadding().padding(bottom = 52.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (date == today) "Today" else "Next birthday",
                Modifier.weight(1f), color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onSearch) { Icon(Icons.Default.Search, "Search people", tint = colors.onPrimaryContainer) }
            Box {
                var open by remember { mutableStateOf(false) }
                IconButton({ open = true }) { Icon(Icons.Default.MoreVert, "More", tint = colors.onPrimaryContainer) }
                DropdownMenu(open, { open = false }) {
                    DropdownMenuItem({ Text("Import birthdays") }, { open = false; onImport() })
                    DropdownMenuItem({ Text("Save a backup") }, { open = false; onBackup() })
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().clickable(enabled = sharing.size == 1, onClickLabel = "See details") { onOpen(first) }
                .padding(horizontal = 20.dp),
        ) {
            val age = first.ageIn(date.year)?.takeIf { it > 0 }
            Text(
                if (sharing.size <= 2) sharing.joinToString(" and ") { it.name } else "${sharing.size} people",
                color = colors.onPrimaryContainer, style = MaterialTheme.typography.displaySmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val day = date.format("EEEEdMMMM")
            Text(
                when {
                    sharing.size > 1 && date == today -> "Share a birthday today"
                    sharing.size > 1 -> "Share a birthday ${countdown(first.daysUntil(today)).lowercase()}, $day"
                    date == today -> if (age == null) "Has a birthday today" else "Turns $age today"
                    age == null -> "${countdown(first.daysUntil(today))}, $day"
                    else -> "Turns $age ${countdown(first.daysUntil(today)).lowercase()}, $day"
                },
                Modifier.padding(top = 4.dp), color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge,
            )
            Cake(age.takeIf { sharing.size == 1 }, Modifier.fillMaxWidth().padding(top = 8.dp).height(200.dp), sharing.size)
        }
    }
}

/** One person, led by the day of the month in their own colour. */
@Composable
fun PersonRow(person: Person, date: LocalDate, trailing: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.size(56.dp).background(person.color, RoundedCornerShape(16.dp)),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(date.dayOfMonth.toString(), color = Plum, style = MaterialTheme.typography.titleLarge)
            Text(date.format("EEE"), color = Plum, style = MaterialTheme.typography.bodySmall.copy(lineHeight = MaterialTheme.typography.bodySmall.fontSize))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val age = person.ageIn(date.year)?.let { if (it == 0) "Born this year" else "Turns $it" }
            val line = listOfNotNull(age, person.relation.ifBlank { null }).joinToString(", ")
            if (line.isNotEmpty()) Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        if (trailing != null) {
            val near = trailing == "Today" || trailing == "Tomorrow"
            Text(
                trailing, style = MaterialTheme.typography.labelLarge,
                color = if (near) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchPeople(
    people: List<Person>, today: LocalDate, query: String, onQuery: (String) -> Unit, onClose: () -> Unit,
    modifier: Modifier, onOpen: (Person) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val found = remember(people, query, today) { people.matching(query).byNextBirthday(today) }
    Column(modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(end = 20.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") }
            Spacer(Modifier.width(4.dp))
            TextField(
                query, onQuery, Modifier.weight(1f).focusRequester(focus),
                placeholder = { Text("Name, gift idea or note") }, singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            )
        }
        if (found.isEmpty()) Text(
            "No one matches “${query.trim()}”.", Modifier.padding(20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(contentPadding = PaddingValues(bottom = ListEndSpace)) {
            items(found, key = { it.id }) { p ->
                PersonRow(p, p.nextBirthday(today), p.nextBirthday(today).format("dMMM")) { onOpen(p) }
            }
        }
    }
}

@Composable
private fun Welcome(modifier: Modifier, onAdd: () -> Unit, onImport: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(DripShape(40.dp)).background(colors.primaryContainer)
                .statusBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 60.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Birthdays", Modifier.padding(top = 20.dp), color = colors.onPrimaryContainer, style = MaterialTheme.typography.displaySmall)
            Cake(null, Modifier.fillMaxWidth().weight(1f, fill = false).height(280.dp))
        }
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 24.dp)) {
            Text("Whose birthday comes first?", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Add someone and you'll see their countdown here and their day on the calendar.",
                Modifier.padding(top = 8.dp, bottom = 20.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
            )
            Button(onAdd, Modifier.fillMaxWidth().height(56.dp)) { Text("Add a birthday") }
            OutlinedButton(onImport, Modifier.padding(top = 12.dp).fillMaxWidth().height(56.dp)) { Text("Import birthdays") }
        }
    }
}
