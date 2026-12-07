package com.example.laboratory_pad

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.laboratory_pad.core.network.LabLoanDto
import com.example.laboratory_pad.databinding.ItemRiwayatLoanBinding

class LoanHistoryAdapter(
    private val onItemClick: (LabLoanDto) -> Unit
) : ListAdapter<LabLoanDto, LoanHistoryAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRiwayatLoanBinding.inflate(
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
        private val binding: ItemRiwayatLoanBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(loan: LabLoanDto) {
            binding.tvRefNumber.text = loan.nomorReferensi
            binding.tvMataKuliah.text = loan.mataKuliah
            val totalJenis = loan.items.size
            val totalUnit = loan.items.sumOf { it.jumlah }
            val firstName = loan.items.firstOrNull()?.labItem?.nama
            binding.tvItemsSummary.text = if (firstName != null) {
                "$firstName ($totalJenis jenis • $totalUnit unit)"
            } else {
                "$totalJenis jenis • $totalUnit unit"
            }
            binding.tvDateRange.text = "${loan.tanggalPinjam} – ${loan.tanggalKembali}"

            when (loan.status.lowercase()) {
                "menunggu", "menunggu_guru", "pending" -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_waiting_yellow)
                    binding.tvStatusBadge.text = "Menunggu ACC"
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#B45309"))
                }
                "selesai", "returned" -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                    binding.tvStatusBadge.text = "Selesai"
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#047857"))
                }
                "ditolak", "rejected" -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_borrowed)
                    binding.tvStatusBadge.text = "Ditolak"
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#991B1B"))
                }
                "approved", "disetujui" -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_active_blue)
                    binding.tvStatusBadge.text = "Disetujui"
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#1D4ED8"))
                }
                "menunggu_pengembalian" -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_active_blue)
                    binding.tvStatusBadge.text = "Menunggu Pengembalian"
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#1D4ED8"))
                }
                else -> {
                    binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_active_blue)
                    binding.tvStatusBadge.text = loan.status.replaceFirstChar { it.uppercase() }
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#1D4ED8"))
                }
            }

            binding.root.setOnClickListener { onItemClick(loan) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<LabLoanDto>() {
        override fun areItemsTheSame(oldItem: LabLoanDto, newItem: LabLoanDto): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: LabLoanDto, newItem: LabLoanDto): Boolean =
            oldItem == newItem
    }
}
