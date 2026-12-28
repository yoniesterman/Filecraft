package com.scriptedgenius.filemanager.ui.screens.home

import android.accounts.AccountManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.compose.material.icons.rounded.Key
import com.scriptedgenius.filemanager.core.cloud.CloudAccount
import com.scriptedgenius.filemanager.core.cloud.CloudAuthMode
import com.scriptedgenius.filemanager.core.cloud.CloudProvider
import com.scriptedgenius.filemanager.core.cloud.DeviceGoogleAuthStep
import com.scriptedgenius.filemanager.core.model.CategoryStat
import com.scriptedgenius.filemanager.core.model.ExternalDriveEntry
import com.scriptedgenius.filemanager.core.model.ExternalDriveProvider
import com.scriptedgenius.filemanager.core.model.FileCategory
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.IndexState
import com.scriptedgenius.filemanager.core.model.RecommendationKind
import com.scriptedgenius.filemanager.core.model.RecommendationStat
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.StorageOverview
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.shizuku.ShizukuStatus
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.AddExternalDriveSheet
import com.scriptedgenius.filemanager.ui.components.ClipboardPasteBar
import com.scriptedgenius.filemanager.ui.components.CloudAuthSetupSheet
import com.scriptedgenius.filemanager.ui.components.ConfigureDriveDialog
import com.scriptedgenius.filemanager.ui.components.ExternalDrivesSection
import com.scriptedgenius.filemanager.ui.components.FileActionSheet
import com.scriptedgenius.filemanager.ui.components.FileDetailsDialog
import com.scriptedgenius.filemanager.ui.components.FileListRow
import com.scriptedgenius.filemanager.ui.components.FileThumbnail
import com.scriptedgenius.filemanager.ui.components.DeleteConfirmDialog
import com.scriptedgenius.filemanager.ui.components.RemoveDriveConfirmDialog
import com.scriptedgenius.filemanager.ui.components.StorageBreakdownCard
import com.scriptedgenius.filemanager.ui.components.TextInputDialog
import com.scriptedgenius.filemanager.ui.components.TonalIconBadge
import com.scriptedgenius.filemanager.ui.theme.CatApk
import com.scriptedgenius.filemanager.ui.theme.CatAudio
import com.scriptedgenius.filemanager.ui.theme.CatDocuments
import com.scriptedgenius.filemanager.ui.theme.CatDownloads
import com.scriptedgenius.filemanager.ui.theme.CatImages
import com.scriptedgenius.filemanager.ui.theme.CatPinned
import com.scriptedgenius.filemanager.ui.theme.CatStorage
import com.scriptedgenius.filemanager.ui.theme.CatVideo
import com.scriptedgenius.filemanager.ui.theme.OrigamiGold
import com.scriptedgenius.filemanager.ui.theme.OrigamiSapphire
import com.scriptedgenius.filemanager.ui.theme.OrigamiTeal

