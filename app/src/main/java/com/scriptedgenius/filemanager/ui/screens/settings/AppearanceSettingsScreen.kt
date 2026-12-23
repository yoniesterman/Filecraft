package com.scriptedgenius.filemanager.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.prefs.AppColorTheme
import com.scriptedgenius.filemanager.core.prefs.AppearanceState
import com.scriptedgenius.filemanager.core.prefs.DisplayDensity
import com.scriptedgenius.filemanager.core.prefs.LayoutMode
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.TonalIconBadge
import com.scriptedgenius.filemanager.ui.theme.LocalDensityMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    viewModel: FileManagerViewModel,
    onBack: () -> Unit,
    onOpenDualPane: () -> Unit
) {
    val appearance by viewModel.appearanceState.collectAsStateWithLifecycle()

    BackHandler { onBack() }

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
                    modifier = Modifier.testTag("appearance_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Appearance & Layout",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Live Preview Card
                item(key = "live_preview") {
                    LiveAppearancePreviewCard(appearance = appearance)
                }

                // Layout Mode Selector
                item(key = "layout_modes") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Layout mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LayoutMode.entries.forEach { mode ->
                            val icon = when (mode) {
                                LayoutMode.DASHBOARD -> Icons.Outlined.Dashboard
                                LayoutMode.CLASSIC_EXPLORER -> Icons.Outlined.TableRows
                                LayoutMode.DUAL_PANE -> Icons.Outlined.Splitscreen
                            }
                            LayoutModeCard(
                                icon = icon,
                                mode = mode,
                                selected = appearance.layoutMode == mode,
                                onClick = {
                                    viewModel.setLayoutMode(mode)
                                    if (mode == LayoutMode.DUAL_PANE) {
                                        onOpenDualPane()
                                    }
                                }
                            )
                        }
                    }
                }

                // Color Theme Swatches
                item(key = "color_themes") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Color theme",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val themes = AppColorTheme.entries
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            themes.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    pair.forEach { theme ->
                                        ThemeSwatchCard(
                                            theme = theme,
                                            selected = appearance.colorTheme == theme,
                                            onClick = { viewModel.setColorTheme(theme) },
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
                }

                // Display Density Segmented Row
                item(key = "display_density") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Display density",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Adjust row height, padding, and thumbnail size across file lists.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            DisplayDensity.entries.forEachIndexed { index, density ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = DisplayDensity.entries.size
                                    ),
                                    selected = appearance.displayDensity == density,
                                    onClick = { viewModel.setDisplayDensity(density) },
                                    modifier = Modifier.testTag("density_${density.name.lowercase()}")
                                ) {
                                    Text(
                                        text = density.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // Left-Handed Ergonomics Toggle
                item(key = "left_handed") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Left-handed mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Mirror FAB, row action menus, and swipe triggers to the left edge for one-handed reach.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = appearance.isLeftHanded,
                                onCheckedChange = viewModel::setLeftHanded,
                                modifier = Modifier.testTag("left_handed_switch")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAppearancePreviewCard(appearance: AppearanceState) {
    val density = LocalDensityMetrics.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(density.itemSpacing),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Live preview",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${appearance.layoutMode.label} • ${appearance.displayDensity.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (appearance.layoutMode == LayoutMode.CLASSIC_EXPLORER) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Name", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(2.2f))
                    Text("Size", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f))
                    Text("Type", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.7f))
                }
            }

            PreviewRow(
                icon = Icons.Outlined.Folder,
                name = "Projects",
                meta = "12 items • 2m ago",
                sizeLabel = "12 items",
                typeLabel = "DIR",
                isLeftHanded = appearance.isLeftHanded,
                classic = appearance.layoutMode == LayoutMode.CLASSIC_EXPLORER
            )
            PreviewRow(
                icon = Icons.Outlined.Description,
                name = "Q4_Notes.md",
                meta = "42 KB • Yesterday",
                sizeLabel = "42 KB",
                typeLabel = "MD",
                isLeftHanded = appearance.isLeftHanded,
                classic = appearance.layoutMode == LayoutMode.CLASSIC_EXPLORER
            )
            PreviewRow(
                icon = Icons.Outlined.Image,
                name = "IMG_2048.jpg",
                meta = "3.4 MB • Dec 18",
                sizeLabel = "3.4 MB",
                typeLabel = "JPG",
                isLeftHanded = appearance.isLeftHanded,
                classic = appearance.layoutMode == LayoutMode.CLASSIC_EXPLORER
            )
        }
    }
}

@Composable
private fun PreviewRow(
    icon: ImageVector,
    name: String,
    meta: String,
    sizeLabel: String,
    typeLabel: String,
    isLeftHanded: Boolean,
    classic: Boolean
) {
    val density = LocalDensityMetrics.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = density.rowHorizontalPadding, vertical = density.rowVerticalPadding)
        ) {
            if (isLeftHanded) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            TonalIconBadge(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                containerSize = density.thumbSize,
                iconSize = (density.thumbSize * 0.5f).coerceAtLeast(14.dp),
                cornerRadius = density.iconCornerRadius
            )
            Spacer(modifier = Modifier.width(10.dp))
            if (classic) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(2.2f)
                )
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.7f)
                )
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (!isLeftHanded) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LayoutModeCard(
    icon: ImageVector,
    mode: LayoutMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("layout_mode_${mode.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            TonalIconBadge(
                icon = icon,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                containerSize = 42.dp,
                iconSize = 22.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

@Composable
private fun ThemeSwatchCard(
    theme: AppColorTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgSwatch, cardSwatch, accentSwatch) = when (theme) {
        AppColorTheme.ORIGAMI_SLATE -> Triple(
            Color(0xFF0F141D),
            Color(0xFF161E2B),
            Color(0xFFC99E32)
        )
        AppColorTheme.DYNAMIC -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerLowest,
            MaterialTheme.colorScheme.primary
        )
        AppColorTheme.OLED_BLACK -> Triple(
            Color(0xFF000000),
            Color(0xFF161618),
            Color(0xFF93C5FD)
        )
        AppColorTheme.EDITORIAL_DARK -> Triple(
            Color(0xFF181715),
            Color(0xFF2A2723),
            Color(0xFFD4A359)
        )
        AppColorTheme.PAPER_LIGHT -> Triple(
            Color(0xFFFAFAFA),
            Color(0xFFFFFFFF),
            Color(0xFF1E293B)
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("theme_${theme.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(bgSwatch)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(cardSwatch)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentSwatch)
                )
                Spacer(modifier = Modifier.weight(1f))
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = theme.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = theme.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
