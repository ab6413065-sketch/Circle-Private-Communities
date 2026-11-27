package com.example.core

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/**
 * Helper for creating secure FileProvider URIs for live Camera photo & video captures
 * via ActivityResultContracts.TakePicture and ActivityResultContracts.CaptureVideo.
 */
object CameraCaptureHelper {

    private fun getCameraDir(context: Context): File {
        val dir = File(context.cacheDir, "camera")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createPhotoUri(context: Context): Result<Uri> = runCatching {
        val file = File(
            getCameraDir(context),
            "IMG_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        )
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun createVideoUri(context: Context): Result<Uri> = runCatching {
        val file = File(
            getCameraDir(context),
            "VID_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.mp4"
        )
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }
}
