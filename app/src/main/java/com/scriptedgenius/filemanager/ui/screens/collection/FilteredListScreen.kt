package com.scriptedgenius.filemanager.ui.screens.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.foundation.clickable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.model.FileCategory
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.RecommendationKind
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.model.sortFileItems
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.BatchRenameDialog
import com.scriptedgenius.filemanager.ui.components.DeleteConfirmDialog
import com.scriptedgenius.filemanager.ui.components.FileActionSheet
import com.scriptedgenius.filemanager.ui.components.FileDetailsDialog
import com.scriptedgenius.filemanager.ui.components.FileGridCard
import com.scriptedgenius.filemanager.ui.components.FileListRow
import com.scriptedgenius.filemanager.ui.components.MultiSelectBottomBar
import com.scriptedgenius.filemanager.ui.components.SortOptionsSheet
import com.scriptedgenius.filemanager.ui.components.StorageBreakdownCard
import com.scriptedgenius.filemanager.ui.components.TextInputDialog

@Composable
fun FilteredListScreen(
    viewModel: FileManagerViewModel,
    collectionType: String, // "category", "filter", "recommendation"
    collectionKey: String,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onSwitchSmartFilter: (SmartFilter) -> Unit
) {
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val storageOverview by viewModel.storageOverview.collectAsStateWithLifecycle()
    val categoryStats by viewModel.categoryStats.collectAsStateWithLifecycle()

    val title = remember(collectionType, collectionKey) {
        when (collectionType) {
            "category" -> runCatching { FileCategory.valueOf(collectionKey).label }.getOrDefault("Category")
            "filter" -> runCatching { SmartFilter.valueOf(collectionKey).label }.getOrDefault("Smart View")
            "recommendation" -> runCatching { RecommendationKind.valueOf(collectionKey).title }.getOrDefault("Cleanup")
            else -> "Files"
        }
    }

    val subtitle = remember(collectionType, collectionKey) {
        when (collectionType) {
            "recommendation" -> runCatching { RecommendationKind.valueOf(collectionKey).subtitle }.getOrDefault("")
            else -> ""
        }
    }

    val flow = remember(collectionType, collectionKey) {
        when (collectionType) {
            "category" -> {
                val cat = runCatching { FileCategory.valueOf(collectionKey) }.getOrDefault(FileCategory.DOWNLOADS)
                viewModel.observeCategory(cat)
            }
            "filter" -> {
                val filter = runCatching { SmartFilter.valueOf(collectionKey) }.getOrDefault(SmartFilter.MOST_RECENT)
                viewModel.observeSmartFilter(filter)
            }
            else -> {
                val kind = runCatching { RecommendationKind.valueOf(collectionKey) }
                    .getOrDefault(RecommendationKind.LARGE_FILES)
                viewModel.observeRecommendation(kind)
            }
        }
    }

    val rawItems by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val defaultSort = remember(collectionType, collectionKey) {
        when {
            collectionType == "recommendation" && collectionKey == RecommendationKind.LARGE_FILES.name ->
                SortOption.SIZE to SortOrder.DESC
            collectionType == "recommendation" && collectionKey == RecommendationKind.OLD_DOWNLOADS.name ->
                SortOption.DATE to SortOrder.ASC
            else -> SortOption.DATE to SortOrder.DESC
        }
    }
    var sortOption by remember(collectionType, collectionKey) { mutableStateOf(defaultSort.first) }
    var sortOrder by remember(collectionType, collectionKey) { mutableStateOf(defaultSort.second) }
    var showSortSheet by remember { mutableStateOf(false) }

    val items = remember(rawItems, sortOption, sortOrder) {
        sortFileItems(rawItems, sortOption, sortOrder)
    }
    val totalBytes = remember(items) { items.sumOf { it.sizeBytes } }

    LaunchedEffect(collectionType, collectionKey) {
        val isRecentOrDownload = (collectionType == "category" && collectionKey == FileCategory.DOWNLOADS.name) ||
            (collectionType == "filter" && collectionKey in setOf(
                SmartFilter.JUST_DOWNLOADED.name,
                SmartFilter.MOST_RECENT.name,
                SmartFilter.THIS_WEEK.name
            ))
        if (isRecentOrDownload) {
            viewModel.refreshRecentDownloadsNow()
        }
    }

    var selectedPaths by remember { mutableStateOf(setOf<String>()) }
    val selectionMode = selectedPaths.isNotEmpty()

    var activeSheetItem by remember { mutableStateOf<FileItem?>(null) }
    var renameItem by remember { mutableStateOf<FileItem?>(null) }
    var zipTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var extractTarget by remember { mutableStateOf<FileItem?>(null) }
    var batchRenameTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var detailsItem by remember { mutableStateOf<FileItem?>(null) }

    val showQuickFilterChips = collectionType == "filter" ||
        (collectionType == "category" && collectionKey == FileCategory.DOWNLOADS.name)

    BackHandler {
        if (selectionMode) selectedPaths = emptySet() else onBack()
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
                        selectedPaths = if (selectedPaths.size == items.size) emptySet()
                        else items.map { it.path }.toSet()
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
                        modifier = Modifier.testTag("filtered_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${items.size} item${if (items.size == 1) "" else "s"} • ${Formatters.formatBytes(totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (showQuickFilterChips) {
                        IconButton(
                            onClick = { viewModel.refreshRecentDownloadsNow() },
                            modifier = Modifier.testTag("filtered_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh recent downloads"
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSortSheet = true },
                        modifier = Modifier.testTag("filtered_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = "Sort files"
                        )
                    }
                    IconButton(onClick = viewModel::toggleViewMode) {
                        Icon(
                            imageVector = if (prefs.viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.Outlined.ViewList,
                            contentDescription = "Toggle list/grid view"
                        )
                    }
                }
            }

            // Smart Sorting Quick Filter Chips inside Recent/Downloads views
            if (showQuickFilterChips && !selectionMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    listOf(
                        SmartFilter.THIS_WEEK,
                        SmartFilter.MOST_RECENT,
                        SmartFilter.JUST_DOWNLOADED
                    ).forEach { chipFilter ->
                        val selected = collectionType == "filter" && collectionKey == chipFilter.name
                        FilterChip(
                            selected = selected,
                            onClick = { onSwitchSmartFilter(chipFilter) },
                            label = { Text(chipFilter.label) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Active sort indicator row
            if (!selectionMode && items.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showSortSheet = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("filtered_active_sort_chip")
                    ) {
                        Icon(
                            imageVector = if (sortOrder == SortOrder.ASC) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = if (sortOrder == SortOrder.ASC) "Ascending" else "Descending",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sorted by ${sortOption.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Summary banner on Recommendation screens
            if (collectionType == "recommendation" && items.isNotEmpty() && !selectionMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Long-press items to Delete, Move, or Archive to ZIP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatBytes(totalBytes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    if (collectionType == "recommendation") {
                        item(key = "storage_breakdown_empty") {
                            StorageBreakdownCard(
                                overview = storageOverview,
                                categoryStats = categoryStats
                            )
                        }
                    }
                    item(key = "all_clean_empty") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "All clean!",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "No matching files found in this view.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (prefs.viewMode == ViewMode.LIST || collectionType == "recommendation") {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (selectionMode) 96.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    if (collectionType == "recommendation" && !selectionMode) {
                        item(key = "storage_breakdown_chart") {
                            StorageBreakdownCard(
                                overview = storageOverview,
                                categoryStats = categoryStats,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                    items(
                        items = items,
                        key = { "${it.duplicateGroupTag ?: ""}_${it.path}" },
                        contentType = { it.isDirectory }
                    ) { item ->
                        FileListRow(
                            item = item,
                            isSelected = item.path in selectedPaths,
                            selectionMode = selectionMode,
                            showFolderBadge = true,
                            onClick = {
                                if (selectionMode) {
                                    selectedPaths = if (item.path in selectedPaths) selectedPaths - item.path
                                    else selectedPaths + item.path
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
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (selectionMode) 96.dp else 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    items(
                        items = items,
                        key = { it.path },
                        contentType = { it.isDirectory }
                    ) { item ->
                        FileGridCard(
                            item = item,
                            isSelected = item.path in selectedPaths,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    selectedPaths = if (item.path in selectedPaths) selectedPaths - item.path
                                    else selectedPaths + item.path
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

        if (selectionMode) {
            val selectedItems = items.filter { it.path in selectedPaths }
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
            "cleanup_archive.zip"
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

    if (showSortSheet) {
        SortOptionsSheet(
            currentOption = sortOption,
            currentOrder = sortOrder,
            onSelect = { nextOption, nextOrder ->
                sortOption = nextOption
                sortOrder = nextOrder
                viewModel.setSort(nextOption, nextOrder)
            },
            onDismiss = { showSortSheet = false }
        )
    }
}
