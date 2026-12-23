package com.ecochallenge.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.widget.ImageView
import androidx.core.content.FileProvider
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import coil.dispose
import coil.load
import java.io.File

/** Affiche une image distante si elle existe ; en son absence ou en cas d'échec, le visuel dessiné dessous reste visible. */
fun ImageView.loadOrHide(url: String?) {
    dispose()
    isVisible = false
    if (url.isNullOrBlank()) return
    // INVISIBLE et non GONE : Coil a besoin des dimensions de la vue pour décoder l'image.
    isInvisible = true
    load(url) {
        crossfade(!UiKit.isReducedMotion(context))
        listener(onSuccess = { _, _ -> isVisible = true }, onError = { _, _ -> isVisible = false })
    }
}

/** Fichiers temporaires partagés avec l'appareil photo ou la visionneuse, via FileProvider uniquement. */
object SharedFiles {
    private fun authority(context: Context) = "${context.packageName}.fileprovider"

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, authority(context), file)

    fun newCameraFile(context: Context): File =
        File(context.cacheDir, "camera").apply { mkdirs() }.resolve("preuve_${System.currentTimeMillis()}.jpg")

    /** Une seule preuve reste en cache : la précédente est supprimée à chaque ouverture. */
    fun writeMedia(context: Context, name: String, bytes: ByteArray): File {
        val folder = File(context.cacheDir, "media").apply { deleteRecursively(); mkdirs() }
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(80).ifBlank { "fichier" }
        return folder.resolve(safeName).apply { writeBytes(bytes) }
    }

    fun viewIntent(context: Context, file: File, mimeType: String?): Intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri(context, file), mimeType ?: "application/octet-stream")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** Ramène une photo de l'appareil sous la limite de 5 Mo du serveur, sans perdre son orientation. */
    fun shrinkPhoto(file: File, maxSide: Int = 2048) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return
        val rotation = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        file.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }
}
