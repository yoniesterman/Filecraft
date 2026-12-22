package com.scriptedgenius.filemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BatchSortOrder(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size")
}

private data class BatchRenamePreview(
    val item: FileItem,
    val newName: String,
    val isValid: Boolean,
    val isDuplicate: Boolean
)

private val batchDateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

@Composable
fun BatchRenameDialog(
    items: List<FileItem>,
    onDismiss: () -> Unit,
    onConfirm: (List<Pair<String, String>>) -> Unit
) {
    var pattern by remember { mutableStateOf("{name}_{nn}") }
    var startNumber by remember { mutableIntStateOf(1) }
    var preserveExtension by remember { mutableStateOf(true) }
    var useFileDate by remember { mutableStateOf(true) }
    var sortOrder by remember { mutableStateOf(BatchSortOrder.NAME) }

    val orderedItems = remember(items, sortOrder) {
        when (sortOrder) {
            BatchSortOrder.NAME -> items.sortedBy { it.name.lowercase() }
            BatchSortOrder.DATE -> items.sortedBy { it.lastModifiedMs }
            BatchSortOrder.SIZE -> items.sortedByDescending { it.sizeBytes }
        }
    }

    val previews = remember(orderedItems, pattern, startNumber, preserveExtension, useFileDate) {
        val todayStr = batchDateFormatter.format(Date())
        val rawResults = orderedItems.mapIndexed { index, item ->
            val seq = startNumber + index
            val hasExt = !item.isDirectory && item.name.contains('.') && item.name.substringAfterLast('.').isNotEmpty()
            val baseName = if (preserveExtension && hasExt) item.name.substringBeforeLast('.') else item.name
            val extSuffix = if (preserveExtension && hasExt) ".${item.name.substringAfterLast('.')}" else ""
            val dateStr = if (useFileDate && item.lastModifiedMs > 0L) {
                batchDateFormatter.format(Date(item.lastModifiedMs))
            } else {
                todayStr
            }

            val formattedBase = pattern
                .replace("{name}", baseName)
                .replace("{nnn}", seq.toString().padStart(3, '0'))
                .replace("{nn}", seq.toString().padStart(2, '0'))
                .replace("{n}", seq.toString())
                .replace("{date}", dateStr)

            val candidate = (formattedBase + extSuffix).trim()
            item to candidate
        }

        val nameCounts = rawResults
            .groupBy { (item, name) -> "${item.parentPath}|${name.lowercase()}" }
            .mapValues { it.value.size }

        rawResults.map { (item, newName) ->
            val key = "${item.parentPath}|${newName.lowercase()}"
            BatchRenamePreview(
                item = item,
                newName = newName,
                isValid = Formatters.isValidFileName(newName),
                isDuplicate = (nameCounts[key] ?: 0) > 1
            )
        }
    }

    val hasInvalid = previews.any { !it.isValid }
    val hasDuplicates = previews.any { it.isDuplicate }
    val anyChange = previews.any { it.item.name != it.newName }
    val canApply = pattern.isNotBlank() && !hasInvalid && !hasDuplicates && anyChange

    val tokens = remember {
        listOf(
            "{name}" to "Name",
            "{n}" to "1,2",
            "{nn}" to "01,02",
            "{nnn}" to "001",
            "{date}" to "Date"
        )
    }
    val presets = remember {
        listOf(
            "{date}_{name}",
            "Item_{nnn}",
            "{name}_{nn}",
            "{date}_{nn}_{name}"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Batch rename (${items.size})",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Naming pattern") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_rename_pattern_input")
                )

                // Token insert chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    tokens.forEach { (token, desc) ->
                        AssistChip(
                            onClick = { pattern += token },
                            label = {
                                Text(
                                    text = "$token ($desc)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("batch_token_${token.trim('{', '}')}")
                        )
                    }
                }

                // Quick presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = pattern == preset,
                            onClick = { pattern = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                // Start number & sequence sort controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start #",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { if (startNumber > 0) startNumber-- },
                        modifier = Modifier.testTag("batch_start_minus")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease start number", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = startNumber.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { startNumber++ },
                        modifier = Modifier.testTag("batch_start_plus")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase start number", modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BatchSortOrder.entries.forEach { order ->
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sortOrder == order) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (sortOrder == order) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    )
                                    .clickable { sortOrder = order }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Compact options row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Keep ext",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Switch(
                            checked = preserveExtension,
                            onCheckedChange = { preserveExtension = it }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (useFileDate) "File date" else "Today",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Switch(
                            checked = useFileDate,
                            onCheckedChange = { useFileDate = it }
                        )
                    }
                }

                if (hasInvalid || hasDuplicates) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    hasInvalid -> "Pattern produces invalid characters."
                                    else -> "Include {n}, {nn}, or {nnn} to avoid duplicate names."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Live Preview List
                Text(
                    text = "Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        itemsIndexed(
                            items = previews,
                            key = { _, p -> p.item.path }
                        ) { _, preview ->
                            val rowError = !preview.isValid || preview.isDuplicate
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (rowError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surfaceContainerLowest
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = preview.item.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = if (rowError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(14.dp)
                                )
                                Text(
                                    text = preview.newName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = if (rowError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ops = previews.map { it.item.path to it.newName }
                    onConfirm(ops)
                },
                enabled = canApply,
                modifier = Modifier.testTag("batch_rename_confirm_button")
            ) {
                Text("Rename ${items.size}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(24.dp)
    )
}
