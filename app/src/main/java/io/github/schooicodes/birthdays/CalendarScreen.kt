package io.github.schooicodes.birthdays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.launch

private val FirstMonth = YearMonth.of(1900, 1)
private const val MonthCount = 12 * 300
private fun pageOf(month: YearMonth) = ChronoUnit.MONTHS.between(FirstMonth, month).toInt()

@Composable
fun CalendarScreen(
    people: List<Person>, today: LocalDate, modifier: Modifier = Modifier,
    onOpen: (Person) -> Unit, onAdd: (monthDay: Int) -> Unit,
) {
    val pager = rememberPagerState(pageOf(YearMonth.from(today))) { MonthCount }
    val scope = rememberCoroutineScope()
    val month = FirstMonth.plusMonths(pager.currentPage.toLong())
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(month) { if (selected?.let { YearMonth.from(it) } != month) selected = null }
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page.coerceIn(0, MonthCount - 1)) } }

    val colors = MaterialTheme.colorScheme
    val inMonth = remember(people, month) { people.inMonth(month) }
    val day = selected?.takeIf { YearMonth.from(it) == month }
    val shown = if (day == null) inMonth else inMonth.filter { it.birthdayIn(month.year) == day }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = ListEndSpace)) {
        item(key = "month") {
            Column(
                Modifier.fillMaxWidth().clip(DripShape(36.dp)).background(colors.primaryContainer)
                    .statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 44.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        month.atDay(1).format("LLLLy"), Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
                        color = colors.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium,
                    )
                    if (month != YearMonth.from(today)) TextButton({ go(pageOf(YearMonth.from(today))) }) {
                        Text("Today", color = colors.onPrimaryContainer)
                    }
                    IconButton({ go(pager.currentPage - 1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", tint = colors.onPrimaryContainer)
                    }
                    IconButton({ go(pager.currentPage + 1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", tint = colors.onPrimaryContainer)
                    }
                }
                HorizontalPager(pager, Modifier.padding(top = 8.dp), key = { it }) { page ->
                    val shownMonth = FirstMonth.plusMonths(page.toLong())
                    MonthGrid(shownMonth, remember(people, shownMonth) { people.inMonth(shownMonth) }, today, day) {
                        selected = if (it == selected) null else it
                    }
                }
            }
        }
        item(key = "title") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        day != null -> day.format("EEEEdMMMM")
                        inMonth.isEmpty() -> "No birthdays this month"
                        inMonth.size == 1 -> "1 birthday"
                        else -> "${inMonth.size} birthdays"
                    },
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                )
                if (day != null) TextButton({ selected = null }) { Text("Whole month") }
            }
        }
        items(shown, key = { it.id }) { p ->
            val date = p.birthdayIn(month.year)
            PersonRow(p, date, if (date == today) "Today" else null, Modifier.animateItem()) { onOpen(p) }
        }
        if (day != null && shown.isEmpty()) item(key = "add") {
            TextButton({ onAdd(day.monthValue * 100 + day.dayOfMonth) }, Modifier.padding(horizontal = 8.dp)) {
                Text("Add a birthday on this day")
            }
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, people: List<Person>, today: LocalDate, selected: LocalDate?, onSelect: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val locale = Locale.getDefault()
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val byDay = people.groupBy { it.birthdayIn(month.year).dayOfMonth }
    val lead = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, 7)
    Column {
        Row(Modifier.clearAndSetSemantics { }) {
            repeat(7) {
                Text(
                    firstDay.plus(it.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale), Modifier.weight(1f).padding(bottom = 4.dp),
                    color = colors.onPrimaryContainer, textAlign = TextAlign.Center, maxLines = 1, style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        // Always six weeks, so the page keeps its height while swiping.
        repeat(6) { week ->
            Row(Modifier.height(46.dp)) {
                repeat(7) { column ->
                    val n = week * 7 + column - lead + 1
                    if (n in 1..month.lengthOfMonth()) {
                        val date = month.atDay(n)
                        DayCell(date, byDay[n].orEmpty(), date == today, date == selected, Modifier.weight(1f)) { onSelect(date) }
                    } else Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, people: List<Person>, isToday: Boolean, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val label = buildString {
        append(date.format("EEEEdMMMM"))
        if (isToday) append(", today")
        if (people.isNotEmpty()) append(", birthday: " + people.joinToString { it.name })
    }
    Box(
        modifier.fillMaxHeight().padding(2.dp).clip(shape)
            .then(if (isSelected) Modifier.border(2.5.dp, colors.onPrimaryContainer, shape) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label; selected = isSelected },
        contentAlignment = Alignment.Center,
    ) {
        // People who share the day share the tile.
        if (people.isNotEmpty()) Row(Modifier.fillMaxSize().padding(if (isSelected) 4.dp else 0.dp).clip(RoundedCornerShape(if (isSelected) 8.dp else 12.dp))) {
            people.take(4).forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it.color)) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date.dayOfMonth.toString(), Modifier.clearAndSetSemantics { },
                color = if (people.isNotEmpty()) Plum else colors.onPrimaryContainer,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (people.isNotEmpty() || isToday) FontWeight.Bold else FontWeight.Normal,
            )
            if (isToday) Box(Modifier.height(3.dp).fillMaxWidth(.36f).background(if (people.isNotEmpty()) Plum else colors.onPrimaryContainer, RoundedCornerShape(2.dp)))
        }
    }
}
