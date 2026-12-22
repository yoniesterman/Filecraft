package com.scriptedgenius.filemanager.ui.screens.preview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scriptedgenius.filemanager.core.data.TextFileContent
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch
import java.io.File

private enum class MdViewMode { RENDERED, SOURCE }

@Composable
fun MarkdownPreviewScreen(
    viewModel: FileManagerViewModel,
    filePath: String,
    onBack: () -> Unit
) {
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val fileItem = remember(filePath) { FileItem.fromFile(File(filePath)) }

    var contentState by remember { mutableStateOf<TextFileContent?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(MdViewMode.RENDERED) }
    var menuExpanded by remember { mutableStateOf(false) }

    var isEditing by remember { mutableStateOf(false) }
    var editDraft by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(filePath) {
        isLoading = true
        viewModel.readTextFile(filePath)
            .onSuccess {
                contentState = it
                editDraft = it.text
            }
            .onFailure {
                errorMessage = it.message ?: "Unable to read markdown file"
            }
        isLoading = false
    }

    val blocks = remember(contentState?.text) {
        contentState?.text?.let { MarkdownParser.parse(it) } ?: emptyList()
    }

    BackHandler {
        if (isEditing) isEditing = false else onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = { if (isEditing) isEditing = false else onBack() },
                modifier = Modifier.testTag("markdown_preview_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fileItem.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                contentState?.let { c ->
                    Text(
                        text = "Markdown • ${Formatters.formatBytes(c.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isEditing) {
                IconButton(
                    enabled = !isSaving,
                    onClick = {
                        scope.launch {
                            isSaving = true
                            val res = viewModel.saveTextFile(filePath, editDraft)
                            if (res.isSuccess) {
                                contentState = contentState?.copy(
                                    text = editDraft,
                                    totalBytes = editDraft.toByteArray().size.toLong()
                                )
                                isEditing = false
                            }
                            isSaving = false
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save markdown", tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                if (contentState?.isEditable == true) {
                    IconButton(onClick = {
                        editDraft = contentState?.text ?: ""
                        isEditing = true
                    }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit markdown")
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Quick Email") },
                            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                            onClick = {
                                viewModel.quickSendEmail(listOf(fileItem))
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Quick Text / SMS") },
                            leadingIcon = { Icon(Icons.Outlined.Sms, contentDescription = null) },
                            onClick = {
                                viewModel.quickSendSms(listOf(fileItem))
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                viewModel.shareFiles(listOf(fileItem))
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open with...") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                            onClick = {
                                viewModel.openWithChooser(fileItem)
                                menuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Rendered / Source toggle
        if (!isEditing && contentState != null) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 780.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                MdViewMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { mode = option },
                        shape = SegmentedButtonDefaults.itemShape(index, MdViewMode.entries.size),
                        modifier = Modifier.testTag("md_mode_${option.name.lowercase()}")
                    ) {
                        Text(if (option == MdViewMode.RENDERED) "Rendered" else "Source")
                    }
                }
            }
        }

        // Content area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 780.dp)
        ) {
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                errorMessage != null -> Text(
                    text = errorMessage ?: "Error",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                isEditing -> {
                    BasicTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = prefs.textPreviewFontSizeSp.sp,
                            lineHeight = (prefs.textPreviewFontSizeSp * 1.5f).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(16.dp)
                    )
                }
                mode == MdViewMode.SOURCE -> {
                    SelectionContainer {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            item {
                                Text(
                                    text = contentState?.text ?: "",
                                    fontFamily = JetBrainsMono,
                                    fontSize = prefs.textPreviewFontSizeSp.sp,
                                    lineHeight = (prefs.textPreviewFontSizeSp * 1.5f).sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                else -> {
                    SelectionContainer {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            items(blocks) { block ->
                                MarkdownBlockView(
                                    block = block,
                                    baseFontSp = prefs.textPreviewFontSizeSp,
                                    onCopied = { viewModel.emitToast("Copied code block") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    baseFontSp: Float,
    onCopied: () -> Unit
) {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val linkColor = MaterialTheme.colorScheme.primary
    val clipboard = LocalClipboardManager.current

    when (block) {
        is MarkdownBlock.Heading -> {
            val sizeSp = when (block.level) {
                1 -> baseFontSp + 12f
                2 -> baseFontSp + 8f
                3 -> baseFontSp + 5f
                4 -> baseFontSp + 3f
                else -> baseFontSp + 1f
            }
            Column {
                Text(
                    text = renderInlineMarkdown(block.text, codeBg, linkColor),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = sizeSp.sp,
                        lineHeight = (sizeSp * 1.28f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (block.level <= 2) {
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }

        is MarkdownBlock.Paragraph -> {
            Text(
                text = renderInlineMarkdown(block.text, codeBg, linkColor),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = baseFontSp.sp,
                    lineHeight = (baseFontSp * 1.55f).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        is MarkdownBlock.BulletItem -> {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(start = 6.dp)
            ) {
                if (block.checked != null) {
                    Icon(
                        imageVector = if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = if (block.checked) "Checked" else "Unchecked",
                        tint = if (block.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 8.dp)
                            .size(18.dp)
                    )
                } else {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
                Text(
                    text = renderInlineMarkdown(block.text, codeBg, linkColor),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = baseFontSp.sp,
                        lineHeight = (baseFontSp * 1.5f).sp,
                        textDecoration = if (block.checked == true) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is MarkdownBlock.NumberedItem -> {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(start = 6.dp)
            ) {
                Text(
                    text = "${block.number}.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMono
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = renderInlineMarkdown(block.text, codeBg, linkColor),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = baseFontSp.sp,
                        lineHeight = (baseFontSp * 1.5f).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is MarkdownBlock.Quote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = renderInlineMarkdown(block.text, codeBg, linkColor),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = baseFontSp.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = (baseFontSp * 1.5f).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        is MarkdownBlock.CodeBlock -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp)
                    ) {
                        Text(
                            text = block.language.ifBlank { "code" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(block.code))
                            onCopied()
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy code",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = block.code,
                        fontFamily = JetBrainsMono,
                        fontSize = (baseFontSp - 1f).coerceAtLeast(10f).sp,
                        lineHeight = (baseFontSp * 1.45f).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    )
                }
            }
        }

        is MarkdownBlock.Table -> {
            val outline = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .border(1.dp, outline, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
            ) {
                Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    block.headers.forEach { header ->
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .width(136.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                HorizontalDivider(color = outline)
                block.rows.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier.background(
                            if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                            else Color.Transparent
                        )
                    ) {
                        row.forEach { cell ->
                            Text(
                                text = renderInlineMarkdown(cell, codeBg, linkColor),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .width(136.dp)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    if (idx < block.rows.lastIndex) HorizontalDivider(color = outline.copy(alpha = 0.5f))
                }
            }
        }

        MarkdownBlock.HorizontalRule -> {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}

private fun renderInlineMarkdown(
    input: String,
    codeBg: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("""(\*\*(.+?)\*\*|~~(.+?)~~|`([^`]+)`|\[([^]]+)]\(([^)]+)\)|\*([^*]+)\*|_([^_]+)_)""")
    var lastIndex = 0

    for (match in pattern.findAll(input)) {
        if (match.range.first > lastIndex) {
            append(input.substring(lastIndex, match.range.first))
        }
        when {
            match.groupValues[2].isNotEmpty() -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(match.groupValues[2])
                pop()
            }
            match.groupValues[3].isNotEmpty() -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(match.groupValues[3])
                pop()
            }
            match.groupValues[4].isNotEmpty() -> {
                pushStyle(SpanStyle(fontFamily = JetBrainsMono, background = codeBg))
                append(" ${match.groupValues[4]} ")
                pop()
            }
            match.groupValues[5].isNotEmpty() -> {
                pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                append(match.groupValues[5])
                pop()
            }
            match.groupValues[7].isNotEmpty() -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(match.groupValues[7])
                pop()
            }
            match.groupValues[8].isNotEmpty() -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(match.groupValues[8])
                pop()
            }
        }
        lastIndex = match.range.last + 1
    }

    if (lastIndex < input.length) {
        append(input.substring(lastIndex))
    }
}
