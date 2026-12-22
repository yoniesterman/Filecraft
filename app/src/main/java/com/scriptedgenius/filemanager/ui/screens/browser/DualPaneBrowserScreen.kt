package com.scriptedgenius.filemanager.ui.screens.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.data.DirectoryLoadResult
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.FileThumbnail
import com.scriptedgenius.filemanager.ui.theme.LocalDensityMetrics
import java.io.File

@Composable
fun DualPaneBrowserScreen(
    viewModel: FileManagerViewModel,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val rootPath = StorageConstants.INTERNAL_ROOT
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val refreshSignal by viewModel.refreshSignal.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()

    var activePane by remember { mutableIntStateOf(0) }
    var pathA by remember { mutableStateOf(StorageConstants.INTERNAL_ROOT) }
    var pathB by remember { mutableStateOf(StorageConstants.DOWNLOADS_DIR) }

    var itemsA by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var itemsB by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loadingA by remember { mutableStateOf(true) }
    var loadingB by remember { mutableStateOf(true) }
    var errorA by remember { mutableStateOf<String?>(null) }
    var errorB by remember { mutableStateOf<String?>(null) }

    var selectedA by remember { mutableStateOf(setOf<String>()) }
    var selectedB by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(pathA, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder, refreshSignal, shizukuStatus) {
        loadingA = true
        errorA = null
        when (val res = viewModel.loadDirectory(pathA, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder)) {
            is DirectoryLoadResult.Success -> itemsA = res.items
            is DirectoryLoadResult.Error -> {
                itemsA = emptyList()
                errorA = res.message
            }
        }
        loadingA = false
        selectedA = selectedA.intersect(itemsA.map { it.path }.toSet())
    }

    LaunchedEffect(pathB, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder, refreshSignal, shizukuStatus) {
        loadingB = true
        errorB = null
        when (val res = viewModel.loadDirectory(pathB, prefs.showHiddenFiles, prefs.sortOption, prefs.sortOrder)) {
            is DirectoryLoadResult.Success -> itemsB = res.items
            is DirectoryLoadResult.Error -> {
                itemsB = emptyList()
                errorB = res.message
            }
        }
        loadingB = false
        selectedB = selectedB.intersect(itemsB.map { it.path }.toSet())
    }

    BackHandler {
        when {
            activePane == 0 && selectedA.isNotEmpty() -> selectedA = emptySet()
            activePane == 1 && selectedB.isNotEmpty() -> selectedB = emptySet()
            activePane == 0 && pathA != rootPath -> pathA = File(pathA).parent ?: rootPath
            activePane == 1 && pathB != rootPath -> pathB = File(pathB).parent ?: rootPath
            else -> onBack()
        }
    }

    val sourceSelection = if (activePane == 0) selectedA else selectedB
    val targetDir = if (activePane == 0) pathB else pathA

    fun executeCopy() {
        if (sourceSelection.isEmpty()) {
            viewModel.emitToast("Long-press items in the active pane to select for copy.")
            return
        }
        viewModel.copyDirectTo(sourceSelection.toList(), targetDir)
        if (activePane == 0) selectedA = emptySet() else selectedB = emptySet()
    }

    fun executeMove() {
        if (sourceSelection.isEmpty()) {
            viewModel.emitToast("Long-press items in the active pane to select for move.")
            return
        }
        viewModel.moveDirectTo(sourceSelection.toList(), targetDir)
        if (activePane == 0) selectedA = emptySet() else selectedB = emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("dual_pane_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dual Pane Explorer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (sourceSelection.isEmpty()) {
                        "Long-press items to select for quick transfer"
                    } else {
                        "${sourceSelection.size} selected → ${Formatters.folderDisplayName(targetDir, rootPath)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    val tmp = pathA
                    pathA = pathB
                    pathB = tmp
                    selectedA = emptySet()
                    selectedB = emptySet()
                },
                modifier = Modifier.testTag("dual_pane_swap_button")
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap panes")
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val sideBySide = maxWidth >= 600.dp

            if (sideBySide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    BrowserPane(
                        title = Formatters.folderDisplayName(pathA, rootPath),
                        path = pathA,
                        rootPath = rootPath,
                        items = itemsA,
                        selectedPaths = selectedA,
                        isActive = activePane == 0,
                        isLoading = loadingA,
                        errorMessage = errorA,
                        onFocus = { activePane = 0 },
                        onNavigateUp = {
                            if (pathA != rootPath) {
                                pathA = File(pathA).parent ?: rootPath
                                selectedA = emptySet()
                            }
                        },
                        onItemClick = { item ->
                            activePane = 0
                            when {
                                selectedA.isNotEmpty() -> {
                                    selectedA = if (item.path in selectedA) selectedA - item.path else selectedA + item.path
                                }
                                item.isDirectory -> pathA = item.path
                                else -> onOpenFile(item)
                            }
                        },
                        onItemLongClick = { item ->
                            activePane = 0
                            selectedA = if (item.path in selectedA) selectedA - item.path else selectedA + item.path
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // Center Transfer Rail
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        val dirIcon = if (activePane == 0) {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        } else {
                            Icons.AutoMirrored.Rounded.ArrowBack
                        }
                        Icon(
                            imageVector = dirIcon,
                            contentDescription = "Transfer direction",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalIconButton(
                            onClick = ::executeCopy,
                            enabled = sourceSelection.isNotEmpty(),
                            modifier = Modifier.testTag("dual_pane_copy_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy to other pane")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        FilledTonalIconButton(
                            onClick = ::executeMove,
                            enabled = sourceSelection.isNotEmpty(),
                            modifier = Modifier.testTag("dual_pane_move_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move to other pane")
                        }
                    }

                    BrowserPane(
                        title = Formatters.folderDisplayName(pathB, rootPath),
                        path = pathB,
                        rootPath = rootPath,
                        items = itemsB,
                        selectedPaths = selectedB,
                        isActive = activePane == 1,
                        isLoading = loadingB,
                        errorMessage = errorB,
                        onFocus = { activePane = 1 },
                        onNavigateUp = {
                            if (pathB != rootPath) {
                                pathB = File(pathB).parent ?: rootPath
                                selectedB = emptySet()
                            }
                        },
                        onItemClick = { item ->
                            activePane = 1
                            when {
                                selectedB.isNotEmpty() -> {
                                    selectedB = if (item.path in selectedB) selectedB - item.path else selectedB + item.path
                                }
                                item.isDirectory -> pathB = item.path
                                else -> onOpenFile(item)
                            }
                        },
                        onItemLongClick = { item ->
                            activePane = 1
                            selectedB = if (item.path in selectedB) selectedB - item.path else selectedB + item.path
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    BrowserPane(
                        title = Formatters.folderDisplayName(pathA, rootPath),
                        path = pathA,
                        rootPath = rootPath,
                        items = itemsA,
                        selectedPaths = selectedA,
                        isActive = activePane == 0,
                        isLoading = loadingA,
                        errorMessage = errorA,
                        onFocus = { activePane = 0 },
                        onNavigateUp = {
                            if (pathA != rootPath) {
                                pathA = File(pathA).parent ?: rootPath
                                selectedA = emptySet()
                            }
                        },
                        onItemClick = { item ->
                            activePane = 0
                            when {
                                selectedA.isNotEmpty() -> {
                                    selectedA = if (item.path in selectedA) selectedA - item.path else selectedA + item.path
                                }
                                item.isDirectory -> pathA = item.path
                                else -> onOpenFile(item)
                            }
                        },
                        onItemLongClick = { item ->
                            activePane = 0
                            selectedA = if (item.path in selectedA) selectedA - item.path else selectedA + item.path
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    // Horizontal Transfer Bar
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (activePane == 0) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = "Transfer direction",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (sourceSelection.isEmpty()) {
                                    "Select items to transfer"
                                } else {
                                    "Transfer ${sourceSelection.size} item(s)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalIconButton(
                                onClick = ::executeCopy,
                                enabled = sourceSelection.isNotEmpty(),
                                modifier = Modifier.testTag("dual_pane_copy_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy to other pane")
                            }
                            FilledTonalIconButton(
                                onClick = ::executeMove,
                                enabled = sourceSelection.isNotEmpty(),
                                modifier = Modifier.testTag("dual_pane_move_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move to other pane")
                            }
                            IconButton(
                                onClick = {
                                    val tmp = pathA
                                    pathA = pathB
                                    pathB = tmp
                                    selectedA = emptySet()
                                    selectedB = emptySet()
                                }
                            ) {
                                Icon(Icons.Outlined.SwapVert, contentDescription = "Swap top and bottom panes")
                            }
                        }
                    }

                    BrowserPane(
                        title = Formatters.folderDisplayName(pathB, rootPath),
                        path = pathB,
                        rootPath = rootPath,
                        items = itemsB,
                        selectedPaths = selectedB,
                        isActive = activePane == 1,
                        isLoading = loadingB,
                        errorMessage = errorB,
                        onFocus = { activePane = 1 },
                        onNavigateUp = {
                            if (pathB != rootPath) {
                                pathB = File(pathB).parent ?: rootPath
                                selectedB = emptySet()
                            }
                        },
                        onItemClick = { item ->
                            activePane = 1
                            when {
                                selectedB.isNotEmpty() -> {
                                    selectedB = if (item.path in selectedB) selectedB - item.path else selectedB + item.path
                                }
                                item.isDirectory -> pathB = item.path
                                else -> onOpenFile(item)
                            }
                        },
                        onItemLongClick = { item ->
                            activePane = 1
                            selectedB = if (item.path in selectedB) selectedB - item.path else selectedB + item.path
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowserPane(
    title: String,
    path: String,
    rootPath: String,
    items: List<FileItem>,
    selectedPaths: Set<String>,
    isActive: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onFocus: () -> Unit,
    onNavigateUp: () -> Unit,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: (FileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensityMetrics.current
    val haptics = LocalHapticFeedback.current
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onFocus)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pane Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                        }
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = onNavigateUp,
                    enabled = path != rootPath
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Up one folder",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedPaths.isNotEmpty()) {
                            "${selectedPaths.size} selected"
                        } else {
                            "${items.size} item${if (items.size == 1) "" else "s"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(28.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                    errorMessage != null -> {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp)
                        )
                    }
                    items.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Empty folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(density.itemSpacing.coerceAtMost(4.dp)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = items,
                                key = { it.path },
                                contentType = { it.isDirectory }
                            ) { item ->
                                val selected = item.path in selectedPaths
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = { onItemClick(item) },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onItemLongClick(item)
                                            }
                                        )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        FileThumbnail(
                                            item = item,
                                            size = 32.dp,
                                            cornerRadius = 8.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (item.isDirectory) "Folder" else Formatters.formatBytes(item.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        if (selectedPaths.isNotEmpty()) {
                                            Icon(
                                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
