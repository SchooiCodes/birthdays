package io.github.schooicodes.birthdays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

private val Relations = listOf("Family", "Friend", "Partner", "Work")
private val FieldShape = RoundedCornerShape(14.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(
    person: Person?, presetDate: Int?, today: LocalDate, modifier: Modifier = Modifier,
    onClose: () -> Unit, onSave: (Person) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(person?.name.orEmpty()) }
    var day by rememberSaveable { mutableStateOf((person?.day ?: presetDate?.rem(100))?.toString().orEmpty()) }
    var month by rememberSaveable { mutableStateOf(person?.month ?: presetDate?.div(100)) }
    var year by rememberSaveable { mutableStateOf(person?.year?.toString().orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(person?.relation.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(person?.phone.orEmpty()) }
    var gifts by rememberSaveable { mutableStateOf(person?.gifts.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(person?.notes.orEmpty()) }
    var triedToSave by rememberSaveable { mutableStateOf(false) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }

    val start = rememberSaveable { listOf(name, day, "$month", year, relation, phone, gifts, notes).joinToString("\u0000") }
    val changed = start != listOf(name, day, "$month", year, relation, phone, gifts, notes).joinToString("\u0000")
    val nameProblem = if (triedToSave && name.isBlank()) "Enter a name" else null
    val dateProblem = if (triedToSave) dateProblem(day, month, year, today) else null
    val scroll = rememberScrollState()
    // Small screens with large text get the month on its own line.
    val cramped = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 300

    fun close() { if (changed) askDiscard = true else onClose() }
    BackHandler { close() }

    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().imePadding()) {
        FormHeader(if (person == null) "Add a birthday" else "Edit birthday", ::close)
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, shape = FieldShape,
                isError = nameProblem != null, supportingText = nameProblem?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            Column {
                val monthField = @Composable { m: Modifier -> MonthField(month, { month = it }, dateProblem != null, m) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(day, { day = it }, "Day", 2, dateProblem != null, Modifier.weight(.8f))
                    if (!cramped) monthField(Modifier.weight(1.5f))
                    NumberField(year, { year = it }, "Year", 4, dateProblem != null, Modifier.weight(1f))
                }
                if (cramped) monthField(Modifier.fillMaxWidth().padding(top = 8.dp))
                Text(
                    dateProblem ?: "Leave the year empty if you don't know it.", Modifier.padding(start = 4.dp, top = 6.dp),
                    color = if (dateProblem != null) colors.error else colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Relations.forEach {
                    FilterChip(relation == it, { relation = if (relation == it) "" else it }, { Text(it) })
                }
            }
            OutlinedTextField(
                phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("Phone") }, singleLine = true, shape = FieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                gifts, { gifts = it }, Modifier.fillMaxWidth(), label = { Text("Gift ideas") }, minLines = 2, shape = FieldShape,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            OutlinedTextField(
                notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2, shape = FieldShape,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
        Button(
            {
                triedToSave = true
                val m = month
                if (name.isNotBlank() && m != null && dateProblem(day, m, year, today) == null) onSave(
                    (person ?: Person(name = "", month = m, day = 1)).copy(
                        name = name.trim(), month = m, day = day.toInt(), year = year.toIntOrNull(),
                        relation = relation, phone = phone.trim(), gifts = gifts.trim(), notes = notes.trim(),
                    ),
                )
            },
            Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().height(56.dp),
        ) { Text("Save") }
    }

    if (askDiscard) AlertDialog(
        onDismissRequest = { askDiscard = false },
        title = { Text(if (person == null) "Discard this birthday?" else "Discard your changes?") },
        confirmButton = { TextButton({ askDiscard = false; onClose() }) { Text("Discard") } },
        dismissButton = { TextButton({ askDiscard = false }) { Text("Keep editing") } },
    )
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, length: Int, error: Boolean, modifier: Modifier) =
    OutlinedTextField(
        value, { new -> onChange(new.filter { it in '0'..'9' }.take(length)) }, modifier,
        label = { Text(label) }, singleLine = true, isError = error, shape = FieldShape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthField(month: Int?, onChange: (Int) -> Unit, error: Boolean, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    fun nameOf(m: Int) = Month.of(m).getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
    ExposedDropdownMenuBox(open, { open = it }, modifier) {
        OutlinedTextField(
            month?.let(::nameOf).orEmpty(), {}, Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            readOnly = true, label = { Text("Month") }, singleLine = true, isError = error, shape = FieldShape,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
        )
        ExposedDropdownMenu(open, { open = false }) {
            (1..12).forEach { m -> DropdownMenuItem({ Text(nameOf(m)) }, { onChange(m); open = false }) }
        }
    }
}
