package com.scriptedgenius.filemanager.ui.screens.external

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.model.SafDocumentItem
import com.scriptedgenius.filemanager.core.model.SafFolderCrumb
import com.scriptedgenius.filemanager.core.model.SafLoadResult
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.ConfigureDriveDialog
import com.scriptedgenius.filemanager.ui.components.RemoveDriveConfirmDialog
import com.scriptedgenius.filemanager.ui.components.providerAccentColor
import com.scriptedgenius.filemanager.ui.components.providerIcon
import com.scriptedgenius.filemanager.ui.theme.CatApk
import com.scriptedgenius.filemanager.ui.theme.CatArchive
import com.scriptedgenius.filemanager.ui.theme.CatAudio
import com.scriptedgenius.filemanager.ui.theme.CatCode
import com.scriptedgenius.filemanager.ui.theme.CatDocuments
import com.scriptedgenius.filemanager.ui.theme.CatFolder
import com.scriptedgenius.filemanager.ui.theme.CatImages
import com.scriptedgenius.filemanager.ui.theme.CatVideo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalDriveBrowserScreen(
    viewModel: FileManagerViewModel,
    driveId: String,
    onBack: () -> Unit
) {
    val drives by viewModel.externalDrives.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val drive = remember(drives, driveId) { drives.firstOrNull { it.id == driveId } }
    val scope = rememberCoroutineScope()

    var crumbs by remember(driveId) { mutableStateOf<List<SafFolderCrumb>>(emptyList()) }
    var loadResult by remember { mutableStateOf<SafLoadResult?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var filterQuery by remember { mutableStateOf("") }
    var showFilterBar by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }

    var activeSheetDoc by remember { mutableStateOf<SafDocumentItem?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameDoc by remember { mutableStateOf<SafDocumentItem?>(null) }
    var deleteDoc by remember { mutableStateOf<SafDocumentItem?>(null) }
    var detailsDoc by remember { mutableStateOf<SafDocumentItem?>(null) }
    var showEditDriveDialog by remember { mutableStateOf(false) }
    var showRemoveDriveDialog by remember { mutableStateOf(false) }
    var copyingLabel by remember { mutableStateOf<String?>(null) }

    val reconnectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val treeUri = data?.data
        if (treeUri != null && drive != null) {
            viewModel.reconnectExternalDrive(drive.id, treeUri, data.flags)
            crumbs = emptyList()
            reloadKey++
        }
    }

    val launchReconnect: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
        reconnectLauncher.launch(intent)
    }

    BackHandler {
        if (crumbs.size > 1) {
            crumbs = crumbs.dropLast(1)
        } else {
            onBack()
        }
    }

    LaunchedEffect(drive?.treeUri, crumbs.lastOrNull()?.documentId, prefs.showHiddenFiles, reloadKey) {
        val activeDrive = drive ?: return@LaunchedEffect
        isLoading = true
        val targetDocId = crumbs.lastOrNull()?.documentId
        val result = viewModel.loadExternalDriveChildren(
            treeUriString = activeDrive.treeUri,
            parentDocumentId = targetDocId,
            showHidden = prefs.showHiddenFiles
        )
        loadResult = result
        if (result is SafLoadResult.Success && crumbs.isEmpty()) {
            crumbs = listOf(SafFolderCrumb(result.parentDocumentId, activeDrive.label))
        }
        isLoading = false
    }

    val displayedItems = remember(loadResult, filterQuery, prefs.sortOption, prefs.sortOrder) {
        val raw = (loadResult as? SafLoadResult.Success)?.items.orEmpty()
        val filtered = if (filterQuery.isBlank()) {
            raw
        } else {
            raw.filter { it.name.contains(filterQuery.trim(), ignoreCase = true) }
        }
        val comparator = when (prefs.sortOption) {
            SortOption.NAME -> compareBy<SafDocumentItem> { it.name.lowercase() }
            SortOption.DATE -> compareBy<SafDocumentItem> { it.lastModifiedMs }
            SortOption.SIZE -> compareBy<SafDocumentItem> { it.sizeBytes }
            SortOption.TYPE -> compareBy<SafDocumentItem> { it.extension.ifBlank { it.mimeType } }.thenBy { it.name.lowercase() }
        }
        val ordered = if (prefs.sortOrder == SortOrder.ASC) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
        ordered.sortedByDescending { it.isDirectory }
    }

    val canCreateHere = (loadResult as? SafLoadResult.Success)?.canCreateChild == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (drive == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LinkOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Drive no longer available",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onBack) {
                    Text("Go back")
                }
            }
            return@Box
        }

        val accent = providerAccentColor(drive.provider)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        if (crumbs.size > 1) crumbs = crumbs.dropLast(1) else onBack()
                    },
                    modifier = Modifier.testTag("external_drive_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = providerIcon(drive.provider),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = drive.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = drive.provider.label + if (!drive.canWrite && drive.isAccessible) " • Read-only" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        showFilterBar = !showFilterBar
                        if (!showFilterBar) filterQuery = ""
                    },
                    modifier = Modifier.testTag("external_drive_filter_toggle")
                ) {
                    Icon(
                        imageVector = if (showFilterBar) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Filter folder"
                    )
                }

                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort options"
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        option.label + if (prefs.sortOption == option) {
                                            if (prefs.sortOrder == SortOrder.ASC) " ↑" else " ↓"
                                        } else ""
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    val nextOrder = if (prefs.sortOption == option) {
                                        if (prefs.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
                                    } else SortOrder.ASC
                                    viewModel.setSort(option, nextOrder)
                                }
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More options"
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (prefs.viewMode == ViewMode.LIST) "Grid view" else "List view") },
                            leadingIcon = {
                                Icon(
                                    if (prefs.viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                    null
                                )
                            },
                            onClick = {
                                overflowExpanded = false
                                viewModel.toggleViewMode()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                            onClick = {
                                overflowExpanded = false
                                reloadKey++
                            }
                        )
                        if (canCreateHere) {
                            DropdownMenuItem(
                                text = { Text("New folder") },
                                leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                                onClick = {
                                    overflowExpanded = false
                                    showCreateFolderDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Edit label & type") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                            onClick = {
                                overflowExpanded = false
                                showEditDriveDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reconnect access") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                            onClick = {
                                overflowExpanded = false
                                launchReconnect()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove drive") },
                            leadingIcon = { Icon(Icons.Outlined.LinkOff, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                overflowExpanded = false
                                showRemoveDriveDialog = true
                            }
                        )
                    }
                }
            }

            if (showFilterBar) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filter items in this folder") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Breadcrumbs
            if (crumbs.isNotEmpty()) {
                LazyRow(
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(crumbs) { index, crumb ->
                        val isLast = index == crumbs.lastIndex
                        TextButton(
                            onClick = {
                                if (!isLast) crumbs = crumbs.take(index + 1)
                            }
                        ) {
                            Text(
                                text = crumb.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isLast) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (copyingLabel != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = "Copying $copyingLabel to Downloads...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isLoading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    loadResult is SafLoadResult.AccessRevoked -> {
                        val message = (loadResult as SafLoadResult.AccessRevoked).message
                        DriveMessageState(
                            icon = Icons.Rounded.WarningAmber,
                            tint = MaterialTheme.colorScheme.error,
                            title = "Drive access expired",
                            subtitle = message,
                            actionLabel = "Reconnect drive",
                            onAction = launchReconnect
                        )
                    }

                    loadResult is SafLoadResult.Error -> {
                        val message = (loadResult as SafLoadResult.Error).message
                        DriveMessageState(
                            icon = Icons.Rounded.WarningAmber,
                            tint = MaterialTheme.colorScheme.error,
                            title = "Couldn't load folder",
                            subtitle = message,
                            actionLabel = "Retry",
                            onAction = { reloadKey++ }
                        )
                    }

                    displayedItems.isEmpty() -> {
                        DriveMessageState(
                            icon = Icons.Rounded.Folder,
                            tint = accent,
                            title = if (filterQuery.isNotBlank()) "No matching items" else "This folder is empty",
                            subtitle = if (filterQuery.isNotBlank()) {
                                "Try a different filter term."
                            } else {
                                "Files and subfolders in this drive folder will appear here."
                            },
                            actionLabel = if (filterQuery.isNotBlank()) "Clear filter" else "Refresh",
                            onAction = {
                                if (filterQuery.isNotBlank()) filterQuery = "" else reloadKey++
                            }
                        )
                    }

                    prefs.viewMode == ViewMode.GRID -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 112.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            gridItems(displayedItems, key = { it.documentId }) { doc ->
                                SafGridTile(
                                    doc = doc,
                                    onClick = {
                                        if (doc.isDirectory) {
                                            crumbs = crumbs + SafFolderCrumb(doc.documentId, doc.name)
                                            filterQuery = ""
                                        } else {
                                            viewModel.openExternalDocument(doc)
                                        }
                                    },
                                    onMore = { activeSheetDoc = doc }
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = if (canCreateHere) 92.dp else 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(displayedItems, key = { it.documentId }) { doc ->
                                SafListRow(
                                    doc = doc,
                                    onClick = {
                                        if (doc.isDirectory) {
                                            crumbs = crumbs + SafFolderCrumb(doc.documentId, doc.name)
                                            filterQuery = ""
                                        } else {
                                            viewModel.openExternalDocument(doc)
                                        }
                                    },
                                    onMore = { activeSheetDoc = doc }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (canCreateHere && !isLoading) {
            FloatingActionButton(
                onClick = { showCreateFolderDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("external_drive_new_folder_fab")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreateNewFolder,
                    contentDescription = "New folder"
                )
            }
        }
    }

    // Item Action Bottom Sheet
    activeSheetDoc?.let { doc ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheetDoc = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    SafDocBadge(doc = doc, sizeDp = 42)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(if (doc.isDirectory) "Folder" else Formatters.formatBytes(doc.sizeBytes))
                                if (doc.lastModifiedMs > 0L) {
                                    append(" • ")
                                    append(Formatters.formatRelativeTime(doc.lastModifiedMs))
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = if (doc.isDirectory) "Open folder" else "Open",
                    onClick = {
                        activeSheetDoc = null
                        if (doc.isDirectory) {
                            crumbs = crumbs + SafFolderCrumb(doc.documentId, doc.name)
                            filterQuery = ""
                        } else {
                            viewModel.openExternalDocument(doc)
                        }
                    }
                )
                if (!doc.isDirectory) {
                    SheetActionRow(
                        icon = Icons.Outlined.Download,
                        label = "Save copy to Downloads",
                        onClick = {
                            activeSheetDoc = null
                            copyingLabel = doc.name
                            scope.launch {
                                viewModel.copyExternalDocToDownloads(doc)
                                copyingLabel = null
                            }
                        }
                    )
                    SheetActionRow(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        onClick = {
                            activeSheetDoc = null
                            viewModel.shareExternalDocument(doc)
                        }
                    )
                }
                if (doc.canRename) {
                    SheetActionRow(
                        icon = Icons.Outlined.DriveFileRenameOutline,
                        label = "Rename",
                        onClick = {
                            activeSheetDoc = null
                            renameDoc = doc
                        }
                    )
                }
                SheetActionRow(
                    icon = Icons.Outlined.Info,
                    label = "Details",
                    onClick = {
                        activeSheetDoc = null
                        detailsDoc = doc
                    }
                )
                if (doc.canDelete) {
                    SheetActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            activeSheetDoc = null
                            deleteDoc = doc
                        }
                    )
                }
            }
        }
    }

    if (showCreateFolderDialog && drive != null && crumbs.isNotEmpty()) {
        SimpleNameDialog(
            title = "New folder",
            initialValue = "",
            confirmText = "Create",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                scope.launch {
                    val ok = viewModel.createExternalFolder(drive.treeUri, crumbs.last().documentId, name)
                    if (ok) reloadKey++
                }
            }
        )
    }

    renameDoc?.let { target ->
        if (drive != null) {
            SimpleNameDialog(
                title = "Rename item",
                initialValue = target.name,
                confirmText = "Rename",
                onDismiss = { renameDoc = null },
                onConfirm = { newName ->
                    renameDoc = null
                    scope.launch {
                        val ok = viewModel.renameExternalDocument(drive.treeUri, target.documentId, newName)
                        if (ok) reloadKey++
                    }
                }
            )
        }
    }

    deleteDoc?.let { target ->
        if (drive != null) {
            AlertDialog(
                onDismissRequest = { deleteDoc = null },
                icon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("Delete \"${target.name}\"?") },
                text = { Text("This deletes the item directly through the drive provider (it bypasses FileCraft's local Recycle Bin).") },
                confirmButton = {
                    Button(
                        onClick = {
                            deleteDoc = null
                            scope.launch {
                                val ok = viewModel.deleteExternalDocument(drive.treeUri, target.documentId)
                                if (ok) reloadKey++
                            }
                        }
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deleteDoc = null }) { Text("Cancel") }
                }
            )
        }
    }

    detailsDoc?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsDoc = null },
            title = { Text(target.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${if (target.isDirectory) "Folder" else target.mimeType}", style = MaterialTheme.typography.bodySmall)
                    if (!target.isDirectory) {
                        Text("Size: ${Formatters.formatBytes(target.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (target.lastModifiedMs > 0L) {
                        Text("Modified: ${Formatters.formatDateTime(target.lastModifiedMs)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Permissions: ${if (target.canRename || target.canDelete) "Writable" else "Read-only"}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsDoc = null }) { Text("Close") }
            }
        )
    }

    if (showEditDriveDialog && drive != null) {
        ConfigureDriveDialog(
            title = "Edit external drive",
            initialLabel = drive.label,
            initialProvider = drive.provider,
            authorityHint = drive.authority,
            confirmButtonText = "Save",
            onDismiss = { showEditDriveDialog = false },
            onConfirm = { label, provider ->
                showEditDriveDialog = false
                viewModel.updateExternalDriveMetadata(drive.id, label, provider)
            }
        )
    }

    if (showRemoveDriveDialog && drive != null) {
        RemoveDriveConfirmDialog(
            driveLabel = drive.label,
            onDismiss = { showRemoveDriveDialog = false },
            onConfirm = {
                showRemoveDriveDialog = false
                viewModel.removeExternalDrive(drive.id)
                onBack()
            }
        )
    }
}

@Composable
private fun SafListRow(
    doc: SafDocumentItem,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
        ) {
            SafDocBadge(doc = doc, sizeDp = 42)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(if (doc.isDirectory) "Folder" else Formatters.formatBytes(doc.sizeBytes))
                        if (doc.lastModifiedMs > 0L) {
                            append(" • ")
                            append(Formatters.formatRelativeTime(doc.lastModifiedMs))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onMore) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Item options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SafGridTile(
    doc: SafDocumentItem,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    SafDocBadge(doc = doc, sizeDp = 48)
                }
                IconButton(
                    onClick = onMore,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = doc.name,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (doc.isDirectory) "Folder" else Formatters.formatBytes(doc.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SafDocBadge(doc: SafDocumentItem, sizeDp: Int) {
    val (icon, tint) = when {
        doc.isDirectory -> Icons.Rounded.Folder to CatFolder
        doc.isPdf -> Icons.Outlined.PictureAsPdf to Color(0xFFDC2626)
        doc.isMarkdown -> Icons.AutoMirrored.Outlined.Article to CatCode
        doc.isImage -> Icons.Outlined.Image to CatImages
        doc.isVideo -> Icons.Outlined.VideoFile to CatVideo
        doc.isAudio -> Icons.Outlined.AudioFile to CatAudio
        doc.isApk -> Icons.Outlined.Android to CatApk
        doc.isArchive -> Icons.Outlined.FolderZip to CatArchive
        doc.isPlainText -> Icons.Outlined.Code to CatDocuments
        doc.isDocument -> Icons.Outlined.Description to CatDocuments
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile to Color(0xFF64748B)
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (doc.isDirectory) "Folder" else "File",
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.54f).dp)
        )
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
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun DriveMessageState(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun SimpleNameDialog(
    title: String,
    initialValue: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                placeholder = { Text("Enter name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (value.isNotBlank()) onConfirm(value.trim()) },
                enabled = Formatters.isValidFileName(value)
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
