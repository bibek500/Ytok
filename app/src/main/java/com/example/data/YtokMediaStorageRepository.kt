package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val STORAGE_TAG = "YtokStorage"
private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L // 10 MB
private const val MAX_AVATAR_BYTES = 5L * 1024L * 1024L // 5 MB
private const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L // 100 MB

class YtokMediaStorageRepository {

    private fun storageInstance() = Firebase.storage

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in before uploading media.")

    fun isRemoteUrl(uriString: String): Boolean {
        val trimmed = uriString.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun hasConfiguredBucket(): Boolean {
        return !Firebase.app.options.storageBucket.isNullOrBlank()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return runCatching { java.io.File(uri.path.orEmpty()).length() }.getOrDefault(-1L)
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst()) c.getLong(idx) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun detectMimeAndExt(context: Context, uri: Uri, fallbackVideo: Boolean): Pair<String, String> {
        val mime = context.contentResolver.getType(uri)
            ?: if (fallbackVideo) "video/mp4" else "image/jpeg"
        val ext = when {
            mime.contains("png", ignoreCase = true) -> "png"
            mime.contains("webp", ignoreCase = true) -> "webp"
            mime.contains("gif", ignoreCase = true) -> "gif"
            mime.contains("quicktime", ignoreCase = true) || mime.contains("mov", ignoreCase = true) -> "mov"
            mime.contains("webm", ignoreCase = true) -> "webm"
            mime.startsWith("video/") -> "mp4"
            else -> "jpg"
        }
        return mime to ext
    }

    private fun mapStorageError(e: Exception): String {
        val se = e as? StorageException
        val code = se?.errorCode
        return when (code) {
            StorageException.ERROR_BUCKET_NOT_FOUND,
            StorageException.ERROR_PROJECT_NOT_FOUND,
            StorageException.ERROR_OBJECT_NOT_FOUND,
            -> "Firebase Storage is not activated yet. Open Firebase Console -> Build -> Storage -> Get started, then paste storage.rules."
            StorageException.ERROR_NOT_AUTHORIZED,
            StorageException.ERROR_NOT_AUTHENTICATED,
            -> "Storage upload permission denied. Check that you are signed in and storage.rules is published in Firebase Console."
            StorageException.ERROR_QUOTA_EXCEEDED ->
                "Firebase Storage quota exceeded for this project. Check your Firebase billing/quota."
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                "Upload timed out on this network. Please check your internet connection and retry."
            else -> e.localizedMessage
                ?: "Failed to upload media to Firebase Storage. Make sure Storage is enabled in Firebase Console."
        }
    }

    suspend fun uploadPostMedia(
        context: Context,
        uid: String,
        uriString: String,
        postType: String,
        onProgress: (Float) -> Unit,
    ): Result<String> {
        if (uriString.isBlank() || isRemoteUrl(uriString)) {
            return Result.success(uriString)
        }
        return try {
            check(requireUserId() == uid) { "Account changed; refusing upload." }
            check(hasConfiguredBucket()) {
                "No Firebase Storage bucket configured in google-services.json."
            }
            val uri = Uri.parse(uriString)
            val isVideo = postType.equals("VIDEO", ignoreCase = true)
            val (mime, ext) = detectMimeAndExt(context, uri, fallbackVideo = isVideo)
            val actualVideo = mime.startsWith("video/") || isVideo
            val maxBytes = if (actualVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
            val sizeBytes = queryFileSize(context, uri)
            if (sizeBytes > maxBytes) {
                val mb = maxBytes / (1024L * 1024L)
                return Result.failure(IllegalArgumentException("File is too large. Maximum allowed size is ${mb} MB."))
            }

            val objectPath = "users/$uid/posts/${UUID.randomUUID()}.$ext"
            val ref = storageInstance().reference.child(objectPath)
            val metadata = storageMetadata {
                contentType = mime
                setCustomMetadata("ownerUid", uid)
                setCustomMetadata("postType", postType)
            }

            val task = ref.putFile(uri, metadata)
            task.addOnProgressListener { snap ->
                val total = snap.totalByteCount
                if (total > 0L) {
                    val p = (snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    onProgress(p)
                }
            }
            task.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Log.i(STORAGE_TAG, "Uploaded $objectPath -> download URL ready")
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(STORAGE_TAG, "Post media upload failed", e)
            Result.failure(IllegalStateException(mapStorageError(e), e))
        }
    }

    suspend fun uploadSlideshowMedia(
        context: Context,
        uid: String,
        uriStrings: List<String>,
        onProgress: (Float) -> Unit,
    ): Result<List<String>> {
        if (uriStrings.isEmpty()) return Result.success(emptyList())
        val results = mutableListOf<String>()
        val totalCount = uriStrings.size.toFloat()
        uriStrings.forEachIndexed { index, item ->
            val res = uploadPostMedia(
                context = context,
                uid = uid,
                uriString = item,
                postType = "PHOTO",
                onProgress = { single ->
                    onProgress(((index + single) / totalCount).coerceIn(0f, 1f))
                },
            )
            res.onSuccess { results.add(it) }
                .onFailure { return Result.failure(it) }
        }
        return Result.success(results)
    }

    suspend fun uploadAvatar(
        context: Context,
        uid: String,
        uriString: String,
        onProgress: (Float) -> Unit = {},
    ): Result<String> {
        if (uriString.isBlank() || isRemoteUrl(uriString)) {
            return Result.success(uriString)
        }
        return try {
            check(requireUserId() == uid) { "Account changed; refusing avatar upload." }
            check(hasConfiguredBucket()) {
                "No Firebase Storage bucket configured in google-services.json."
            }
            val uri = Uri.parse(uriString)
            val (mime, ext) = detectMimeAndExt(context, uri, fallbackVideo = false)
            if (!mime.startsWith("image/")) {
                return Result.failure(IllegalArgumentException("Profile photo must be an image."))
            }
            val sizeBytes = queryFileSize(context, uri)
            if (sizeBytes > MAX_AVATAR_BYTES) {
                return Result.failure(IllegalArgumentException("Profile photo must be 5 MB or smaller."))
            }
            val objectPath = "users/$uid/avatar/profile_${System.currentTimeMillis()}.$ext"
            val ref = storageInstance().reference.child(objectPath)
            val metadata = storageMetadata {
                contentType = mime
                setCustomMetadata("ownerUid", uid)
            }
            val task = ref.putFile(uri, metadata)
            task.addOnProgressListener { snap ->
                val total = snap.totalByteCount
                if (total > 0L) {
                    onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
            task.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(STORAGE_TAG, "Avatar upload failed", e)
            Result.failure(IllegalStateException(mapStorageError(e), e))
        }
    }

    suspend fun deleteMediaByUrl(url: String) {
        if (!url.contains("firebasestorage.googleapis.com", ignoreCase = true)) return
        try {
            storageInstance().getReferenceFromUrl(url).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORAGE_TAG, "Skipping media delete cleanup: ${e.message}")
        }
    }
}
