package com.scriptedgenius.filemanager.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.request.ErrorResult
import coil.request.Options
import coil.size.pxOrElse
import java.io.File

/**
 * Lightweight first-page PDF thumbnail fetcher powered by Android's built-in PdfRenderer.
 * Keeps everything strictly offline with zero extra PDF dependencies.
 */
class PdfThumbnailFetcher(
    private val file: File,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        val targetSize = options.size.width.pxOrElse { 256 }.coerceIn(64, 512)

        val bitmap = runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@runCatching null
                    renderer.openPage(0).use { page ->
                        val ratio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 1f
                        val bmpW: Int
                        val bmpH: Int
                        if (ratio >= 1f) {
                            bmpW = targetSize
                            bmpH = (targetSize / ratio).toInt().coerceAtLeast(1)
                        } else {
                            bmpH = targetSize
                            bmpW = (targetSize * ratio).toInt().coerceAtLeast(1)
                        }
                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull() ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory : Fetcher.Factory<File> {
        override fun create(data: File, options: Options, imageLoader: ImageLoader): Fetcher? {
            return if (data.extension.equals("pdf", ignoreCase = true)) {
                PdfThumbnailFetcher(data, options)
            } else {
                null
            }
        }
    }
}

object ThumbnailLoader {
    private const val DISK_CACHE_BYTES: Long = 100L * 1024L * 1024L // 100 MB
    private const val MEMORY_CACHE_PERCENT: Double = 0.20 // 20% of available heap

    @Volatile
    private var instance: ImageLoader? = null

    fun getOrCreate(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildOfflineLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildOfflineLoader(context: Context): ImageLoader {
        val offlineOnlyInterceptor = Interceptor { chain ->
            val data = chain.request.data
            val scheme = when (data) {
                is Uri -> data.scheme?.lowercase()
                is String -> Uri.parse(data).scheme?.lowercase()
                else -> null
            }
            if (scheme == "http" || scheme == "https") {
                return@Interceptor ErrorResult(
                    drawable = null,
                    request = chain.request,
                    throwable = SecurityException("Network image loading is disabled in FileCraft.")
                )
            }
            chain.proceed(chain.request)
        }

        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(MEMORY_CACHE_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "folio_thumb_cache"))
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .components {
                add(offlineOnlyInterceptor)
                add(VideoFrameDecoder.Factory())
                add(PdfThumbnailFetcher.Factory())
            }
            .networkObserverEnabled(false)
            .respectCacheHeaders(false)
            .crossfade(140)
            .build()
    }
}
