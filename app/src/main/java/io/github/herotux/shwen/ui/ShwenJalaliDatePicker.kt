package io.github.herotux.shwen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val jalaliMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)
private val jalaliWeekDays = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

private fun persianDigits(value: Int): String =
    value.toString().map { ('۰'.code + it.code - '0'.code).toChar() }.joinToString("")

private fun normalizeDateDigits(value: String): String = value.map { ch ->
    when (ch) {
        in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
        in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
        else -> ch
    }
}.joinToString("")

@Composable
fun ShwenJalaliDateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "انتخاب تاریخ شمسی"
) {
    var showPicker by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth().clickable { showPicker = true },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value.ifBlank { placeholder },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text("تقویم", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (showPicker) {
        ShwenJalaliDatePickerSheet(
            initialValue = value,
            onDismiss = { showPicker = false },
            onSelect = { onValueChange(it); showPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShwenJalaliDatePickerSheet(
    initialValue: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val todayText = remember { ShwenPersianDate.formatEpochDay(today.toEpochDay()) }
    val todayParts = remember(todayText) { normalizeDateDigits(todayText).split("/") }
    val todayYear = todayParts[0].toInt()
    val todayMonth = todayParts[1].toInt()
    val todayDay = todayParts[2].toInt()

    val initialEpoch = remember(initialValue) {
        runCatching { ShwenPersianDate.parseToEpochDay(initialValue) }.getOrNull() ?: today.toEpochDay()
    }
    val initialParts = remember(initialEpoch) {
        normalizeDateDigits(ShwenPersianDate.formatEpochDay(initialEpoch)).split("/")
    }
    var year by remember(initialEpoch) { mutableStateOf(initialParts[0].toInt()) }
    var month by remember(initialEpoch) { mutableStateOf(initialParts[1].toInt()) }
    var selectedDay by remember(initialEpoch) { mutableStateOf(initialParts[2].toInt()) }
    var showMonthYear by remember { mutableStateOf(false) }
    var yearInput by remember { mutableStateOf(year.toString()) }
    var monthDraft by remember { mutableStateOf(month) }

    val firstDayEpoch = remember(year, month) { ShwenPersianDate.jalaliMonthStartEpochDay(year, month) }
    // java.time: Monday=1..Sunday=7. Jalali grid starts on Saturday=0.
    val leadingCells = remember(firstDayEpoch) { (LocalDate.ofEpochDay(firstDayEpoch).dayOfWeek.value + 1) % 7 }
    val monthLength = remember(year, month) { ShwenPersianDate.jalaliMonthLength(year, month) }
    val cells = remember(leadingCells, monthLength) { List(leadingCells) { 0 } + (1..monthLength).toList() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showMonthYear) {
                Text("رفتن به تاریخ دلخواه", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' || ch in '٠'..'٩' }.take(4) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("سال شمسی") }
                )
                Text("ماه", style = MaterialTheme.typography.titleSmall)
                (0 until 4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..3).forEach { col ->
                            val monthIndex = row * 3 + col
                            FilterChip(
                                selected = monthDraft == monthIndex,
                                onClick = { monthDraft = monthIndex },
                                label = { Text(jalaliMonthNames[monthIndex - 1]) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showMonthYear = false }) { Text("بازگشت") }
                    TextButton(onClick = {
                        val targetYear = normalizeDateDigits(yearInput).toIntOrNull()
                        if (targetYear != null && targetYear in 1200..1600) {
                            year = targetYear
                            month = monthDraft
                            selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                            showMonthYear = false
                        }
                    }, enabled = normalizeDateDigits(yearInput).toIntOrNull()?.let { it in 1200..1600 } == true) { Text("اعمال") }
                }
            } else {
                Text("انتخاب تاریخ شمسی", style = MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (month == 1) { if (year > 1200) { year--; month = 12 } } else month--
                        selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                    }) { Text("›", style = MaterialTheme.typography.headlineMedium) }
                    TextButton(
                        onClick = { yearInput = year.toString(); monthDraft = month; showMonthYear = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(jalaliMonthNames[month - 1], style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(persianDigits(year), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        if (month == 12) { if (year < 1600) { year++; month = 1 } } else month++
                        selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                    }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
                }
                Row(Modifier.fillMaxWidth()) {
                    jalaliWeekDays.forEach { day ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                if (day > 0) {
                                    val selected = day == selectedDay
                                    val isToday = year == todayYear && month == todayMonth && day == todayDay
                                    Surface(
                                        modifier = Modifier.size(38.dp).clickable { selectedDay = day },
                                        shape = CircleShape,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surface
                                        },
                                        border = if (isToday && !selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) else null
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                persianDigits(day),
                                                color = when {
                                                    selected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        year = todayYear; month = todayMonth; selectedDay = todayDay
                    }) { Text("امروز") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("انصراف") }
                    TextButton(onClick = { onSelect(ShwenPersianDate.formatJalaliDate(year, month, selectedDay)) }) { Text("تأیید") }
                }
            }
        }
    }
}
