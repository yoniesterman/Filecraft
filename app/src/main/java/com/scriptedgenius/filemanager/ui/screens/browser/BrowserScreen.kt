package com.scriptedgenius.filemanager.ui.screens.browser

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import com.scriptedgenius.filemanager.core.shizuku.ShizukuStatus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.data.DirectoryLoadResult
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.BatchRenameDialog
import com.scriptedgenius.filemanager.ui.components.ClassicExplorerHeader
import com.scriptedgenius.filemanager.ui.components.ClassicExplorerRow
import com.scriptedgenius.filemanager.ui.components.ClipboardPasteBar
import com.scriptedgenius.filemanager.ui.components.DeleteConfirmDialog
import com.scriptedgenius.filemanager.ui.components.FileActionSheet
import com.scriptedgenius.filemanager.ui.components.FileDetailsDialog
import com.scriptedgenius.filemanager.ui.components.FileGridCard
import com.scriptedgenius.filemanager.ui.components.FileListRow
import com.scriptedgenius.filemanager.ui.components.MultiSelectBottomBar
import com.scriptedgenius.filemanager.ui.components.SortOptionsSheet
import com.scriptedgenius.filemanager.ui.components.TextInputDialog
import com.scriptedgenius.filemanager.ui.theme.CatPinned
import com.scriptedgenius.filemanager.ui.theme.LocalAppearanceState
import com.scriptedgenius.filemanager.ui.theme.LocalDensityMetrics
import com.scriptedgenius.filemanager.ui.theme.LocalLeftHandedMode
import com.scriptedgenius.filemanager.core.prefs.LayoutMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: FileManagerViewModel,
    initialPath: String,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val rootPath = StorageConstants.INTERNAL_ROOT
    var currentPath by remember(initialPath) {
        mutableStateOf(initialPath.ifBlank { rootPath })
    }

    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceState.current
    val density = LocalDensityMetrics.current
    val isLeftHanded = LocalLeftHandedMode.current
    val clipboard by viewModel.clipboard.collectAsStateWithLifecycle()
    val refreshSignal by viewModel.refreshSignal.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()

    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRestricted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var inlineQuery by remember { mutableStateOf("") }
    var showInlineSearch by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    var selectedPaths by remember { mutableStateOf(setOf<String>()) }
    val selectionMode = selectedPaths.isNotEmpty()

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var activeSheetItem by remember { mutableStateOf<FileItem?>(null) }
    var renameItem by remember { mutableStateOf<FileItem?>(null) }
    var zipTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var extractTarget by remember { mutableStateOf<FileItem?>(null) }
    var batchRenameTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var detailsItem by remember { mutableStateOf<FileItem?>(null) }
    var detailsFolderSize by remember { mutableStateOf<Long?>(null) }

    val isCurrentPinned = currentPath in prefs.pinnedFolders
    val inRestrictedTree = StorageConstants.isRestrictedPath(currentPath)

    LaunchedEffect(currentPath, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder, refreshSignal, shizukuStatus) {
        isLoading = true
        errorMessage = null
        when (val result = viewModel.loadDirectory(currentPath, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder)) {
            is DirectoryLoadResult.Success -> {
                items = result.items
                isRestricted = result.isRestricted
            }
            is DirectoryLoadResult.Error -> {
                items = emptyList()
                isRestricted = result.isRestricted
                errorMessage = result.message
            }
        }
        isLoading = false
        selectedPaths = selectedPaths.intersect(items.map { it.path }.toSet())
    }

    LaunchedEffect(detailsItem) {
        val target = detailsItem
        detailsFolderSize = if (target != null && target.isDirectory) {
            viewModel.computeFolderSize(target.path)
        } else null
    }

    val filteredItems = remember(items, inlineQuery) {
        if (inlineQuery.isBlank()) items
        else items.filter { it.name.contains(inlineQuery.trim(), ignoreCase = true) }
    }

    fun stepUpOrExit() {
        when {
            selectionMode -> selectedPaths = emptySet()
            showInlineSearch -> {
                showInlineSearch = false
                inlineQuery = ""
            }
            currentPath != rootPath && currentPath.startsWith(rootPath) -> {
                val parent = File(currentPath).parent ?: rootPath
                currentPath = if (parent.startsWith(rootPath)) parent else rootPath
            }
            else -> onBack()
        }
    }

    BackHandler { stepUpOrExit() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top App Bar
            if (selectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = { selectedPaths = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Exit selection")
                    }
                    Text(
                        text = "${selectedPaths.size} selected",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        selectedPaths = if (selectedPaths.size == filteredItems.size) {
                            emptySet()
                        } else {
                            filteredItems.map { it.path }.toSet()
                        }
                    }) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = "Select all")
                    }
                }
            } else {
                val overflowMenu: @Composable () -> Unit = {
                    Box {
                        IconButton(onClick = { overflowExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort by...") },
                                leadingIcon = { Icon(Icons.Outlined.Sort, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    showSortSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (prefs.viewMode == ViewMode.LIST) "Grid view" else "List view")
                                },
                                leadingIcon = {
                                    Icon(
                                        if (prefs.viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.Outlined.ViewList,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    viewModel.toggleViewMode()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (prefs.showHiddenFiles) "Hide hidden files" else "Show hidden files")
                                },
                                leadingIcon = {
                                    Icon(
                                        if (prefs.showHiddenFiles) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    viewModel.setShowHiddenFiles(!prefs.showHiddenFiles)
                                }
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    if (isLeftHanded) {
                        overflowMenu()
                    }
                    IconButton(
                        onClick = { stepUpOrExit() },
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Formatters.folderDisplayName(currentPath, rootPath),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${filteredItems.size} item${if (filteredItems.size == 1) "" else "s"}")
                                if (inRestrictedTree && shizukuStatus == ShizukuStatus.READY) {
                                    append(" • Shizuku")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (inRestrictedTree && shizukuStatus == ShizukuStatus.READY) {
                                Color(0xFF16A34A)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = { viewModel.togglePinnedFolder(currentPath) },
                        modifier = Modifier.testTag("browser_pin_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isCurrentPinned) "Unpin folder" else "Pin folder",
                            tint = if (isCurrentPinned) CatPinned else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showInlineSearch = !showInlineSearch }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Filter folder")
                    }
                    if (!isLeftHanded) {
                        overflowMenu()
                    }
                }
            }

            // Optional inline folder search
            if (showInlineSearch && !selectionMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    TextField(
                        value = inlineQuery,
                        onValueChange = { inlineQuery = it },
                        placeholder = { Text("Filter current folder...") },
                        singleLine = true,
                        trailingIcon = {
                            if (inlineQuery.isNotEmpty()) {
                                IconButton(onClick = { inlineQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Breadcrumbs
            BreadcrumbBar(
                currentPath = currentPath,
                rootPath = rootPath,
                onNavigate = { target ->
                    selectedPaths = emptySet()
                    currentPath = target
                }
            )

            // Main Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    isRestricted -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(28.dp)
                                .testTag("shizuku_restricted_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Shizuku required (${shizukuStatus.label})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = shizukuStatus.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            when (shizukuStatus) {
                                ShizukuStatus.PERMISSION_REQUIRED -> {
                                    Button(
                                        onClick = viewModel::requestShizukuPermission,
                                        modifier = Modifier.testTag("browser_shizuku_grant")
                                    ) {
                                        Text("Grant Shizuku Permission")
                                    }
                                }
                                ShizukuStatus.READY -> {
                                    OutlinedButton(onClick = viewModel::reconnectShizuku) {
                                        Text("Retry Folder")
                                    }
                                }
                                else -> {
                                    OutlinedButton(
                                        onClick = viewModel::reconnectShizuku,
                                        modifier = Modifier.testTag("browser_shizuku_retry")
                                    ) {
                                        Text("Retry Connection")
                                    }
                                }
                            }
                        }
                    }
                    errorMessage != null -> {
                        Text(
                            text = errorMessage ?: "Error loading folder",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                        )
                    }
                    filteredItems.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "This folder is empty",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + to create a new folder or navigate back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    appearance.layoutMode == LayoutMode.CLASSIC_EXPLORER && prefs.viewMode == ViewMode.LIST -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ClassicExplorerHeader()
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = if (selectionMode || !clipboard.isEmpty) 112.dp else 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(density.itemSpacing.coerceAtMost(4.dp)),
                                modifier = Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                items(
                                    items = filteredItems,
                                    key = { it.path },
                                    contentType = { it.isDirectory }
                                ) { item ->
                                    ClassicExplorerRow(
                                        item = item,
                                        isSelected = item.path in selectedPaths,
                                        selectionMode = selectionMode,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedPaths = if (item.path in selectedPaths) {
                                                    selectedPaths - item.path
                                                } else {
                                                    selectedPaths + item.path
                                                }
                                            } else if (item.isDirectory) {
                                                currentPath = item.path
                                            } else if (item.isZip) {
                                                extractTarget = item
                                            } else {
                                                onOpenFile(item)
                                            }
                                        },
                                        onLongClick = { selectedPaths = selectedPaths + item.path },
                                        onMoreClick = { activeSheetItem = item }
                                    )
                                }
                            }
                        }
                    }
                    prefs.viewMode == ViewMode.LIST -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (selectionMode || !clipboard.isEmpty) 112.dp else 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(density.itemSpacing),
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            items(
                                items = filteredItems,
                                key = { it.path },
                                contentType = { it.isDirectory }
                            ) { item ->
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        val triggerValue = if (isLeftHanded) {
                                            SwipeToDismissBoxValue.StartToEnd
                                        } else {
                                            SwipeToDismissBoxValue.EndToStart
                                        }
                                        if (value == triggerValue && !selectionMode && !inRestrictedTree) {
                                            viewModel.deleteItems(listOf(item.path))
                                        }
                                        false
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = isLeftHanded && !selectionMode && !inRestrictedTree,
                                    enableDismissFromEndToStart = !isLeftHanded && !selectionMode && !inRestrictedTree,
                                    backgroundContent = {
                                        Box(
                                            contentAlignment = if (isLeftHanded) Alignment.CenterStart else Alignment.CenterEnd,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(MaterialTheme.colorScheme.errorContainer)
                                                .padding(horizontal = 20.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Move to Recycle Bin",
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                ) {
                                    FileListRow(
                                        item = item,
                                        isSelected = item.path in selectedPaths,
                                        selectionMode = selectionMode,
                                        isPinned = item.path in prefs.pinnedFolders,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedPaths = if (item.path in selectedPaths) {
                                                    selectedPaths - item.path
                                                } else {
                                                    selectedPaths + item.path
                                                }
                                            } else if (item.isDirectory) {
                                                currentPath = item.path
                                            } else if (item.isZip) {
                                                extractTarget = item
                                            } else {
                                                onOpenFile(item)
                                            }
                                        },
                                        onLongClick = { selectedPaths = selectedPaths + item.path },
                                        onMoreClick = { activeSheetItem = item }
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 112.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (selectionMode || !clipboard.isEmpty) 112.dp else 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            items(
                                items = filteredItems,
                                key = { it.path },
                                contentType = { it.isDirectory }
                            ) { item ->
                                FileGridCard(
                                    item = item,
                                    isSelected = item.path in selectedPaths,
                                    selectionMode = selectionMode,
                                    isPinned = item.path in prefs.pinnedFolders,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedPaths = if (item.path in selectedPaths) {
                                                selectedPaths - item.path
                                            } else {
                                                selectedPaths + item.path
                                            }
                                        } else if (item.isDirectory) {
                                            currentPath = item.path
                                        } else if (item.isZip) {
                                            extractTarget = item
                                        } else {
                                            onOpenFile(item)
                                        }
                                    },
                                    onLongClick = { selectedPaths = selectedPaths + item.path },
                                    onMoreClick = { activeSheetItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }

        // FAB for New Folder (mirrored in Left-Handed Mode)
        if (!selectionMode && clipboard.isEmpty && !isRestricted) {
            FloatingActionButton(
                onClick = { showNewFolderDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(if (isLeftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(20.dp)
                    .testTag("new_folder_fab")
            ) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create new folder")
            }
        }

        // Sticky Clipboard Paste/Move bar
        if (!clipboard.isEmpty && !selectionMode) {
            ClipboardPasteBar(
                clipboard = clipboard,
                destinationName = Formatters.folderDisplayName(currentPath, rootPath),
                onPasteHere = { viewModel.executeClipboardIn(currentPath) },
                onCancel = viewModel::clearClipboard,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp)
            )
        }

        // Multi-Select Bottom Bar
        if (selectionMode) {
            val selectedItems = filteredItems.filter { it.path in selectedPaths }
            val hasFilesOnly = selectedItems.isNotEmpty() && selectedItems.none { it.isDirectory }
            MultiSelectBottomBar(
                selectedCount = selectedItems.size,
                hasFilesOnly = hasFilesOnly,
                onCopy = {
                    viewModel.stageCopy(selectedItems.map { it.path })
                    selectedPaths = emptySet()
                },
                onMove = {
                    viewModel.stageMove(selectedItems.map { it.path })
                    selectedPaths = emptySet()
                },
                onQuickEmail = {
                    viewModel.quickSendEmail(selectedItems)
                    selectedPaths = emptySet()
                },
                onQuickSms = {
                    viewModel.quickSendSms(selectedItems)
                    selectedPaths = emptySet()
                },
                onZip = { zipTargets = selectedItems },
                onExtract = if (selectedItems.size == 1 && selectedItems.first().isZip) {
                    { extractTarget = selectedItems.first() }
                } else null,
                onShare = { viewModel.shareFiles(selectedItems) },
                onRename = if (selectedItems.size == 1) {
                    { renameItem = selectedItems.first() }
                } else null,
                onBatchRename = if (selectedItems.size > 1) {
                    { batchRenameTargets = selectedItems }
                } else null,
                onDelete = { deleteTargets = selectedItems },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showSortSheet) {
        SortOptionsSheet(
            currentOption = prefs.sortOption,
            currentOrder = prefs.sortOrder,
            onSelect = viewModel::setSort,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "New folder",
            initialValue = "",
            confirmLabel = "Create",
            placeholder = "Folder name",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                viewModel.createFolder(currentPath, name)
                showNewFolderDialog = false
            }
        )
    }

    activeSheetItem?.let { item ->
        FileActionSheet(
            item = item,
            isPinned = item.path in prefs.pinnedFolders,
            emailAppLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.emailPackage),
            smsAppLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.smsPackage),
            onDismiss = { activeSheetItem = null },
            onOpen = {
                if (item.isDirectory) currentPath = item.path else onOpenFile(item)
            },
            onOpenWithChooser = { viewModel.openWithChooser(item) },
            onShare = { viewModel.shareFiles(listOf(item)) },
            onQuickEmail = { viewModel.quickSendEmail(listOf(item)) },
            onQuickSms = { viewModel.quickSendSms(listOf(item)) },
            onCopy = { viewModel.stageCopy(listOf(item.path)) },
            onMove = { viewModel.stageMove(listOf(item.path)) },
            onRename = { renameItem = item },
            onZip = { zipTargets = listOf(item) },
            onExtract = if (item.isZip) {
                { extractTarget = item }
            } else null,
            onTogglePin = { viewModel.togglePinnedFolder(item.path) },
            onDetails = { detailsItem = item },
            onDelete = { deleteTargets = listOf(item) }
        )
    }

    renameItem?.let { item ->
        TextInputDialog(
            title = "Rename",
            initialValue = item.name,
            confirmLabel = "Rename",
            placeholder = "New name",
            onDismiss = { renameItem = null },
            onConfirm = { newName ->
                viewModel.renameItem(item.path, newName)
                renameItem = null
                selectedPaths = emptySet()
            }
        )
    }

    zipTargets?.let { targets ->
        val defaultName = if (targets.size == 1) {
            "${targets.first().name.substringBeforeLast('.')}.zip"
        } else {
            "archive.zip"
        }
        TextInputDialog(
            title = "Archive to ZIP",
            initialValue = defaultName,
            confirmLabel = "Create ZIP",
            placeholder = "archive.zip",
            onDismiss = { zipTargets = null },
            onConfirm = { name ->
                viewModel.archiveItems(targets.map { it.path }, currentPath, name)
                zipTargets = null
                selectedPaths = emptySet()
            }
        )
    }

    extractTarget?.let { zipItem ->
        val defaultFolder = zipItem.name.substringBeforeLast('.').ifBlank { "extracted" }
        TextInputDialog(
            title = "Extract ZIP",
            initialValue = defaultFolder,
            confirmLabel = "Extract",
            placeholder = "Folder name",
            onDismiss = { extractTarget = null },
            onConfirm = { folderName ->
                viewModel.extractZip(zipItem, folderName, currentPath)
                extractTarget = null
                selectedPaths = emptySet()
            }
        )
    }

    batchRenameTargets?.let { targets ->
        BatchRenameDialog(
            items = targets,
            onDismiss = { batchRenameTargets = null },
            onConfirm = { ops ->
                viewModel.batchRename(ops)
                batchRenameTargets = null
                selectedPaths = emptySet()
            }
        )
    }

    deleteTargets?.let { targets ->
        DeleteConfirmDialog(
            itemCount = targets.size,
            sampleName = targets.firstOrNull()?.name,
            onDismiss = { deleteTargets = null },
            onConfirm = {
                viewModel.deleteItems(targets.map { it.path })
                deleteTargets = null
                selectedPaths = emptySet()
            }
        )
    }

    detailsItem?.let { item ->
        FileDetailsDialog(
            item = item,
            computedFolderSize = detailsFolderSize,
            onDismiss = { detailsItem = null }
        )
    }
}

@Composable
private fun BreadcrumbBar(
    currentPath: String,
    rootPath: String,
    onNavigate: (String) -> Unit
) {
    val scrollState = rememberScrollState()
    val segments = remember(currentPath, rootPath) {
        val list = mutableListOf(Pair("Internal", rootPath))
        if (currentPath.startsWith(rootPath) && currentPath.length > rootPath.length) {
            val relative = currentPath.removePrefix(rootPath).trim('/')
            var built = rootPath
            relative.split('/').filter { it.isNotBlank() }.forEach { part ->
                built = "$built/$part"
                list.add(Pair(part, built))
            }
        }
        list
    }

    LaunchedEffect(segments.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        segments.forEachIndexed { index, (label, path) ->
            val isLast = index == segments.lastIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isLast) { onNavigate(path) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
