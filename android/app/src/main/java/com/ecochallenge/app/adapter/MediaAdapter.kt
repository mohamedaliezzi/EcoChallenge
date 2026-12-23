package com.ecochallenge.app.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ItemMediaBinding
import com.ecochallenge.app.model.MediaItem
import com.ecochallenge.app.util.loadOrHide

/** Galerie publique d'un défi : vignettes pour les images, nom de fichier pour les documents. */
class MediaAdapter(
    private val items: List<MediaItem>,
    private val imageUrl: (String) -> String,
    private val onOpen: (MediaItem) -> Unit
) : RecyclerView.Adapter<MediaAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemMediaBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class ViewHolder(private val binding: ItemMediaBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: MediaItem) {
            val label = item.caption?.takeIf { it.isNotBlank() } ?: item.fileName
            val isImage = item.fileType?.startsWith("image/") == true
            binding.mediaName.text = label
            binding.mediaIcon.setImageResource(if (isImage) R.drawable.ic_image else R.drawable.ic_file)
            binding.mediaImage.loadOrHide(if (isImage) imageUrl(item.url) else null)
            binding.root.contentDescription = label
            binding.root.setOnClickListener { onOpen(item) }
        }
    }
}
