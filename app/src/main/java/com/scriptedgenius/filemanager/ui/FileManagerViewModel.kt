package com.scriptedgenius.filemanager.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scriptedgenius.filemanager.AppContainer
import com.scriptedgenius.filemanager.core.background.IndexWorker
import com.scriptedgenius.filemanager.core.cloud.CloudAccount
import com.scriptedgenius.filemanager.core.cloud.CloudAuthMode
import com.scriptedgenius.filemanager.core.cloud.CloudAuthResult
import com.scriptedgenius.filemanager.core.cloud.CloudFileItem
import com.scriptedgenius.filemanager.core.cloud.CloudListResult
import com.scriptedgenius.filemanager.core.cloud.CloudProvider
import com.scriptedgenius.filemanager.core.cloud.DeviceGoogleAuthStep
import com.scriptedgenius.filemanager.core.data.ConflictChoice
import com.scriptedgenius.filemanager.core.data.ConflictPromptState
import com.scriptedgenius.filemanager.core.data.DirectoryLoadResult
import com.scriptedgenius.filemanager.core.data.TextFileContent
import com.scriptedgenius.filemanager.core.data.UndoTrashPayload
import com.scriptedgenius.filemanager.core.db.TrashEntity
import com.scriptedgenius.filemanager.core.model.CategoryStat
import com.scriptedgenius.filemanager.core.model.ClipboardMode
import com.scriptedgenius.filemanager.core.model.ClipboardState
import com.scriptedgenius.filemanager.core.model.ExternalDriveEntry
import com.scriptedgenius.filemanager.core.model.ExternalDriveProvider
import com.scriptedgenius.filemanager.core.model.FileCategory
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.FileOpEvent
import com.scriptedgenius.filemanager.core.model.FileOpProgress
import com.scriptedgenius.filemanager.core.model.IndexState
import com.scriptedgenius.filemanager.core.model.IncomingShareItem
import com.scriptedgenius.filemanager.core.model.IncomingSharePayload
import com.scriptedgenius.filemanager.core.model.RecommendationKind
import com.scriptedgenius.filemanager.core.model.RecommendationStat
import com.scriptedgenius.filemanager.core.model.ResolvedAppInfo
import com.scriptedgenius.filemanager.core.model.SafDocumentItem
import com.scriptedgenius.filemanager.core.model.SafLoadResult
import com.scriptedgenius.filemanager.core.model.SearchSortOption
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.StorageOverview
import com.scriptedgenius.filemanager.core.model.UserPreferencesState
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.prefs.AppColorTheme
import com.scriptedgenius.filemanager.core.prefs.AppearanceState
import com.scriptedgenius.filemanager.core.prefs.DisplayDensity
import com.scriptedgenius.filemanager.core.prefs.LayoutMode
import com.scriptedgenius.filemanager.core.shizuku.ShizukuManager
import com.scriptedgenius.filemanager.core.shizuku.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SmartSearchUiState(
    val query: String = "",
    val activeFilters: Set<SmartFilter> = emptySet(),
    val sortOption: SearchSortOption = SearchSortOption.RELEVANCE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val results: List<FileItem> = emptyList(),
    val isLoading: Boolean = false
)

