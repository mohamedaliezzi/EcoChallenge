package com.ecochallenge.app.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ViewStateBinding
import com.ecochallenge.app.repository.ErrorKind
import com.ecochallenge.app.repository.Resource
import com.google.android.material.snackbar.Snackbar
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okio.source
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Helpers partagés : formats, libellés, retours d'action et animations respectueuses de la préférence système. */
object UiKit {
    fun isReducedMotion(context: Context): Boolean {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        return scale == 0f
    }

    fun message(anchor: View, text: CharSequence, onRetry: (() -> Unit)? = null) {
        Snackbar.make(anchor, text, Snackbar.LENGTH_LONG).apply {
            if (onRetry != null) setAction(R.string.retry) { onRetry() }
        }.show()
    }

    fun message(anchor: View, @StringRes text: Int) = message(anchor, anchor.context.getString(text))

    /** Retour d'erreur d'une action ; « Réessayer » n'est proposé que si une nouvelle tentative peut aboutir. */
    fun error(anchor: View, error: Resource.Error, onRetry: (() -> Unit)? = null) =
        message(anchor, error.message, onRetry.takeIf { error.isRetryable() })

    fun Resource.Error.isRetryable(): Boolean =
        kind == ErrorKind.NETWORK || kind == ErrorKind.OFFLINE || kind == ErrorKind.SERVER || kind == ErrorKind.RATE_LIMIT

    fun styleRefresh(refresh: SwipeRefreshLayout) {
        refresh.setColorSchemeColors(ContextCompat.getColor(refresh.context, R.color.colorAccent))
        refresh.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(refresh.context, R.color.colorSurface))
    }

    fun hideKeyboard(view: View) {
        (view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun formatDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val datePart = raw.take(10)
        return if (datePart.length == 10 && datePart[4] == '-' && datePart[7] == '-') {
            "${datePart.substring(8, 10)}/${datePart.substring(5, 7)}/${datePart.substring(0, 4)}"
        } else raw
    }

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Nombre de jours entre aujourd'hui et une date ISO ; négatif si elle est passée, nul si elle est illisible. */
    fun daysUntil(raw: String?, today: String = today()): Int? {
        if (raw == null || raw.length < 10) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }
        return try {
            ((format.parse(raw.take(10))!!.time - format.parse(today)!!.time) / 86_400_000L).toInt()
        } catch (_: java.text.ParseException) {
            null
        }
    }

    fun deadline(context: Context, endDate: String?): String {
        val days = daysUntil(endDate) ?: return ""
        return when {
            days < 0 -> context.getString(R.string.deadline_over)
            days == 0 -> context.getString(R.string.deadline_today)
            days <= 30 -> context.resources.getQuantityString(R.plurals.deadline_days, days, days)
            else -> context.getString(R.string.deadline_date, formatDate(endDate))
        }
    }

    fun formatNumber(value: Double?): String {
        if (value == null) return "—"
        return if (value % 1.0 == 0.0) formatCount(value.toLong())
        else String.format(Locale.FRANCE, "%,.2f", value)
    }

    /** Total d'impact. Le facteur est par unité d'action (« kgCO2e/km ») : une fois multiplié, seul « kgCO2e » subsiste. */
    fun quantity(value: Double?, factorUnit: String?): String =
        "${formatNumber(value)} ${factorUnit.orEmpty().substringBefore('/')}".trim()

    fun formatCount(value: Long): String = String.format(Locale.FRANCE, "%,d", value)
    fun formatCount(value: Int): String = formatCount(value.toLong())

    fun points(context: Context, value: Int): String =
        context.resources.getQuantityString(R.plurals.points_count, kotlin.math.abs(value), formatCount(value))

    fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .let { parts -> if (parts.size > 1) listOf(parts.first(), parts.last()) else parts }
        .joinToString("") { it.take(1).uppercase() }

    fun difficulty(context: Context, raw: String?): String = when (raw?.uppercase()) {
        "EASY" -> context.getString(R.string.difficulty_easy)
        "MEDIUM" -> context.getString(R.string.difficulty_medium)
        "HARD" -> context.getString(R.string.difficulty_hard)
        else -> raw.orEmpty()
    }

    fun participationStatus(context: Context, raw: String): String = context.getString(
        when (raw.uppercase()) {
            "PENDING" -> R.string.status_pending
            "APPROVED" -> R.string.status_approved
            "REJECTED" -> R.string.status_rejected
            else -> R.string.status_unknown
        }
    )

    @DrawableRes
    fun participationIcon(raw: String): Int = when (raw.uppercase()) {
        "PENDING" -> R.drawable.ic_clock
        "APPROVED" -> R.drawable.ic_check
        "REJECTED" -> R.drawable.ic_close
        else -> R.drawable.ic_leaf
    }

    /** Les catégories sont gérées par l'administrateur : on reconnaît l'icône puis le nom, sinon une feuille. */
    @DrawableRes
    fun categoryIcon(icon: String?, name: String?): Int {
        val key = "${icon.orEmpty()} ${name.orEmpty()}".lowercase()
        return when {
            listOf("water", "eau", "drop").any { it in key } -> R.drawable.ic_cat_water
            listOf("bolt", "energ", "énerg", "zap").any { it in key } -> R.drawable.ic_cat_energy
            listOf("bike", "transport", "mobil", "vélo").any { it in key } -> R.drawable.ic_cat_transport
            listOf("recycl", "tri ").any { it in key } -> R.drawable.ic_cat_recycle
            listOf("tree", "arbre", "nature", "biodiv", "forêt", "foret").any { it in key } -> R.drawable.ic_cat_nature
            else -> R.drawable.ic_leaf
        }
    }
}

