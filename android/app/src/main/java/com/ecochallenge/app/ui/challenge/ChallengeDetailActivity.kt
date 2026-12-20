package com.ecochallenge.app.ui.challenge

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.ActivityChallengeDetailBinding
import com.ecochallenge.app.util.TokenStore
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class ChallengeDetailActivity : AppCompatActivity() {
    private lateinit var b: ActivityChallengeDetailBinding
    private var challengeId: Long = -1
    private var proofUri: Uri? = null

    private val pick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            proofUri = uri
            b.tvProof.text = "Preuve sélectionnée: ${uri.lastPathSegment}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityChallengeDetailBinding.inflate(layoutInflater)
        setContentView(b.root)
        challengeId = intent.getLongExtra("challengeId", -1)
        b.btnPickProof.setOnClickListener { pick.launch("image/*") }
        b.btnSubmit.setOnClickListener { submit() }

        lifecycleScope.launch {
            try {
                val res = ApiClient.api(TokenStore(this@ChallengeDetailActivity)).challenge(challengeId)
                if (res.isSuccessful && res.body() != null) {
                    val c = res.body()!!
                    b.tvTitle.text = c.title
                    b.tvDesc.text = c.description
                    b.tvInstructions.text = "Consignes: ${c.instructions ?: "-"}"
                    b.tvMeta.text = "${c.difficulty} • ${c.points} pts • ${c.startDate} → ${c.endDate}"
                } else {
                    Toast.makeText(this@ChallengeDetailActivity, "Erreur HTTP ${res.code()}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ChallengeDetailActivity, "Erreur réseau", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun submit() {
        val desc = b.etDescription.text.toString().trim()
        if (desc.isBlank()) {
            b.etDescription.error = "Description requise"
            return
        }
        b.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val parts = mutableListOf<MultipartBody.Part>()
                proofUri?.let { uri ->
                    val path = getRealPathFromUri(uri)
                    if (path != null) {
                        val file = File(path)
                        val req = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                        parts.add(MultipartBody.Part.createFormData("files", file.name, req))
                    }
                }
                val descReq = desc.toRequestBody("text/plain".toMediaTypeOrNull())
                val res = ApiClient.api(TokenStore(this@ChallengeDetailActivity)).participate(challengeId, descReq, parts)
                if (res.isSuccessful) {
                    Toast.makeText(this@ChallengeDetailActivity, "Participation envoyée ! En attente de modération.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    Toast.makeText(this@ChallengeDetailActivity, "Erreur HTTP ${res.code()}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ChallengeDetailActivity, "Erreur: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                b.progress.visibility = View.GONE
            }
        }
    }

    private fun getRealPathFromUri(uri: Uri): String? {
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && idx >= 0) {
                val name = it.getString(idx)
                val file = File(cacheDir, name)
                contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { out -> input.copyTo(out) } }
                return file.absolutePath
            }
        }
        return null
    }
}
