package com.scriptedgenius.filemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.ui.theme.CatApk
import com.scriptedgenius.filemanager.ui.theme.CatArchive
import com.scriptedgenius.filemanager.ui.theme.CatAudio
import com.scriptedgenius.filemanager.ui.theme.CatCode
import com.scriptedgenius.filemanager.ui.theme.CatDocuments
import com.scriptedgenius.filemanager.ui.theme.CatFolder
import com.scriptedgenius.filemanager.ui.theme.CatImages
import com.scriptedgenius.filemanager.ui.theme.CatVideo
import java.io.File

data class FileBadgeVisual(
    val icon: ImageVector,
    val tint: Color
)

fun fileBadgeVisual(item: FileItem): FileBadgeVisual = when {
    item.isDirectory -> FileBadgeVisual(Icons.Rounded.Folder, CatFolder)
    item.isPdf -> FileBadgeVisual(Icons.Outlined.PictureAsPdf, Color(0xFFDC2626))
    item.isMarkdown -> FileBadgeVisual(Icons.AutoMirrored.Outlined.Article, CatCode)
    item.isImage -> FileBadgeVisual(Icons.Outlined.Image, CatImages)
    item.isVideo -> FileBadgeVisual(Icons.Outlined.VideoFile, CatVideo)
    item.isAudio -> FileBadgeVisual(Icons.Outlined.AudioFile, CatAudio)
    item.isApk -> FileBadgeVisual(Icons.Outlined.Android, CatApk)
    item.isArchive -> FileBadgeVisual(Icons.Outlined.FolderZip, CatArchive)
    item.isPlainText -> FileBadgeVisual(Icons.Outlined.Code, CatDocuments)
    item.isDocument -> FileBadgeVisual(Icons.Outlined.Description, CatDocuments)
    else -> FileBadgeVisual(Icons.AutoMirrored.Outlined.InsertDriveFile, Color(0xFF8CA0BA))
}

@Composable
fun FileThumbnail(
    item: FileItem,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val visual = fileBadgeVisual(item)
    val shape = RoundedCornerShape(cornerRadius)
    val context = LocalContext.current

    val showRealThumb = !item.isDirectory && (item.isImage || item.isVideo || item.isPdf)

    if (showRealThumb) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(visual.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.tint.copy(alpha = 0.6f),
                modifier = Modifier.size(size * 0.45f)
            )
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(item.path))
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(visual.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = if (item.isDirectory) "Folder" else "File",
                tint = visual.tint,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

@Composable
fun TonalIconBadge(
    icon: ImageVector,
    tint: Color,
    containerSize: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.24f),
                        tint.copy(alpha = 0.09f)
                    )
                )
            )
            .border(
                width = 0.8.dp,
                color = tint.copy(alpha = 0.28f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun CompactBadgeLabel(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
    ) {
        androidx.compose.material3.Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.background(Color.Transparent)
        )
    }
}
