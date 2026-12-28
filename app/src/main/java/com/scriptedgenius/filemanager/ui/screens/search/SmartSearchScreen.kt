package com.scriptedgenius.filemanager.ui.screens.search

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.SearchSortOption
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.BatchRenameDialog
import com.scriptedgenius.filemanager.ui.components.DeleteConfirmDialog
import com.scriptedgenius.filemanager.ui.components.FileActionSheet
import com.scriptedgenius.filemanager.ui.components.FileDetailsDialog
import com.scriptedgenius.filemanager.ui.components.FileListRow
import com.scriptedgenius.filemanager.ui.components.MultiSelectBottomBar
import com.scriptedgenius.filemanager.ui.components.TextInputDialog
import com.scriptedgenius.filemanager.ui.theme.LocalDensityMetrics

@Composable
fun SmartSearchScreen(
    viewModel: FileManagerViewModel,
    initialFilter: SmartFilter? = null,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val state by viewModel.smartSearchState.collectAsStateWithLifecycle()
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val density = LocalDensityMetrics.current
    val focusRequester = remember { FocusRequester() }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf(setOf<String>()) }
    val selectionMode = selectedPaths.isNotEmpty()

    var activeSheetItem by remember { mutableStateOf<FileItem?>(null) }
    var renameItem by remember { mutableStateOf<FileItem?>(null) }
    var zipTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var extractTarget by remember { mutableStateOf<FileItem?>(null) }
    var batchRenameTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var detailsItem by remember { mutableStateOf<FileItem?>(null) }

    LaunchedEffect(initialFilter) {
        if (initialFilter != null) {
            viewModel.setInitialSearchFilter(initialFilter)
        } else {
            focusRequester.requestFocus()
        }
    }

    BackHandler {
        if (selectionMode) {
            selectedPaths = emptySet()
        } else {
            onBack()
        }
    }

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
            // Search header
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
                        selectedPaths = if (selectedPaths.size == state.results.size) {
                            emptySet()
                        } else {
                            state.results.map { it.path }.toSet()
                        }
                    }) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = "Select all")
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("search_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.weight(1f)
                    ) {
                        TextField(
                            value = state.query,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text("Search files, extensions, folders...") },
                            singleLine = true,
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("smart_search_input")
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("search_sort_button")
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = "Sort search results")
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            SearchSortOption.entries.forEach { option ->
                                val isSelected = option == state.sortOption
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    leadingIcon = {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = if (state.sortOrder == SortOrder.ASC) {
                                                    Icons.Rounded.ArrowUpward
                                                } else {
                                                    Icons.Rounded.ArrowDownward
                                                },
                                                contentDescription = if (state.sortOrder == SortOrder.ASC) "Ascending" else "Descending",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        viewModel.updateSearchSort(option)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Combined Filter Chips Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                SmartFilter.entries.forEach { filter ->
                    val selected = filter in state.activeFilters
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleSearchFilter(filter) },
                        label = { Text(filter.label, maxLines = 1) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("search_chip_${filter.name.lowercase()}")
                    )
                }
            }

            // Result count & active sort indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${state.results.size} result${if (state.results.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { sortMenuExpanded = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("search_sort_indicator")
                ) {
                    Icon(
                        imageVector = if (state.sortOrder == SortOrder.ASC) {
                            Icons.Rounded.ArrowUpward
                        } else {
                            Icons.Rounded.ArrowDownward
                        },
                        contentDescription = if (state.sortOrder == SortOrder.ASC) "Ascending" else "Descending",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Sorted by ${state.sortOption.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Search Results List
            if (state.results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No matching files found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try a shorter keyword or adjust the filter chips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (selectionMode) 96.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(density.itemSpacing),
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    items(
                        items = state.results,
                        key = { it.path },
                        contentType = { it.isDirectory }
                    ) { item ->
                        FileListRow(
                            item = item,
                            isSelected = item.path in selectedPaths,
                            selectionMode = selectionMode,
                            showFolderBadge = true,
                            onClick = {
                                if (selectionMode) {
                                    selectedPaths = if (item.path in selectedPaths) {
                                        selectedPaths - item.path
                                    } else {
                                        selectedPaths + item.path
                                    }
                                } else if (item.isZip) {
                                    extractTarget = item
                                } else {
                                    onOpenFile(item)
                                }
                            },
                            onLongClick = {
                                selectedPaths = selectedPaths + item.path
                            },
                            onMoreClick = { activeSheetItem = item }
                        )
                    }
                }
            }
        }

        if (selectionMode) {
            val selectedItems = state.results.filter { it.path in selectedPaths }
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

    activeSheetItem?.let { item ->
        FileActionSheet(
            item = item,
            isPinned = item.path in prefs.pinnedFolders,
            emailAppLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.emailPackage),
            smsAppLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.smsPackage),
            onDismiss = { activeSheetItem = null },
            onOpen = { onOpenFile(item) },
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
            "folio_archive.zip"
        }
        val destDir = targets.firstOrNull()?.parentPath ?: StorageConstants.DOWNLOADS_DIR
        TextInputDialog(
            title = "Archive to ZIP",
            initialValue = defaultName,
            confirmLabel = "Create ZIP",
            placeholder = "archive.zip",
            onDismiss = { zipTargets = null },
            onConfirm = { name ->
                viewModel.archiveItems(targets.map { it.path }, destDir, name)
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
                viewModel.extractZip(zipItem, folderName)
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
        FileDetailsDialog(item = item, onDismiss = { detailsItem = null })
    }
}
