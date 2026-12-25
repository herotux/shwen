package io.github.herotux.shwen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

@Composable
fun ShwenJalaliDateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "انتخاب تاریخ شمسی"
) {
    var showPicker by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { showPicker = true },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyLarge,
                color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    }
    if (showPicker) {
        ShwenJalaliDatePickerDialog(
            initialValue = value,
            onDismiss = { showPicker = false },
            onSelect = {
                onValueChange(it)
                showPicker = false
            }
        )
    }
}

@Composable
private fun ShwenJalaliDatePickerDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val todayText = ShwenPersianDate.formatEpochDay(LocalDate.now().toEpochDay())
    val initialEpoch = ShwenPersianDate.parseToEpochDay(initialValue) ?: LocalDate.now().toEpochDay()
    val initialFormatted = ShwenPersianDate.formatEpochDay(initialEpoch)
    val initialParts = initialFormatted.map { char ->
        when (char) {
            in '۰'..'۹' -> ('0'.code + char.code - '۰'.code).toChar()
            else -> char
        }
    }.joinToString("").split("/")
    var year by remember { mutableStateOf(initialParts[0].toInt()) }
    var month by remember { mutableStateOf(initialParts[1].toInt()) }
    var selectedDay by remember { mutableStateOf(initialParts[2].toInt()) }
    var showMonthYearPicker by remember { mutableStateOf(false) }
    var yearInput by remember { mutableStateOf(initialParts[0]) }
    var selectedMonth by remember { mutableStateOf(initialParts[1].toInt()) }
    val firstDayEpoch = remember(year, month) { ShwenPersianDate.jalaliMonthStartEpochDay(year, month) }
    val firstDayOfWeek = remember(firstDayEpoch) {
        // Jalali week begins on Saturday; java.time uses Monday=1 ... Sunday=7.
        (LocalDate.ofEpochDay(firstDayEpoch).dayOfWeek.value + 1) % 7
    }
    val daysInMonth = remember(year, month) { ShwenPersianDate.jalaliMonthLength(year, month) }
    val todayParts = todayText.map { char ->
        when (char) {
            in '۰'..'۹' -> ('0'.code + char.code - '۰'.code).toChar()
            else -> char
        }
    }.joinToString("").split("/")
    val todayYear = todayParts[0].toInt()
    val todayMonth = todayParts[1].toInt()
    val todayDay = todayParts[2].toInt()

    if (showMonthYearPicker) {
        AlertDialog(
            onDismissRequest = { showMonthYearPicker = false },
            title = { Text("رفتن مستقیم به ماه و سال") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = yearInput,
                        onValueChange = { input ->
                            yearInput = input.filter { it.isDigit() || it in '۰'..'۹' || it in '٠'..'٩' }.take(4)
                        },
                        label = { Text("سال شمسی") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("ماه", style = MaterialTheme.typography.labelLarge)
                    (0 until 4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..3).forEach { col ->
                                val monthIndex = row * 3 + col
                                FilterChip(
                                    selected = selectedMonth == monthIndex,
                                    onClick = { selectedMonth = monthIndex },
                                    label = { Text(jalaliMonthNames[monthIndex - 1]) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val normalized = yearInput.map { ch ->
                        when (ch) {
                            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                            else -> ch
                        }
                    }.joinToString("")
                    val targetYear = normalized.toIntOrNull()
                    if (targetYear != null && targetYear in 1200..1600) {
                        year = targetYear
                        month = selectedMonth
                        selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                        showMonthYearPicker = false
                    }
                }) { Text("رفتن") }
            },
            dismissButton = { TextButton(onClick = { showMonthYearPicker = false }) { Text("انصراف") } }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("انتخاب تاریخ شمسی", style = MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (month == 1) { month = 12; year-- } else month--
                        selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                    }) { Text("‹", style = MaterialTheme.typography.headlineSmall) }
                    TextButton(onClick = { yearInput = year.toString(); selectedMonth = month; showMonthYearPicker = true }, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(jalaliMonthNames[month - 1], style = MaterialTheme.typography.titleMedium)
                            Text(year.toString().map { ('۰'.code + it.code - '0'.code).toChar() }.joinToString(""), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        if (month == 12) { month = 1; year++ } else month++
                        selectedDay = selectedDay.coerceAtMost(ShwenPersianDate.jalaliMonthLength(year, month))
                    }) { Text("›", style = MaterialTheme.typography.headlineSmall) }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    jalaliWeekDays.forEach { day ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val cells = List(firstDayOfWeek) { 0 } + (1..daysInMonth).toList()
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                                if (day > 0) {
                                    val selected = day == selectedDay
                                    val isToday = year == todayYear && month == todayMonth && day == todayDay
                                    TextButton(
                                        onClick = { selectedDay = day },
                                        modifier = Modifier.size(38.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                    ) {
                                        Box(
                                            Modifier.size(34.dp).background(
                                                when {
                                                    selected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.secondaryContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                },
                                                CircleShape
                                            ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                day.toString().map { ('۰'.code + it.code - '0'.code).toChar() }.joinToString(""),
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
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelect(ShwenPersianDate.formatJalaliDate(year, month, selectedDay))
            }) { Text("تأیید") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val parts = todayText.map { char ->
                        if (char in '۰'..'۹') ('0'.code + char.code - '۰'.code).toChar() else char
                    }.joinToString("").split("/")
                    year = parts[0].toInt()
                    month = parts[1].toInt()
                    selectedDay = parts[2].toInt()
                }) { Text("امروز") }
                TextButton(onClick = onDismiss) { Text("انصراف") }
            }
        }
    )
}
