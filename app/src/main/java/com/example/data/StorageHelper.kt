package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

enum class StorageFolder(val folderName: String, val maxBytes: Long) {
    STUDY_MATERIALS("study_materials", 25L * 1024L * 1024L),
    HOMEWORK("homework", 15L * 1024L * 1024L),
    ASSIGNMENTS("assignments", 15L * 1024L * 1024L),
    STUDENT_SUBMISSIONS("student_submissions", 15L * 1024L * 1024L),
    TEACHER_PROFILES("teacher_profiles", 5L * 1024L * 1024L),
    APP_ASSETS("app_assets", 5L * 1024L * 1024L)
}

data class StorageUploadResult(
    val downloadUrl: String,
    val storagePath: String,
    val bytesTransferred: Long
)

object FirebaseStorageHelper {
    private const val TAG = "GkcStorage"

    suspend fun uploadStudyMaterialFile(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<StorageUploadResult> = uploadFile(
        context = context,
        uri = uri,
        folder = StorageFolder.STUDY_MATERIALS,
        mimeType = mimeType,
        fileName = fileName,
        onProgress = onProgress
    )

    suspend fun uploadFile(
        context: Context,
        uri: Uri,
        folder: StorageFolder,
        mimeType: String,
        fileName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<StorageUploadResult> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in required before uploading to Firebase Storage."))

        return try {
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: return Result.failure(IllegalStateException("Unable to read selected file."))

            val limitMb = folder.maxBytes / (1024L * 1024L)
            if (bytes.size.toLong() > folder.maxBytes) {
                return Result.failure(
                    IllegalArgumentException("File exceeds ${limitMb} MB Firebase Storage limit for /${folder.folderName}/.")
                )
            }

            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(80).ifBlank { "uploaded_file" }
            val path = "${folder.folderName}/${user.uid}/${UUID.randomUUID().toString().take(8)}_$safeName"
            val ref = Firebase.storage.reference.child(path)
            val metadata = storageMetadata {
                contentType = mimeType.ifBlank { "application/octet-stream" }
            }

            val uploadTask = ref.putBytes(bytes, metadata)
            uploadTask.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0) {
                    onProgress(snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat())
                }
            }
            val snap = uploadTask.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(
                StorageUploadResult(
                    downloadUrl = downloadUrl,
                    storagePath = path,
                    bytesTransferred = snap.totalByteCount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            Log.e(TAG, "Firebase Storage upload failed (code=${e.errorCode})", e)
            val friendly = when (e.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND ->
                    "Firebase Storage bucket is not initialized yet. Enable Storage in Firebase Console (Spark free tier) or paste a Google Drive / PDF link."
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "Firebase Storage permission denied. Verify storage.rules deployment."
                else -> e.localizedMessage ?: "Firebase Storage upload failed."
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Storage upload failed", e)
            Result.failure(e)
        }
    }

    suspend fun downloadPdfToCache(context: Context, pdfUrl: String, key: String): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val safeKey = key.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "preview" }
                val cacheDir = File(context.cacheDir, "pdf_previews").apply { mkdirs() }
                val outFile = File(cacheDir, "$safeKey.pdf")
                if (outFile.exists() && outFile.length() > 128L) {
                    return@withContext Result.success(outFile)
                }
                val conn = (URL(pdfUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 12000
                    readTimeout = 20000
                }
                conn.connect()
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("PDF server returned HTTP ${conn.responseCode}")
                    )
                }
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (!outFile.exists() || outFile.length() < 64L) {
                    outFile.delete()
                    return@withContext Result.failure(IllegalStateException("Downloaded file is not a valid PDF."))
                }
                Result.success(outFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
