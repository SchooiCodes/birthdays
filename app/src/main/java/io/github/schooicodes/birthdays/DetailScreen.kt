package io.github.schooicodes.birthdays

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun DetailScreen(
    person: Person, today: LocalDate, modifier: Modifier = Modifier,
    onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val next = person.nextBirthday(today)
    val age = person.ageIn(next.year)?.takeIf { it > 0 }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            Modifier.fillMaxWidth().clip(DripShape(40.dp)).background(colors.primaryContainer)
                .statusBarsPadding().padding(bottom = 52.dp),
        ) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.onPrimaryContainer) }
                Spacer(Modifier.weight(1f))
                IconButton(onEdit) { Icon(Icons.Default.Edit, "Edit", tint = colors.onPrimaryContainer) }
                IconButton(onDelete) { Icon(Icons.Default.Delete, "Delete", tint = colors.onPrimaryContainer) }
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    person.name, Modifier.semantics { heading() },
                    color = colors.onPrimaryContainer, style = MaterialTheme.typography.displaySmall,
                )
                val days = countdown(person.daysUntil(today))
                Text(
                    if (age == null) days else "Turns $age ${days.lowercase()}",
                    Modifier.padding(top = 4.dp), color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge,
                )
                Cake(age, Modifier.fillMaxWidth().padding(top = 8.dp).height(200.dp))
            }
        }
        Column(
            Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 32.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (person.phone.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ context.launch(Intent.ACTION_SENDTO, "smsto", person.phone) }, Modifier.weight(1f).height(52.dp)) { Text("Message") }
                OutlinedButton({ context.launch(Intent.ACTION_DIAL, "tel", person.phone) }, Modifier.weight(1f).height(52.dp)) { Text("Call") }
            }
            Fact("Birthday", person.birthDate())
            Fact("Next one", next.format("EEEEdMMMMy") + if (person.movesIn(next.year)) "\nNo 29 February that year, so it's shown a day early." else "")
            if (person.relation.isNotBlank()) Fact("Relationship", person.relation)
            if (person.phone.isNotBlank()) Fact("Phone", person.phone)
            if (person.gifts.isNotBlank()) Fact("Gift ideas", person.gifts)
            if (person.notes.isNotBlank()) Fact("Notes", person.notes)
        }
    }
}

@Composable
private fun Fact(label: String, value: String) = Column(Modifier.semantics(mergeDescendants = true) { }) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    Text(value, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge)
}

private fun Context.launch(action: String, scheme: String, number: String) = try {
    startActivity(Intent(action, Uri.fromParts(scheme, number, null)))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, "No app on this phone can do that", Toast.LENGTH_SHORT).show()
}
