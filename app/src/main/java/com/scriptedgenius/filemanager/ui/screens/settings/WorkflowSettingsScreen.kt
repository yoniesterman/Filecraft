package com.scriptedgenius.filemanager.ui.screens.settings

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import com.scriptedgenius.filemanager.core.shizuku.ShizukuStatus
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.model.ResolvedAppInfo
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.TonalIconBadge
import com.scriptedgenius.filemanager.ui.theme.CatDocuments
import com.scriptedgenius.filemanager.ui.theme.CatDownloads
import com.scriptedgenius.filemanager.ui.theme.CatImages

private enum class RoutingSlot(
    val title: String,
    val hint: String
) {
    PDF("PDF files (.pdf)", "Targets PDF Craft or any installed PDF viewer"),
    DOCUMENT("Documents (.doc, .docx, .txt, .md, .rtf)", "Targets WordCraft or any installed editor"),
    EMAIL("Quick Email share", "One-tap attachment routing via mailto: apps"),
    SMS("Quick Text / SMS share", "One-tap attachment routing via smsto: apps")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowSettingsScreen(
    viewModel: FileManagerViewModel,
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val appearance by viewModel.appearanceState.collectAsStateWithLifecycle()
    val trashCount by viewModel.trashCount.collectAsStateWithLifecycle()
    val trashTotalBytes by viewModel.trashTotalBytes.collectAsStateWithLifecycle()
    val indexState by viewModel.indexState.collectAsStateWithLifecycle()
    val candidates by viewModel.workflowCandidates.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()

    var pickingSlot by remember { mutableStateOf<RoutingSlot?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshWorkflowCandidates()
        viewModel.refreshShizukuStatus()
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Workflow & Defaults",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Appearance & Layout Shortcut
                item(key = "appearance_shortcut") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenAppearance)
                            .testTag("settings_open_appearance")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            TonalIconBadge(
                                icon = Icons.Outlined.Palette,
                                tint = MaterialTheme.colorScheme.primary,
                                containerSize = 42.dp,
                                iconSize = 22.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Appearance & Layout", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${appearance.layoutMode.label} • ${appearance.colorTheme.label} • ${appearance.displayDensity.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Recycle Bin Shortcut
                item(key = "trash_shortcut") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenTrash)
                            .testTag("settings_open_trash")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            TonalIconBadge(
                                icon = Icons.Outlined.DeleteOutline,
                                tint = MaterialTheme.colorScheme.error,
                                containerSize = 42.dp,
                                iconSize = 22.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Recycle Bin", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (trashCount == 0) {
                                        "Empty • Auto-purges after 30 days"
                                    } else {
                                        "$trashCount item${if (trashCount == 1) "" else "s"} • ${Formatters.formatBytes(trashTotalBytes)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Shizuku / Almost-Root Access Card
                item(key = "shizuku_card") {
                    ShizukuStatusCard(
                        status = shizukuStatus,
                        onGrantPermission = viewModel::requestShizukuPermission,
                        onReconnect = viewModel::reconnectShizuku
                    )
                }

                // Local Search Index Card
                item(key = "index_card") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Local FTS4 search index",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            indexState.isIndexing -> "Scanning shared storage (${indexState.scannedCount} items)..."
                                            indexState.lastIndexedAtMs > 0L ->
                                                "${indexState.totalIndexedFiles} files • Updated ${Formatters.formatRelativeTime(indexState.lastIndexedAtMs)}"
                                            else -> "${indexState.totalIndexedFiles} files indexed locally"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (indexState.lastError != null) {
                                        Text(
                                            text = indexState.lastError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (indexState.isIndexing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.triggerExpeditedReindex(context) },
                                enabled = !indexState.isIndexing,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("reindex_storage_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Re-index Storage")
                            }
                        }
                    }
                }

                item(key = "routing_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Explicit app routing",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Skip the system share sheet and route files directly to your preferred apps. Falls back safely to Android's chooser if an app isn't installed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item(key = "slot_pdf") {
                    RoutingSettingCard(
                        icon = Icons.Outlined.PictureAsPdf,
                        tint = Color(0xFFDC2626),
                        slot = RoutingSlot.PDF,
                        selectedPackage = prefs.workflowDefaults.pdfPackage,
                        selectedLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.pdfPackage),
                        onPick = { pickingSlot = RoutingSlot.PDF },
                        onOpenDefaults = {
                            val pkg = prefs.workflowDefaults.pdfPackage
                            if (pkg.isNotBlank()) viewModel.openAppDefaultSettings(pkg)
                        }
                    )
                }

                item(key = "slot_doc") {
                    RoutingSettingCard(
                        icon = Icons.Outlined.Description,
                        tint = CatDocuments,
                        slot = RoutingSlot.DOCUMENT,
                        selectedPackage = prefs.workflowDefaults.documentPackage,
                        selectedLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.documentPackage),
                        onPick = { pickingSlot = RoutingSlot.DOCUMENT },
                        onOpenDefaults = {
                            val pkg = prefs.workflowDefaults.documentPackage
                            if (pkg.isNotBlank()) viewModel.openAppDefaultSettings(pkg)
                        }
                    )
                }

                item(key = "slot_email") {
                    RoutingSettingCard(
                        icon = Icons.Outlined.Email,
                        tint = CatDownloads,
                        slot = RoutingSlot.EMAIL,
                        selectedPackage = prefs.workflowDefaults.emailPackage,
                        selectedLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.emailPackage),
                        onPick = { pickingSlot = RoutingSlot.EMAIL },
                        onOpenDefaults = {
                            val pkg = prefs.workflowDefaults.emailPackage
                            if (pkg.isNotBlank()) viewModel.openAppDefaultSettings(pkg)
                        }
                    )
                }

                item(key = "slot_sms") {
                    RoutingSettingCard(
                        icon = Icons.Outlined.Sms,
                        tint = CatImages,
                        slot = RoutingSlot.SMS,
                        selectedPackage = prefs.workflowDefaults.smsPackage,
                        selectedLabel = viewModel.router.getAppLabel(prefs.workflowDefaults.smsPackage),
                        onPick = { pickingSlot = RoutingSlot.SMS },
                        onOpenDefaults = {
                            val pkg = prefs.workflowDefaults.smsPackage
                            if (pkg.isNotBlank()) viewModel.openAppDefaultSettings(pkg)
                        }
                    )
                }

                item(key = "display_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Display & privacy",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                item(key = "display_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Show hidden files", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Display files and folders starting with a dot",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = prefs.showHiddenFiles,
                                    onCheckedChange = viewModel::setShowHiddenFiles
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Default Grid view", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Use thumbnail grid instead of vertical list",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = prefs.viewMode == ViewMode.GRID,
                                    onCheckedChange = { isGrid ->
                                        viewModel.setViewMode(if (isGrid) ViewMode.GRID else ViewMode.LIST)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pickingSlot?.let { slot ->
        val apps = when (slot) {
            RoutingSlot.PDF -> candidates.pdfApps
            RoutingSlot.DOCUMENT -> candidates.documentApps
            RoutingSlot.EMAIL -> candidates.emailApps
            RoutingSlot.SMS -> candidates.smsApps
        }
        val currentPkg = when (slot) {
            RoutingSlot.PDF -> prefs.workflowDefaults.pdfPackage
            RoutingSlot.DOCUMENT -> prefs.workflowDefaults.documentPackage
            RoutingSlot.EMAIL -> prefs.workflowDefaults.emailPackage
            RoutingSlot.SMS -> prefs.workflowDefaults.smsPackage
        }

        ModalBottomSheet(
            onDismissRequest = { pickingSlot = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = slot.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Option to clear back to system chooser
                AppCandidateRow(
                    label = "System chooser (always ask)",
                    packageName = "Default Android behavior",
                    appIconPackage = null,
                    selected = currentPkg.isBlank(),
                    onClick = {
                        applySlotSelection(viewModel, slot, "")
                        pickingSlot = null
                    },
                    onOpenSystemDefaults = null
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (apps.isEmpty()) {
                    Text(
                        text = "No matching apps discovered on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightInMax()
                    ) {
                        items(apps, key = { it.packageName }) { app ->
                            AppCandidateRow(
                                label = app.label,
                                packageName = app.packageName,
                                appIconPackage = app.packageName,
                                selected = app.packageName == currentPkg,
                                onClick = {
                                    applySlotSelection(viewModel, slot, app.packageName)
                                    pickingSlot = null
                                },
                                onOpenSystemDefaults = {
                                    viewModel.openAppDefaultSettings(app.packageName)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun applySlotSelection(viewModel: FileManagerViewModel, slot: RoutingSlot, pkg: String) {
    when (slot) {
        RoutingSlot.PDF -> viewModel.setPdfPackage(pkg)
        RoutingSlot.DOCUMENT -> viewModel.setDocumentPackage(pkg)
        RoutingSlot.EMAIL -> viewModel.setEmailPackage(pkg)
        RoutingSlot.SMS -> viewModel.setSmsPackage(pkg)
    }
}

private fun Modifier.heightInMax(): Modifier = this.then(Modifier.heightIn(max = 340.dp))

@Composable
private fun ShizukuStatusCard(
    status: ShizukuStatus,
    onGrantPermission: () -> Unit,
    onReconnect: () -> Unit
) {
    val badgeColor = when (status) {
        ShizukuStatus.READY -> Color(0xFF16A34A)
        ShizukuStatus.PERMISSION_REQUIRED -> Color(0xFFD97706)
        ShizukuStatus.NOT_RUNNING -> Color(0xFF2563EB)
        ShizukuStatus.NOT_INSTALLED -> Color(0xFF64748B)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shizuku_status_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TonalIconBadge(
                    icon = Icons.Outlined.Shield,
                    tint = badgeColor,
                    containerSize = 44.dp,
                    iconSize = 22.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Shizuku / Almost-Root Access",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = status.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                when (status) {
                    ShizukuStatus.PERMISSION_REQUIRED -> {
                        Button(
                            onClick = onGrantPermission,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("shizuku_grant_button")
                        ) {
                            Text("Grant Permission")
                        }
                    }
                    ShizukuStatus.READY -> {
                        OutlinedButton(
                            onClick = onReconnect,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("shizuku_reconnect_button")
                        ) {
                            Text("Reconnect")
                        }
                    }
                    ShizukuStatus.NOT_RUNNING -> {
                        OutlinedButton(
                            onClick = onReconnect,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("shizuku_retry_button")
                        ) {
                            Text("Reconnect Service")
                        }
                    }
                    ShizukuStatus.NOT_INSTALLED -> {
                        OutlinedButton(
                            onClick = onReconnect,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Check Again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutingSettingCard(
    icon: ImageVector,
    tint: Color,
    slot: RoutingSlot,
    selectedPackage: String,
    selectedLabel: String,
    onPick: () -> Unit,
    onOpenDefaults: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPick)
            .testTag("routing_slot_${slot.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TonalIconBadge(icon = icon, tint = tint, containerSize = 42.dp, iconSize = 22.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = slot.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selectedPackage.isNotBlank()) {
                        Text(
                            text = selectedPackage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (selectedPackage.isNotBlank()) {
                    IconButton(onClick = onOpenDefaults) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open by default settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppCandidateRow(
    label: String,
    packageName: String,
    appIconPackage: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onOpenSystemDefaults: (() -> Unit)?
) {
    val context = LocalContext.current
    val bitmap = remember(appIconPackage) {
        appIconPackage?.let { pkg ->
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(pkg)
                drawableToBitmap(drawable, 96)
            }.getOrNull()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                TonalIconBadge(
                    icon = Icons.Outlined.Settings,
                    tint = MaterialTheme.colorScheme.primary,
                    containerSize = 38.dp,
                    iconSize = 20.dp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onOpenSystemDefaults != null) {
                IconButton(onClick = onOpenSystemDefaults) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "System Open by default",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (selected) "Selected" else null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}
