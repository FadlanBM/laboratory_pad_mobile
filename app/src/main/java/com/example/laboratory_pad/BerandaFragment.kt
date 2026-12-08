package com.example.laboratory_pad

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabLoanDto
import com.example.laboratory_pad.databinding.FragmentBerandaBinding
import com.example.laboratory_pad.databinding.ItemActiveLoanBinding
import kotlinx.coroutines.launch

class BerandaFragment : Fragment() {

    private var _binding: FragmentBerandaBinding? = null
    private val binding get() = _binding!!

    private var skeletonAnimator: ObjectAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBerandaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cardStatDipinjam.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        binding.cardStatMenunggu.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        binding.cardActionPinjam.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_BARANG)
        }

        binding.cardActionRiwayat.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        binding.btnLihatSemua.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        val openQrScanner = View.OnClickListener {
            startActivity(Intent(requireContext(), ScanQrBarangActivity::class.java))
        }
        binding.cardScanQr.setOnClickListener(openQrScanner)
        binding.btnScanQr.setOnClickListener(openQrScanner)
    }

    override fun onResume() {
        super.onResume()
        loadBeranda()
    }

    private fun loadBeranda() {
        setLoadingSkeleton(visible = true)
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                when (val res = repo.getBeranda()) {
                    is Resource.Success -> {
                        val data = res.data
                        setUserName(data.userNama)
                        binding.tvStatDipinjam.text = data.stats.sedangDipinjam.toString()
                        binding.tvStatMenunggu.text = data.stats.menungguApproval.toString()
                        binding.tvStatPengembalian.text = data.stats.pengembalian.toString()
                        renderActiveLoans(data.peminjamanAktif)
                    }
                    is Resource.Error -> {
                        context?.let {
                            Toast.makeText(it, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                    is Resource.Loading -> Unit
                }
            } finally {
                setLoadingSkeleton(visible = false)
            }
        }
    }

    private fun setLoadingSkeleton(visible: Boolean) {
        if (_binding == null) return
        val skeleton = binding.layoutBerandaSkeleton
        if (visible) {
            skeleton.visibility = View.VISIBLE
            skeletonAnimator?.cancel()
            skeletonAnimator = ObjectAnimator.ofFloat(skeleton, View.ALPHA, 0.45f, 1f).apply {
                duration = 700L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
        } else {
            skeletonAnimator?.cancel()
            skeletonAnimator = null
            skeleton.alpha = 1f
            skeleton.visibility = View.GONE
            binding.layoutContent.visibility = View.VISIBLE
        }
    }

    private fun renderActiveLoans(loans: List<LabLoanDto>) {
        val container = binding.layoutActiveLoans
        container.removeAllViews()
        if (loans.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Belum ada peminjaman aktif"
                setTextColor(0xFF64748B.toInt())
                textSize = 13f
                setPadding(0, 24, 0, 12)
            }
            container.addView(emptyTv)
            return
        }

        val inflater = LayoutInflater.from(requireContext())
        loans.forEach { loan ->
            val itemBinding = ItemActiveLoanBinding.inflate(inflater, container, false)
            val totalUnits = loan.items.sumOf { it.jumlah }
            val firstItem = loan.items.firstOrNull()?.labItem
            itemBinding.tvUnitBadge.text = "$totalUnits UNIT • ${loan.status.uppercase()}"
            itemBinding.tvItemTitle.text = firstItem?.nama ?: loan.mataKuliah
            itemBinding.tvItemSubtitle.text = "${firstItem?.laboratorium ?: loan.mataKuliah} • ${loan.nomorReferensi}"
            itemBinding.tvReturnDate.text = "Kembali: ${loan.tanggalKembali}"
            itemBinding.root.setOnClickListener {
                startActivity(
                    Intent(requireContext(), DetailPeminjamanActivity::class.java)
                        .putExtra(DetailPeminjamanActivity.EXTRA_LOAN_ID, loan.id)
                )
            }
            container.addView(itemBinding.root)
        }
    }

    fun setUserName(name: String) {
        if (_binding != null && name.isNotBlank()) {
            binding.tvGreetingName.text = "Halo, $name"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        skeletonAnimator?.cancel()
        skeletonAnimator = null
        _binding = null
    }
}
