package com.scriptedgenius.filemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.model.ClipboardMode
import com.scriptedgenius.filemanager.core.model.ClipboardState
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionSheet(
    item: FileItem,
    isPinned: Boolean,
    emailAppLabel: String,
    smsAppLabel: String,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenWithChooser: () -> Unit,
    onShare: () -> Unit,
    onQuickEmail: () -> Unit,
    onQuickSms: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onZip: () -> Unit,
    onExtract: (() -> Unit)? = null,
    onTogglePin: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FileThumbnail(item = item, size = 48.dp, cornerRadius = 14.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.isDirectory) "Folder • ${Formatters.formatRelativeTime(item.lastModifiedMs)}"
                        else "${Formatters.formatBytes(item.sizeBytes)} • ${Formatters.formatRelativeTime(item.lastModifiedMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // One-tap quick Email & SMS workflow buttons for files
            if (!item.isDirectory) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickWorkflowChip(
                        icon = Icons.Outlined.Email,
                        label = "Email",
                        subLabel = emailAppLabel,
                        onClick = {
                            onDismiss()
                            onQuickEmail()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_quick_email")
                    )
                    QuickWorkflowChip(
                        icon = Icons.Outlined.Sms,
                        label = "Text / SMS",
                        subLabel = smsAppLabel,
                        onClick = {
                            onDismiss()
                            onQuickSms()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_quick_sms")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionRow(
                icon = if (item.isDirectory) Icons.Outlined.Visibility else Icons.AutoMirrored.Rounded.OpenInNew,
                label = if (item.isDirectory) "Open folder" else "Open",
                onClick = {
                    onDismiss()
                    onOpen()
                }
            )
            if (!item.isDirectory) {
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "Open with...",
                    onClick = {
                        onDismiss()
                        onOpenWithChooser()
                    }
                )
                SheetActionRow(
                    icon = Icons.Outlined.Share,
                    label = "Share via system sheet",
                    onClick = {
                        onDismiss()
                        onShare()
                    }
                )
            } else {
                SheetActionRow(
                    icon = Icons.Outlined.PushPin,
                    label = if (isPinned) "Unpin from Home" else "Pin to Home",
                    onClick = {
                        onDismiss()
                        onTogglePin()
                    }
                )
            }

            SheetActionRow(
                icon = Icons.Outlined.ContentCopy,
                label = "Copy",
                onClick = {
                    onDismiss()
                    onCopy()
                }
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                label = "Move",
                onClick = {
                    onDismiss()
                    onMove()
                }
            )
            SheetActionRow(
                icon = Icons.Outlined.DriveFileRenameOutline,
                label = "Rename",
                onClick = {
                    onDismiss()
                    onRename()
                }
            )
            if (item.isZip && onExtract != null) {
                SheetActionRow(
                    icon = Icons.Outlined.Unarchive,
                    label = "Extract ZIP here...",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        onDismiss()
                        onExtract()
                    }
                )
            }
            SheetActionRow(
                icon = Icons.Outlined.FolderZip,
                label = "Archive to ZIP",
                onClick = {
                    onDismiss()
                    onZip()
                }
            )
            SheetActionRow(
                icon = Icons.Outlined.Info,
                label = "Details",
                onClick = {
                    onDismiss()
                    onDetails()
                }
            )
            SheetActionRow(
                icon = Icons.Outlined.Delete,
                label = "Delete",
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDismiss()
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun QuickWorkflowChip(
    icon: ImageVector,
    label: String,
    subLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    val valid = Formatters.isValidFileName(value)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    isError = value.isNotEmpty() && !valid,
                    placeholder = { Text(placeholder) },
                    supportingText = if (value.isNotEmpty() && !valid) {
                        { Text("Avoid / \\ : * ? \" < > |") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = valid,
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    itemCount: Int,
    sampleName: String? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val message = if (itemCount == 1 && !sampleName.isNullOrBlank()) {
        "Permanently delete \"$sampleName\"? This cannot be undone."
    } else {
        "Permanently delete $itemCount selected items? This cannot be undone."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete permanently?", style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun FileDetailsDialog(
    item: FileItem,
    computedFolderSize: Long? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Details", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow("Name", item.name)
                DetailRow("Type", if (item.isDirectory) "Folder" else item.mimeType)
                DetailRow(
                    "Size",
                    when {
                        item.isDirectory && computedFolderSize != null -> Formatters.formatBytes(computedFolderSize)
                        item.isDirectory -> "Calculating..."
                        else -> "${Formatters.formatBytes(item.sizeBytes)} (${item.sizeBytes} bytes)"
                    }
                )
                DetailRow("Modified", Formatters.formatDateTime(item.lastModifiedMs))
                DetailRow("Location", item.path, mono = true)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (mono) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortOptionsSheet(
    currentOption: SortOption,
    currentOrder: SortOrder,
    onSelect: (SortOption, SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Sort by",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            SortOption.entries.forEach { option ->
                val isSelected = option == currentOption
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else Color.Transparent
                        )
                        .clickable {
                            val nextOrder = if (isSelected) {
                                if (currentOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
                            } else {
                                if (option == SortOption.DATE || option == SortOption.SIZE) SortOrder.DESC else SortOrder.ASC
                            }
                            onSelect(option, nextOrder)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = if (currentOrder == SortOrder.ASC) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = if (currentOrder == SortOrder.ASC) "Ascending" else "Descending",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClipboardPasteBar(
    clipboard: ClipboardState,
    destinationName: String,
    onPasteHere: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (clipboard.isEmpty) return
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("clipboard_paste_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentPaste,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${clipboard.count} item${if (clipboard.count == 1) "" else "s"} staged",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${if (clipboard.mode == ClipboardMode.COPY) "Copy" else "Move"} to $destinationName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onPasteHere,
                modifier = Modifier.testTag("paste_here_button")
            ) {
                Text(if (clipboard.mode == ClipboardMode.COPY) "Paste" else "Move here")
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear clipboard",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun MultiSelectBottomBar(
    selectedCount: Int,
    hasFilesOnly: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onQuickEmail: () -> Unit,
    onQuickSms: () -> Unit,
    onZip: () -> Unit,
    onExtract: (() -> Unit)? = null,
    onShare: () -> Unit,
    onRename: (() -> Unit)?,
    onBatchRename: (() -> Unit)? = null,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            BottomBarAction(Icons.Outlined.ContentCopy, "Copy", onCopy)
            BottomBarAction(Icons.AutoMirrored.Rounded.DriveFileMove, "Move", onMove)
            if (hasFilesOnly) {
                BottomBarAction(Icons.Outlined.Email, "Email", onQuickEmail)
                BottomBarAction(Icons.Outlined.Sms, "SMS", onQuickSms)
                BottomBarAction(Icons.Outlined.Share, "Share", onShare)
            }
            BottomBarAction(Icons.Outlined.FolderZip, "Zip", onZip)
            if (selectedCount == 1 && onExtract != null) {
                BottomBarAction(Icons.Outlined.Unarchive, "Extract", onExtract)
            }
            if (selectedCount == 1 && onRename != null) {
                BottomBarAction(Icons.Outlined.DriveFileRenameOutline, "Rename", onRename)
            } else if (selectedCount > 1 && onBatchRename != null) {
                BottomBarAction(Icons.Outlined.DriveFileRenameOutline, "Batch", onBatchRename)
            }
            BottomBarAction(
                icon = Icons.Outlined.Delete,
                label = "Delete",
                tint = MaterialTheme.colorScheme.error,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun BottomBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}
