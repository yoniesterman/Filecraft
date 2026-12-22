package com.scriptedgenius.filemanager.core.routing

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.ResolvedAppInfo
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.WorkflowDefaults
import com.scriptedgenius.filemanager.core.util.MimeHelper
import java.io.File

class AppRouter(private val context: Context) {

    val authority: String = "${context.packageName}.fileprovider"

    fun uriForFile(file: File): Uri = FileProvider.getUriForFile(context, authority, file)

    fun discoverPdfApps(): List<ResolvedAppInfo> {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://example/sample.pdf"), "application/pdf")
        }
        val altIntent = Intent(Intent.ACTION_VIEW).apply {
            type = "application/pdf"
        }
        return queryDistinctApps(listOf(intent, altIntent), preferredHint = "pdf craft")
    }

    fun discoverDocumentApps(): List<ResolvedAppInfo> {
        val intents = listOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "application/rtf",
            "text/plain",
            "text/markdown"
        ).map { mime ->
            Intent(Intent.ACTION_VIEW).apply { type = mime }
        }
        return queryDistinctApps(intents, preferredHint = "wordcraft")
    }

    fun discoverEmailApps(): List<ResolvedAppInfo> {
        val sendTo = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        return queryDistinctApps(listOf(sendTo), preferredHint = "mail")
    }

    fun discoverSmsApps(): List<ResolvedAppInfo> {
        val sendTo = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        return queryDistinctApps(listOf(sendTo), preferredHint = "messages")
    }

    fun getAppLabel(packageName: String): String {
        if (packageName.isBlank()) return "System chooser"
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    /**
     * Opens a PDF or document directly in the configured default package if available,
     * falling back safely to the Android chooser if unset or uninstalled.
     */
    fun openWithWorkflowDefault(
        item: FileItem,
        defaults: WorkflowDefaults,
        overrideFile: File? = null
    ): Result<String> {
        val targetPackage = when {
            item.isPdf -> defaults.pdfPackage
            item.isWordDocument -> defaults.documentPackage
            else -> ""
        }
        return if (targetPackage.isNotBlank()) {
            openWithSpecificPackage(item, targetPackage, overrideFile)
                .recoverCatching {
                    openWithChooser(item, overrideFile).getOrThrow()
                    "Opened via chooser (default app unavailable)"
                }
        } else {
            openWithChooser(item, overrideFile)
        }
    }

    fun openWithSpecificPackage(
        item: FileItem,
        packageName: String,
        overrideFile: File? = null
    ): Result<String> = runCatching {
        val file = overrideFile ?: item.toFile()
        require(file.exists() && file.isFile) { "File not found." }
        val uri = uriForFile(file)
        val mime = item.mimeType.ifBlank { MimeHelper.detectMimeType(item.name, item.extension) }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            setPackage(packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri(item.name, uri)
        }

        context.startActivity(intent)
        "Opened with ${getAppLabel(packageName)}"
    }

    fun openWithChooser(
        item: FileItem,
        overrideFile: File? = null
    ): Result<String> = runCatching {
        val file = overrideFile ?: item.toFile()
        require(file.exists() && file.isFile) { "File not found." }
        val uri = uriForFile(file)
        val mime = item.mimeType.ifBlank { MimeHelper.detectMimeType(item.name, item.extension) }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(item.name, uri)
        }
        val chooser = Intent.createChooser(viewIntent, "Open ${item.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        "Opened chooser"
    }

    fun shareFiles(
        items: List<FileItem>,
        chooserTitle: String = "Share files",
        overrideFiles: Map<String, File> = emptyMap()
    ): Result<Unit> = runCatching {
        val validPairs = items
            .filter { !it.isDirectory }
            .map { it to (overrideFiles[it.path] ?: it.toFile()) }
            .filter { (_, f) -> f.exists() }
        require(validPairs.isNotEmpty()) { "Select at least one file to share." }

        val sendIntent = buildShareIntent(validPairs)
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun quickSendEmail(
        items: List<FileItem>,
        emailPackage: String,
        overrideFiles: Map<String, File> = emptyMap()
    ): Result<String> = runCatching {
        val validPairs = items
            .filter { !it.isDirectory }
            .map { it to (overrideFiles[it.path] ?: it.toFile()) }
            .filter { (_, f) -> f.exists() }
        require(validPairs.isNotEmpty()) { "Select at least one file to email." }

        val intent = buildShareIntent(validPairs)
        if (emailPackage.isNotBlank()) {
            intent.setPackage(emailPackage)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { context.startActivity(intent) }.isSuccess
            if (resolved) return@runCatching "Sent to ${getAppLabel(emailPackage)}"
        }

        val fallback = buildShareIntent(validPairs)
        val chooser = Intent.createChooser(fallback, "Send via Email").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        "Opened share sheet"
    }

    fun quickSendSms(
        items: List<FileItem>,
        smsPackage: String,
        overrideFiles: Map<String, File> = emptyMap()
    ): Result<String> = runCatching {
        val validPairs = items
            .filter { !it.isDirectory }
            .map { it to (overrideFiles[it.path] ?: it.toFile()) }
            .filter { (_, f) -> f.exists() }
        require(validPairs.isNotEmpty()) { "Select at least one file to text." }

        val intent = buildShareIntent(validPairs)
        if (smsPackage.isNotBlank()) {
            intent.setPackage(smsPackage)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { context.startActivity(intent) }.isSuccess
            if (resolved) return@runCatching "Sent to ${getAppLabel(smsPackage)}"
        }

        val fallback = buildShareIntent(validPairs)
        val chooser = Intent.createChooser(fallback, "Send via Messages").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        "Opened share sheet"
    }

    fun openAllFilesAccessSettings(): Result<Unit> = runCatching {
        val appSpecific = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(appSpecific) }.isSuccess
        if (!launched) {
            val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    fun openAppOpenByDefaultSettings(targetPackage: String): Result<Unit> = runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(
                Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                Uri.parse("package:$targetPackage")
            )
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$targetPackage")
            )
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { context.startActivity(intent) }.isSuccess
        if (!ok) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$targetPackage")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    private fun buildShareIntent(files: List<Pair<FileItem, File>>): Intent {
        val uris = ArrayList<Uri>(files.size)
        val mimes = ArrayList<String>(files.size)
        files.forEach { (item, actualFile) ->
            uris.add(uriForFile(actualFile))
            mimes.add(item.mimeType.ifBlank { MimeHelper.detectMimeType(item.name, item.extension) })
        }
        val commonMime = MimeHelper.resolveCommonMimeType(mimes)

        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = commonMime
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = ClipData.newRawUri(files.first().first.name, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val clip = ClipData.newRawUri(files.first().first.name, uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = commonMime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun queryDistinctApps(
        intents: List<Intent>,
        preferredHint: String
    ): List<ResolvedAppInfo> {
        val pm = context.packageManager
        val seen = LinkedHashMap<String, ResolvedAppInfo>()

        for (intent in intents) {
            val matches: List<ResolveInfo> = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrDefault(emptyList())

            for (ri in matches) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (seen.containsKey(pkg)) continue
                val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
                seen[pkg] = ResolvedAppInfo(packageName = pkg, label = label)
            }
        }

        return seen.values.sortedWith(
            compareByDescending<ResolvedAppInfo> {
                it.label.contains(preferredHint, ignoreCase = true) ||
                    it.packageName.contains(preferredHint.replace(" ", ""), ignoreCase = true)
            }.thenBy { it.label.lowercase() }
        )
    }
}
