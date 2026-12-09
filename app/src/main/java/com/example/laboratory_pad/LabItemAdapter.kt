package com.example.laboratory_pad

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.laboratory_pad.core.network.LabItemDto
import com.example.laboratory_pad.core.ui.RemoteImageLoader
import com.example.laboratory_pad.databinding.ItemCatalogBarangBinding

class LabItemAdapter(
    private val onItemClick: (LabItemDto) -> Unit,
    private val onActionClick: (LabItemDto) -> Unit
) : ListAdapter<LabItemDto, LabItemAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCatalogBarangBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemCatalogBarangBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: LabItemDto) {
            RemoteImageLoader.load(binding.ivBarangImage, item.gambarUrl, R.drawable.ic_flask_round)
            binding.tvKategori.text = item.kategori.uppercase()
            binding.tvNama.text = item.nama
            binding.tvLab.text = item.laboratorium
            binding.tvKode.text = item.kodeAlat

            val isAvailable = item.stokTersedia > 0 && item.status.lowercase() in setOf("aktif", "tersedia")
            if (isAvailable) {
                binding.badgeStatus.setBackgroundResource(R.drawable.bg_badge_available)
                binding.dotStatus.setBackgroundResource(R.drawable.bg_circle_dot_green)
                binding.tvStatusBadge.text = "${item.stokTersedia} Tersedia"
                binding.tvStatusBadge.setTextColor(Color.parseColor("#065F46"))

                binding.btnAction.setBackgroundResource(R.drawable.bg_btn_pinjam)
                binding.btnAction.isEnabled = true
                binding.btnAction.alpha = 1f
                binding.tvAction.text = "Pinjam"
                binding.tvAction.setTextColor(Color.WHITE)
            } else {
                binding.badgeStatus.setBackgroundResource(R.drawable.bg_badge_borrowed)
                binding.dotStatus.setBackgroundResource(R.drawable.bg_circle_dot_red)
                binding.tvStatusBadge.text = when (item.status.lowercase()) {
                    "perbaikan" -> "Perbaikan"
                    "nonaktif" -> "Nonaktif"
                    else -> "Habis"
                }
                binding.tvStatusBadge.setTextColor(Color.parseColor("#991B1B"))

                binding.btnAction.setBackgroundResource(R.drawable.bg_btn_antre)
                binding.btnAction.isEnabled = false
                binding.btnAction.alpha = 0.6f
                binding.tvAction.text = when (item.status.lowercase()) {
                    "perbaikan" -> "Perbaikan"
                    "nonaktif" -> "Nonaktif"
                    else -> "Stok Habis"
                }
                binding.tvAction.setTextColor(Color.parseColor("#64748B"))
            }

            binding.root.setOnClickListener { onItemClick(item) }
            binding.btnAction.setOnClickListener { onActionClick(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<LabItemDto>() {
        override fun areItemsTheSame(oldItem: LabItemDto, newItem: LabItemDto): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: LabItemDto, newItem: LabItemDto): Boolean =
            oldItem == newItem
    }
}
