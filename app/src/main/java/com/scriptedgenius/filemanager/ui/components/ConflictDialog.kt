package com.scriptedgenius.filemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.data.ConflictChoice
import com.scriptedgenius.filemanager.core.data.ConflictPromptState
import com.scriptedgenius.filemanager.core.util.Formatters

@Composable
fun ConflictDialog(
    prompt: ConflictPromptState,
    onResolve: (ConflictChoice, Boolean) -> Unit
) {
    var applyToAll by remember(prompt.fileName, prompt.remainingConflicts) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onResolve(ConflictChoice.SKIP, false) },
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "File conflict",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "File already exists",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = prompt.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        ConflictMetaRow(
                            label = "New item",
                            size = prompt.sourceSize,
                            modifiedMs = prompt.sourceModifiedMs,
                            badgeColor = MaterialTheme.colorScheme.primary
                        )
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        ConflictMetaRow(
                            label = "Existing",
                            size = prompt.existingSize,
                            modifiedMs = prompt.existingModifiedMs,
                            badgeColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (prompt.remainingConflicts > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { applyToAll = !applyToAll }
                            .padding(vertical = 2.dp)
                            .testTag("conflict_apply_all_row")
                    ) {
                        Checkbox(
                            checked = applyToAll,
                            onCheckedChange = { applyToAll = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Apply to all remaining conflicts (${prompt.remainingConflicts} more)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onResolve(ConflictChoice.KEEP_BOTH, applyToAll) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("conflict_keep_both_button")
                    ) {
                        Text("Keep Both (auto-rename)")
                    }
                    OutlinedButton(
                        onClick = { onResolve(ConflictChoice.REPLACE, applyToAll) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("conflict_replace_button")
                    ) {
                        Text(
                            text = "Replace (verified)",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(
                        onClick = { onResolve(ConflictChoice.SKIP, applyToAll) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("conflict_skip_button")
                    ) {
                        Text("Skip")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {},
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun ConflictMetaRow(
    label: String,
    size: Long,
    modifiedMs: Long,
    badgeColor: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = badgeColor
        )
        Text(
            text = "${Formatters.formatBytes(size)} • ${Formatters.formatDateTime(modifiedMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
