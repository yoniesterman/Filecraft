package com.scriptedgenius.filemanager

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.core.content.IntentCompat
import com.scriptedgenius.filemanager.core.background.IndexWorker
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.IncomingSharePayload
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.ui.FileManagerViewModel
import com.scriptedgenius.filemanager.ui.components.ConflictDialog
import com.scriptedgenius.filemanager.ui.components.OperationProgressOverlay
import com.scriptedgenius.filemanager.ui.components.SaveSharedFilesSheet
import com.scriptedgenius.filemanager.ui.screens.browser.BrowserScreen
import com.scriptedgenius.filemanager.ui.screens.browser.DualPaneBrowserScreen
import com.scriptedgenius.filemanager.ui.screens.collection.FilteredListScreen
import com.scriptedgenius.filemanager.ui.screens.external.CloudDriveBrowserScreen
import com.scriptedgenius.filemanager.ui.screens.external.ExternalDriveBrowserScreen
import com.scriptedgenius.filemanager.ui.screens.home.HomeScreen
import kotlinx.coroutines.flow.MutableStateFlow
import com.scriptedgenius.filemanager.ui.screens.permission.PermissionGateScreen
import com.scriptedgenius.filemanager.ui.screens.preview.ImagePreviewScreen
import com.scriptedgenius.filemanager.ui.screens.preview.MarkdownPreviewScreen
import com.scriptedgenius.filemanager.ui.screens.preview.TextPreviewScreen
import com.scriptedgenius.filemanager.ui.screens.search.SmartSearchScreen
import com.scriptedgenius.filemanager.ui.screens.settings.AppearanceSettingsScreen
import com.scriptedgenius.filemanager.ui.screens.settings.WorkflowSettingsScreen
import com.scriptedgenius.filemanager.ui.screens.trash.TrashScreen
import com.scriptedgenius.filemanager.ui.theme.ThemeEngine

class MainActivity : ComponentActivity() {
    private data class RawShareIntent(
        val uris: List<Uri>,
        val sharedText: String?,
        val sharedSubject: String?,
        val mimeType: String
    )

    private val pendingOAuthRedirect = MutableStateFlow<Uri?>(null)
    private val pendingRawShare = MutableStateFlow<RawShareIntent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureOAuthIntent(intent)
        captureShareIntent(intent)

        IndexWorker.schedulePeriodic(this)
        val appContainer = (application as FolioApplication).container

        setContent {
            val vm: FileManagerViewModel = viewModel(
                factory = FileManagerViewModel.Factory(appContainer)
            )
            val oauthUri by pendingOAuthRedirect.collectAsStateWithLifecycle()
            LaunchedEffect(oauthUri) {
                val uri = oauthUri ?: return@LaunchedEffect
                pendingOAuthRedirect.value = null
                vm.handleOAuthRedirect(uri)
            }

            val rawShare by pendingRawShare.collectAsStateWithLifecycle()
            var resolvedShare by remember { mutableStateOf<IncomingSharePayload?>(null) }
            LaunchedEffect(rawShare) {
                val incoming = rawShare ?: return@LaunchedEffect
                pendingRawShare.value = null
                val payload = vm.buildIncomingSharePayload(
                    uris = incoming.uris,
                    sharedText = incoming.sharedText,
                    sharedSubject = incoming.sharedSubject,
                    fallbackMimeType = incoming.mimeType
                )
                if (!payload.isEmpty) {
                    resolvedShare = payload
                } else {
                    vm.emitToast("Nothing shareable was received.")
                }
            }

            val appearance by vm.appearanceState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDarkUi = when (appearance.colorTheme) {
                com.scriptedgenius.filemanager.core.prefs.AppColorTheme.PAPER_LIGHT -> false
                com.scriptedgenius.filemanager.core.prefs.AppColorTheme.DYNAMIC -> systemDark
                else -> true
            }
            LaunchedEffect(isDarkUi) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkUi) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkUi) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }
            ThemeEngine(appearance = appearance) {
                FolioAppRoot(
                    viewModel = vm,
                    incomingShare = resolvedShare,
                    onConsumeIncomingShare = { resolvedShare = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOAuthIntent(intent)
        captureShareIntent(intent)
    }

    private fun captureOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "com.scriptedgenius.filemanager" && data.host == "oauth") {
            pendingOAuthRedirect.value = data
            intent.data = null
        }
    }

    private fun captureShareIntent(intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val uris = linkedSetOf<Uri>()
        when (action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let {
                    uris.add(it)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.forEach { uris.add(it) }
            }
        }
        // Fallback for apps that attach URIs strictly via ClipData
        if (uris.isEmpty()) {
            val clip = intent.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            }
        }

        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() }
        val mime = intent.type?.takeIf { it.isNotBlank() } ?: "*/*"

        if (uris.isNotEmpty() || sharedText != null) {
            pendingRawShare.value = RawShareIntent(
                uris = uris.toList(),
                sharedText = sharedText,
                sharedSubject = sharedSubject,
                mimeType = mime
            )
            // Prevent re-triggering on configuration change
            intent.action = null
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search?filter={filter}"
    const val BROWSER = "browser?path={path}"
    const val COLLECTION = "collection/{type}/{key}"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val TRASH = "trash"
    const val DUAL_PANE = "dual_pane"
    const val EXTERNAL_DRIVE = "external_drive/{driveId}"
    const val CLOUD_DRIVE = "cloud_drive/{accountId}"
    const val PREVIEW_TEXT = "preview_text?path={path}"
    const val PREVIEW_MARKDOWN = "preview_markdown?path={path}"
    const val PREVIEW_IMAGE = "preview_image?path={path}&dir={dir}"

    fun externalDrive(driveId: String): String =
        "external_drive/${Uri.encode(driveId)}"

    fun cloudDrive(accountId: String): String =
        "cloud_drive/${Uri.encode(accountId)}"

    fun search(filter: SmartFilter? = null): String =
        if (filter != null) "search?filter=${filter.name}" else "search?filter="

    fun browser(path: String): String =
        "browser?path=${Uri.encode(path)}"

    fun collection(type: String, key: String): String =
        "collection/$type/$key"

    fun previewText(path: String): String =
        "preview_text?path=${Uri.encode(path)}"

    fun previewMarkdown(path: String): String =
        "preview_markdown?path=${Uri.encode(path)}"

    fun previewImage(path: String, dir: String): String =
        "preview_image?path=${Uri.encode(path)}&dir=${Uri.encode(dir)}"
}

