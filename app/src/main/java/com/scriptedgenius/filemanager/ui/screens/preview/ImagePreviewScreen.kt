package com.scriptedgenius.filemanager.ui.screens.preview

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.DeleteConfirmDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ImagePreviewScreen(
    viewModel: FileManagerViewModel,
    initialPath: String,
    parentDirPath: String,
    onBack: () -> Unit
) {
    var images by remember { mutableStateOf(listOf(FileItem.fromFile(File(initialPath)))) }
    var stagedPaths by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showHud by remember { mutableStateOf(true) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var imageDimensions by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(initialPath, parentDirPath) {
        val dir = parentDirPath.ifBlank { File(initialPath).parent ?: "" }
        if (dir.isNotBlank()) {
            val siblings = viewModel.getSiblingImages(dir)
            if (siblings.isNotEmpty()) {
                images = siblings
            }
        }
    }

    val initialPage = remember(images, initialPath) {
        images.indexOfFirst { it.path == initialPath }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { images.size.coerceAtLeast(1) }
    )

    LaunchedEffect(initialPage, images.size) {
        if (images.isNotEmpty() && pagerState.currentPage != initialPage && initialPage < images.size) {
            pagerState.scrollToPage(initialPage)
        }
    }

    val currentItem = images.getOrNull(pagerState.currentPage) ?: FileItem.fromFile(File(initialPath))
    val currentReadablePath = stagedPaths[currentItem.path] ?: currentItem.path

    LaunchedEffect(currentItem.path) {
        if (com.scriptedgenius.filemanager.core.model.StorageConstants.isRestrictedPath(currentItem.path) &&
            !stagedPaths.containsKey(currentItem.path)
        ) {
            val staged = viewModel.stageRestrictedFileForPreview(currentItem)
            if (staged != null) {
                stagedPaths = stagedPaths + (currentItem.path to staged.absolutePath)
            }
        }
    }

    LaunchedEffect(currentReadablePath) {
        imageDimensions = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(currentReadablePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Swipeable offline Coil Image Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = images[page]
            val readablePath = stagedPaths[item.path] ?: item.path
            ZoomableLocalImage(
                path = readablePath,
                contentDescription = item.name,
                onTap = { showHud = !showHud }
            )
        }

        // Top HUD Overlay
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("image_preview_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentItem.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (images.size > 1) append("${pagerState.currentPage + 1} / ${images.size} • ")
                            append(Formatters.formatBytes(currentItem.sizeBytes))
                            imageDimensions?.let { (w, h) -> append(" • ${w}×${h}") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                IconButton(onClick = { showInfoDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Image details",
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom HUD Action Bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    ImageHudAction(Icons.Outlined.Email, "Email") {
                        viewModel.quickSendEmail(listOf(currentItem))
                    }
                    ImageHudAction(Icons.Outlined.Sms, "SMS") {
                        viewModel.quickSendSms(listOf(currentItem))
                    }
                    ImageHudAction(Icons.Outlined.Share, "Share") {
                        viewModel.shareFiles(listOf(currentItem))
                    }
                    ImageHudAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open") {
                        viewModel.openWithChooser(currentItem)
                    }
                    ImageHudAction(Icons.Outlined.Delete, "Delete", tint = Color(0xFFFF8A80)) {
                        showDeleteDialog = true
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Image Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Name: ${currentItem.name}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Resolution: ${imageDimensions?.let { "${it.first} × ${it.second} px" } ?: "Unknown"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Size: ${Formatters.formatBytes(currentItem.sizeBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Modified: ${Formatters.formatDateTime(currentItem.lastModifiedMs)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Path: ${currentItem.path}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            itemCount = 1,
            sampleName = currentItem.name,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                val targetPath = currentItem.path
                viewModel.deleteItems(listOf(targetPath))
                showDeleteDialog = false
                val remaining = images.filter { it.path != targetPath }
                if (remaining.isEmpty()) {
                    onBack()
                } else {
                    images = remaining
                }
            }
        )
    }
}

@Composable
private fun ZoomableLocalImage(
    path: String,
    contentDescription: String,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(path) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(path) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale > 1.01f) {
                        offset + pan
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(File(path))
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun ImageHudAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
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
            color = tint
        )
    }
}
