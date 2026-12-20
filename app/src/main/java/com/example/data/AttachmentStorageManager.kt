package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AttachmentStorageManager(private val context: Context) {

    val rootDir: File by lazy {
        File(context.filesDir, "attachments").apply { mkdirs() }
    }

    private val thumbCacheDir: File by lazy {
        File(context.cacheDir, "media_thumbs").apply { mkdirs() }
    }

    private val pdfMutex = Mutex()

    fun resolveFile(attachment: EntryAttachment): File {
        val normalized = attachment.relativePath.trimStart('/', '\\')
        val candidate = File(rootDir, normalized)
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrDefault(rootDir.absolutePath)
        val candCanonical = runCatching { candidate.canonicalPath }.getOrDefault(candidate.absolutePath)
        if (!candCanonical.startsWith(rootCanonical)) {
            return File(rootDir, sanitizeFileName(attachment.fileName))
        }
        return candidate
    }

    fun fileExists(attachment: EntryAttachment): Boolean {
        val file = resolveFile(attachment)
        return file.exists() && file.isFile
    }

    fun contentUri(attachment: EntryAttachment): Uri {
        val file = resolveFile(attachment)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun importUriToEntry(
        uri: Uri,
        entryId: String,
        domain: DomainType,
        entryDate: String
    ): EntryAttachment = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var rawDisplayName = ""
        var reportedSize = -1L

        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        rawDisplayName = cursor.getString(nameIdx).orEmpty()
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        val resolvedMime = resolver.getType(uri)
            ?.takeIf { it.isNotBlank() }
            ?: guessMimeFromName(rawDisplayName)
            ?: "application/octet-stream"

        val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime)
        val fallbackBase = rawDisplayName.ifBlank {
            uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: "Anhang_${System.currentTimeMillis()}"
        }
        val fileNameWithExt = if ('.' in fallbackBase || extFromMime.isNullOrBlank()) {
            fallbackBase
        } else {
            "$fallbackBase.$extFromMime"
        }
        val cleanDisplayName = sanitizeFileName(fileNameWithExt)
        val attachmentId = "att-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"
        val relativePath = buildStructuredRelativePath(
            domain = domain,
            entryDate = entryDate,
            entryId = entryId,
            attachmentId = attachmentId,
            cleanFileName = cleanDisplayName
        )
        val destFile = File(rootDir, relativePath)
        destFile.parentFile?.mkdirs()

        var copiedBytes = 0L
        try {
            val input = resolver.openInputStream(uri)
                ?: error("Datei „$cleanDisplayName“ konnte nicht gelesen werden.")
            input.use { inStream ->
                FileOutputStream(destFile).use { outStream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        outStream.write(buffer, 0, read)
                        copiedBytes += read
                    }
                    outStream.fd.sync()
                }
            }
        } catch (t: Throwable) {
            runCatching { destFile.delete() }
            throw t
        }

        val finalSize = copiedBytes.takeIf { it > 0L } ?: reportedSize.coerceAtLeast(0L)
        val finalMime = if (resolvedMime == "application/octet-stream") {
            guessMimeFromName(cleanDisplayName) ?: resolvedMime
        } else {
            resolvedMime
        }
        val kind = AttachmentMediaKind.detect(finalMime, cleanDisplayName)

        var durationMs = 0L
        var width = 0
        var height = 0

        when (kind) {
            AttachmentMediaKind.IMAGE -> {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(destFile.absolutePath, opts)
                    if (opts.outWidth > 0) width = opts.outWidth
                    if (opts.outHeight > 0) height = opts.outHeight
                }
            }
            AttachmentMediaKind.AUDIO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(destFile.absolutePath)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                } catch (_: Throwable) {
                } finally {
                    runCatching { retriever.release() }
                }
            }
            AttachmentMediaKind.VIDEO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(destFile.absolutePath)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val thumbFile = File(thumbCacheDir, "${attachmentId}_v.jpg")
                    val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        saveBitmapThumbnail(frame, thumbFile, maxDim = 640)
                        frame.recycle()
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { retriever.release() }
                }
            }
            AttachmentMediaKind.PDF -> {
                runCatching {
                    renderAndCachePdfThumbInternal(destFile, File(thumbCacheDir, "${attachmentId}_p0.jpg"))
                }
            }
            else -> Unit
        }

        EntryAttachment(
            id = attachmentId,
            entryId = entryId,
            fileName = cleanDisplayName,
            mimeType = finalMime,
            mediaKind = kind,
            relativePath = relativePath,
            sizeBytes = finalSize,
            durationMs = durationMs,
            width = width,
            height = height,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun enrichLocalFileMetadata(attachment: EntryAttachment): EntryAttachment =
        withContext(Dispatchers.IO) {
            val file = resolveFile(attachment)
            if (!file.exists() || !file.isFile) return@withContext attachment

            val finalSize = file.length().takeIf { it > 0L } ?: attachment.sizeBytes.coerceAtLeast(0L)
            val finalMime = if (attachment.mimeType.isBlank() || attachment.mimeType == "application/octet-stream") {
                guessMimeFromName(attachment.fileName) ?: attachment.mimeType.ifBlank { "application/octet-stream" }
            } else {
                attachment.mimeType
            }
            val kind = if (attachment.mediaKind == AttachmentMediaKind.OTHER) {
                AttachmentMediaKind.detect(finalMime, attachment.fileName)
            } else {
                attachment.mediaKind
            }

            var durationMs = attachment.durationMs
            var width = attachment.width
            var height = attachment.height

            when (kind) {
                AttachmentMediaKind.IMAGE -> {
                    if (width <= 0 || height <= 0) {
                        runCatching {
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(file.absolutePath, opts)
                            if (opts.outWidth > 0) width = opts.outWidth
                            if (opts.outHeight > 0) height = opts.outHeight
                        }
                    }
                }
                AttachmentMediaKind.AUDIO -> {
                    if (durationMs <= 0L) {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(file.absolutePath)
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        } catch (_: Throwable) {
                        } finally {
                            runCatching { retriever.release() }
                        }
                    }
                }
                AttachmentMediaKind.VIDEO -> {
                    val thumbFile = File(thumbCacheDir, "${attachment.id}_v.jpg")
                    if (durationMs <= 0L || width <= 0 || height <= 0 || !thumbFile.exists()) {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(file.absolutePath)
                            if (durationMs <= 0L) {
                                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                            }
                            if (width <= 0) {
                                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                                    ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            }
                            if (height <= 0) {
                                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                                    ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            }
                            if (!thumbFile.exists()) {
                                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    ?: retriever.frameAtTime
                                if (frame != null) {
                                    saveBitmapThumbnail(frame, thumbFile, maxDim = 640)
                                    frame.recycle()
                                }
                            }
                        } catch (_: Throwable) {
                        } finally {
                            runCatching { retriever.release() }
                        }
                    }
                }
                AttachmentMediaKind.PDF -> {
                    val thumbFile = File(thumbCacheDir, "${attachment.id}_p0.jpg")
                    if (!thumbFile.exists()) {
                        runCatching {
                            pdfMutex.withLock {
                                if (!thumbFile.exists()) {
                                    renderAndCachePdfThumbInternal(file, thumbFile)
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            attachment.copy(
                mimeType = finalMime,
                mediaKind = kind,
                sizeBytes = finalSize,
                durationMs = durationMs,
                width = width,
                height = height
            )
        }

    suspend fun getOrCreateVideoThumbnail(attachment: EntryAttachment): File? = withContext(Dispatchers.IO) {
        if (attachment.mediaKind != AttachmentMediaKind.VIDEO) return@withContext null
        val thumbFile = File(thumbCacheDir, "${attachment.id}_v.jpg")
        if (thumbFile.exists() && thumbFile.length() > 0L) return@withContext thumbFile
        val src = resolveFile(attachment)
        if (!src.exists()) return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(src.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return@withContext null
            saveBitmapThumbnail(frame, thumbFile, maxDim = 640)
            frame.recycle()
            thumbFile.takeIf { it.exists() && it.length() > 0L }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun getOrCreatePdfThumbnail(attachment: EntryAttachment): File? = withContext(Dispatchers.IO) {
        if (attachment.mediaKind != AttachmentMediaKind.PDF) return@withContext null
        val thumbFile = File(thumbCacheDir, "${attachment.id}_p0.jpg")
        if (thumbFile.exists() && thumbFile.length() > 0L) return@withContext thumbFile
        val src = resolveFile(attachment)
        if (!src.exists()) return@withContext null
        pdfMutex.withLock {
            if (thumbFile.exists() && thumbFile.length() > 0L) return@withLock thumbFile
            renderAndCachePdfThumbInternal(src, thumbFile)
            thumbFile.takeIf { it.exists() && it.length() > 0L }
        }
    }

    suspend fun getPdfPageCount(attachment: EntryAttachment): Int = withContext(Dispatchers.IO) {
        val src = resolveFile(attachment)
        if (!src.exists()) return@withContext 0
        pdfMutex.withLock {
            runCatching {
                ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.pageCount
                    }
                }
            }.getOrDefault(0)
        }
    }

    suspend fun renderPdfPage(
        attachment: EntryAttachment,
        pageIndex: Int,
        targetWidthPx: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        val src = resolveFile(attachment)
        if (!src.exists()) return@withContext null
        pdfMutex.withLock {
            runCatching {
                ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@runCatching null
                        val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                            val widthPx = targetWidthPx.coerceIn(480, 2200)
                            val heightPx = (widthPx * aspect).toInt().coerceIn(480, 3200)
                            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun exportAttachmentToUri(attachment: EntryAttachment, destUri: Uri): Long =
        withContext(Dispatchers.IO) {
            val src = resolveFile(attachment)
            if (!src.exists()) error("Lokale Anhangsdatei nicht gefunden.")
            val out = context.contentResolver.openOutputStream(destUri, "wt")
                ?: context.contentResolver.openOutputStream(destUri, "w")
                ?: error("Zielort konnte nicht zum Schreiben geöffnet werden.")
            var copied = 0L
            out.use { outStream ->
                src.inputStream().use { inStream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        outStream.write(buffer, 0, read)
                        copied += read
                    }
                }
                outStream.flush()
            }
            copied
        }

    fun deleteLocalFile(attachment: EntryAttachment) {
        runCatching {
            val file = resolveFile(attachment)
            val entryDir = file.parentFile
            if (file.exists()) file.delete()
            // Clean up empty entry/month parent folders cleanly
            if (entryDir != null && entryDir != rootDir && entryDir.listFiles().isNullOrEmpty()) {
                val monthDir = entryDir.parentFile
                entryDir.delete()
                if (monthDir != null && monthDir != rootDir && monthDir.listFiles().isNullOrEmpty()) {
                    monthDir.delete()
                }
            }
            File(thumbCacheDir, "${attachment.id}_v.jpg").takeIf { it.exists() }?.delete()
            File(thumbCacheDir, "${attachment.id}_p0.jpg").takeIf { it.exists() }?.delete()
        }
    }

    fun clearAllLocalFiles() {
        runCatching { rootDir.deleteRecursively() }
        runCatching { rootDir.mkdirs() }
        runCatching { thumbCacheDir.deleteRecursively() }
        runCatching { thumbCacheDir.mkdirs() }
    }

    fun buildViewIntent(attachment: EntryAttachment): Intent {
        val uri = contentUri(attachment)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildShareIntent(attachment: EntryAttachment): Intent {
        val uri = contentUri(attachment)
        return Intent(Intent.ACTION_SEND).apply {
            type = attachment.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, attachment.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun renderAndCachePdfThumbInternal(pdfFile: File, thumbFile: File) {
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@runCatching
                    renderer.openPage(0).use { page ->
                        val w = 480
                        val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                        val h = (w * aspect).toInt().coerceIn(320, 820)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        saveBitmapThumbnail(bmp, thumbFile, maxDim = 640)
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private fun saveBitmapThumbnail(source: Bitmap, targetFile: File, maxDim: Int) {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val scale = if (w > maxDim || h > maxDim) {
            minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
        } else 1f
        val scaled = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                source,
                (w * scale).toInt().coerceAtLeast(1),
                (h * scale).toInt().coerceAtLeast(1),
                true
            )
        } else source
        try {
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 84, out)
                out.flush()
            }
        } finally {
            if (scaled !== source) scaled.recycle()
        }
    }

    fun buildStructuredRelativePath(
        domain: DomainType,
        entryDate: String,
        entryId: String,
        attachmentId: String,
        cleanFileName: String
    ): String {
        val monthSegment = entryDate.trim().take(7)
            .takeIf { Regex("""\d{4}-\d{2}""").matches(it) }
            ?: SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        val safeEntrySegment = entryId
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .take(40)
            .ifBlank { "unassigned" }
        val shortId = attachmentId.takeLast(8)
        return "${domain.id}/$monthSegment/$safeEntrySegment/${shortId}_$cleanFileName"
    }

    companion object {
        fun sanitizeFileName(raw: String): String {
            val cleaned = raw
                .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trim('.')
            if (cleaned.isBlank()) return "Anhang"
            if (cleaned.length <= 120) return cleaned
            val dot = cleaned.lastIndexOf('.')
            return if (dot > 0 && cleaned.length - dot <= 12) {
                val ext = cleaned.substring(dot)
                cleaned.take(120 - ext.length) + ext
            } else {
                cleaned.take(120)
            }
        }

        fun guessMimeFromName(fileName: String): String? {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext.isBlank()) return null
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
                "md", "markdown" -> "text/markdown"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "flac" -> "audio/flac"
                "mp4", "m4v" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "pdf" -> "application/pdf"
                "epub" -> "application/epub+zip"
                else -> null
            }
        }

        fun formatFileSize(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe B"
                safe < 1024L * 1024L -> String.format(Locale.GERMAN, "%.1f KB", safe / 1024.0)
                safe < 1024L * 1024L * 1024L -> String.format(Locale.GERMAN, "%.1f MB", safe / (1024.0 * 1024.0))
                else -> String.format(Locale.GERMAN, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            }
        }

        fun formatDuration(durationMs: Long): String {
            val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%d:%02d", minutes, seconds)
            }
        }
    }
}
