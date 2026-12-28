package com.scriptedgenius.filemanager

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.scriptedgenius.filemanager.core.background.DownloadFileObserver
import com.scriptedgenius.filemanager.core.cloud.CloudAccountPreferences
import com.scriptedgenius.filemanager.core.cloud.CloudDriveClient
import com.scriptedgenius.filemanager.core.cloud.CloudOAuthManager
import com.scriptedgenius.filemanager.core.cloud.DeviceGoogleAuthManager
import com.scriptedgenius.filemanager.core.data.FileOperationWorker
import com.scriptedgenius.filemanager.core.data.FileRepository
import com.scriptedgenius.filemanager.core.data.LocalFileRepository
import com.scriptedgenius.filemanager.core.data.SafDriveRepository
import com.scriptedgenius.filemanager.core.db.AppDatabase
import com.scriptedgenius.filemanager.core.db.FileIndexer
import com.scriptedgenius.filemanager.core.media.ThumbnailLoader
import com.scriptedgenius.filemanager.core.prefs.AppearancePreferences
import com.scriptedgenius.filemanager.core.prefs.ExternalDrivePreferences
import com.scriptedgenius.filemanager.core.prefs.WorkflowPreferences
import com.scriptedgenius.filemanager.core.routing.AppRouter
import com.scriptedgenius.filemanager.core.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val cacheDir: File = application.cacheDir
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val preferences: WorkflowPreferences by lazy { WorkflowPreferences(application) }
    val appearancePrefs: AppearancePreferences by lazy { AppearancePreferences(application) }
    val externalDrivePrefs: ExternalDrivePreferences by lazy { ExternalDrivePreferences(application) }
    val safDriveRepository: SafDriveRepository by lazy { SafDriveRepository(application) }
    val cloudAccountPrefs: CloudAccountPreferences by lazy { CloudAccountPreferences(application) }
    val deviceGoogleAuthManager: DeviceGoogleAuthManager by lazy { DeviceGoogleAuthManager(application, cloudAccountPrefs) }
    val cloudOAuthManager: CloudOAuthManager by lazy { CloudOAuthManager(application, cloudAccountPrefs, deviceGoogleAuthManager) }
    val cloudDriveClient: CloudDriveClient by lazy { CloudDriveClient(cloudOAuthManager) }
    val indexer: FileIndexer by lazy { FileIndexer(database.fileIndexDao(), appScope) }
    val downloadObserver: DownloadFileObserver by lazy { DownloadFileObserver(indexer) }
    val repository: FileRepository by lazy { LocalFileRepository(database.fileIndexDao()) }
    val worker: FileOperationWorker by lazy { FileOperationWorker(indexer, database.trashDao()) }
    val router: AppRouter by lazy { AppRouter(application) }
}

class FolioApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        ShizukuManager.init(this)
        container = AppContainer(this)
    }

    /**
     * Offline-only Coil ImageLoader with bounded 20% memory cache, 100 MB disk cache,
     * VideoFrameDecoder, and PdfRenderer first-page thumbnails.
     */
    override fun newImageLoader(): ImageLoader = ThumbnailLoader.getOrCreate(this)
}
