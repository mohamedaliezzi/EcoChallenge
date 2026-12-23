package com.ecochallenge.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.EcoApplication
import com.ecochallenge.app.R
import com.ecochallenge.app.model.MediaItem
import com.ecochallenge.app.model.Participation
import com.ecochallenge.app.repository.EcoRepository
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.util.SharedFiles
import com.ecochallenge.app.util.UiKit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

val Activity.repo: EcoRepository get() = (application as EcoApplication).repository
val Fragment.repo: EcoRepository get() = requireActivity().repo

/** Donnée d'un bloc secondaire : nulle si sa lecture a échoué, l'écran reste utilisable. */
fun <T> Resource<T>.dataOrNull(): T? = (this as? Resource.Success)?.data

/** Télécharge un fichier avec la session du participant puis l'ouvre dans l'application adaptée. */
fun AppCompatActivity.openMedia(anchor: View, media: MediaItem) {
    UiKit.message(anchor, R.string.evidence_opening)
    lifecycleScope.launch {
        when (val result = repo.downloadMedia(repo.absoluteUrl(media.url))) {
            is Resource.Error -> UiKit.error(anchor, result) { openMedia(anchor, media) }
            is Resource.Success -> try {
                val file = withContext(Dispatchers.IO) {
                    SharedFiles.writeMedia(this@openMedia, media.fileName, result.data.use { it.bytes() })
                }
                startActivity(SharedFiles.viewIntent(this@openMedia, file, media.fileType))
            } catch (_: ActivityNotFoundException) {
                UiKit.message(anchor, R.string.no_viewer)
            } catch (_: IOException) {
                UiKit.message(anchor, R.string.evidence_download_error)
            }
        }
    }
}

fun AppCompatActivity.openEvidence(anchor: View, participation: Participation) {
    if (participation.media.size == 1) {
        openMedia(anchor, participation.media.first())
        return
    }
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.view_evidence)
        .setItems(participation.media.map { it.fileName }.toTypedArray()) { _, index -> openMedia(anchor, participation.media[index]) }
        .setNegativeButton(R.string.close, null)
        .show()
}