@Composable
private fun FolioAppRoot(
    viewModel: FileManagerViewModel,
    incomingShare: IncomingSharePayload?,
    onConsumeIncomingShare: () -> Unit
) {
    var hasAllFilesAccess by remember {
        mutableStateOf(Environment.isExternalStorageManager())
    }
    var isSavingShare by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val opProgress by viewModel.opProgress.collectAsStateWithLifecycle()
    val conflictPrompt by viewModel.conflictPrompt.collectAsStateWithLifecycle()

    LaunchedEffect(hasAllFilesAccess) {
        if (hasAllFilesAccess) {
            viewModel.onStoragePermissionGranted()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (hasAllFilesAccess) {
            viewModel.startDownloadObserver()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (hasAllFilesAccess) {
            viewModel.refreshRecentDownloadsNow()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.stopDownloadObserver()
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.undoTrashEvents.collect { payload ->
            val result = snackbarHostState.showSnackbar(
                message = payload.message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreTrash(payload.entries)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!hasAllFilesAccess) {
            PermissionGateScreen(
                onGrantClick = viewModel::openAllFilesAccessSettings,
                onPermissionConfirmed = { hasAllFilesAccess = true }
            )
        } else {
            val navController = rememberNavController()

            val handleFileOpen: (FileItem) -> Unit = { item ->
                when {
                    item.isDirectory -> navController.navigate(Routes.browser(item.path))
                    item.isImage -> navController.navigate(Routes.previewImage(item.path, item.parentPath))
                    item.isMarkdown -> navController.navigate(Routes.previewMarkdown(item.path))
                    item.isPlainText -> navController.navigate(Routes.previewText(item.path))
                    item.isPdf || item.isWordDocument -> viewModel.openExternalWithWorkflowDefault(item)
                    else -> viewModel.openWithChooser(item)
                }
            }

            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = viewModel,
                        onOpenSearch = { filter ->
                            navController.navigate(Routes.search(filter))
                        },
                        onOpenFolder = { path ->
                            navController.navigate(Routes.browser(path))
                        },
                        onOpenCategory = { cat ->
                            navController.navigate(Routes.collection("category", cat.name))
                        },
                        onOpenSmartFilter = { filter ->
                            navController.navigate(Routes.collection("filter", filter.name))
                        },
                        onOpenRecommendation = { rec ->
                            navController.navigate(Routes.collection("recommendation", rec.name))
                        },
                        onOpenWorkflowSettings = {
                            navController.navigate(Routes.SETTINGS)
                        },
                        onOpenAppearance = {
                            navController.navigate(Routes.APPEARANCE)
                        },
                        onOpenTrash = {
                            navController.navigate(Routes.TRASH)
                        },
                        onOpenDualPane = {
                            navController.navigate(Routes.DUAL_PANE)
                        },
                        onOpenExternalDrive = { driveId ->
                            navController.navigate(Routes.externalDrive(driveId))
                        },
                        onOpenCloudDrive = { accountId ->
                            navController.navigate(Routes.cloudDrive(accountId))
                        },
                        onOpenFile = handleFileOpen
                    )
                }

                composable(
                    route = Routes.SEARCH,
                    arguments = listOf(
                        navArgument("filter") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val filterName = entry.arguments?.getString("filter").orEmpty()
                    val initialFilter = filterName.takeIf { it.isNotBlank() }?.let {
                        runCatching { SmartFilter.valueOf(it) }.getOrNull()
                    }
                    SmartSearchScreen(
                        viewModel = viewModel,
                        initialFilter = initialFilter,
                        onBack = { navController.popBackStack() },
                        onOpenFile = handleFileOpen
                    )
                }

                composable(
                    route = Routes.BROWSER,
                    arguments = listOf(
                        navArgument("path") {
                            type = NavType.StringType
                            defaultValue = StorageConstants.INTERNAL_ROOT
                        }
                    )
                ) { entry ->
                    val decodedPath = entry.arguments?.getString("path")?.let { Uri.decode(it) }
                        ?: StorageConstants.INTERNAL_ROOT
                    BrowserScreen(
                        viewModel = viewModel,
                        initialPath = decodedPath,
                        onBack = { navController.popBackStack() },
                        onOpenFile = handleFileOpen
                    )
                }

                composable(
                    route = Routes.COLLECTION,
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("key") { type = NavType.StringType }
                    )
                ) { entry ->
                    val type = entry.arguments?.getString("type").orEmpty()
                    val key = entry.arguments?.getString("key").orEmpty()
                    FilteredListScreen(
                        viewModel = viewModel,
                        collectionType = type,
                        collectionKey = key,
                        onBack = { navController.popBackStack() },
                        onOpenFile = handleFileOpen,
                        onSwitchSmartFilter = { nextFilter ->
                            navController.navigate(Routes.collection("filter", nextFilter.name)) {
                                popUpTo(Routes.COLLECTION) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    WorkflowSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                        onOpenTrash = { navController.navigate(Routes.TRASH) }
                    )
                }

                composable(Routes.APPEARANCE) {
                    AppearanceSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenDualPane = { navController.navigate(Routes.DUAL_PANE) }
                    )
                }

                composable(Routes.TRASH) {
                    TrashScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.DUAL_PANE) {
                    DualPaneBrowserScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenFile = handleFileOpen
                    )
                }

                composable(
                    route = Routes.EXTERNAL_DRIVE,
                    arguments = listOf(navArgument("driveId") { type = NavType.StringType })
                ) { entry ->
                    val driveId = entry.arguments?.getString("driveId")?.let { Uri.decode(it) }.orEmpty()
                    ExternalDriveBrowserScreen(
                        viewModel = viewModel,
                        driveId = driveId,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.CLOUD_DRIVE,
                    arguments = listOf(navArgument("accountId") { type = NavType.StringType })
                ) { entry ->
                    val accountId = entry.arguments?.getString("accountId")?.let { Uri.decode(it) }.orEmpty()
                    CloudDriveBrowserScreen(
                        viewModel = viewModel,
                        accountId = accountId,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PREVIEW_TEXT,
                    arguments = listOf(navArgument("path") { type = NavType.StringType })
                ) { entry ->
                    val path = entry.arguments?.getString("path")?.let { Uri.decode(it) }.orEmpty()
                    TextPreviewScreen(
                        viewModel = viewModel,
                        filePath = path,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PREVIEW_MARKDOWN,
                    arguments = listOf(navArgument("path") { type = NavType.StringType })
                ) { entry ->
                    val path = entry.arguments?.getString("path")?.let { Uri.decode(it) }.orEmpty()
                    MarkdownPreviewScreen(
                        viewModel = viewModel,
                        filePath = path,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PREVIEW_IMAGE,
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType },
                        navArgument("dir") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val path = entry.arguments?.getString("path")?.let { Uri.decode(it) }.orEmpty()
                    val dir = entry.arguments?.getString("dir")?.let { Uri.decode(it) }.orEmpty()
                    ImagePreviewScreen(
                        viewModel = viewModel,
                        initialPath = path,
                        parentDirPath = dir,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        // Global async file operation progress banner
        OperationProgressOverlay(
            progress = opProgress,
            onCancel = viewModel::cancelActiveOperation,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 64.dp)
        )

        // Global feedback snackbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
        )

        // Smart Conflict Resolution modal dialog
        conflictPrompt?.let { prompt ->
            ConflictDialog(
                prompt = prompt,
                onResolve = viewModel::respondToConflict
            )
        }

        // Incoming Share Sheet modal
        if (hasAllFilesAccess && incomingShare != null) {
            SaveSharedFilesSheet(
                payload = incomingShare,
                isSaving = isSavingShare,
                onDismiss = {
                    if (!isSavingShare) onConsumeIncomingShare()
                },
                onSave = { destinationDir, customName ->
                    isSavingShare = true
                    viewModel.saveIncomingShare(
                        payload = incomingShare,
                        destinationDirPath = destinationDir,
                        customFileName = customName
                    ) { _ ->
                        isSavingShare = false
                        onConsumeIncomingShare()
                    }
                }
            )
        }
    }
}