/**
 * États d'un écran : chargement, contenu, vide, erreur. Dès qu'un contenu est affiché, une erreur de
 * rafraîchissement passe en message temporaire au lieu de le masquer.
 */
class ScreenState(private val state: ViewStateBinding, private val content: View) {
    private var hasContent = false

    fun loading() {
        if (hasContent) return
        content.isInvisible = true
        show(progress = true)
    }

    fun content() {
        val first = !hasContent
        hasContent = true
        state.root.isVisible = false
        content.isInvisible = false
        if (first && !UiKit.isReducedMotion(content.context)) {
            content.alpha = 0f
            content.animate().alpha(1f).setDuration(200).start()
        }
    }

    fun error(error: Resource.Error, onRetry: () -> Unit) {
        if (hasContent) {
            UiKit.message(content, error.message, onRetry)
            return
        }
        content.isInvisible = true
        val offline = error.kind == ErrorKind.OFFLINE || error.kind == ErrorKind.NETWORK
        show(
            icon = if (offline) R.drawable.ic_offline else R.drawable.ic_alert,
            title = content.context.getString(if (offline) R.string.error_title_offline else R.string.error_title),
            message = error.message,
            action = content.context.getString(R.string.retry),
            onAction = onRetry
        )
    }

    fun empty(@DrawableRes icon: Int, @StringRes title: Int, @StringRes message: Int, @StringRes action: Int = 0, onAction: () -> Unit = {}) {
        hasContent = false
        content.isInvisible = true
        val context = content.context
        show(
            icon = icon, title = context.getString(title), message = context.getString(message),
            action = if (action == 0) null else context.getString(action), onAction = onAction
        )
    }

    private fun show(
        progress: Boolean = false, icon: Int = 0, title: String? = null, message: String? = null,
        action: String? = null, onAction: () -> Unit = {}
    ) {
        state.root.isVisible = true
        state.stateProgress.isVisible = progress
        state.stateIcon.isVisible = icon != 0
        if (icon != 0) state.stateIcon.setImageResource(icon)
        state.stateTitle.isVisible = title != null
        state.stateTitle.text = title
        state.stateMessage.isVisible = message != null
        state.stateMessage.text = message
        state.stateRetry.isVisible = action != null
        state.stateRetry.text = action
        state.stateRetry.setOnClickListener { onAction() }
    }
}

