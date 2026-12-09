package com.example.laboratory_pad

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabItemDto
import com.example.laboratory_pad.core.network.MasterOptionDto
import com.example.laboratory_pad.databinding.FragmentBarangBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BarangFragment : Fragment() {

    private var _binding: FragmentBarangBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: LabItemAdapter
    private var selectedKategori: String = "Semua"
    private var selectedKategoriId: Long? = null
    private var categoriesLoaded = false
    private var searchQuery: String = ""
    private var sortByNameAsc = true
    private var searchJob: Job? = null
    private var filterJob: Job? = null
    private var loadJob: Job? = null
    private var allItems: List<LabItemDto> = emptyList()
    private var currentPage = 1
    private var hasMorePages = false
    private var isLoadingPage = false
    private var totalItemsFromServer: Int? = null
    private var skeletonAnimator: ObjectAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBarangBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = LabItemAdapter(
            onItemClick = { item ->
                startActivity(
                    Intent(requireContext(), DetailBarangActivity::class.java)
                        .putExtra(DetailBarangActivity.EXTRA_LAB_ITEM_ID, item.id)
                )
            },
            onActionClick = { item ->
                if (item.stokTersedia > 0 && item.status.lowercase() in setOf("aktif", "tersedia")) {
                    addToCart(item)
                } else {
                    Toast.makeText(requireContext(), "Stok barang habis", Toast.LENGTH_SHORT).show()
                }
            }
        )

        binding.rvCatalog.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvCatalog.adapter = adapter

        binding.btnHeaderBasket.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_KERANJANG)
        }

        binding.btnScanQr.setOnClickListener {
            startActivity(Intent(requireContext(), ScanQrBarangActivity::class.java))
        }

        setupInitialChips()
        loadCategories()

        binding.btnSort.setOnClickListener {
            sortByNameAsc = !sortByNameAsc
            binding.tvSortLabel.text = if (sortByNameAsc) "Nama A-Z" else "Stok Terbanyak"
            applyFilterSortAndSubmit()
        }

        binding.etSearchBarang.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString().orEmpty().trim()
                searchJob?.cancel()
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(350)
                    loadFirstPage()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.scrollCatalog.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { v, _, scrollY, _, _ ->
                val content = v.getChildAt(0) ?: return@OnScrollChangeListener
                val distanceToBottom = content.bottom - (v.height + scrollY)
                if (distanceToBottom <= 400 && hasMorePages && !isLoadingPage) {
                    loadNextPage()
                }
            }
        )
    }

    /**
     * Menginisialisasi listener pada chip filter kategori awal sebelum data kategori dari server dimuat.
     */
    private fun setupInitialChips() {
        val initialChips = listOf(
            Triple(binding.chipSemua, null as Long?, "Semua"),
            Triple(binding.chipElektronik, null as Long?, "Elektronik"),
            Triple(binding.chipAlatUkur, null as Long?, "Alat Ukur"),
            Triple(binding.chipKimiaKaca, null as Long?, "Kimia & Kaca")
        )
        val allViews = initialChips.map { it.first }
        initialChips.forEach { (chip, katId, nama) ->
            chip.setOnClickListener {
                onCategoryChipSelected(chip, allViews, katId, nama)
            }
        }
    }

    private fun loadCategories() {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.getKategoriList()) {
                is Resource.Success -> {
                    if (_binding == null || res.data.isEmpty()) return@launch
                    categoriesLoaded = true
                    renderCategoryChips(res.data)
                }
                is Resource.Error -> Unit
                is Resource.Loading -> Unit
            }
        }
    }

    private fun renderCategoryChips(categories: List<MasterOptionDto>) {
        val container = binding.layoutFilterChips
        val semuaChip = binding.chipSemua
        container.removeAllViews()
        container.addView(semuaChip)

        val dp = resources.displayMetrics.density
        val padH = (18 * dp).toInt()
        val padV = (9 * dp).toInt()
        val marginStart = (8 * dp).toInt()

        val chipEntries = mutableListOf<Triple<TextView, Long?, String>>()
        chipEntries.add(Triple(semuaChip, null, "Semua"))

        categories.forEach { category ->
            val chip = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    this.marginStart = marginStart
                }
                setPadding(padH, padV, padH, padV)
                text = category.nama
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(null, Typeface.BOLD)
                isClickable = true
                isFocusable = true
            }
            container.addView(chip)
            chipEntries.add(Triple(chip, category.id, category.nama))
        }

        val allViews = chipEntries.map { it.first }
        val selectedView = chipEntries.firstOrNull { (_, id, _) -> id == selectedKategoriId }?.first ?: semuaChip
        selectChip(selectedView, allViews)

        chipEntries.forEach { (chip, katId, nama) ->
            chip.setOnClickListener {
                onCategoryChipSelected(chip, allViews, katId, nama)
            }
        }
    }

    private fun onCategoryChipSelected(
        selectedChip: TextView,
        allChips: List<TextView>,
        kategoriId: Long?,
        kategoriNama: String
    ) {
        selectChip(selectedChip, allChips)
        selectedKategoriId = kategoriId
        selectedKategori = kategoriNama
        filterJob?.cancel()
        filterJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(250)
            loadFirstPage()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!categoriesLoaded) {
            loadCategories()
        }
        loadFirstPage()
        loadBasketCount()
    }

    private fun loadFirstPage() {
        loadJob?.cancel()
        isLoadingPage = false
        currentPage = 1
        hasMorePages = false
        totalItemsFromServer = null
        loadPage(page = 1, append = false)
    }

    private fun loadNextPage() {
        if (isLoadingPage || !hasMorePages) return
        loadPage(page = currentPage + 1, append = true)
    }

    private fun loadPage(page: Int, append: Boolean) {
        if (isLoadingPage) return
        isLoadingPage = true
        if (!append) {
            setLoadingSkeleton(isInitialLoad = true, visible = true)
        } else {
            setLoadingSkeleton(isInitialLoad = false, visible = true)
        }
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        val activeSearch = searchQuery
        val activeKategoriId = selectedKategoriId
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                when (val res = repo.getLabItemsPage(
                    page = page,
                    perPage = 15,
                    kategoriId = activeKategoriId,
                    search = activeSearch
                )) {
                    is Resource.Success -> {
                        val pageResult = res.data
                        currentPage = pageResult.meta?.currentPage ?: page
                        hasMorePages = pageResult.meta?.hasMore ?: false
                        totalItemsFromServer = pageResult.meta?.total
                        allItems = if (append) {
                            (allItems + pageResult.items).distinctBy { it.id }
                        } else {
                            pageResult.items
                        }
                        applyFilterSortAndSubmit()
                    }
                    is Resource.Error -> {
                        context?.let {
                            Toast.makeText(it, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                    is Resource.Loading -> Unit
                }
            } finally {
                isLoadingPage = false
                setLoadingSkeleton(isInitialLoad = !append, visible = false)
            }
        }
    }

    private fun setLoadingSkeleton(isInitialLoad: Boolean, visible: Boolean) {
        if (_binding == null) return
        val target = if (isInitialLoad) binding.layoutSkeleton else binding.layoutPaginationSkeleton
        if (visible) {
            if (isInitialLoad) {
                binding.layoutPaginationSkeleton.visibility = View.GONE
                binding.rvCatalog.visibility = View.GONE
            }
            target.visibility = View.VISIBLE
            skeletonAnimator?.cancel()
            skeletonAnimator = ObjectAnimator.ofFloat(target, View.ALPHA, 0.45f, 1f).apply {
                duration = 700L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
        } else {
            skeletonAnimator?.cancel()
            target.alpha = 1f
            target.visibility = View.GONE
            if (isInitialLoad) {
                binding.rvCatalog.visibility = View.VISIBLE
            }
        }
    }

    private fun loadItems() {
        loadFirstPage()
    }

    private fun applyFilterSortAndSubmit() {
        val filtered = allItems.filter { item ->
            val matchesKategori = when {
                selectedKategoriId == null && selectedKategori == "Semua" -> true
                selectedKategoriId != null -> {
                    item.kategoriId == selectedKategoriId ||
                        item.kategori.equals(selectedKategori, ignoreCase = true)
                }
                selectedKategori.equals("Kimia & Kaca", ignoreCase = true) -> {
                    item.kategori.equals("Kimia & Kaca", ignoreCase = true) ||
                        item.kategori.contains("kimia", ignoreCase = true) ||
                        item.kategori.contains("kaca", ignoreCase = true)
                }
                else -> {
                    item.kategori.equals(selectedKategori, ignoreCase = true) ||
                        item.kategori.contains(selectedKategori, ignoreCase = true)
                }
            }

            val matchesSearch = if (searchQuery.isBlank()) {
                true
            } else {
                item.nama.contains(searchQuery, ignoreCase = true) ||
                    item.kodeAlat.contains(searchQuery, ignoreCase = true) ||
                    item.laboratorium.contains(searchQuery, ignoreCase = true) ||
                    item.kategori.contains(searchQuery, ignoreCase = true) ||
                    item.lokasi.orEmpty().contains(searchQuery, ignoreCase = true)
            }

            matchesKategori && matchesSearch
        }

        val sorted = if (sortByNameAsc) {
            filtered.sortedBy { it.nama.lowercase() }
        } else {
            filtered.sortedByDescending { it.stokTersedia }
        }
        binding.tvItemCount.text = sorted.size.toString()
        adapter.submitList(sorted)

        if (selectedKategori != "Semua" && sorted.size < 6 && hasMorePages && !isLoadingPage) {
            loadNextPage()
        }
    }

    private fun loadBasketCount() {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            val res = repo.getCart()
            if (res is Resource.Success) {
                binding.tvBasketBadge.text = res.data.totalUnit.toString()
            }
        }
    }

    private fun addToCart(item: LabItemDto) {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.addToCart(item.id, 1, item)) {
                is Resource.Success -> {
                    Toast.makeText(requireContext(), res.data, Toast.LENGTH_SHORT).show()
                    loadBasketCount()
                }
                is Resource.Error -> Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun joinWaitlist(item: LabItemDto) {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.joinWaitlist(item.id)) {
                is Resource.Success -> {
                    Toast.makeText(requireContext(), res.data, Toast.LENGTH_SHORT).show()
                    loadItems()
                }
                is Resource.Error -> Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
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
        filterJob?.cancel()
        loadJob?.cancel()
        skeletonAnimator?.cancel()
        skeletonAnimator = null
        _binding = null
    }
}
