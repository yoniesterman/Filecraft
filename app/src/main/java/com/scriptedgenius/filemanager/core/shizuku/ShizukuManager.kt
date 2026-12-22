package com.scriptedgenius.filemanager.core.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.RemoteException
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File

enum class ShizukuStatus(val label: String, val description: String) {
    NOT_INSTALLED(
        label = "Not installed",
        description = "Install the Shizuku app to unlock Android/data and Android/obb folders."
    ),
    NOT_RUNNING(
        label = "Not running",
        description = "Open Shizuku and start the service (Wireless Debugging or ADB)."
    ),
    PERMISSION_REQUIRED(
        label = "Permission required",
        description = "Grant FileCraft permission to access Shizuku's privileged service."
    ),
    READY(
        label = "Connected",
        description = "Almost-root access active via Shizuku UserService."
    )
}

object ShizukuManager {
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE_SHIZUKU = 7042
    private const val BRIDGE_CACHE_DIR = "shizuku_bridge"

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var fileService: IPrivilegedFileService? = null

    @Volatile
    private var isBound = false

    @Volatile
    private var listenersRegistered = false

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        fileService = null
        isBound = false
        refreshStatus()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_SHIZUKU) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                bindService()
            } else {
                _status.value = ShizukuStatus.PERMISSION_REQUIRED
            }
        }
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service != null && service.pingBinder()) {
                fileService = IPrivilegedFileService.Stub.asInterface(service)
                isBound = true
                _status.value = ShizukuStatus.READY
            } else {
                fileService = null
                isBound = false
                refreshStatus()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            fileService = null
            isBound = false
            refreshStatus()
        }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }
        }
        refreshStatus()
    }

    fun refreshStatus() {
        val ctx = appContext ?: return
        if (!isShizukuInstalled(ctx)) {
            fileService = null
            isBound = false
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            fileService = null
            isBound = false
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }

        val hasPermission = runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!hasPermission) {
            fileService = null
            isBound = false
            _status.value = ShizukuStatus.PERMISSION_REQUIRED
            return
        }

        val activeSvc = fileService
        if (activeSvc != null && runCatching { activeSvc.asBinder().pingBinder() }.getOrDefault(false)) {
            _status.value = ShizukuStatus.READY
        } else {
            bindService()
        }
    }

    fun requestPermission() {
        val ctx = appContext ?: return
        if (!isShizukuInstalled(ctx)) {
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }
        runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindService()
            } else {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        }.onFailure {
            refreshStatus()
        }
    }

    fun bindService() {
        val ctx = appContext ?: return
        val args = buildUserServiceArgs(ctx) ?: return
        runCatching {
            Shizuku.bindUserService(args, userServiceConnection)
            isBound = true
        }.onFailure {
            isBound = false
            fileService = null
            refreshStatus()
        }
    }

    fun unbindService() {
        val ctx = appContext ?: return
        val args = buildUserServiceArgs(ctx)
        if (args != null && isBound) {
            runCatching { Shizuku.unbindUserService(args, userServiceConnection, true) }
        }
        fileService = null
        isBound = false
        refreshStatus()
    }

    fun isReady(): Boolean {
        val svc = fileService ?: return false
        return _status.value == ShizukuStatus.READY &&
            runCatching { svc.asBinder().pingBinder() }.getOrDefault(false)
    }

    private fun buildUserServiceArgs(context: Context): Shizuku.UserServiceArgs? {
        return runCatching {
            Shizuku.UserServiceArgs(
                ComponentName(context, PrivilegedFileService::class.java)
            )
                .daemon(false)
                .processNameSuffix("folio_file_service")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)
        }.getOrNull()
    }

    private fun isShizukuInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    // ---- Suspend AIDL helpers (safe against RemoteException / mid-session disconnects) ----

    suspend fun listFiles(path: String, showHidden: Boolean): List<PrivilegedFileItem>? =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext null
            try {
                svc.listFiles(path, showHidden)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                null
            } catch (_: SecurityException) {
                handleRemoteFailure()
                null
            }
        }

    suspend fun copyFile(srcPath: String, destPath: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.copyFile(srcPath, destPath)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    suspend fun moveFile(srcPath: String, destPath: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.moveFile(srcPath, destPath)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    suspend fun renameFile(path: String, newName: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.renameFile(path, newName)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    suspend fun deleteRecursive(path: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.deleteRecursive(path)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    suspend fun mkdirs(path: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.mkdirs(path)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    suspend fun exists(path: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = fileService ?: return@withContext false
            try {
                svc.exists(path)
            } catch (_: RemoteException) {
                handleRemoteFailure()
                false
            }
        }

    /**
     * Copies a restricted file (from Android/data or Android/obb) into app cacheDir/shizuku_bridge/
     * so FileProvider and native Compose previews can access it securely.
     */
    suspend fun stageFileToCache(srcPath: String, cacheDir: File): File? =
        withContext(Dispatchers.IO) {
            if (!isReady()) return@withContext null
            val bridgeDir = File(cacheDir, BRIDGE_CACHE_DIR).apply {
                if (!exists()) mkdirs()
                setReadable(true, false)
                setExecutable(true, false)
            }
            val srcName = File(srcPath).name.ifBlank { "shared_file" }
            val stableHash = Integer.toHexString(srcPath.hashCode())
            val cachedFile = File(bridgeDir, "${stableHash}_$srcName")
            val copied = copyFile(srcPath, cachedFile.absolutePath)
            if (copied && cachedFile.exists() && cachedFile.canRead()) cachedFile else null
        }

    fun clearBridgeCache(cacheDir: File) {
        val bridgeDir = File(cacheDir, BRIDGE_CACHE_DIR)
        if (bridgeDir.exists()) {
            bridgeDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    private fun handleRemoteFailure() {
        fileService = null
        isBound = false
        refreshStatus()
    }
}
