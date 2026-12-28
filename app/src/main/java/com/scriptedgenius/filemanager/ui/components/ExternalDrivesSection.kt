package com.scriptedgenius.filemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.rounded.Key
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.cloud.CloudAccount
import com.scriptedgenius.filemanager.core.cloud.CloudProvider
import com.scriptedgenius.filemanager.core.model.ExternalDriveEntry
import com.scriptedgenius.filemanager.core.model.ExternalDriveProvider

fun providerAccentColor(provider: ExternalDriveProvider): Color = Color(provider.accentHex)

fun providerIcon(provider: ExternalDriveProvider): ImageVector = when (provider) {
    ExternalDriveProvider.GOOGLE_DRIVE -> Icons.Rounded.AddToDrive
    ExternalDriveProvider.DROPBOX -> Icons.Outlined.Cloud
    ExternalDriveProvider.ONEDRIVE -> Icons.Outlined.CloudQueue
    ExternalDriveProvider.USB_SD -> Icons.Outlined.SdStorage
    ExternalDriveProvider.CLOUD_OTHER -> Icons.Rounded.CloudSync
    ExternalDriveProvider.OTHER -> Icons.Rounded.FolderShared
}

@Composable
fun ExternalDrivesSection(
    cloudAccounts: List<CloudAccount>,
    drives: List<ExternalDriveEntry>,
    onAddDriveClick: () -> Unit,
    onOpenAuthSetup: () -> Unit,
    onOpenNativePicker: () -> Unit,
    onOpenCloudAccount: (CloudAccount) -> Unit,
    onEditCloudAccount: (CloudAccount) -> Unit,
    onReconnectCloudAccount: (CloudAccount) -> Unit,
    onRemoveCloudAccount: (CloudAccount) -> Unit,
    onOpenDrive: (ExternalDriveEntry) -> Unit,
    onEditDrive: (ExternalDriveEntry) -> Unit,
    onReconnectDrive: (ExternalDriveEntry) -> Unit,
    onRemoveDrive: (ExternalDriveEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCount = cloudAccounts.size + drives.size
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "External & cloud drives",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (totalCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "$totalCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onAddDriveClick,
                modifier = Modifier.testTag("add_external_drive_header_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add drive")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (totalCount == 0) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onAddDriveClick)
                    .testTag("empty_external_drives_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sampleProviders = listOf(
                            ExternalDriveProvider.GOOGLE_DRIVE,
                            ExternalDriveProvider.DROPBOX,
                            ExternalDriveProvider.ONEDRIVE,
                            ExternalDriveProvider.USB_SD
                        )
                        sampleProviders.forEach { provider ->
                            val accent = providerAccentColor(provider)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = providerIcon(provider),
                                    contentDescription = provider.label,
                                    tint = accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Mount cloud & external drives",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sign in to one or more Google Drives, Dropbox, or OneDrive to browse their root folders directly, or mount USB/SD cards and NAS folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onAddDriveClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_external_drive_empty_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add drive", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenNativePicker,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("native_picker_empty_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("File picker", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onOpenAuthSetup,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("auth_setup_empty_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Set up cloud sign-in (OAuth)")
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cloudAccounts.forEach { account ->
                    CloudAccountCard(
                        account = account,
                        onOpen = {
                            if (account.needsReauth) onReconnectCloudAccount(account) else onOpenCloudAccount(account)
                        },
                        onEdit = { onEditCloudAccount(account) },
                        onReconnect = { onReconnectCloudAccount(account) },
                        onSignOut = { onRemoveCloudAccount(account) }
                    )
                }
                drives.forEach { drive ->
                    ExternalDriveCard(
                        drive = drive,
                        onOpen = {
                            if (drive.isAccessible) onOpenDrive(drive) else onReconnectDrive(drive)
                        },
                        onEdit = { onEditDrive(drive) },
                        onReconnect = { onReconnectDrive(drive) },
                        onRemove = { onRemoveDrive(drive) }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onAddDriveClick)
                            .testTag("add_another_drive_row")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add drive",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenNativePicker)
                            .testTag("open_native_picker_row")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "File picker",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onOpenAuthSetup,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("auth_setup_footer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cloud sign-in setup")
                }
            }
        }
    }
}

