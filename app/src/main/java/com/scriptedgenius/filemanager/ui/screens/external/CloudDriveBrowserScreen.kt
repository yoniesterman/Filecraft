package com.scriptedgenius.filemanager.ui.screens.external

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.cloud.CloudAuthMode
import com.scriptedgenius.filemanager.core.cloud.CloudFileItem
import com.scriptedgenius.filemanager.core.cloud.CloudFolderCrumb
import com.scriptedgenius.filemanager.core.cloud.CloudListResult
import com.scriptedgenius.filemanager.core.cloud.DeviceGoogleAuthStep
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.SortOptionsSheet
import com.scriptedgenius.filemanager.ui.components.TextInputDialog
import com.scriptedgenius.filemanager.ui.components.providerIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudDriveBrowserScreen(
    viewModel: FileManagerViewModel,
    accountId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by viewModel.cloudAccounts.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val account = remember(accounts, accountId) { accounts.firstOrNull { it.id == accountId } }

    val crumbs = remember(accountId) { mutableStateListOf<CloudFolderCrumb>() }
    var refreshTick by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CloudFileItem>>(emptyList()) }
    var errorState by remember { mutableStateOf<CloudListResult?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CloudFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<CloudFileItem?>(null) }
    var detailsTarget by remember { mutableStateOf<CloudFileItem?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SortOption.NAME) }
    var sortOrder by remember { mutableStateOf(SortOrder.ASC) }
    var showSortSheet by remember { mutableStateOf(false) }
    var pendingDeviceStep by remember { mutableStateOf<DeviceGoogleAuthStep.NeedsResolution?>(null) }

    val deviceResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val step = pendingDeviceStep
        pendingDeviceStep = null
        if (step != null) {
            viewModel.handleDeviceGoogleResolution(
                data = result.data,
                accountEmail = step.accountEmail,
                customLabel = step.customLabel,
                reconnectAccountId = step.reconnectAccountId,
                onSuccess = { refreshTick++ }
            )
        }
    }

    LaunchedEffect(account?.id) {
        if (account != null && crumbs.isEmpty()) {
            crumbs.add(CloudFolderCrumb(id = account.provider.rootFolderId, label = account.label))
        }
    }

    val activeFolderId = crumbs.lastOrNull()?.id ?: account?.provider?.rootFolderId.orEmpty()

    LaunchedEffect(account?.id, account?.needsReauth, activeFolderId, prefs.showHiddenFiles, refreshTick) {
        val current = account ?: return@LaunchedEffect
        isLoading = true
        errorState = null
        val result = viewModel.listCloudChildren(current, activeFolderId, prefs.showHiddenFiles)
        isLoading = false
        when (result) {
            is CloudListResult.Success -> {
                items = result.items
            }
            else -> {
                items = emptyList()
                errorState = result
            }
        }
    }

    val filteredItems = remember(items, searchQuery, sortOption, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) items else items.filter { it.name.lowercase().contains(q) }
        val base = when (sortOption) {
            SortOption.NAME -> compareBy<CloudFileItem> { it.name.lowercase() }
            SortOption.DATE -> compareBy<CloudFileItem> { it.lastModifiedMs }.thenBy { it.name.lowercase() }
            SortOption.SIZE -> compareBy<CloudFileItem> { it.sizeBytes }.thenBy { it.name.lowercase() }
            SortOption.TYPE -> compareBy<CloudFileItem> {
                if (it.isDirectory) "" else it.name.substringAfterLast('.', "").lowercase()
            }.thenBy { it.name.lowercase() }
        }
        val ordered = if (sortOrder == SortOrder.ASC) base else base.reversed()
        matched.sortedWith(compareByDescending<CloudFileItem> { it.isDirectory }.then(ordered))
    }

    BackHandler(enabled = true) {
        if (searchOpen) {
            searchOpen = false
            searchQuery = ""
        } else if (crumbs.size > 1) {
            crumbs.removeAt(crumbs.lastIndex)
        } else {
            onBack()
        }
    }

    val accent = account?.let { Color(it.provider.accentHex) } ?: MaterialTheme.colorScheme.primary

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            if (crumbs.size > 1) crumbs.removeAt(crumbs.lastIndex) else onBack()
                        },
                        modifier = Modifier.testTag("cloud_drive_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    if (account != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = providerIcon(account.provider.toExternalProvider()),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = crumbs.lastOrNull()?.label ?: account?.label ?: "Cloud Drive",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (account != null) {
                            Text(
                                text = account.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        modifier = Modifier.testTag("cloud_drive_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Filter items"
                        )
                    }
                    IconButton(
                        onClick = { showSortSheet = true },
                        modifier = Modifier.testTag("cloud_drive_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = "Sort cloud files"
                        )
                    }
                    IconButton(
                        onClick = { refreshTick++ },
                        modifier = Modifier.testTag("cloud_drive_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh"
                        )
                    }
                    if (account != null) {
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("cloud_drive_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                }

                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter current folder...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("cloud_drive_search_input")
                    )
                }

                if (crumbs.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        crumbs.forEachIndexed { index, crumb ->
                            if (index > 0) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            TextButton(
                                onClick = {
                                    while (crumbs.size > index + 1) {
                                        crumbs.removeAt(crumbs.lastIndex)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (index == 0) "Root" else crumb.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (index == crumbs.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isWorking || isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        floatingActionButton = {
            if (account != null && errorState == null) {
                FloatingActionButton(
                    onClick = { showCreateFolderDialog = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.testTag("cloud_drive_new_folder_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = "New folder"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                account == null -> {
                    CloudStateCard(
                        icon = Icons.Rounded.CloudOff,
                        title = "Account not found",
                        message = "This cloud account was removed or signed out.",
                        actionLabel = "Go back",
                        onAction = onBack
                    )
                }
                errorState is CloudListResult.AuthExpired -> {
                    CloudStateCard(
                        icon = Icons.Rounded.Key,
                        title = "Sign in again",
                        message = (errorState as CloudListResult.AuthExpired).message,
                        actionLabel = "Reconnect ${account.provider.displayName}",
                        onAction = {
                            if (account.authMode == CloudAuthMode.DEVICE_ACCOUNT) {
                                viewModel.authorizeDeviceGoogleAccount(
                                    accountEmail = account.email,
                                    customLabel = account.label,
                                    reconnectAccountId = account.id,
                                    onNeedsResolution = { step ->
                                        pendingDeviceStep = step
                                        deviceResolutionLauncher.launch(
                                            IntentSenderRequest.Builder(step.pendingIntent.intentSender).build()
                                        )
                                    },
                                    onReady = { refreshTick++ }
                                )
                            } else {
                                viewModel.startCloudSignIn(
                                    provider = account.provider,
                                    customLabel = account.label,
                                    reconnectAccountId = account.id
                                )
                            }
                        }
                    )
                }
                errorState is CloudListResult.NotConfigured -> {
                    CloudStateCard(
                        icon = Icons.Rounded.Key,
                        title = "OAuth setup required",
                        message = (errorState as CloudListResult.NotConfigured).message,
                        actionLabel = "Go back",
                        onAction = onBack
                    )
                }
                errorState is CloudListResult.Error -> {
                    CloudStateCard(
                        icon = Icons.Rounded.CloudOff,
                        title = "Unable to load folder",
                        message = (errorState as CloudListResult.Error).message,
                        actionLabel = "Retry",
                        onAction = { refreshTick++ }
                    )
                }
                isLoading && items.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator()
                    }
                }
                filteredItems.isEmpty() -> {
                    CloudStateCard(
                        icon = Icons.Outlined.Folder,
                        title = if (searchQuery.isNotBlank()) "No matches" else "This folder is empty",
                        message = if (searchQuery.isNotBlank()) {
                            "No items in this folder match \"$searchQuery\"."
                        } else {
                            "Tap + to create a new folder in ${crumbs.lastOrNull()?.label ?: "root"}."
                        },
                        actionLabel = if (searchQuery.isNotBlank()) "Clear filter" else "Refresh",
                        onAction = {
                            if (searchQuery.isNotBlank()) searchQuery = "" else refreshTick++
                        }
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        items(
                            items = filteredItems,
                            key = { it.id },
                            contentType = { it.isDirectory }
                        ) { item ->
                            CloudFileRow(
                                item = item,
                                accentColor = accent,
                                onOpen = {
                                    if (item.isDirectory) {
                                        crumbs.add(CloudFolderCrumb(id = item.path, label = item.name))
                                        searchQuery = ""
                                    } else if (item.webUrl.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.webUrl)))
                                        }.onFailure {
                                            viewModel.emitToast("No browser available to open link.")
                                        }
                                    } else {
                                        scope.launch {
                                            isWorking = true
                                            viewModel.downloadCloudItem(account, item)
                                            isWorking = false
                                        }
                                    }
                                },
                                onDownload = {
                                    scope.launch {
                                        isWorking = true
                                        viewModel.downloadCloudItem(account, item)
                                        isWorking = false
                                    }
                                },
                                onOpenInBrowser = if (item.webUrl.isNotBlank()) {
                                    {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.webUrl)))
                                        }.onFailure {
                                            viewModel.emitToast("No browser available to open link.")
                                        }
                                    }
                                } else null,
                                onRename = { renameTarget = item },
                                onDetails = { detailsTarget = item },
                                onDelete = { deleteTarget = item }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog && account != null) {
        TextInputDialog(
            title = "New folder",
            initialValue = "",
            confirmLabel = "Create",
            placeholder = "Folder name",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                scope.launch {
                    isWorking = true
                    if (viewModel.createCloudFolder(account, activeFolderId, name)) {
                        refreshTick++
                    }
                    isWorking = false
                }
            }
        )
    }

    renameTarget?.let { target ->
        if (account != null) {
            TextInputDialog(
                title = "Rename",
                initialValue = target.name,
                confirmLabel = "Rename",
                placeholder = "New name",
                onDismiss = { renameTarget = null },
                onConfirm = { newName ->
                    renameTarget = null
                    scope.launch {
                        isWorking = true
                        if (viewModel.renameCloudItem(account, target, newName)) {
                            refreshTick++
                        }
                        isWorking = false
                    }
                }
            )
        }
    }

    deleteTarget?.let { target ->
        if (account != null) {
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text("Delete \"${target.name}\"?") },
                text = {
                    Text("This will delete the item from your ${account.provider.displayName} account.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            deleteTarget = null
                            scope.launch {
                                isWorking = true
                                if (viewModel.deleteCloudItem(account, target)) {
                                    refreshTick++
                                }
                                isWorking = false
                            }
                        }
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
                }
            )
        }
    }

    detailsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            title = { Text(target.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${if (target.isDirectory) "Folder" else target.mimeType.ifBlank { "File" }}")
                    if (!target.isDirectory && target.sizeBytes > 0L) {
                        Text("Size: ${Formatters.formatBytes(target.sizeBytes)}")
                    }
                    if (target.lastModifiedMs > 0L) {
                        Text("Modified: ${Formatters.formatDateTime(target.lastModifiedMs)}")
                    }
                    if (target.isGoogleWorkspaceDoc) {
                        Text("Exports to: .${target.exportExtension.uppercase()} when downloaded")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsTarget = null }) { Text("Close") }
            }
        )
    }

    if (showSignOutDialog && account != null) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out of ${account.label}?") },
            text = { Text("Your encrypted tokens will be removed from this device. Your cloud files will not be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.removeCloudAccount(account.id)
                        onBack()
                    }
                ) {
                    Text("Sign out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSortSheet) {
        SortOptionsSheet(
            currentOption = sortOption,
            currentOrder = sortOrder,
            onSelect = { opt, ord ->
                sortOption = opt
                sortOrder = ord
            },
            onDismiss = { showSortSheet = false }
        )
    }
}

