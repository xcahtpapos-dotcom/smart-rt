package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Opens Android's System File Manager (Storage Access Framework) filtered to images,
 * allowing users to browse folders (Downloads, Pictures, Internal Storage, Drive, etc.)
 * and pick image files without requiring broad storage permissions.
 */
class OpenImageFileManagerContract : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*"))
            putExtra("android.content.extra.SHOW_ADVANCED", true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

object ImageStorageHelper {
    /**
     * Copies a picked image URI from File Manager or Android Photo Picker into app-internal storage
     * so it remains permanently accessible across restarts without broad storage permissions.
     */
    suspend fun savePickedImageToInternalStorage(context: Context, sourceUri: Uri): String =
        withContext(Dispatchers.IO) {
            try {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        sourceUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                    // Photo Picker or non-persistable providers don't support persistable grants
                }

                val mimeType = context.contentResolver.getType(sourceUri).orEmpty().lowercase()
                val extension = when {
                    mimeType.contains("png") -> "png"
                    mimeType.contains("webp") -> "webp"
                    mimeType.contains("gif") -> "gif"
                    else -> "jpg"
                }

                val imagesDir = File(context.filesDir, "forum_images")
                if (!imagesDir.exists()) {
                    imagesDir.mkdirs()
                }
                val destFile = File(imagesDir, "img_${UUID.randomUUID()}.$extension")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    Uri.fromFile(destFile).toString()
                } else {
                    sourceUri.toString()
                }
            } catch (_: Exception) {
                sourceUri.toString()
            }
        }
}
