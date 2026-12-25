package io.github.herotux.shwen.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class SearchableSelectionOption(
    val value: String,
    val label: String,
    val supportingText: String? = null,
    val icon: ImageVector? = null,
    val tint: Color? = null
)

/** Searchable selector with optional caller-persisted custom values. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableSelectionBottomSheet(
    title: String,
    options: List<SearchableSelectionOption>,
    selectedValue: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    allowCustomValue: Boolean = false,
    customValueHint: String = "نام مورد جدید",
    onAddCustomValue: ((String) -> Unit)? = null
) {
    var query by remember(title) { mutableStateOf("") }
    var newValue by remember(title) { mutableStateOf("") }
    val filtered = options.filter {
        it.label.contains(query.trim(), ignoreCase = true) ||
            it.supportingText.orEmpty().contains(query.trim(), ignoreCase = true)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                label = { Text("جست‌وجو") },
                placeholder = { Text("عبارت موردنظر را بنویس…") }
            )
            if (filtered.isEmpty()) {
                Text("موردی با این عبارت پیدا نشد.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.value }) { option ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(option.value) },
                            color = if (option.value == selectedValue) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                option.icon?.let { Icon(it, contentDescription = null, tint = option.tint ?: MaterialTheme.colorScheme.onSurfaceVariant) }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                                    option.supportingText?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (option.value == selectedValue) Icon(Icons.Outlined.Check, contentDescription = "انتخاب‌شده", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            if (allowCustomValue && onAddCustomValue != null) {
                HorizontalDivider()
                Text("افزودن مورد تازه", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = newValue,
                    onValueChange = { newValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(customValueHint) }
                )
                TextButton(
                    onClick = { onAddCustomValue(newValue.trim()); newValue = "" },
                    enabled = newValue.isNotBlank() && options.none { it.label.equals(newValue.trim(), ignoreCase = true) },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("افزودن و انتخاب") }
            }
        }
    }
}
