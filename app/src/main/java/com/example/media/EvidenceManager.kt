package com.example.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.EvidenceAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

object EvidenceManager {

    fun evidenceDir(context: Context): File {
        return File(context.filesDir, "evidence").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        description: String = ""
    ): Result<EvidenceAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val isVideo = mimeType.startsWith("video/")
            val originalName = queryFilename(context, uri)
                ?: if (isVideo) "evidence_${System.currentTimeMillis()}.mp4" else "evidence_${System.currentTimeMillis()}.jpg"
            val sanitizedName = originalName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val destFile = File(evidenceDir(context), "${UUID.randomUUID().toString().take(8)}_$sanitizedName")

            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Unable to read selected media file.")

            val hash = sha256(destFile)
            Result.success(
                EvidenceAttachment(
                    id = UUID.randomUUID().toString(),
                    filename = sanitizedName,
                    mimeType = mimeType,
                    sizeBytes = destFile.length(),
                    sha256Hash = hash,
                    localPath = destFile.absolutePath,
                    isVideo = isVideo,
                    description = description
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerCapturedFile(
        file: File,
        mimeType: String,
        isVideo: Boolean,
        description: String = ""
    ): Result<EvidenceAttachment> = withContext(Dispatchers.IO) {
        try {
            val hash = sha256(file)
            Result.success(
                EvidenceAttachment(
                    id = UUID.randomUUID().toString(),
                    filename = file.name,
                    mimeType = mimeType,
                    sizeBytes = file.length(),
                    sha256Hash = hash,
                    localPath = file.absolutePath,
                    isVideo = isVideo,
                    description = description
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun queryFilename(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
