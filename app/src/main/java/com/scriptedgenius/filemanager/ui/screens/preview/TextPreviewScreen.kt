package com.scriptedgenius.filemanager.ui.screens.preview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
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

@Composable
fun TextPreviewScreen(
    viewModel: FileManagerViewModel,
    filePath: String,
    onBack: () -> Unit
) {
    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val fileItem = remember(filePath) { FileItem.fromFile(File(filePath)) }

    var contentState by remember { mutableStateOf<TextFileContent?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showLineNumbers by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }

    var isEditing by remember { mutableStateOf(false) }
    var editDraft by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(filePath) {
        isLoading = true
        errorMessage = null
        viewModel.readTextFile(filePath)
            .onSuccess {
                contentState = it
                editDraft = it.text
            }
            .onFailure {
                errorMessage = it.message ?: "Unable to read file"
            }
        isLoading = false
    }

    val lines = remember(contentState?.text) {
        contentState?.text?.split('\n') ?: emptyList()
    }

    val matchLineIndices = remember(lines, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else {
            val q = searchQuery.lowercase()
            lines.mapIndexedNotNull { idx, line ->
                if (line.lowercase().contains(q)) idx else null
            }
        }
    }

    LaunchedEffect(matchLineIndices, activeMatchIdx) {
        if (matchLineIndices.isNotEmpty()) {
            val safeIdx = activeMatchIdx.coerceIn(0, matchLineIndices.lastIndex)
            listState.animateScrollToItem(matchLineIndices[safeIdx])
        }
    }

    BackHandler {
        when {
            isEditing -> isEditing = false
            showSearchBar -> {
                showSearchBar = false
                searchQuery = ""
            }
            else -> onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top App Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = {
                    if (isEditing) isEditing = false else onBack()
                },
                modifier = Modifier.testTag("text_preview_back")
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
                        text = "${Formatters.formatBytes(c.totalBytes)} • ${c.lineCount} lines • ${c.charsetName}",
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
                                    lineCount = if (editDraft.isEmpty()) 1 else editDraft.count { it == '\n' } + 1,
                                    totalBytes = editDraft.toByteArray().size.toLong()
                                )
                                isEditing = false
                            }
                            isSaving = false
                        }
                    },
                    modifier = Modifier.testTag("text_save_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save changes", tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                IconButton(onClick = { showSearchBar = !showSearchBar }) {
                    Icon(Icons.Outlined.Search, contentDescription = "Find in file")
                }
                if (contentState?.isEditable == true) {
                    IconButton(onClick = {
                        editDraft = contentState?.text ?: ""
                        isEditing = true
                    }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit text")
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(if (showLineNumbers) "Hide line numbers" else "Show line numbers") },
                            leadingIcon = { Icon(Icons.Outlined.FormatListNumbered, contentDescription = null) },
                            onClick = {
                                showLineNumbers = !showLineNumbers
                                menuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (prefs.textWrapLines) "Disable word wrap" else "Enable word wrap") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.WrapText, contentDescription = null) },
                            onClick = {
                                viewModel.setTextWrapLines(!prefs.textWrapLines)
                                menuExpanded = false
                            }
                        )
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

        // In-file search bar
        if (showSearchBar && !isEditing) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            activeMatchIdx = 0
                        },
                        placeholder = { Text("Find in file...") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (searchQuery.isNotBlank()) {
                        Text(
                            text = if (matchLineIndices.isEmpty()) "0/0" else "${activeMatchIdx + 1}/${matchLineIndices.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            enabled = matchLineIndices.isNotEmpty(),
                            onClick = {
                                activeMatchIdx = if (activeMatchIdx <= 0) matchLineIndices.lastIndex else activeMatchIdx - 1
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                        }
                        IconButton(
                            enabled = matchLineIndices.isNotEmpty(),
                            onClick = {
                                activeMatchIdx = (activeMatchIdx + 1) % matchLineIndices.size
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                        }
                    }
                    IconButton(onClick = {
                        showSearchBar = false
                        searchQuery = ""
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close find")
                    }
                }
            }
        }

        // Font size toolbar
        if (!isEditing) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (contentState?.isTruncated == true) "Showing first 2 MB (read-only)" else "Plain text viewer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.setTextPreviewFontSize(prefs.textPreviewFontSizeSp - 1f) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Smaller text", modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "${prefs.textPreviewFontSizeSp.toInt()}sp",
                            style = MaterialTheme.typography.labelSmall
                        )
                        IconButton(onClick = { viewModel.setTextPreviewFontSize(prefs.textPreviewFontSizeSp + 1f) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Larger text", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                errorMessage != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    ) {
                        Text(errorMessage ?: "Error", color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { viewModel.openWithChooser(fileItem) }) {
                            Text("Open with external app")
                        }
                    }
                }
                isEditing -> {
                    BasicTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = prefs.textPreviewFontSizeSp.sp,
                            lineHeight = (prefs.textPreviewFontSizeSp * 1.48f).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(16.dp)
                    )
                }
                else -> {
                    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer
                    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer
                    val textStyle = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = prefs.textPreviewFontSizeSp.sp,
                        lineHeight = (prefs.textPreviewFontSizeSp * 1.5f).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val hScroll = rememberScrollState()
                    val wrap = prefs.textWrapLines

                    val listContent: @Composable () -> Unit = {
                        SelectionContainer {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(vertical = 10.dp)
                            ) {
                                itemsIndexed(lines) { index, line ->
                                    val annotated = remember(line, searchQuery, highlightBg, highlightFg) {
                                        if (searchQuery.isBlank()) {
                                            buildAnnotatedString { append(line) }
                                        } else {
                                            val lowerLine = line.lowercase()
                                            val lowerQuery = searchQuery.lowercase()
                                            buildAnnotatedString {
                                                append(line)
                                                var start = lowerLine.indexOf(lowerQuery)
                                                while (start >= 0) {
                                                    addStyle(
                                                        SpanStyle(background = highlightBg, color = highlightFg),
                                                        start,
                                                        start + lowerQuery.length
                                                    )
                                                    start = lowerLine.indexOf(lowerQuery, start + lowerQuery.length)
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 1.dp)
                                    ) {
                                        if (showLineNumbers) {
                                            Text(
                                                text = (index + 1).toString().padStart(4, ' '),
                                                style = textStyle.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                ),
                                                modifier = Modifier.padding(end = 12.dp)
                                            )
                                        }
                                        Text(
                                            text = annotated,
                                            style = textStyle,
                                            softWrap = wrap
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (wrap) {
                        listContent()
                    } else {
                        Box(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                            Box(modifier = Modifier.width(1200.dp)) {
                                listContent()
                            }
                        }
                    }
                }
            }
        }
    }
}