data class WorkflowCandidates(
    val pdfApps: List<ResolvedAppInfo> = emptyList(),
    val documentApps: List<ResolvedAppInfo> = emptyList(),
    val emailApps: List<ResolvedAppInfo> = emptyList(),
    val smsApps: List<ResolvedAppInfo> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class FileManagerViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val preferences = container.preferences
    private val appearancePrefs = container.appearancePrefs
    private val externalDrivePrefs = container.externalDrivePrefs
    private val safRepo = container.safDriveRepository
    private val cloudAccountPrefs = container.cloudAccountPrefs
    private val deviceGoogleAuthManager = container.deviceGoogleAuthManager
    private val cloudOAuthManager = container.cloudOAuthManager
    private val cloudDriveClient = container.cloudDriveClient
    private val trashDao = container.database.trashDao()
    private val downloadObserver = container.downloadObserver
    private val repository = container.repository
    private val indexer = container.indexer
    private val worker = container.worker
    val router = container.router

    val userPrefs: StateFlow<UserPreferencesState> = preferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferencesState())

    val appearanceState: StateFlow<AppearanceState> = appearancePrefs.appearanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppearanceState())

    val externalDrives: StateFlow<List<ExternalDriveEntry>> = externalDrivePrefs.drivesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudAccounts: StateFlow<List<CloudAccount>> = cloudAccountPrefs.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCloudClientIds: StateFlow<Map<CloudProvider, String>> = cloudOAuthManager.customClientIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val trashItems: StateFlow<List<TrashEntity>> = trashDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashCount: StateFlow<Int> = trashDao.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val trashTotalBytes: StateFlow<Long> = trashDao.observeTotalBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val indexState: StateFlow<IndexState> = indexer.state
    val opProgress: StateFlow<FileOpProgress?> = worker.progress
    val conflictPrompt: StateFlow<ConflictPromptState?> = worker.conflictPrompt
    val undoTrashEvents: SharedFlow<UndoTrashPayload> = worker.undoTrashEvents
    val shizukuStatus: StateFlow<ShizukuStatus> = ShizukuManager.status

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    val opEvents: SharedFlow<FileOpEvent> = worker.events

    private val _storageOverview = MutableStateFlow(StorageOverview())
    val storageOverview: StateFlow<StorageOverview> = _storageOverview.asStateFlow()

    private val _clipboard = MutableStateFlow(ClipboardState())
    val clipboard: StateFlow<ClipboardState> = _clipboard.asStateFlow()

    private val _refreshSignal = MutableStateFlow(0L)
    val refreshSignal: StateFlow<Long> = _refreshSignal.asStateFlow()

    private val _workflowCandidates = MutableStateFlow(WorkflowCandidates())
    val workflowCandidates: StateFlow<WorkflowCandidates> = _workflowCandidates.asStateFlow()

    // Home dashboard reactive Room streams
    val recentFiles: StateFlow<List<FileItem>> = userPrefs
        .map { it.showHiddenFiles }
        .distinctUntilChanged()
        .flatMapLatest { showHidden -> repository.observeRecentFiles(showHidden, limit = 15) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryStats: StateFlow<List<CategoryStat>> = userPrefs
        .map { it.showHiddenFiles }
        .distinctUntilChanged()
        .flatMapLatest { showHidden -> repository.observeCategoryStats(showHidden) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recommendationStats: StateFlow<List<RecommendationStat>> = userPrefs
        .map { it.showHiddenFiles }
        .distinctUntilChanged()
        .flatMapLatest { showHidden -> repository.observeRecommendationStats(showHidden) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Smart Search (FTS4 + combined filters + sort)
    private val _searchQuery = MutableStateFlow("")
    private val _searchFilters = MutableStateFlow<Set<SmartFilter>>(emptySet())
    private val _searchSort = MutableStateFlow(SearchSortOption.RELEVANCE)
    private val _searchSortOrder = MutableStateFlow(SortOrder.DESC)

    private val searchSortPair = combine(_searchSort, _searchSortOrder) { opt, order -> opt to order }

    val smartSearchState: StateFlow<SmartSearchUiState> = combine(
        _searchQuery,
        _searchQuery.debounce(120),
        _searchFilters,
        searchSortPair,
        userPrefs.map { it.showHiddenFiles }.distinctUntilChanged()
    ) { rawQuery, debouncedQuery, filters, sortPair, showHidden ->
        SearchParams(rawQuery, debouncedQuery, filters, sortPair.first, sortPair.second, showHidden)
    }.flatMapLatest { params ->
        repository.observeSmartSearch(
            query = params.debouncedQuery,
            activeFilters = params.filters,
            sortOption = params.sort,
            sortOrder = params.sortOrder,
            showHidden = params.showHidden
        ).map { results ->
            SmartSearchUiState(
                query = params.rawQuery,
                activeFilters = params.filters,
                sortOption = params.sort,
                sortOrder = params.sortOrder,
                results = results,
                isLoading = false
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SmartSearchUiState())

    private data class SearchParams(
        val rawQuery: String,
        val debouncedQuery: String,
        val filters: Set<SmartFilter>,
        val sort: SearchSortOption,
        val sortOrder: SortOrder,
        val showHidden: Boolean
    )

    init {
        viewModelScope.launch {
            preferences.ensureDefaultPinsSeeded()
        }
        viewModelScope.launch {
            worker.events.collect { event ->
                val message = when (event) {
                    is FileOpEvent.Success -> event.message
                    is FileOpEvent.Partial -> event.message
                    is FileOpEvent.Error -> event.message
                    is FileOpEvent.Cancelled -> event.message
                }
                _toastMessages.emit(message)
                _refreshSignal.update { it + 1L }
                refreshStorageOverview()
            }
        }
        refreshStorageOverview()
        refreshWorkflowCandidates()
    }

    fun onStoragePermissionGranted() {
        refreshStorageOverview()
        indexer.scheduleIncrementalScan(force = false)
    }

    fun triggerReindex() {
        indexer.scheduleIncrementalScan(force = true)
        emitToast("Scanning local storage...")
    }

    fun triggerExpeditedReindex(context: Context) {
        IndexWorker.enqueueExpedited(context)
        emitToast("Background storage scan queued...")
    }

    fun startDownloadObserver() {
        downloadObserver.startWatching()
    }

    fun refreshRecentDownloadsNow() {
        downloadObserver.refreshPriorityDirs()
    }

    fun stopDownloadObserver() {
        downloadObserver.stopWatching()
    }

    fun refreshStorageOverview() {
        viewModelScope.launch {
            _storageOverview.value = repository.getStorageOverview()
        }
    }

    fun refreshWorkflowCandidates() {
        viewModelScope.launch(Dispatchers.IO) {
            val candidates = WorkflowCandidates(
                pdfApps = router.discoverPdfApps(),
                documentApps = router.discoverDocumentApps(),
                emailApps = router.discoverEmailApps(),
                smsApps = router.discoverSmsApps()
            )
            _workflowCandidates.value = candidates
        }
    }

    // Smart Search controls
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSearchFilter(filter: SmartFilter) {
        _searchFilters.update { current ->
            if (filter in current) current - filter else current + filter
        }
    }

    fun setInitialSearchFilter(filter: SmartFilter?) {
        _searchFilters.value = if (filter != null) setOf(filter) else emptySet()
    }

    fun updateSearchSort(sort: SearchSortOption) {
        if (_searchSort.value == sort) {
            _searchSortOrder.value = if (_searchSortOrder.value == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
        } else {
            _searchSort.value = sort
            _searchSortOrder.value = when (sort) {
                SearchSortOption.NAME, SearchSortOption.TYPE -> SortOrder.ASC
                SearchSortOption.RELEVANCE, SearchSortOption.DATE, SearchSortOption.SIZE -> SortOrder.DESC
            }
        }
    }

    fun toggleSearchSortOrder() {
        _searchSortOrder.value = if (_searchSortOrder.value == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchFilters.value = emptySet()
    }

    // Directory & collections
    suspend fun loadDirectory(
        path: String,
        showHidden: Boolean,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): DirectoryLoadResult = repository.listDirectory(path, showHidden, sortOption, sortOrder)

    fun observeCategory(category: FileCategory): Flow<List<FileItem>> =
        userPrefs.map { it.showHiddenFiles }.distinctUntilChanged().flatMapLatest { showHidden ->
            repository.observeCategory(category, showHidden)
        }

    fun observeSmartFilter(filter: SmartFilter): Flow<List<FileItem>> =
        userPrefs.map { it.showHiddenFiles }.distinctUntilChanged().flatMapLatest { showHidden ->
            repository.observeSmartFilter(filter, showHidden)
        }

    fun observeRecommendation(kind: RecommendationKind): Flow<List<FileItem>> =
        userPrefs.map { it.showHiddenFiles }.distinctUntilChanged().flatMapLatest { showHidden ->
            repository.observeRecommendation(kind, showHidden)
        }

    suspend fun getSiblingImages(parentPath: String): List<FileItem> =
        repository.getSiblingImages(parentPath, userPrefs.value.showHiddenFiles)

    suspend fun readTextFile(path: String): Result<TextFileContent> =
        repository.readTextFile(path, cacheDir = container.cacheDir)

    suspend fun stageRestrictedFileForPreview(item: FileItem): File? =
        repository.stageRestrictedFileForAccess(item, container.cacheDir)

    // Shizuku / Almost-Root controls
    fun requestShizukuPermission() {
        ShizukuManager.requestPermission()
    }

    fun reconnectShizuku() {
        ShizukuManager.refreshStatus()
        if (ShizukuManager.status.value == ShizukuStatus.READY) {
            emitToast("Shizuku service connected")
        }
    }

    fun refreshShizukuStatus() {
        ShizukuManager.refreshStatus()
    }

    suspend fun saveTextFile(path: String, content: String): Result<Unit> {
        val result = repository.saveTextFile(path, content)
        if (result.isSuccess) {
            withContext(Dispatchers.IO) { indexer.notifyPathCreatedOrUpdated(path) }
            emitToast("Saved changes")
        } else {
            emitToast(result.exceptionOrNull()?.message ?: "Failed to save file")
        }
        return result
    }

    suspend fun computeFolderSize(path: String): Long = repository.computeFolderSizeBytes(path)

    // Preferences
    fun toggleViewMode() {
        viewModelScope.launch { preferences.toggleViewMode() }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch { preferences.setViewMode(mode) }
    }

    fun setSort(option: SortOption, order: SortOrder) {
        viewModelScope.launch { preferences.setSort(option, order) }
    }

    fun setShowHiddenFiles(show: Boolean) {
        viewModelScope.launch { preferences.setShowHiddenFiles(show) }
    }

    fun togglePinnedFolder(path: String) {
        viewModelScope.launch {
            val wasPinned = path in userPrefs.value.pinnedFolders
            preferences.togglePinnedFolder(path)
            emitToast(if (wasPinned) "Removed from pinned folders" else "Pinned to Home")
        }
    }

    fun setTextPreviewFontSize(sp: Float) {
        viewModelScope.launch { preferences.setTextPreviewFontSize(sp) }
    }

    fun setTextWrapLines(wrap: Boolean) {
        viewModelScope.launch { preferences.setTextWrapLines(wrap) }
    }

    fun setPdfPackage(pkg: String) {
        viewModelScope.launch {
            preferences.setPdfPackage(pkg)
            emitToast("Updated default PDF app")
        }
    }

    fun setDocumentPackage(pkg: String) {
        viewModelScope.launch {
            preferences.setDocumentPackage(pkg)
            emitToast("Updated default document app")
        }
    }

    fun setEmailPackage(pkg: String) {
        viewModelScope.launch {
            preferences.setEmailPackage(pkg)
            emitToast("Updated quick email app")
        }
    }

    fun setSmsPackage(pkg: String) {
        viewModelScope.launch {
            preferences.setSmsPackage(pkg)
            emitToast("Updated quick text/SMS app")
        }
    }

    // Clipboard & async background workers
    fun stageCopy(paths: List<String>) {
        if (paths.isEmpty()) return
        _clipboard.value = ClipboardState(paths = paths, mode = ClipboardMode.COPY)
        emitToast("${paths.size} item(s) ready to copy. Open destination folder and tap Paste.")
    }

    fun stageMove(paths: List<String>) {
        if (paths.isEmpty()) return
        _clipboard.value = ClipboardState(paths = paths, mode = ClipboardMode.MOVE)
        emitToast("${paths.size} item(s) ready to move. Open destination folder and tap Move here.")
    }

    fun clearClipboard() {
        _clipboard.value = ClipboardState()
    }

    fun executeClipboardIn(destinationDirPath: String) {
        val current = _clipboard.value
        if (current.isEmpty) return
        _clipboard.value = ClipboardState()
        when (current.mode) {
            ClipboardMode.COPY -> worker.copyFiles(current.paths, destinationDirPath)
            ClipboardMode.MOVE -> worker.moveFiles(current.paths, destinationDirPath)
        }
    }

    fun renameItem(path: String, newName: String) {
        worker.renameFile(path, newName)
    }

    fun createFolder(parentDirPath: String, name: String) {
        worker.createFolder(parentDirPath, name)
    }

    fun deleteItems(paths: List<String>, permanent: Boolean = false) {
        worker.deleteFiles(paths, permanent = permanent)
    }

    fun restoreTrash(entries: List<TrashEntity>) {
        worker.restoreFromTrash(entries)
    }

    fun deleteTrashPermanently(entries: List<TrashEntity>) {
        worker.deleteTrashPermanently(entries)
    }

    fun emptyTrash() {
        worker.emptyTrash()
    }

    fun respondToConflict(choice: ConflictChoice, applyToAll: Boolean) {
        worker.respondToConflict(choice, applyToAll)
    }

    fun copyDirectTo(sourcePaths: List<String>, destinationDirPath: String) {
        worker.copyFiles(sourcePaths, destinationDirPath)
    }

    fun moveDirectTo(sourcePaths: List<String>, destinationDirPath: String) {
        worker.moveFiles(sourcePaths, destinationDirPath)
    }

    fun setLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { appearancePrefs.setLayoutMode(mode) }
    }

    fun setColorTheme(theme: AppColorTheme) {
        viewModelScope.launch { appearancePrefs.setColorTheme(theme) }
    }

    fun setDisplayDensity(density: DisplayDensity) {
        viewModelScope.launch { appearancePrefs.setDisplayDensity(density) }
    }

    fun setLeftHanded(enabled: Boolean) {
        viewModelScope.launch { appearancePrefs.setLeftHanded(enabled) }
    }

    fun archiveItems(paths: List<String>, destinationDirPath: String, archiveName: String) {
        worker.archiveToZip(paths, destinationDirPath, archiveName)
    }

    fun extractZip(item: FileItem, targetFolderName: String, destinationDirPath: String = item.parentPath) {
        if (repository.isRestrictedPath(item.path)) {
            viewModelScope.launch {
                val staged = repository.stageRestrictedFileForAccess(item, container.cacheDir)
                if (staged == null) {
                    emitToast("Connect Shizuku to extract archives from Android/data or Android/obb.")
                    return@launch
                }
                val safeDest = if (repository.isRestrictedPath(destinationDirPath)) {
                    StorageConstants.DOWNLOADS_DIR
                } else {
                    destinationDirPath
                }
                worker.extractZip(
                    zipPath = item.path,
                    destinationDirPath = safeDest,
                    targetFolderName = targetFolderName,
                    overrideZipFile = staged
                )
            }
        } else {
            worker.extractZip(
                zipPath = item.path,
                destinationDirPath = destinationDirPath,
                targetFolderName = targetFolderName
            )
        }
    }

    fun batchRename(operations: List<Pair<String, String>>) {
        worker.batchRename(operations)
    }

    fun cancelActiveOperation() {
        worker.cancelActiveOperation()
    }

    // Explicit app routing actions (bridges restricted Android/data files via cacheDir/shizuku_bridge/)
    fun openExternalWithWorkflowDefault(item: FileItem) {
        viewModelScope.launch {
            val staged = if (repository.isRestrictedPath(item.path)) {
                repository.stageRestrictedFileForAccess(item, container.cacheDir)
                    ?: run {
                        emitToast("Connect Shizuku to open files in Android/data or Android/obb.")
                        return@launch
                    }
            } else null
            router.openWithWorkflowDefault(item, userPrefs.value.workflowDefaults, overrideFile = staged)
                .onSuccess { msg -> emitToast(msg) }
                .onFailure { err -> emitToast(err.message ?: "No app available to open this file.") }
        }
    }

    fun openWithChooser(item: FileItem) {
        viewModelScope.launch {
            val staged = if (repository.isRestrictedPath(item.path)) {
                repository.stageRestrictedFileForAccess(item, container.cacheDir)
                    ?: run {
                        emitToast("Connect Shizuku to open files in Android/data or Android/obb.")
                        return@launch
                    }
            } else null
            router.openWithChooser(item, overrideFile = staged)
                .onFailure { err -> emitToast(err.message ?: "No app available to open this file.") }
        }
    }

    fun shareFiles(items: List<FileItem>) {
        viewModelScope.launch {
            val overrides = stageRestrictedMap(items) ?: return@launch
            router.shareFiles(items, overrideFiles = overrides)
                .onFailure { err -> emitToast(err.message ?: "Unable to share selected file(s).") }
        }
    }

    fun quickSendEmail(items: List<FileItem>) {
        viewModelScope.launch {
            val overrides = stageRestrictedMap(items) ?: return@launch
            router.quickSendEmail(items, userPrefs.value.workflowDefaults.emailPackage, overrideFiles = overrides)
                .onSuccess { msg -> emitToast(msg) }
                .onFailure { err -> emitToast(err.message ?: "No email app found.") }
        }
    }

    fun quickSendSms(items: List<FileItem>) {
        viewModelScope.launch {
            val overrides = stageRestrictedMap(items) ?: return@launch
            router.quickSendSms(items, userPrefs.value.workflowDefaults.smsPackage, overrideFiles = overrides)
                .onSuccess { msg -> emitToast(msg) }
                .onFailure { err -> emitToast(err.message ?: "No messaging app found.") }
        }
    }

    private suspend fun stageRestrictedMap(items: List<FileItem>): Map<String, File>? {
        val restricted = items.filter { !it.isDirectory && repository.isRestrictedPath(it.path) }
        if (restricted.isEmpty()) return emptyMap()
        if (!ShizukuManager.isReady()) {
            emitToast("Connect Shizuku to share files from Android/data or Android/obb.")
            return null
        }
        val map = mutableMapOf<String, File>()
        for (item in restricted) {
            val staged = repository.stageRestrictedFileForAccess(item, container.cacheDir)
            if (staged != null) {
                map[item.path] = staged
            } else {
                emitToast("Could not stage ${item.name} from restricted storage.")
                return null
            }
        }
        return map
    }

    fun openAppDefaultSettings(packageName: String) {
        router.openAppOpenByDefaultSettings(packageName)
            .onFailure { emitToast("Could not open system settings.") }
    }

    fun openAllFilesAccessSettings() {
        router.openAllFilesAccessSettings()
            .onFailure { emitToast("Could not open All files access settings.") }
    }

    fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    // External & Cloud Drives (Android SAF)
    data class PendingExternalDrive(
        val treeUri: Uri,
        val authority: String,
        val suggestedLabel: String,
        val detectedProvider: ExternalDriveProvider,
        val canWrite: Boolean
    )

    fun prepareExternalDrive(
        treeUri: Uri,
        grantFlags: Int,
        preferredProvider: ExternalDriveProvider,
        onReady: (PendingExternalDrive) -> Unit
    ) {
        viewModelScope.launch {
            val (hasRead, hasWrite) = safRepo.takePersistablePermission(treeUri, grantFlags)
            if (!hasRead) {
                emitToast("Could not save persistent access for that folder.")
                return@launch
            }
            val (_, rootName) = safRepo.resolveRootInfo(treeUri)
            val detected = ExternalDriveProvider.detectFromUri(treeUri).let { auto ->
                if (auto == ExternalDriveProvider.OTHER) preferredProvider else auto
            }
            val suggested = when {
                rootName.isBlank() || rootName.equals("primary", ignoreCase = true) -> detected.defaultName
                detected != ExternalDriveProvider.USB_SD && detected != ExternalDriveProvider.OTHER ->
                    if (rootName.contains(detected.label, ignoreCase = true)) rootName else "${detected.label} ($rootName)"
                else -> rootName
            }
            onReady(
                PendingExternalDrive(
                    treeUri = treeUri,
                    authority = treeUri.authority.orEmpty(),
                    suggestedLabel = suggested,
                    detectedProvider = detected,
                    canWrite = hasWrite
                )
            )
        }
    }

    fun saveNewExternalDrive(
        label: String,
        provider: ExternalDriveProvider,
        pending: PendingExternalDrive
    ) {
        viewModelScope.launch {
            val entry = ExternalDriveEntry(
                id = UUID.randomUUID().toString(),
                label = label.trim().ifBlank { provider.defaultName },
                provider = provider,
                treeUri = pending.treeUri.toString(),
                authority = pending.authority,
                addedAtMs = System.currentTimeMillis(),
                canWrite = pending.canWrite,
                isAccessible = true
            )
            externalDrivePrefs.addDrive(entry)
            emitToast("Added \"${entry.label}\"")
        }
    }

    fun updateExternalDriveMetadata(
        id: String,
        label: String,
        provider: ExternalDriveProvider
    ) {
        viewModelScope.launch {
            externalDrivePrefs.updateDriveMetadata(id, label, provider)
            emitToast("Drive updated")
        }
    }

    fun reconnectExternalDrive(id: String, newTreeUri: Uri, grantFlags: Int) {
        viewModelScope.launch {
            val (hasRead, hasWrite) = safRepo.takePersistablePermission(newTreeUri, grantFlags)
            if (!hasRead) {
                emitToast("Permission could not be saved. Try again.")
                return@launch
            }
            externalDrivePrefs.reconnectDrive(
                id = id,
                newTreeUri = newTreeUri.toString(),
                newAuthority = newTreeUri.authority.orEmpty(),
                canWrite = hasWrite
            )
            emitToast("Drive reconnected")
        }
    }

    fun removeExternalDrive(id: String) {
        viewModelScope.launch {
            val removed = externalDrivePrefs.removeDrive(id)
            if (removed != null) {
                safRepo.releasePersistablePermission(removed.treeUri)
                emitToast("Removed \"${removed.label}\"")
            }
        }
    }

    suspend fun loadExternalDriveChildren(
        treeUriString: String,
        parentDocumentId: String?,
        showHidden: Boolean
    ): SafLoadResult = safRepo.listChildren(treeUriString, parentDocumentId, showHidden)

    suspend fun createExternalFolder(
        treeUriString: String,
        parentDocumentId: String,
        name: String
    ): Boolean {
        val result = safRepo.createFolder(treeUriString, parentDocumentId, name)
        result.onSuccess { emitToast("Created folder \"$name\"") }
            .onFailure { emitToast(it.message ?: "Could not create folder.") }
        return result.isSuccess
    }

    suspend fun renameExternalDocument(
        treeUriString: String,
        documentId: String,
        newName: String
    ): Boolean {
        val result = safRepo.renameDocument(treeUriString, documentId, newName)
        result.onSuccess { emitToast("Renamed to \"$newName\"") }
            .onFailure { emitToast(it.message ?: "Could not rename item.") }
        return result.isSuccess
    }

    suspend fun deleteExternalDocument(
        treeUriString: String,
        documentId: String
    ): Boolean {
        val result = safRepo.deleteDocument(treeUriString, documentId)
        result.onSuccess { emitToast("Item deleted") }
            .onFailure { emitToast(it.message ?: "Could not delete item.") }
        return result.isSuccess
    }

    suspend fun copyExternalDocToDownloads(doc: SafDocumentItem) {
        val result = safRepo.copyToLocalDownloads(doc.uri, doc.name)
        result.onSuccess { file ->
            withContext(Dispatchers.IO) { indexer.notifyPathCreatedOrUpdated(file.absolutePath) }
            emitToast("Saved to Download/${file.name}")
        }.onFailure { err ->
            emitToast(err.message ?: "Could not save copy to Downloads.")
        }
    }

    fun openExternalDocument(doc: SafDocumentItem) {
        safRepo.openDocument(doc)
            .onFailure { emitToast(it.message ?: "No app found to open this file.") }
    }

    fun quickOpenSingleCloudUri(uri: Uri) {
        safRepo.openSinglePickedUri(uri)
            .onFailure { emitToast(it.message ?: "Could not open selected file.") }
    }

    fun shareExternalDocument(doc: SafDocumentItem) {
        safRepo.shareDocument(doc)
            .onFailure { emitToast(it.message ?: "Could not share this file.") }
    }

    // Cloud Drives (OAuth 2.0 + PKCE direct root browsing)
    fun isCloudProviderConfigured(provider: CloudProvider): Boolean =
        cloudOAuthManager.isConfiguredWith(provider, customCloudClientIds.value)

    fun saveCloudClientId(provider: CloudProvider, rawClientId: String) {
        val cleaned = rawClientId.trim()
        if (cleaned.isEmpty()) {
            viewModelScope.launch {
                cloudAccountPrefs.setCustomClientId(provider, "")
                emitToast("Cleared custom ${provider.displayName} Client ID")
            }
            return
        }
        if (cleaned.any { it.isWhitespace() } || cleaned.length < 6 || cleaned.length > 256) {
            emitToast("Enter a valid ${provider.displayName} Client ID without spaces.")
            return
        }
        viewModelScope.launch {
            cloudAccountPrefs.setCustomClientId(provider, cleaned)
            emitToast("Saved ${provider.displayName} Client ID")
        }
    }

    fun clearCloudClientId(provider: CloudProvider) {
        viewModelScope.launch {
            cloudAccountPrefs.setCustomClientId(provider, "")
            emitToast("Removed custom ${provider.displayName} Client ID")
        }
    }

    fun importPickedUrisToDownloads(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            safRepo.copyPickedUrisToDownloads(uris)
                .onSuccess { count ->
                    withContext(Dispatchers.IO) { indexer.scanPriorityFolders() }
                    refreshStorageOverview()
                    emitToast(
                        if (count == 1) "Saved 1 file to Download/"
                        else "Saved $count files to Download/"
                    )
                }
                .onFailure { err ->
                    emitToast(err.message ?: "Could not import selected file(s).")
                }
        }
    }

    suspend fun buildIncomingSharePayload(
        uris: List<Uri>,
        sharedText: String?,
        sharedSubject: String?,
        fallbackMimeType: String
    ): IncomingSharePayload = withContext(Dispatchers.IO) {
        val items = uris.map { uri ->
            val name = safRepo.resolveDisplayName(uri)
            val size = safRepo.resolveSizeBytes(uri)
            IncomingShareItem(
                uri = uri,
                displayName = name,
                mimeType = fallbackMimeType,
                sizeBytes = size
            )
        }
        IncomingSharePayload(
            items = items,
            sharedText = sharedText,
            sharedSubject = sharedSubject
        )
    }

    fun saveIncomingShare(
        payload: IncomingSharePayload,
        destinationDirPath: String,
        customFileName: String?,
        onFinished: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            safRepo.saveSharedPayload(payload, destinationDirPath, customFileName)
                .onSuccess { savedFiles ->
                    withContext(Dispatchers.IO) {
                        savedFiles.forEach { file ->
                            indexer.notifyPathCreatedOrUpdated(file.absolutePath)
                        }
                    }
                    refreshStorageOverview()
                    val folderLabel = File(destinationDirPath).name.ifBlank { "Download" }
                    val message = if (savedFiles.size == 1) {
                        "Saved \"${savedFiles.first().name}\" to $folderLabel/"
                    } else {
                        "Saved ${savedFiles.size} files to $folderLabel/"
                    }
                    emitToast(message)
                    onFinished(true)
                }
                .onFailure { err ->
                    emitToast(err.message ?: "Could not save shared file(s).")
                    onFinished(false)
                }
        }
    }

    fun createGoogleAccountPickerIntent(selectedEmail: String? = null) =
        deviceGoogleAuthManager.createGoogleAccountPickerIntent(selectedEmail)

    fun authorizeDeviceGoogleAccount(
        accountEmail: String,
        customLabel: String = "",
        reconnectAccountId: String? = null,
        onNeedsResolution: (DeviceGoogleAuthStep.NeedsResolution) -> Unit,
        onReady: (CloudAccount) -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val step = deviceGoogleAuthManager.authorizeAccount(accountEmail, customLabel, reconnectAccountId)) {
                is DeviceGoogleAuthStep.Ready -> {
                    val verb = if (step.isReconnect) "Reconnected" else "Connected"
                    emitToast("$verb ${step.account.label}")
                    onReady(step.account)
                }
                is DeviceGoogleAuthStep.NeedsResolution -> onNeedsResolution(step)
                is DeviceGoogleAuthStep.Failure -> emitToast(step.message)
            }
        }
    }

    fun handleDeviceGoogleResolution(
        data: android.content.Intent?,
        accountEmail: String,
        customLabel: String,
        reconnectAccountId: String?,
        onSuccess: (CloudAccount) -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val result = deviceGoogleAuthManager.handleResolutionResult(
                data = data,
                accountEmail = accountEmail,
                customLabel = customLabel,
                reconnectAccountId = reconnectAccountId
            )) {
                is CloudAuthResult.Success -> {
                    val verb = if (result.isReconnect) "Reconnected" else "Connected"
                    emitToast("$verb ${result.account.label}")
                    onSuccess(result.account)
                }
                is CloudAuthResult.Error -> emitToast(result.message)
            }
        }
    }

    fun startCloudSignIn(
        provider: CloudProvider,
        customLabel: String = "",
        reconnectAccountId: String? = null
    ) {
        viewModelScope.launch {
            cloudOAuthManager.startSignIn(provider, customLabel, reconnectAccountId)
                .onFailure { err -> emitToast(err.message ?: "Could not launch ${provider.displayName} sign-in.") }
        }
    }

    fun handleOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            when (val result = cloudOAuthManager.handleRedirect(uri)) {
                is CloudAuthResult.Success -> {
                    val verb = if (result.isReconnect) "Reconnected" else "Signed in to"
                    emitToast("$verb ${result.account.label}")
                }
                is CloudAuthResult.Error -> {
                    emitToast(result.message)
                }
            }
        }
    }

    fun renameCloudAccount(accountId: String, newLabel: String) {
        viewModelScope.launch {
            cloudAccountPrefs.updateLabel(accountId, newLabel)
            emitToast("Account label updated")
        }
    }

    fun removeCloudAccount(accountId: String) {
        viewModelScope.launch {
            val removed = cloudAccountPrefs.removeAccount(accountId)
            if (removed != null) {
                cloudOAuthManager.revokeBestEffort(removed)
                emitToast("Signed out of ${removed.label}")
            }
        }
    }

    suspend fun listCloudChildren(
        account: CloudAccount,
        folderId: String,
        showHidden: Boolean
    ): CloudListResult = cloudDriveClient.listChildren(account, folderId, showHidden)

    suspend fun createCloudFolder(
        account: CloudAccount,
        parentId: String,
        name: String
    ): Boolean {
        val result = cloudDriveClient.createFolder(account, parentId, name)
        result.onSuccess { emitToast("Created folder \"$name\"") }
            .onFailure { emitToast(it.message ?: "Could not create folder.") }
        return result.isSuccess
    }

    suspend fun renameCloudItem(
        account: CloudAccount,
        item: CloudFileItem,
        newName: String
    ): Boolean {
        val result = cloudDriveClient.renameItem(account, item, newName)
        result.onSuccess { emitToast("Renamed to \"$newName\"") }
            .onFailure { emitToast(it.message ?: "Could not rename item.") }
        return result.isSuccess
    }

    suspend fun deleteCloudItem(
        account: CloudAccount,
        item: CloudFileItem
    ): Boolean {
        val result = cloudDriveClient.deleteItem(account, item)
        val doneMsg = if (account.provider == CloudProvider.GOOGLE_DRIVE) "Moved to Drive Trash" else "Item deleted"
        result.onSuccess { emitToast(doneMsg) }
            .onFailure { emitToast(it.message ?: "Could not delete item.") }
        return result.isSuccess
    }

    suspend fun downloadCloudItem(account: CloudAccount, item: CloudFileItem): Boolean {
        val result = cloudDriveClient.downloadToDownloads(account, item)
        result.onSuccess { file ->
            withContext(Dispatchers.IO) { indexer.notifyPathCreatedOrUpdated(file.absolutePath) }
            refreshStorageOverview()
            emitToast("Saved to Download/${file.name}")
        }.onFailure { err ->
            emitToast(err.message ?: "Could not download file.")
        }
        return result.isSuccess
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FileManagerViewModel(container) as T
        }
    }
}
