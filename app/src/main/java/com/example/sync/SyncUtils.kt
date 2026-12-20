package com.example.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object SyncUtils {
    private val fileHashCache = ConcurrentHashMap<String, String>()

    private val utcPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss.SSS",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd"
    )

    fun nowUtcStamp(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    fun formatUtcStamp(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }

    fun parseTimestampMillis(stamp: String?): Long {
        if (stamp.isNullOrBlank()) return 0L
        val clean = stamp.trim()
        clean.toLongOrNull()?.let { if (it > 1_000_000_000_000L) return it }
        for (pattern in utcPatterns) {
            val parsed = runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.isLenient = false
                if (pattern.endsWith("'Z'")) {
                    fmt.timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(clean)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256FileHex(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        val cacheKey = "${file.absolutePath}|${file.length()}|${file.lastModified()}"
        fileHashCache[cacheKey]?.let { return it }
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        val hex = md.digest().joinToString("") { "%02x".format(it) }
        if (fileHashCache.size > 128) fileHashCache.clear()
        fileHashCache[cacheKey] = hex
        return hex
    }

    fun gzipCompress(data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream(maxOf(64, data.size / 2))
        GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    fun gzipDecompress(data: ByteArray, maxBytes: Int = 24 * 1024 * 1024): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(data)).use { gis ->
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = gis.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) error("Dekomprimierte Daten überschreiten das Sicherheitslimit")
                bos.write(buf, 0, read)
            }
        }
        return bos.toByteArray()
    }
}
