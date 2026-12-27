package com.finsync.ui.transactions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Imported receipt image stored in private app storage with metadata ready for the backend API. */
data class ImportedReceipt(
    val storageKey: String,
    val localPath: String,
    val originalName: String,
    val contentType: String,
    val sizeBytes: Long,
)

/** Private app storage for transaction receipt images, keyed by file name from backend storageKey. */
class ReceiptAttachmentStore(context: Context) {
    private val app = context.applicationContext
    private fun receiptDir() = File(app.filesDir, "receipt-attachments").also { check(it.exists() || it.mkdirs()) }

    /** Decode a bounded image and re-encode as JPEG so receipt previews stay lightweight and safe. */
    suspend fun importReceipt(uri: Uri): ImportedReceipt = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        app.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0 && options.outWidth <= 30_000 && options.outHeight <= 30_000)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > 1280) sample *= 2
        val decoded = app.contentResolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Cannot read receipt photo")
        try {
            val fileName = "${UUID.randomUUID()}.jpg"
            val photo = File(receiptDir(), fileName)
            try {
                photo.outputStream().use { check(decoded.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
            } catch (error: Exception) {
                photo.delete()
                throw error
            }
            val originalName = queryDisplayName(uri) ?: "receipt-$fileName"
            val sizeBytes = photo.length().coerceAtLeast(1L)
            ImportedReceipt(
                storageKey = "receipts/$fileName",
                localPath = photo.absolutePath,
                originalName = originalName.take(255),
                contentType = "image/jpeg",
                sizeBytes = sizeBytes,
            )
        } finally {
            decoded.recycle()
        }
    }

    fun resolveLocalPath(storageKey: String): String? {
        val safeName = File(storageKey).name
        if (safeName.isBlank()) return null
        val file = File(receiptDir(), safeName)
        return file.takeIf { it.isFile }?.absolutePath
    }

    suspend fun discard(path: String?) = withContext(Dispatchers.IO) {
        if (path != null) {
            val file = File(path).canonicalFile
            if (file.parentFile == receiptDir().canonicalFile) file.delete()
        }
        Unit
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() } else null
        }
    }.getOrNull()
}
