package me.mudkip.moememos.ui.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContract

/**
 * Picks several images or videos.
 *
 * [mimeType] narrows the picker to images or to videos; on Android 13+ this maps to the
 * system photo picker, which also understands video, and on older devices it falls back to
 * ACTION_OPEN_DOCUMENT with the matching type.
 *
 * Do not write media MIME types with a glob star inside a Kotlin block comment: Kotlin
 * nests block comments, so the two-character sequence glob-star plus slash opens a nested
 * comment and swallows the rest of the file.
 */
class PickMultipleImagesContract(
    private val requestedLimit: Int,
    private val mimeType: String = "image/*",
) : ActivityResultContract<Unit, List<Uri>>() {

    override fun createIntent(context: Context, input: Unit): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                type = mimeType
                putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, resolvedPickImagesLimit())
            }
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = mutableListOf<Uri>()
        intent.clipData?.appendUrisTo(result)
        intent.data?.let { uri ->
            if (!result.contains(uri)) {
                result.add(uri)
            }
        }
        return result.take(requestedLimit.coerceAtLeast(0))
    }

    private fun resolvedPickImagesLimit(): Int {
        val safeRequestedLimit = requestedLimit.coerceAtLeast(1)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            minOf(safeRequestedLimit, MediaStore.getPickImagesMaxLimit())
        } else {
            safeRequestedLimit
        }
    }

    private fun ClipData.appendUrisTo(destination: MutableList<Uri>) {
        for (index in 0 until itemCount) {
            val uri = getItemAt(index).uri ?: continue
            if (!destination.contains(uri)) {
                destination.add(uri)
            }
        }
    }
}
