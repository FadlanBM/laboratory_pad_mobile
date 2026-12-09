package com.example.laboratory_pad

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabItemDto
import com.example.laboratory_pad.core.ui.RemoteImageLoader
import com.example.laboratory_pad.databinding.ActivityDetailBarangBinding
import kotlinx.coroutines.launch

class DetailBarangActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LAB_ITEM_ID = "EXTRA_LAB_ITEM_ID"
    }

    private lateinit var binding: ActivityDetailBarangBinding
    private var quantity = 0
    private var maxAvailable = 0
    private var isItemActive = false
    private var currentItem: LabItemDto? = null
    private var itemId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityDetailBarangBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.detailRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        itemId = intent.getLongExtra(EXTRA_LAB_ITEM_ID, -1L)
        setupActions()
        if (itemId > 0) {
            loadDetail(itemId)
        } else {
            updateQuantityDisplay()
        }
    }

    private fun loadDetail(id: Long) {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getLabItem(id)) {
                is Resource.Success -> bindItem(res.data)
                is Resource.Error -> Toast.makeText(this@DetailBarangActivity, res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun bindItem(item: LabItemDto) {
        currentItem = item
        RemoteImageLoader.load(binding.ivDetailImage, item.gambarUrl, R.drawable.ic_microscope)
        binding.tvDetailTitle.text = item.nama
        binding.tvSkuCode.text = item.kodeAlat
        binding.tvCategoryBadge.text = item.kategori.uppercase().ifBlank { "BARANG LAB" }
        val labBadgeParts = listOfNotNull(
            item.laboratorium.takeIf { it.isNotBlank() },
            item.lokasi?.takeIf { it.isNotBlank() }
        )
        binding.tvLabBadge.text = labBadgeParts.joinToString(" • ").ifBlank { "Laboratorium" }

        binding.tvDescription.text = item.deskripsi?.takeIf { it.isNotBlank() }
            ?: "${item.nama} tersedia di ${item.laboratorium} (${item.lokasi ?: "-"})."
        binding.btnReadMore.visibility = View.GONE

        val borrowed = (item.stokTotal - item.stokTersedia).coerceAtLeast(0)
        binding.tvStockTotal.text = "Total: ${item.stokTotal} ${item.satuan}"
        binding.tvStockAvailable.text = item.stokTersedia.toString()
        binding.tvStockAvailableUnit.text = item.satuan
        binding.tvStockBorrowed.text = borrowed.toString()
        binding.tvStockBorrowedUnit.text = item.satuan
        binding.tvLocationRack.text = item.lokasi?.takeIf { it.isNotBlank() } ?: item.laboratorium.ifBlank { "-" }
        binding.tvBarcodeLabel.text = item.barcode?.takeIf { it.isNotBlank() }?.let { "Barcode: $it" }
            ?: "Kode: ${item.kodeAlat}"

        binding.tvConditionBadge.text = "Kondisi: ${item.kondisi.ifBlank { "Baik" }}"

        maxAvailable = item.stokTersedia.coerceAtLeast(0)
        isItemActive = item.status.lowercase() in setOf("aktif", "tersedia")
        if (maxAvailable > 0 && isItemActive) {
            binding.badgeAvailability.setBackgroundResource(R.drawable.bg_badge_available)
            binding.dotAvailability.setBackgroundResource(R.drawable.bg_circle_dot_green)
            binding.tvAvailabilityBadge.text = "Tersedia: $maxAvailable ${item.satuan}"
            binding.tvAvailabilityBadge.setTextColor(Color.parseColor("#047857"))
        } else {
            binding.badgeAvailability.setBackgroundResource(R.drawable.bg_badge_borrowed)
            binding.dotAvailability.setBackgroundResource(R.drawable.bg_circle_dot_red)
            binding.tvAvailabilityBadge.text = when (item.status.lowercase()) {
                "perbaikan" -> "Perbaikan"
                "nonaktif" -> "Nonaktif"
                else -> "Stok Habis"
            }
            binding.tvAvailabilityBadge.setTextColor(Color.parseColor("#991B1B"))
        }

        renderSpecs(item)

        quantity = if (maxAvailable > 0 && isItemActive) 1 else 0
        updateQuantityDisplay()
    }

    private fun renderSpecs(item: LabItemDto) {
        val container = binding.layoutSpecsList
        container.removeAllViews()
        val dp = resources.displayMetrics.density

        val specRows = linkedMapOf<String, String>()
        specRows["Jenis"] = item.jenis.replaceFirstChar { it.uppercase() }
        item.merkModel?.takeIf { it.isNotBlank() }?.let { specRows["Merk / Model"] = it }
        item.barcode?.takeIf { it.isNotBlank() }?.let { specRows["Barcode"] = it }
        item.spesifikasi.forEach { (k, v) ->
            if (v.isNotBlank()) specRows[k] = v
        }

        if (specRows.isEmpty()) {
            binding.cardSpecs.visibility = View.GONE
            return
        }
        binding.cardSpecs.visibility = View.VISIBLE

        var index = 0
        specRows.forEach { (label, value) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_blue_soft_card)
                val pad = (12 * dp).toInt()
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = ((if (index == 0) 14 else 8) * dp).toInt()
                }
            }
            val labelTv = TextView(this).apply {
                text = label
                setTextColor(Color.parseColor("#64748B"))
                textSize = 11f
            }
            val valTv = TextView(this).apply {
                text = value
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (2 * dp).toInt()
                }
            }
            card.addView(labelTv)
            card.addView(valTv)
            container.addView(card)
            index++
        }
    }

    /**
     * Mengatur aksi klik pada halaman detail barang, seperti tombol kembali, salin kode SKU,
     * baca selengkapnya, pengatur jumlah pinjam, serta tombol tambah ke keranjang.
     */
    private fun setupActions() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnCopySku.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("SKU", binding.tvSkuCode.text)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "SKU disalin: ${binding.tvSkuCode.text}", Toast.LENGTH_SHORT).show()
        }

        binding.btnReadMore.setOnClickListener {
            binding.btnReadMore.visibility = View.GONE
        }

        binding.btnQtyMinus.setOnClickListener {
            if (quantity > 1) {
                quantity--
                updateQuantityDisplay()
            }
        }

        binding.btnQtyPlus.setOnClickListener {
            if (quantity < maxAvailable) {
                quantity++
                updateQuantityDisplay()
            } else {
                Toast.makeText(this, "Maksimal peminjaman $maxAvailable unit", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnAddToCart.setOnClickListener {
            if (maxAvailable <= 0 || quantity <= 0) {
                Toast.makeText(this, "Stok barang habis", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val item = currentItem
            val id = item?.id ?: itemId
            if (id <= 0) {
                finish()
                return@setOnClickListener
            }
            val repo = (application as LaboratoryPadApp).container.labApiRepository
            binding.btnAddToCart.isEnabled = false
            lifecycleScope.launch {
                val res = repo.addToCart(id, quantity, item)
                binding.btnAddToCart.isEnabled = true
                when (res) {
                    is Resource.Success -> {
                        Toast.makeText(this@DetailBarangActivity, res.data, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    is Resource.Error -> {
                        Toast.makeText(this@DetailBarangActivity, res.message, Toast.LENGTH_SHORT).show()
                    }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    private fun updateQuantityDisplay() {
        binding.tvQuantity.text = quantity.toString()
        val remaining = (maxAvailable - quantity).coerceAtLeast(0)
        binding.tvStockRemaining.text = if (maxAvailable <= 0) {
            "Stok habis (0 unit di lab)"
        } else {
            "Sisa $remaining unit di lab"
        }
        val canIncrement = isItemActive && maxAvailable > 0 && quantity < maxAvailable
        val canDecrement = isItemActive && maxAvailable > 0 && quantity > 1
        binding.btnQtyPlus.isEnabled = canIncrement
        binding.btnQtyPlus.alpha = if (canIncrement) 1f else 0.35f
        binding.btnQtyMinus.isEnabled = canDecrement
        binding.btnQtyMinus.alpha = if (canDecrement) 1f else 0.35f

        val canAddToCart = isItemActive && maxAvailable > 0 && quantity in 1..maxAvailable
        val btnLabel = binding.btnAddToCart.getChildAt(1) as? TextView
        binding.btnAddToCart.isEnabled = canAddToCart
        if (canAddToCart) {
            binding.btnAddToCart.alpha = 1f
            binding.btnAddToCart.setBackgroundResource(R.drawable.bg_primary_button_navy)
            btnLabel?.text = "Tambah ke Keranjang"
            btnLabel?.setTextColor(Color.WHITE)
        } else {
            binding.btnAddToCart.alpha = 0.7f
            binding.btnAddToCart.setBackgroundResource(R.drawable.bg_primary_button_navy)
            btnLabel?.text = if (!isItemActive) "Tidak Tersedia" else "Stok Habis"
            btnLabel?.setTextColor(Color.WHITE)
        }
    }
}
