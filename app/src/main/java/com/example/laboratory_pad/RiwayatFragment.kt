package com.example.laboratory_pad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabLoanDto
import com.example.laboratory_pad.databinding.FragmentRiwayatBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RiwayatFragment : Fragment() {

    private var _binding: FragmentRiwayatBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: LoanHistoryAdapter
    private var selectedStatus = "semua"
    private var searchQuery = ""
    private var searchJob: Job? = null
    private var allLoans: List<LabLoanDto> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRiwayatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = LoanHistoryAdapter { loan ->
            startActivity(
                Intent(requireContext(), DetailPeminjamanActivity::class.java)
                    .putExtra(DetailPeminjamanActivity.EXTRA_LOAN_ID, loan.id)
            )
        }
        binding.rvRiwayat.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRiwayat.adapter = adapter

        val chipMap = listOf(
            binding.chipSemua to "semua",
            binding.chipAktif to "aktif",
            binding.chipMenunggu to "menunggu",
            binding.chipSelesai to "selesai"
        )
        val allChips = chipMap.map { it.first }
        chipMap.forEach { (chip, status) ->
            chip.setOnClickListener {
                selectChip(chip, allChips)
                selectedStatus = status
                if (allLoans.isEmpty()) {
                    loadLoans()
                } else {
                    applyFilterAndSubmit()
                }
            }
        }

        binding.btnEmptyAction.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_BARANG)
        }

        binding.etSearchHistory.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString().orEmpty().trim()
                searchJob?.cancel()
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(200)
                    if (allLoans.isEmpty()) {
                        loadLoans()
                    } else {
                        applyFilterAndSubmit()
                    }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        loadLoans()
    }

    private fun loadLoans() {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.getLoans()) {
                is Resource.Success -> {
                    allLoans = res.data
                    applyFilterAndSubmit()
                }
                is Resource.Error -> {
                    context?.let {
                        Toast.makeText(it, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun applyFilterAndSubmit() {
        val filtered = allLoans.filter { loan ->
            val statusLower = loan.status.lowercase()
            val matchesStatus = when (selectedStatus) {
                "semua" -> true
                "aktif" -> statusLower in setOf("aktif", "dipinjam", "approved", "disetujui", "menunggu_pengembalian")
                "menunggu" -> statusLower in setOf("menunggu", "menunggu_guru", "pending")
                "selesai" -> statusLower in setOf("selesai", "returned", "rejected", "ditolak")
                else -> statusLower == selectedStatus
            }

            val matchesSearch = if (searchQuery.isBlank()) {
                true
            } else {
                loan.nomorReferensi.contains(searchQuery, ignoreCase = true) ||
                    loan.mataKuliah.contains(searchQuery, ignoreCase = true) ||
                    loan.penanggungJawab.contains(searchQuery, ignoreCase = true) ||
                    loan.items.any { item ->
                        item.labItem?.nama?.contains(searchQuery, ignoreCase = true) == true
                    }
            }

            matchesStatus && matchesSearch
        }
        adapter.submitList(filtered)
        renderEmptyState(filtered.isEmpty())
    }

    private fun renderEmptyState(isEmpty: Boolean) {
        binding.cardEmptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        if (!isEmpty) return

        val isUnfiltered = selectedStatus == "semua" && searchQuery.isBlank()
        binding.tvEmptyTitle.text =
            if (isUnfiltered) "Belum Ada Riwayat Peminjaman" else "Riwayat Tidak Ditemukan"
        binding.tvEmptySubtitle.text =
            if (isUnfiltered) {
                "Ajukan peminjaman alat laboratorium terlebih dahulu untuk melihat riwayat di sini."
            } else {
                "Tidak ada peminjaman yang cocok dengan filter atau pencarian Anda."
            }
        binding.btnEmptyAction.visibility = if (isUnfiltered) View.VISIBLE else View.GONE
    }

    private fun selectChip(selected: TextView, allChips: List<TextView>) {
        allChips.forEach { chip ->
            if (chip == selected) {
                chip.setBackgroundResource(R.drawable.bg_chip_selected)
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_unselected)
                chip.setTextColor(Color.parseColor("#475569"))
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        searchJob?.cancel()
        _binding = null
    }
}
