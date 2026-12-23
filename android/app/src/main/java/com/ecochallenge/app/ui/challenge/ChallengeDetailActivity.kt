package com.ecochallenge.app.ui.challenge

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ecochallenge.app.R
import com.ecochallenge.app.adapter.MediaAdapter
import com.ecochallenge.app.databinding.ActivityChallengeDetailBinding
import com.ecochallenge.app.model.Category
import com.ecochallenge.app.model.Challenge
import com.ecochallenge.app.model.ChallengeImpact
import com.ecochallenge.app.model.MediaItem
import com.ecochallenge.app.model.Participation
import com.ecochallenge.app.repository.Resource
import com.ecochallenge.app.ui.dataOrNull
import com.ecochallenge.app.ui.openMedia
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.util.ProofValidator
import com.ecochallenge.app.util.ScreenState
import com.ecochallenge.app.util.SharedFiles
import com.ecochallenge.app.util.UiKit
import com.ecochallenge.app.util.loadOrHide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class ChallengeDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChallengeDetailBinding
    private lateinit var state: ScreenState
    private val challengeId: Long by lazy { intent.getLongExtra(EXTRA_CHALLENGE_ID, -1L) }
    private var favorite = false
    private var selectedFiles: List<ProofValidator.ValidatedFile> = emptyList()
    private var cameraFile: File? = null
    private var loading: Job? = null
    private var submitting = false

    private val pickFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) selectFiles(selectedFiles.map { it.uri } + uris)
    }

    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = cameraFile
        if (!saved || file == null) return@registerForActivityResult
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { SharedFiles.shrinkPhoto(file) }
            selectFiles(selectedFiles.map { it.uri } + SharedFiles.uri(this@ChallengeDetailActivity, file))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChallengeDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        state = ScreenState(binding.detailState, binding.detailScroll)
        cameraFile = savedInstanceState?.getString(STATE_CAMERA)?.let(::File)
        binding.detailToolbar.setNavigationOnClickListener { finish() }
        binding.mediaRecycler.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.btnPickProof.setOnClickListener {
            pickFiles.launch(arrayOf("image/jpeg", "image/png", "image/gif", "image/webp", "application/pdf"))
        }
        binding.btnTakePhoto.setOnClickListener { openCamera() }
        binding.btnSubmitProof.setOnClickListener { submit() }
        binding.detailFavorite.setOnClickListener { toggleFavorite() }
        savedInstanceState?.getStringArrayList(STATE_FILES)?.takeIf { it.isNotEmpty() }?.let { saved ->
            selectFiles(saved.map(Uri::parse))
        }
        load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CAMERA, cameraFile?.path)
        outState.putStringArrayList(STATE_FILES, ArrayList(selectedFiles.map { it.uri.toString() }))
    }

    private fun load() {
        loading?.cancel()
        state.loading()
        loading = lifecycleScope.launch {
            val favoritesCall = async { repo.favorites() }
            val mediaCall = async { repo.challengeMedia(challengeId) }
            val participationsCall = async { repo.myParticipations() }
            val categoriesCall = async { repo.categories() }
            val impactCall = async { repo.challengeImpact(challengeId) }
            val result = repo.challenge(challengeId)
            if (result is Resource.Error) {
                state.error(result) { load() }
                return@launch
            }
            val challenge = (result as Resource.Success).data
            val participations = participationsCall.await()
            if (participations is Resource.Error) {
                // Sans l'historique, on risquerait d'afficher le formulaire à quelqu'un qui a déjà participé.
                state.error(participations) { load() }
                return@launch
            }
            showChallenge(challenge, categoriesCall.await().dataOrNull()?.firstOrNull { it.id == challenge.categoryId })
            showImpact(impactCall.await().dataOrNull())
            showMedia(mediaCall.await().dataOrNull()?.content.orEmpty())
            favorite = favoritesCall.await().dataOrNull()?.any { it.id == challengeId } ?: false
            updateFavoriteButton()
            showParticipation(challenge, (participations as Resource.Success).data.firstOrNull { it.challengeId == challengeId })
            state.content()
        }
    }

    private fun showChallenge(c: Challenge, category: Category?) {
        binding.detailCover.background = ContourDrawable(this, c.id)
        binding.detailImage.loadOrHide(c.imageUrl?.takeIf { it.isNotBlank() }?.let(repo::absoluteUrl))
        binding.detailIcon.setImageResource(UiKit.categoryIcon(category?.icon, category?.name))
        binding.detailCategory.text = category?.name
        binding.detailCategory.isVisible = category != null
        binding.detailTitle.text = c.title
        binding.detailPoints.text = UiKit.points(this, c.points)
        binding.detailDifficulty.text = UiKit.difficulty(this, c.difficulty)
        binding.detailDeadline.text = UiKit.deadline(this, c.endDate)
        binding.detailDescription.text = c.description.orEmpty()
        binding.instructionsBlock.isVisible = !c.instructions.isNullOrBlank()
        binding.detailInstructions.text = c.instructions
        binding.detailPeriod.text = getString(R.string.challenge_period_value, UiKit.formatDate(c.startDate), UiKit.formatDate(c.endDate))
    }

    /** N'annonce un impact que si le facteur est chiffré et sourcé côté serveur. */
    private fun showImpact(impact: ChallengeImpact?) {
        val factor = impact?.factorValue
        val documented = factor != null && impact.quantity != null && !impact.source.isNullOrBlank() && impact.source != "NOT_DOCUMENTED"
        binding.detailImpact.isVisible = documented
        if (!documented) return
        binding.detailImpact.text = getString(
            R.string.challenge_impact,
            UiKit.quantity(factor!! * impact.quantity!!, impact.unit), impact.label.orEmpty(), impact.source
        )
    }

    private fun showMedia(items: List<MediaItem>) {
        binding.mediaBlock.isVisible = items.isNotEmpty()
        binding.mediaRecycler.adapter = MediaAdapter(items, repo::absoluteUrl) { openMedia(binding.root, it) }
    }

    private fun showParticipation(challenge: Challenge, participation: Participation?) {
        val rejected = participation?.status == "REJECTED"
        val open = challenge.isOpen(UiKit.today())
        val canSubmit = open && (participation == null || rejected)
        binding.submitCard.isVisible = canSubmit
        binding.closedNotice.isVisible = !open && (participation == null || rejected)
        binding.btnSubmitProof.setText(if (rejected) R.string.proof_resubmit else R.string.submit)
        binding.statusCard.isVisible = participation != null
        if (participation == null) return
        binding.statusIcon.setImageResource(UiKit.participationIcon(participation.status))
        binding.statusTitle.text = UiKit.participationStatus(this, participation.status)
        binding.statusDate.text = participation.reviewedAt?.let { getString(R.string.reviewed_at, UiKit.formatDate(it)) }
            ?: getString(R.string.submitted_at, UiKit.formatDate(participation.submittedAt))
        binding.statusComment.isVisible = !participation.reviewComment.isNullOrBlank()
        binding.statusComment.text = participation.reviewComment?.let { getString(R.string.review_comment, it) }
        binding.statusHelp.text = when (participation.status) {
            "PENDING" -> getString(R.string.status_pending_help)
            "APPROVED" -> getString(R.string.status_approved_help, UiKit.points(this, participation.pointsAwarded))
            "REJECTED" -> getString(if (open) R.string.status_rejected_help else R.string.status_rejected_closed)
            else -> ""
        }
    }

    private fun updateFavoriteButton() {
        binding.detailFavorite.setImageResource(if (favorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite)
        binding.detailFavorite.contentDescription = getString(if (favorite) R.string.remove_favorite else R.string.add_favorite)
    }

    private fun toggleFavorite() {
        lifecycleScope.launch {
            when (val result = if (favorite) repo.removeFavorite(challengeId) else repo.addFavorite(challengeId)) {
                is Resource.Success -> { favorite = !favorite; updateFavoriteButton() }
                is Resource.Error -> UiKit.error(binding.root, result) { toggleFavorite() }
            }
        }
    }

    private fun openCamera() {
        val file = SharedFiles.newCameraFile(this)
        cameraFile = file
        try {
            takePhoto.launch(SharedFiles.uri(this, file))
        } catch (_: ActivityNotFoundException) {
            UiKit.message(binding.root, R.string.proof_no_camera)
        }
    }

    private fun selectFiles(uris: List<Uri>) {
        lifecycleScope.launch {
            val validation = withContext(Dispatchers.IO) {
                ProofValidator.validate(contentResolver, uris.distinct(), getString(R.string.proof_default_name))
            }
            when (validation) {
                is ProofValidator.Validation.Ok -> { selectedFiles = validation.files; showSubmitError(null) }
                is ProofValidator.Validation.Invalid -> showSubmitError(getString(validation.messageRes))
            }
            showSelectedFiles()
        }
    }

    private fun showSelectedFiles() {
        binding.selectedProofs.removeAllViews()
        selectedFiles.forEach { file ->
            val row = layoutInflater.inflate(R.layout.item_selected_file, binding.selectedProofs, false) as TextView
            row.text = file.displayName
            row.contentDescription = getString(R.string.proof_remove_named, file.displayName)
            row.setOnClickListener {
                if (submitting) return@setOnClickListener
                selectedFiles = selectedFiles - file
                showSelectedFiles()
            }
            binding.selectedProofs.addView(row)
        }
    }

    private fun submit() {
        if (submitting) return
        if (selectedFiles.isEmpty()) {
            showSubmitError(getString(R.string.proof_required))
            return
        }
        UiKit.hideKeyboard(binding.root)
        showSubmitError(null)
        setSubmitting(true)
        val description = binding.proofDescription.text?.toString()?.trim().orEmpty()
            .toRequestBody("text/plain; charset=utf-8".toMediaType())
        val parts = selectedFiles.map { file ->
            val name = file.displayName.ifBlank { getString(R.string.proof_default_name) }
            MultipartBody.Part.createFormData(
                "files",
                if (name.contains('.')) name else "$name.${file.extension}",
                ProofValidator.requestBody(applicationContext, file)
            )
        }
        lifecycleScope.launch {
            val result = repo.submitParticipation(challengeId, description, parts)
            setSubmitting(false)
            when (result) {
                is Resource.Success -> {
                    selectedFiles = emptyList()
                    showSelectedFiles()
                    binding.proofDescription.text = null
                    UiKit.message(binding.root, R.string.evidence_sent)
                    binding.detailScroll.smoothScrollTo(0, 0)
                    load()
                }
                // Les fichiers et la description restent en place : il suffit de renvoyer.
                is Resource.Error -> showSubmitError(result.message)
            }
        }
    }

    private fun setSubmitting(value: Boolean) {
        submitting = value
        binding.submitProgress.isVisible = value
        listOf(binding.btnSubmitProof, binding.btnPickProof, binding.btnTakePhoto).forEach { it.isEnabled = !value }
        if (value) binding.btnSubmitProof.setText(R.string.proof_sending) else binding.btnSubmitProof.setText(R.string.submit)
    }

    private fun showSubmitError(message: String?) {
        binding.submitError.text = message
        binding.submitError.isVisible = message != null
    }

    companion object {
        private const val EXTRA_CHALLENGE_ID = "extra_challenge_id"
        private const val STATE_CAMERA = "camera_file"
        private const val STATE_FILES = "selected_files"
        fun intent(context: Context, challengeId: Long) =
            Intent(context, ChallengeDetailActivity::class.java).putExtra(EXTRA_CHALLENGE_ID, challengeId)
    }
}