/** Validation stricte avant upload : taille ≤ 5 Mo et signature binaire (magic bytes), pas d'extension seule. */
object ProofValidator {
    const val MAX_BYTES = 5L * 1024 * 1024
    const val MAX_FILES = 3

    data class ValidatedFile(val uri: Uri, val mimeType: String, val extension: String, val size: Long, val displayName: String)

    sealed class Validation {
        data class Ok(val files: List<ValidatedFile>) : Validation()
        data class Invalid(val messageRes: Int) : Validation()
    }

    fun validate(resolver: ContentResolver, uris: List<Uri>, fallbackName: String): Validation {
        if (uris.isEmpty()) return Validation.Invalid(R.string.error_file_empty)
        if (uris.size > MAX_FILES) return Validation.Invalid(R.string.proof_max_files)
        val result = mutableListOf<ValidatedFile>()
        for (uri in uris) {
            try {
                val detected = resolver.openInputStream(uri).use { input ->
                    if (input == null) return Validation.Invalid(R.string.error_file_empty)
                    detect(input) ?: return Validation.Invalid(R.string.error_file_type)
                }
                val resolvedSize = countBytes(resolver, uri)
                if (resolvedSize == 0L) return Validation.Invalid(R.string.error_file_empty)
                if (resolvedSize > MAX_BYTES) return Validation.Invalid(R.string.error_file_size)
                val name = queryName(resolver, uri) ?: fallbackName
                result.add(ValidatedFile(uri, detected.first, detected.second, resolvedSize, name))
            } catch (_: Exception) {
                return Validation.Invalid(R.string.error_file_empty)
            }
        }
        return Validation.Ok(result)
    }

    /** Lit exactement le flux une seule fois pour compter les octets (sans le charger en mémoire). */
    private fun countBytes(resolver: ContentResolver, uri: Uri): Long {
        var total = 0L
        val buffer = ByteArray(8192)
        resolver.openInputStream(uri).use { input ->
            if (input == null) return 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_BYTES) return total
            }
        }
        return total
    }

    private fun detect(input: InputStream): Pair<String, String>? {
        val head = ByteArray(12)
        var offset = 0
        while (offset < head.size) {
            val read = input.read(head, offset, head.size - offset)
            if (read == -1) break
            offset += read
        }
        if (offset >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte())
            return "image/jpeg" to "jpg"
        if (offset >= 8 && head[0] == 0x89.toByte() && head[1] == 0x50.toByte() && head[2] == 0x4E.toByte() && head[3] == 0x47.toByte())
            return "image/png" to "png"
        if (offset >= 6 && String(head, 0, 6, Charsets.US_ASCII).let { it == "GIF87a" || it == "GIF89a" })
            return "image/gif" to "gif"
        if (offset >= 12 && String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(head, 8, 4, Charsets.US_ASCII) == "WEBP")
            return "image/webp" to "webp"
        if (offset >= 5 && String(head, 0, 5, Charsets.US_ASCII) == "%PDF-")
            return "application/pdf" to "pdf"
        return null
    }

    private fun queryName(resolver: ContentResolver, uri: Uri): String? {
        val cursor = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        return cursor?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    /** Body streaming ré-ouvrable : évite de charger 5 Mo en mémoire et reste compatible avec les retries OkHttp. */
    fun requestBody(context: Context, file: ValidatedFile): okhttp3.RequestBody {
        return object : okhttp3.RequestBody() {
            override fun contentType() = file.mimeType.toMediaTypeOrNull()
            override fun contentLength() = file.size
            override fun writeTo(sink: okio.BufferedSink) {
                context.contentResolver.openInputStream(file.uri).use { input ->
                    if (input != null) sink.writeAll(input.source())
                }
            }
        }
    }
}