import com.scriptedgenius.filemanager.core.prefs.LayoutMode
import com.scriptedgenius.filemanager.ui.theme.LocalDensityMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: FileManagerViewModel,
    onOpenSearch: (SmartFilter?) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenSmartFilter: (SmartFilter) -> Unit,
    onOpenRecommendation: (RecommendationKind) -> Unit,
    onOpenWorkflowSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenDualPane: () -> Unit,
    onOpenExternalDrive: (String) -> Unit,
    onOpenCloudDrive: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val appearance by viewModel.appearanceState.collectAsStateWithLifecycle()
    val externalDrives by viewModel.externalDrives.collectAsStateWithLifecycle()
    val cloudAccounts by viewModel.cloudAccounts.collectAsStateWithLifecycle()
    val customCloudClientIds by viewModel.customCloudClientIds.collectAsStateWithLifecycle()
    val trashCount by viewModel.trashCount.collectAsStateWithLifecycle()
    val trashTotalBytes by viewModel.trashTotalBytes.collectAsStateWithLifecycle()
    val storage by viewModel.storageOverview.collectAsStateWithLifecycle()
    val categories by viewModel.categoryStats.collectAsStateWithLifecycle()
    val recents by viewModel.recentFiles.collectAsStateWithLifecycle()
    val recommendations by viewModel.recommendationStats.collectAsStateWithLifecycle()
    val indexState by viewModel.indexState.collectAsStateWithLifecycle()
    val clipboard by viewModel.clipboard.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()

    var overflowExpanded by remember { mutableStateOf(false) }
    var activeSheetItem by remember { mutableStateOf<FileItem?>(null) }
    var renameItem by remember { mutableStateOf<FileItem?>(null) }
    var zipItem by remember { mutableStateOf<FileItem?>(null) }
    var extractTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteItem by remember { mutableStateOf<FileItem?>(null) }
    var detailsItem by remember { mutableStateOf<FileItem?>(null) }

    // External drive state & SAF launchers
    var showAddDriveSheet by remember { mutableStateOf(false) }
    var selectedDriveProvider by remember { mutableStateOf(ExternalDriveProvider.GOOGLE_DRIVE) }
    var pendingDrive by remember { mutableStateOf<FileManagerViewModel.PendingExternalDrive?>(null) }
    var editingDrive by remember { mutableStateOf<ExternalDriveEntry?>(null) }
    var reconnectingDriveId by remember { mutableStateOf<String?>(null) }
    var removingDrive by remember { mutableStateOf<ExternalDriveEntry?>(null) }
    var renamingCloudAccount by remember { mutableStateOf<CloudAccount?>(null) }
    var removingCloudAccount by remember { mutableStateOf<CloudAccount?>(null) }
    var showAuthSetupSheet by remember { mutableStateOf(false) }
    var authSetupFocusProvider by remember { mutableStateOf<CloudProvider?>(null) }
    var pendingDeviceLabel by remember { mutableStateOf("") }
    var pendingDeviceStep by remember { mutableStateOf<DeviceGoogleAuthStep.NeedsResolution?>(null) }

    val deviceGoogleResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val step = pendingDeviceStep
        pendingDeviceStep = null
        if (step != null) {
            viewModel.handleDeviceGoogleResolution(
                data = result.data,
                accountEmail = step.accountEmail,
                customLabel = step.customLabel,
                reconnectAccountId = step.reconnectAccountId
            )
        }
    }

    val googleAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME).orEmpty()
        val label = pendingDeviceLabel
        pendingDeviceLabel = ""
        if (email.isNotBlank()) {
            viewModel.authorizeDeviceGoogleAccount(
                accountEmail = email,
                customLabel = label,
                onNeedsResolution = { step ->
                    pendingDeviceStep = step
                    deviceGoogleResolutionLauncher.launch(
                        IntentSenderRequest.Builder(step.pendingIntent.intentSender).build()
                    )
                }
            )
        }
    }

    val openDriveTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val treeUri = data?.data
        val targetReconnectId = reconnectingDriveId
        reconnectingDriveId = null
        if (treeUri != null) {
            if (targetReconnectId != null) {
                viewModel.reconnectExternalDrive(targetReconnectId, treeUri, data.flags)
            } else {
                viewModel.prepareExternalDrive(treeUri, data.flags, selectedDriveProvider) { ready ->
                    pendingDrive = ready
                }
            }
        }
    }

    val quickOpenFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.quickOpenSingleCloudUri(uri)
        }
    }

    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPickedUrisToDownloads(uris)
        }
    }

    val isProviderConfiguredReactive: (CloudProvider) -> Boolean = remember(customCloudClientIds) {
        { provider ->
            customCloudClientIds[provider]?.isNotBlank() == true || viewModel.isCloudProviderConfigured(provider)
        }
    }

    val launchTreePicker: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
        openDriveTreeLauncher.launch(intent)
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.06f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.15f, size.height * 0.06f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.22f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.22f)
                )
            }
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top Brand Header + Search Bar + Overflow Menu
            HomeTopBar(
                viewMode = prefs.viewMode,
                showHidden = prefs.showHiddenFiles,
                indexState = indexState,
                overflowExpanded = overflowExpanded,
                onOverflowToggle = { overflowExpanded = it },
                onSearchClick = { onOpenSearch(null) },
                onToggleViewMode = viewModel::toggleViewMode,
                onToggleShowHidden = { viewModel.setShowHiddenFiles(!prefs.showHiddenFiles) },
                onOpenWorkflowSettings = onOpenWorkflowSettings,
                onOpenAppearance = onOpenAppearance,
                onOpenTrash = onOpenTrash,
                onOpenAuthSetup = {
                    authSetupFocusProvider = null
                    showAuthSetupSheet = true
                },
                onReindex = viewModel::triggerReindex
            )

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = if (clipboard.isEmpty) 36.dp else 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Storage Usage Hero Card
                item(key = "storage_hero") {
                    StorageHeroCard(
                        overview = storage,
                        indexState = indexState,
                        onClick = { onOpenFolder(StorageConstants.INTERNAL_ROOT) }
                    )
                }

                // External & Cloud Drives (Google Drive, Dropbox, OneDrive, USB/SD, NAS)
                item(key = "external_drives_section") {
                    ExternalDrivesSection(
                        cloudAccounts = cloudAccounts,
                        drives = externalDrives,
                        onAddDriveClick = { showAddDriveSheet = true },
                        onOpenAuthSetup = {
                            authSetupFocusProvider = null
                            showAuthSetupSheet = true
                        },
                        onOpenNativePicker = {
                            quickOpenFileLauncher.launch(arrayOf("*/*"))
                        },
                        onOpenCloudAccount = { account -> onOpenCloudDrive(account.id) },
                        onEditCloudAccount = { account -> renamingCloudAccount = account },
                        onReconnectCloudAccount = { account ->
                            if (account.authMode == CloudAuthMode.DEVICE_ACCOUNT) {
                                viewModel.authorizeDeviceGoogleAccount(
                                    accountEmail = account.email,
                                    customLabel = account.label,
                                    reconnectAccountId = account.id,
                                    onNeedsResolution = { step ->
                                        pendingDeviceStep = step
                                        deviceGoogleResolutionLauncher.launch(
                                            IntentSenderRequest.Builder(step.pendingIntent.intentSender).build()
                                        )
                                    }
                                )
                            } else {
                                viewModel.startCloudSignIn(
                                    provider = account.provider,
                                    customLabel = account.label,
                                    reconnectAccountId = account.id
                                )
                            }
                        },
                        onRemoveCloudAccount = { account -> removingCloudAccount = account },
                        onOpenDrive = { drive -> onOpenExternalDrive(drive.id) },
                        onEditDrive = { drive -> editingDrive = drive },
                        onReconnectDrive = { drive ->
                            reconnectingDriveId = drive.id
                            launchTreePicker()
                        },
                        onRemoveDrive = { drive -> removingDrive = drive }
                    )
                }

                // Pinned / Starred Folders (Hero Row / 2-Column Grid)
                item(key = "pinned_section") {
                    SectionHeader(
                        title = "Pinned folders",
                        trailingLabel = if (prefs.pinnedFolders.isEmpty()) null else "${prefs.pinnedFolders.size}"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (prefs.pinnedFolders.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pin favorite folders from the browser for one-tap access here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        PinnedFoldersGrid(
                            pinnedPaths = prefs.pinnedFolders,
                            onOpenFolder = onOpenFolder,
                            onUnpinFolder = { viewModel.togglePinnedFolder(it) }
                        )
                    }
                }

                // Categories Grid
                item(key = "categories_section") {
                    SectionHeader(title = "Categories")
                    Spacer(modifier = Modifier.height(10.dp))
                    CategoriesGrid(
                        stats = categories,
                        onCategoryClick = { cat ->
                            if (cat == FileCategory.INTERNAL_STORAGE) {
                                onOpenFolder(StorageConstants.INTERNAL_ROOT)
                            } else {
                                onOpenCategory(cat)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SystemShortcutCard(
                            label = "Android/data",
                            shizukuReady = shizukuStatus == ShizukuStatus.READY,
                            onClick = { onOpenFolder(StorageConstants.ANDROID_DATA_DIR) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_android_data")
                        )
                        SystemShortcutCard(
                            label = "Android/obb",
                            shizukuReady = shizukuStatus == ShizukuStatus.READY,
                            onClick = { onOpenFolder(StorageConstants.ANDROID_OBB_DIR) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_android_obb")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        UtilityShortcutCard(
                            icon = Icons.Outlined.DeleteOutline,
                            tint = MaterialTheme.colorScheme.error,
                            title = "Recycle Bin",
                            subtitle = if (trashCount == 0) "Empty" else "$trashCount • ${Formatters.formatBytes(trashTotalBytes)}",
                            onClick = onOpenTrash,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_recycle_bin")
                        )
                        UtilityShortcutCard(
                            icon = Icons.Outlined.Splitscreen,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Dual Pane",
                            subtitle = if (appearance.layoutMode == LayoutMode.DUAL_PANE) "Default mode" else "Side-by-side",
                            onClick = onOpenDualPane,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_dual_pane")
                        )
                    }
                }

                // Smart Sorting Quick Filters
                item(key = "smart_filters") {
                    SectionHeader(title = "Smart views")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        SmartFilterChipItem(
                            icon = Icons.Rounded.Schedule,
                            label = SmartFilter.THIS_WEEK.label,
                            onClick = { onOpenSmartFilter(SmartFilter.THIS_WEEK) }
                        )
                        SmartFilterChipItem(
                            icon = Icons.Outlined.History,
                            label = SmartFilter.MOST_RECENT.label,
                            onClick = { onOpenSmartFilter(SmartFilter.MOST_RECENT) }
                        )
                        SmartFilterChipItem(
                            icon = Icons.Outlined.Download,
                            label = SmartFilter.JUST_DOWNLOADED.label,
                            onClick = { onOpenSmartFilter(SmartFilter.JUST_DOWNLOADED) }
                        )
                        SmartFilterChipItem(
                            icon = Icons.Outlined.Tune,
                            label = "Smart Search",
                            onClick = { onOpenSearch(null) }
                        )
                    }
                }

                // Recent Files Strip (15 most recently modified)
                item(key = "recent_header") {
                    SectionHeader(
                        title = "Recent files",
                        actionText = "See all",
                        onActionClick = { onOpenSmartFilter(SmartFilter.MOST_RECENT) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (recents.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (indexState.isIndexing) {
                                    "Indexing local storage (${indexState.scannedCount} scanned)..."
                                } else {
                                    "No recent files indexed yet. Tap the menu to re-index."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(
                                items = recents,
                                key = { it.path },
                                contentType = { it.isDirectory }
                            ) { item ->
                                RecentFileCard(
                                    item = item,
                                    onClick = { if (item.isZip) extractTarget = item else onOpenFile(item) },
                                    onMoreClick = { activeSheetItem = item }
                                )
                            }
                        }
                    }
                }

                // Enhanced Local Recommendations (Room-backed) + Storage Breakdown Chart
                item(key = "recommendations_header") {
                    SectionHeader(
                        title = "Recommendations",
                        trailingLabel = "Local cleanup"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    StorageBreakdownCard(
                        overview = storage,
                        categoryStats = categories
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        recommendations.forEach { stat ->
                            RecommendationCard(
                                stat = stat,
                                onClick = { onOpenRecommendation(stat.kind) }
                            )
                        }
                    }
                }

                // Compact recent list preview for quick scanning if user prefers vertical list
                if (recents.isNotEmpty() && prefs.viewMode == ViewMode.LIST) {
                    item(key = "quick_recent_list_header") {
                        SectionHeader(title = "Jump back in")
                    }
                    items(
                        items = recents.take(5),
                        key = { "jump_${it.path}" },
                        contentType = { it.isDirectory }
                    ) { item ->
                        FileListRow(
                            item = item,
                            isSelected = false,
                            selectionMode = false,
                            showFolderBadge = true,
                            onClick = { if (item.isZip) extractTarget = item else onOpenFile(item) },
                            onLongClick = { activeSheetItem = item },
                            onMoreClick = { activeSheetItem = item }
                        )
                    }
                }
            }
        }

        // Clipboard bar if user staged files for copy/move
        if (!clipboard.isEmpty) {
            ClipboardPasteBar(
                clipboard = clipboard,
                destinationName = "Downloads",
                onPasteHere = { viewModel.executeClipboardIn(StorageConstants.DOWNLOADS_DIR) },
                onCancel = viewModel::clearClipboard,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }
    }

    // Bottom sheets & dialogs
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
            onZip = { zipItem = item },
            onExtract = if (item.isZip) {
                { extractTarget = item }
            } else null,
            onTogglePin = { viewModel.togglePinnedFolder(item.path) },
            onDetails = { detailsItem = item },
            onDelete = { deleteItem = item }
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
            }
        )
    }

    zipItem?.let { item ->
        TextInputDialog(
            title = "Archive to ZIP",
            initialValue = "${item.name.substringBeforeLast('.')}.zip",
            confirmLabel = "Create ZIP",
            placeholder = "archive.zip",
            onDismiss = { zipItem = null },
            onConfirm = { archiveName ->
                viewModel.archiveItems(listOf(item.path), item.parentPath, archiveName)
                zipItem = null
            }
        )
    }

    extractTarget?.let { target ->
        val defaultFolder = target.name.substringBeforeLast('.').ifBlank { "extracted" }
        TextInputDialog(
            title = "Extract ZIP",
            initialValue = defaultFolder,
            confirmLabel = "Extract",
            placeholder = "Folder name",
            onDismiss = { extractTarget = null },
            onConfirm = { folderName ->
                viewModel.extractZip(target, folderName)
                extractTarget = null
            }
        )
    }

    deleteItem?.let { item ->
        DeleteConfirmDialog(
            itemCount = 1,
            sampleName = item.name,
            onDismiss = { deleteItem = null },
            onConfirm = {
                viewModel.deleteItems(listOf(item.path))
                deleteItem = null
            }
        )
    }

    detailsItem?.let { item ->
        FileDetailsDialog(
            item = item,
            onDismiss = { detailsItem = null }
        )
    }

    if (showAddDriveSheet) {
        AddExternalDriveSheet(
            selectedProvider = selectedDriveProvider,
            onSelectProvider = { selectedDriveProvider = it },
            isCloudConfigured = isProviderConfiguredReactive,
            onUseDeviceGoogleAccount = { label ->
                showAddDriveSheet = false
                pendingDeviceLabel = label
                googleAccountPickerLauncher.launch(viewModel.createGoogleAccountPickerIntent())
            },
            onCloudSignIn = { provider, label ->
                showAddDriveSheet = false
                viewModel.startCloudSignIn(provider, customLabel = label)
            },
            onOpenAuthSetup = { provider ->
                showAddDriveSheet = false
                authSetupFocusProvider = provider
                showAuthSetupSheet = true
            },
            onDismiss = { showAddDriveSheet = false },
            onPickFolder = {
                showAddDriveSheet = false
                reconnectingDriveId = null
                launchTreePicker()
            },
            onImportFilesWithPicker = {
                showAddDriveSheet = false
                importFilesLauncher.launch(arrayOf("*/*"))
            },
            onQuickOpenSingleFile = {
                showAddDriveSheet = false
                quickOpenFileLauncher.launch(arrayOf("*/*"))
            }
        )
    }

    if (showAuthSetupSheet) {
        CloudAuthSetupSheet(
            customClientIds = customCloudClientIds,
            isConfigured = isProviderConfiguredReactive,
            initialFocusProvider = authSetupFocusProvider,
            onSaveClientId = viewModel::saveCloudClientId,
            onClearClientId = viewModel::clearCloudClientId,
            onCopiedRedirectUri = { provider ->
                viewModel.emitToast("Copied ${provider.displayName} redirect URI")
            },
            onUseNativePicker = {
                quickOpenFileLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { showAuthSetupSheet = false }
        )
    }

    pendingDrive?.let { pending ->
        ConfigureDriveDialog(
            title = "Name this drive",
            initialLabel = pending.suggestedLabel,
            initialProvider = pending.detectedProvider,
            authorityHint = pending.authority,
            confirmButtonText = "Add drive",
            onDismiss = { pendingDrive = null },
            onConfirm = { label, provider ->
                viewModel.saveNewExternalDrive(label, provider, pending)
                pendingDrive = null
            }
        )
    }

    editingDrive?.let { target ->
        ConfigureDriveDialog(
            title = "Edit external drive",
            initialLabel = target.label,
            initialProvider = target.provider,
            authorityHint = target.authority,
            confirmButtonText = "Save",
            onDismiss = { editingDrive = null },
            onConfirm = { label, provider ->
                viewModel.updateExternalDriveMetadata(target.id, label, provider)
                editingDrive = null
            }
        )
    }

    removingDrive?.let { target ->
        RemoveDriveConfirmDialog(
            driveLabel = target.label,
            onDismiss = { removingDrive = null },
            onConfirm = {
                viewModel.removeExternalDrive(target.id)
                removingDrive = null
            }
        )
    }

    renamingCloudAccount?.let { target ->
        TextInputDialog(
            title = "Rename account label",
            initialValue = target.label,
            confirmLabel = "Save",
            placeholder = "e.g. ${target.provider.displayName} — Work",
            onDismiss = { renamingCloudAccount = null },
            onConfirm = { newLabel ->
                viewModel.renameCloudAccount(target.id, newLabel)
                renamingCloudAccount = null
            }
        )
    }

    removingCloudAccount?.let { target ->
        RemoveDriveConfirmDialog(
            driveLabel = target.label,
            onDismiss = { removingCloudAccount = null },
            onConfirm = {
                viewModel.removeCloudAccount(target.id)
                removingCloudAccount = null
            }
        )
    }
}

@Composable
private fun HomeTopBar(
    viewMode: ViewMode,
    showHidden: Boolean,
    indexState: IndexState,
    overflowExpanded: Boolean,
    onOverflowToggle: (Boolean) -> Unit,
    onSearchClick: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onOpenWorkflowSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAuthSetup: () -> Unit,
    onReindex: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F141D))
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(4.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_filecraft_mark_fg),
                    contentDescription = "FileCraft logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "FileCraft",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenAppearance,
                modifier = Modifier.testTag("open_appearance_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = "Appearance & Layout",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenWorkflowSettings,
                modifier = Modifier.testTag("open_workflow_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Workflow & Defaults Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(
                    onClick = { onOverflowToggle(true) },
                    modifier = Modifier.testTag("home_overflow_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { onOverflowToggle(false) }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(if (viewMode == ViewMode.LIST) "Switch to Grid view" else "Switch to List view")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onToggleViewMode()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (showHidden) "Hide hidden files" else "Show hidden files")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (showHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onToggleShowHidden()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Re-index storage") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Refresh, contentDescription = null)
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onReindex()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Appearance & layout") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Palette, contentDescription = null)
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onOpenAppearance()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Recycle Bin") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.DeleteOutline, contentDescription = null)
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onOpenTrash()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Cloud sign-in setup") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Key, contentDescription = null)
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onOpenAuthSetup()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Workflow & defaults") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Tune, contentDescription = null)
                        },
                        onClick = {
                            onOverflowToggle(false)
                            onOpenWorkflowSettings()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tappable Smart Search bar pill
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(onClick = onSearchClick)
                .testTag("home_search_bar")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search files, PDFs, folders...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (indexState.totalIndexedFiles > 0) {
                    Text(
                        text = "${indexState.totalIndexedFiles}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageHeroCard(
    overview: StorageOverview,
    indexState: IndexState,
    onClick: () -> Unit
) {
    val animatedFraction by animateFloatAsState(
        targetValue = overview.usedFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "storage_hero_arc"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    OrigamiSapphire.copy(alpha = 0.42f),
                    OrigamiTeal.copy(alpha = 0.30f),
                    OrigamiGold.copy(alpha = 0.34f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .animateContentSize()
            .testTag("storage_hero_card")
    ) {
        Box(
            modifier = Modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.24f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Flowing Origami Slate mini arc ring gauge
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(66.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 7.dp.toPx()
                            val inset = stroke / 2f + 2.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            val topLeft = Offset(inset, inset)
                            drawArc(
                                color = trackColor,
                                startAngle = 140f,
                                sweepAngle = 260f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            val sweep = (260f * animatedFraction).coerceAtLeast(if (overview.usedBytes > 0L) 10f else 0f)
                            if (sweep > 0f) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(OrigamiSapphire, OrigamiTeal, OrigamiGold, OrigamiSapphire)
                                    ),
                                    startAngle = 140f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                        val pct = (overview.usedFraction * 100f).toInt().coerceIn(0, 100)
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Internal storage",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (overview.totalBytes > 0L) {
                                Formatters.formatBytes(overview.usedBytes)
                            } else {
                                "Browse"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (overview.totalBytes > 0L) {
                                "used of ${Formatters.formatBytes(overview.totalBytes)}"
                            } else {
                                "Tap to open internal storage"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = "Open internal storage",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Flowing gradient horizontal progress line
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    drawRect(color = trackColor)
                    val fillW = (size.width * animatedFraction).coerceAtLeast(if (overview.usedBytes > 0L) 12f else 0f)
                    if (fillW > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(OrigamiSapphire, OrigamiTeal, OrigamiGold)
                            ),
                            size = Size(fillW, size.height)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OrigamiTeal.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (overview.freeBytes > 0L) "${Formatters.formatBytes(overview.freeBytes)} free" else "Offline vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = when {
                            indexState.isIndexing -> "Indexing ${indexState.scannedCount}..."
                            indexState.totalIndexedFiles > 0 -> "${indexState.totalIndexedFiles} files indexed"
                            else -> "Ready"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedFoldersGrid(
    pinnedPaths: List<String>,
    onOpenFolder: (String) -> Unit,
    onUnpinFolder: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        pinnedPaths.chunked(2).forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowItems.forEach { path ->
                    PinnedFolderCard(
                        path = path,
                        onClick = { onOpenFolder(path) },
                        onLongClick = { onUnpinFolder(path) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedFolderCard(
    path: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = Formatters.folderDisplayName(path, StorageConstants.INTERNAL_ROOT)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("pinned_folder_$label")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            TonalIconBadge(
                icon = Icons.Rounded.Folder,
                tint = CatPinned,
                containerSize = 38.dp,
                iconSize = 22.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pinned",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pinned",
                tint = CatPinned,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun CategoriesGrid(
    stats: List<CategoryStat>,
    onCategoryClick: (FileCategory) -> Unit
) {
    val statMap = remember(stats) { stats.associateBy { it.category } }
    val allCategories = FileCategory.entries

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        allCategories.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                pair.forEach { cat ->
                    val stat = statMap[cat]
                    CategoryCard(
                        category = cat,
                        stat = stat,
                        onClick = { onCategoryClick(cat) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: FileCategory,
    stat: CategoryStat?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, tint) = when (category) {
        FileCategory.DOWNLOADS -> Icons.Outlined.Download to CatDownloads
        FileCategory.DOCUMENTS -> Icons.Outlined.Description to CatDocuments
        FileCategory.IMAGES -> Icons.Outlined.Image to CatImages
        FileCategory.AUDIO -> Icons.Outlined.AudioFile to CatAudio
        FileCategory.VIDEO -> Icons.Outlined.VideoFile to CatVideo
        FileCategory.APKS -> Icons.Outlined.Android to CatApk
        FileCategory.INTERNAL_STORAGE -> Icons.Outlined.Smartphone to CatStorage
    }

    val subtitle = when {
        category == FileCategory.INTERNAL_STORAGE -> "Browse root"
        stat == null -> "—"
        stat.count == 0 -> "0 files"
        else -> "${stat.count} • ${Formatters.formatBytes(stat.totalBytes)}"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("category_${category.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp)
        ) {
            TonalIconBadge(
                icon = icon,
                tint = tint,
                containerSize = 40.dp,
                iconSize = 22.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SmartFilterChipItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("home_filter_${label.lowercase().replace(" ", "_")}")
    )
}

@Composable
private fun RecentFileCard(
    item: FileItem,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val folderName = Formatters.folderDisplayName(item.parentPath, StorageConstants.INTERNAL_ROOT)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                FileThumbnail(
                    item = item,
                    size = 48.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = folderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${Formatters.formatBytes(item.sizeBytes)} • ${Formatters.formatRelativeTime(item.lastModifiedMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecommendationCard(
    stat: RecommendationStat,
    onClick: () -> Unit
) {
    val (icon, tint) = when (stat.kind) {
        RecommendationKind.LARGE_FILES -> Icons.Outlined.CleaningServices to Color(0xFFE11D48)
        RecommendationKind.OLD_DOWNLOADS -> Icons.Outlined.Download to Color(0xFF2563EB)
        RecommendationKind.UNUSED_APKS -> Icons.Outlined.Android to CatApk
        RecommendationKind.DUPLICATES -> Icons.Outlined.FileCopy to Color(0xFFD97706)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("rec_${stat.kind.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            TonalIconBadge(
                icon = icon,
                tint = tint,
                containerSize = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 13.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stat.kind.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stat.kind.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatBytes(stat.reclaimableBytes),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (stat.reclaimableBytes > 0L) tint else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${stat.count} item${if (stat.count == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SystemShortcutCard(
    label: String,
    shizukuReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (shizukuReady) Color(0xFF16A34A) else Color(0xFF64748B)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            TonalIconBadge(
                icon = Icons.Outlined.Shield,
                tint = tint,
                containerSize = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (shizukuReady) "Shizuku ready" else "Shizuku",
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun UtilityShortcutCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            TonalIconBadge(
                icon = icon,
                tint = tint,
                containerSize = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailingLabel: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (trailingLabel != null) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
