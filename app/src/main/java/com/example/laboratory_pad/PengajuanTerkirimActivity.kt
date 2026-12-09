package com.example.laboratory_pad

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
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
import com.example.laboratory_pad.core.network.LabLoanDto
import com.example.laboratory_pad.databinding.ActivityPengajuanTerkirimBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class PengajuanTerkirimActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LOAN_ID = "EXTRA_LOAN_ID"
        const val EXTRA_NOMOR_REFERENSI = "EXTRA_NOMOR_REFERENSI"
    }

    private lateinit var binding: ActivityPengajuanTerkirimBinding
    private var loanId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityPengajuanTerkirimBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.pengajuanTerkirimRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        loanId = intent.getLongExtra(EXTRA_LOAN_ID, -1L)
        intent.getStringExtra(EXTRA_NOMOR_REFERENSI)?.takeIf { it.isNotBlank() }?.let { ref ->
            binding.tvNomorReferensi.text = ref
        }
        binding.tvSubmittedDate.text = SimpleDateFormat("EEEE, d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
        binding.tvSubmittedTime.text = SimpleDateFormat("HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())

        setupActions()
        if (loanId > 0) {
            loadLoanDetail(loanId)
        }
    }

    private fun loadLoanDetail(id: Long) {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getLoanDetail(id)) {
                is Resource.Success -> bindLoan(res.data)
                is Resource.Error -> Toast.makeText(this@PengajuanTerkirimActivity, res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun bindLoan(loan: LabLoanDto) {
        if (loan.nomorReferensi.isNotBlank()) {
            binding.tvNomorReferensi.text = loan.nomorReferensi
        }

        val (topBadgeText, cardBadgeText) = when (loan.status.lowercase()) {
            "menunggu_guru" -> "Menunggu Persetujuan Guru" to "Menunggu\nGuru"
            "pending", "menunggu" -> "Menunggu Persetujuan Laboran" to "Menunggu\nApproval"
            "approved", "disetujui" -> "Pengajuan Disetujui" to "Disetujui"
            "dipinjam" -> "Sedang Dipinjam" to "Dipinjam"
            else -> loan.status.replaceFirstChar { it.uppercase() } to loan.status
        }
        binding.tvTopStatusBadge.text = topBadgeText
        binding.tvCardStatusBadge.text = cardBadgeText

        val startDisplay = formatShortDate(loan.tanggalPinjam)
        val endDisplay = formatShortDate(loan.tanggalKembali)
        binding.tvDurationRange.text = "$startDisplay – $endDisplay"
        binding.tvDurationDays.text = calculateDaysLabel(loan.tanggalPinjam, loan.tanggalKembali)

        val totalUnits = loan.items.sumOf { it.jumlah }
        binding.tvInstrumentsTitle.text = "Instrumen Terdaftar ($totalUnits Unit)"

        renderLoanItems(loan)

        val firstLab = loan.items.firstOrNull()?.labItem
        val locationParts = listOfNotNull(
            firstLab?.laboratorium?.takeIf { it.isNotBlank() },
            firstLab?.lokasi?.takeIf { it.isNotBlank() }
        )
        binding.tvPickupLocation.text = if (locationParts.isNotEmpty()) {
            locationParts.joinToString(" • ")
        } else {
            loan.penanggungJawab.ifBlank { "Ruang Laboran" }
        }
    }

    private fun renderLoanItems(loan: LabLoanDto) {
        val container = binding.layoutLoanItems
        container.removeAllViews()
        val dp = resources.displayMetrics.density

        loan.items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_equipment_item)
                val pad = (10 * dp).toInt()
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = ((if (index == 0) 10 else 8) * dp).toInt()
                }
            }

            val thumb = View(this).apply {
                setBackgroundResource(R.drawable.bg_item_thumb_soft_blue)
                val size = (42 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * dp).toInt()
                }
            }

            val nameTv = TextView(this).apply {
                text = item.labItem?.nama ?: "Barang #${item.labItemId}"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
            }

            val subParts = listOfNotNull(
                item.labItem?.kodeAlat?.takeIf { it.isNotBlank() }?.let { "Kode: $it" },
                item.labItem?.laboratorium?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")

            val subTv = TextView(this).apply {
                text = subParts.ifBlank { item.labItem?.satuan ?: "Unit" }
                setTextColor(Color.parseColor("#64748B"))
                textSize = 10.5f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (2 * dp).toInt()
                }
            }

            val qtyTv = TextView(this).apply {
                text = "${item.jumlah}x"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_badge_count_qty)
                setPadding((8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt())
            }

            textCol.addView(nameTv)
            textCol.addView(subTv)
            row.addView(thumb)
            row.addView(textCol)
            row.addView(qtyTv)
            container.addView(row)
        }
    }

    private fun formatShortDate(raw: String): String {
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw.take(10))
            if (parsed != null) {
                SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
            } else raw
        }.getOrDefault(raw)
    }

    private fun calculateDaysLabel(startRaw: String, endRaw: String): String {
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val start = fmt.parse(startRaw.take(10))
            val end = fmt.parse(endRaw.take(10))
            if (start != null && end != null) {
                val diff = TimeUnit.MILLISECONDS.toDays(end.time - start.time).coerceAtLeast(0) + 1
                "$diff Hari"
            } else "-"
        }.getOrDefault("-")
    }

    /**
     * Mengatur aksi klik pada halaman konfirmasi pengajuan terkirim, meliputi salin nomor referensi,
     * kembali ke beranda, dan lihat detail peminjaman.
     */
    private fun setupActions() {
        binding.btnSalin.setOnClickListener {
            val refNumber = binding.tvNomorReferensi.text.toString()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Nomor Referensi", refNumber)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Nomor referensi disalin: $refNumber", Toast.LENGTH_SHORT).show()
        }

        binding.btnKembaliBeranda.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }

        binding.btnLihatDetail.setOnClickListener {
            val intent = Intent(this, DetailPeminjamanActivity::class.java)
                .putExtra(DetailPeminjamanActivity.EXTRA_LOAN_ID, loanId)
            startActivity(intent)
        }
    }
}