@Composable
private fun CloudAccountCard(
    account: CloudAccount,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onReconnect: () -> Unit,
    onSignOut: () -> Unit
) {
    val accent = Color(account.provider.accentHex)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (account.needsReauth) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                accent.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("cloud_account_card_${account.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = providerIcon(account.provider.toExternalProvider()),
                    contentDescription = account.provider.displayName,
                    tint = accent,
                    modifier = Modifier.size(23.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = account.email.ifBlank { account.provider.displayName },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    val statusColor = if (account.needsReauth) MaterialTheme.colorScheme.error else Color(0xFF22C55E)
                    val statusText = if (account.needsReauth) "Sign in" else "Signed in"
                    Icon(
                        imageVector = if (account.needsReauth) Icons.Rounded.WarningAmber else Icons.Rounded.CloudDone,
                        contentDescription = statusText,
                        tint = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("cloud_account_menu_${account.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Account options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename label") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Re-authenticate") },
                        leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                        onClick = {
                            menuExpanded = false
                            onReconnect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Sign out") },
                        leadingIcon = { Icon(Icons.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onSignOut()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalDriveCard(
    drive: ExternalDriveEntry,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onReconnect: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = providerAccentColor(drive.provider)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (drive.isAccessible) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("external_drive_card_${drive.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = providerIcon(drive.provider),
                    contentDescription = drive.provider.label,
                    tint = accent,
                    modifier = Modifier.size(23.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = drive.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = drive.provider.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    val statusColor = when {
                        !drive.isAccessible -> MaterialTheme.colorScheme.error
                        drive.canWrite -> Color(0xFF15803D)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusText = when {
                        !drive.isAccessible -> "Reconnect"
                        drive.canWrite -> "Connected"
                        else -> "Read-only"
                    }
                    Icon(
                        imageVector = if (drive.isAccessible) Icons.Rounded.CloudDone else Icons.Rounded.WarningAmber,
                        contentDescription = statusText,
                        tint = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("external_drive_menu_${drive.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Drive options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit label & type") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reconnect access") },
                        leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                        onClick = {
                            menuExpanded = false
                            onReconnect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Remove drive") },
                        leadingIcon = { Icon(Icons.Outlined.LinkOff, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExternalDriveSheet(
    selectedProvider: ExternalDriveProvider,
    onSelectProvider: (ExternalDriveProvider) -> Unit,
    isCloudConfigured: (CloudProvider) -> Boolean,
    onUseDeviceGoogleAccount: (String) -> Unit,
    onCloudSignIn: (CloudProvider, String) -> Unit,
    onOpenAuthSetup: (CloudProvider) -> Unit,
    onDismiss: () -> Unit,
    onPickFolder: () -> Unit,
    onImportFilesWithPicker: () -> Unit,
    onQuickOpenSingleFile: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cloudProvider = CloudProvider.fromExternalProvider(selectedProvider)
    var customLabel by remember(selectedProvider) { mutableStateOf("") }
    val configured = cloudProvider?.let(isCloudConfigured) ?: false

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Add cloud or external drive",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when (cloudProvider) {
                    CloudProvider.GOOGLE_DRIVE ->
                        "Use a Google account already signed in on this phone—no browser redirect URI needed—or browse via Android's file picker."
                    CloudProvider.DROPBOX, CloudProvider.ONEDRIVE ->
                        "Android doesn't share tokens from installed ${cloudProvider.displayName} apps, so you can browse right away with Android's file picker or configure a custom OAuth App Key."
                    null ->
                        "Mount USB drives, SD cards, or third-party NAS/WebDAV folders through Android's document picker."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Drive type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ExternalDriveProvider.entries.forEach { provider ->
                    val accent = providerAccentColor(provider)
                    FilterChip(
                        selected = selectedProvider == provider,
                        onClick = { onSelectProvider(provider) },
                        leadingIcon = {
                            Icon(
                                imageVector = providerIcon(provider),
                                contentDescription = null,
                                tint = if (selectedProvider == provider) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(provider.label) },
                        modifier = Modifier.testTag("drive_provider_chip_${provider.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 5.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(providerAccentColor(selectedProvider))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = cloudProvider?.description ?: selectedProvider.helperHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (cloudProvider != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Account label (optional)") },
                    placeholder = { Text("e.g. ${cloudProvider.displayName} — Work") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_account_label_input")
                )

                if (cloudProvider == CloudProvider.GOOGLE_DRIVE) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onUseDeviceGoogleAccount(customLabel) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("use_device_google_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Use Google account on phone")
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = {
                                if (configured) onCloudSignIn(cloudProvider, customLabel)
                                else onOpenAuthSetup(cloudProvider)
                            },
                            modifier = Modifier.testTag("google_oauth_fallback_button")
                        ) {
                            Text(if (configured) "Use OAuth browser sign-in" else "Use custom Client ID")
                        }
                    }
                } else if (!configured) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Choose either option below: use Android's native file picker right now (accesses installed ${cloudProvider.displayName} app), or paste your own OAuth Client ID.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onOpenAuthSetup(cloudProvider) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_auth_setup_from_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set up ${cloudProvider.displayName} sign-in")
                    }
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onCloudSignIn(cloudProvider, customLabel) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cloud_oauth_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign in with ${cloudProvider.displayName}")
                    }
                    TextButton(
                        onClick = { onOpenAuthSetup(cloudProvider) },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("edit_auth_setup_button")
                    ) {
                        Text("Edit OAuth Client ID")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPickFolder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_drive_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mount folder with Android picker")
                }
            } else {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onPickFolder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pick_drive_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select folder or drive")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onQuickOpenSingleFile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_open_cloud_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open file", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportFilesWithPicker,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_cloud_files_button")
                ) {
                    Text("Import files", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Usb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp)
                )
                Text(
                    text = "Tip: You can connect multiple accounts of the same service (for example, Google Drive — Personal and Google Drive — Work).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigureDriveDialog(
    title: String,
    initialLabel: String,
    initialProvider: ExternalDriveProvider,
    authorityHint: String?,
    confirmButtonText: String,
    onDismiss: () -> Unit,
    onConfirm: (label: String, provider: ExternalDriveProvider) -> Unit
) {
    var label by remember(initialLabel) { mutableStateOf(initialLabel) }
    var provider by remember(initialProvider) { mutableStateOf(initialProvider) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Display name") },
                    placeholder = { Text("e.g. Google Drive — Work") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_label_input")
                )
                if (!authorityHint.isNullOrBlank()) {
                    Text(
                        text = "Source: $authorityHint",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Provider icon",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExternalDriveProvider.entries.forEach { option ->
                        FilterChip(
                            selected = provider == option,
                            onClick = { provider = option },
                            label = { Text(option.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = providerIcon(option),
                                    contentDescription = null,
                                    tint = if (provider == option) providerAccentColor(option) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalLabel = label.trim().ifBlank { provider.defaultName }
                    onConfirm(finalLabel, provider)
                },
                modifier = Modifier.testTag("confirm_drive_config_button")
            ) {
                Text(confirmButtonText)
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
fun RemoveDriveConfirmDialog(
    driveLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Remove drive?") },
        text = {
            Text(
                "Remove \"$driveLabel\" from FileCraft? This only disconnects the shortcut and releases saved access—your files in the drive will not be deleted."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_remove_drive_button")
            ) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