@Composable
private fun CloudFileRow(
    item: CloudFileItem,
    accentColor: Color,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onOpenInBrowser: (() -> Unit)?,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val icon = when {
        item.isDirectory -> Icons.Outlined.Folder
        item.isPdf -> Icons.Outlined.PictureAsPdf
        item.isImage -> Icons.Outlined.Image
        item.isVideo -> Icons.Outlined.VideoFile
        item.isAudio -> Icons.Outlined.AudioFile
        item.isArchive -> Icons.Outlined.Archive
        item.isDocument -> Icons.Outlined.Description
        else -> Icons.Outlined.InsertDriveFile
    }
    val tint = if (item.isDirectory) accentColor else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("cloud_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (item.isDirectory) "Folder" else "File",
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val meta = buildList {
                    if (!item.isDirectory && item.sizeBytes > 0L) add(Formatters.formatBytes(item.sizeBytes))
                    if (item.isGoogleWorkspaceDoc) add(item.exportExtension.uppercase())
                    if (item.lastModifiedMs > 0L) add(Formatters.formatDateTime(item.lastModifiedMs))
                }.joinToString(" • ").ifBlank { if (item.isDirectory) "Folder" else "Cloud file" }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Item options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (!item.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Save copy to Downloads") },
                            leadingIcon = { Icon(Icons.Outlined.Download, null) },
                            onClick = {
                                menuOpen = false
                                onDownload()
                            }
                        )
                    }
                    if (onOpenInBrowser != null) {
                        DropdownMenuItem(
                            text = { Text("Open in browser") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                            onClick = {
                                menuOpen = false
                                onOpenInBrowser()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Details") },
                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                        onClick = {
                            menuOpen = false
                            onDetails()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
