package com.example.laboratory_pad

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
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
import com.example.laboratory_pad.databinding.ActivityDetailPeminjamanBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class DetailPeminjamanActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LOAN_ID = "EXTRA_LOAN_ID"
    }

    private lateinit var binding: ActivityDetailPeminjamanBinding
    private var loanId: Long = -1L
    private var currentLoan: LabLoanDto? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityDetailPeminjamanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.detailPeminjamanRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        loanId = intent.getLongExtra(EXTRA_LOAN_ID, -1L)
        setupActions()
    }

    override fun onResume() {
        super.onResume()
        if (loanId > 0) {
            loadLoanDetail(loanId)
        }
    }

    private fun loadLoanDetail(id: Long) {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getLoanDetail(id)) {
                is Resource.Success -> bindLoan(res.data)
                is Resource.Error -> Toast.makeText(this@DetailPeminjamanActivity, res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun bindLoan(loan: LabLoanDto) {
        currentLoan = loan
        val statusLower = loan.status.lowercase()

        binding.tvDetailNoPeminjaman.text = loan.nomorReferensi.ifBlank { "#${loan.id}" }
        binding.tvDetailSubmittedAt.text = "Pinjam: ${formatDisplayDate(loan.tanggalPinjam)}"

        bindStatusBadge(statusLower, loan.status)

        val app = application as LaboratoryPadApp
        val borrower = loan.userName?.takeIf { it.isNotBlank() } ?: app.userName ?: "Peminjam"
        binding.tvBorrowerName.text = borrower
        val metaParts = listOfNotNull(
            loan.mataKuliah.takeIf { it.isNotBlank() },
            loan.penanggungJawab.takeIf { it.isNotBlank() }
        )
        binding.tvBorrowerMeta.text = metaParts.joinToString(" • ").ifBlank { "Peminjaman Laboratorium" }

        val firstLab = loan.items.firstOrNull()?.labItem
        val labText = listOfNotNull(
            (loan.laboratoriumNama ?: firstLab?.laboratorium)?.takeIf { it.isNotBlank() },
            (loan.lokasiLab ?: firstLab?.lokasi)?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        val resolvedLabText = labText.ifBlank { loan.penanggungJawab.ifBlank { "Laboratorium Terpadu" } }
        binding.tvDetailLab.text = resolvedLabText

        binding.tvStepProgress.text = loan.stepProgressLabel?.takeIf { it.isNotBlank() }
            ?: when (statusLower) {
                "menunggu", "menunggu_guru", "pending" -> "Tahap 1 dari 5"
                "approved", "disetujui" -> "Tahap 2 dari 5"
                "dipinjam" -> "Tahap 3 dari 5"
                "pengembalian", "menunggu_pengembalian" -> "Tahap 4 dari 5"
                "selesai", "returned" -> "Tahap 5 dari 5"
                "ditolak", "rejected" -> "Ditolak"
                else -> loan.status
            }
        renderStatusSteps(loan, statusLower, resolvedLabText)

        binding.tvStartDate.text = formatDisplayDate(loan.tanggalPinjam)
        binding.tvStartTime.text = "Mulai Peminjaman"
        binding.tvEndDate.text = formatDisplayDate(loan.tanggalKembali)
        binding.tvEndTime.text = "Batas Pengembalian"
        binding.tvTotalDuration.text = loan.totalDurasiHari?.let { "$it Hari" }
            ?: calculateDaysLabel(loan.tanggalPinjam, loan.tanggalKembali)
        binding.tvPurpose.text = loan.tujuan.ifBlank { loan.mataKuliah.ifBlank { "-" } }

        binding.tvDetailItemsTitle.text = "Instrumen & Alat (${loan.items.size} Barang)"
        renderLoanItems(loan)

        val note = loan.catatanAdmin?.takeIf { it.isNotBlank() }
            ?: loan.catatanPengembalian?.takeIf { it.isNotBlank() }
        val showNote = (loan.hasCatatanLaboran ?: (note != null)) && note != null
        if (showNote) {
            binding.cardLaboranNote.visibility = View.VISIBLE
            binding.tvLaboranName.text = loan.penanggungJawab.ifBlank { "Catatan Laboran" }
            binding.tvLaboranNote.text = note
        } else {
            binding.cardLaboranNote.visibility = View.GONE
        }

        val btnLabel = binding.btnAjukanPengembalian.getChildAt(1) as? TextView
        val canReturn = loan.canAjukanPengembalian
            ?: (statusLower in setOf("approved", "disetujui", "dipinjam", "pengembalian"))
        if (canReturn) {
            binding.btnAjukanPengembalian.visibility = View.VISIBLE
            btnLabel?.text = "Ajukan Pengembalian"
        } else {
            binding.btnAjukanPengembalian.visibility = View.GONE
        }
    }

    private fun bindStatusBadge(statusLower: String, rawStatus: String) {
        when (statusLower) {
            "menunggu", "menunggu_guru", "pending" -> {
                binding.badgeDetailStatus.setBackgroundResource(R.drawable.bg_badge_waiting_yellow)
                binding.dotDetailStatus.setBackgroundResource(R.drawable.bg_circle_dot_yellow)
                binding.tvDetailStatus.text = if (statusLower == "menunggu_guru") "Menunggu Guru" else "Menunggu ACC"
                binding.tvDetailStatus.setTextColor(Color.parseColor("#B45309"))
            }
            "selesai", "returned" -> {
                binding.badgeDetailStatus.setBackgroundResource(R.drawable.bg_badge_success_soft)
                binding.dotDetailStatus.setBackgroundResource(R.drawable.bg_circle_dot_green)
                binding.tvDetailStatus.text = "Selesai"
                binding.tvDetailStatus.setTextColor(Color.parseColor("#047857"))
            }
            "ditolak", "rejected" -> {
                binding.badgeDetailStatus.setBackgroundResource(R.drawable.bg_badge_borrowed)
                binding.dotDetailStatus.setBackgroundResource(R.drawable.bg_circle_dot_red)
                binding.tvDetailStatus.text = "Ditolak"
                binding.tvDetailStatus.setTextColor(Color.parseColor("#991B1B"))
            }
            else -> {
                binding.badgeDetailStatus.setBackgroundResource(R.drawable.bg_badge_active_blue)
                binding.dotDetailStatus.setBackgroundResource(R.drawable.bg_circle_dot_blue)
                binding.tvDetailStatus.text = when (statusLower) {
                    "approved", "disetujui" -> "Disetujui"
                    "dipinjam" -> "Sedang Dipinjam"
                    "menunggu_pengembalian" -> "Menunggu Pengembalian"
                    else -> rawStatus.replaceFirstChar { it.uppercase() }
                }
                binding.tvDetailStatus.setTextColor(Color.parseColor("#2563EB"))
            }
        }
    }

    private fun renderStatusSteps(loan: LabLoanDto, statusLower: String, labText: String) {
        val container = binding.layoutStatusSteps
        container.removeAllViews()
        val dp = resources.displayMetrics.density

        val isRejected = statusLower in setOf("ditolak", "rejected")
        val currentStep = loan.stepProgressCurrent ?: when (statusLower) {
            "menunggu", "menunggu_guru", "pending" -> 1
            "approved", "disetujui" -> 2
            "dipinjam" -> 3
            "pengembalian", "menunggu_pengembalian" -> 4
            "selesai", "returned" -> 5
            else -> 1
        }

        val steps = listOf(
            Triple(
                "Pengajuan Terkirim",
                formatDisplayDate(loan.tanggalPinjam),
                "Formulir ${loan.nomorReferensi.ifBlank { "#${loan.id}" }} diterima oleh sistem."
            ),
            Triple(
                "Persetujuan Guru / Laboran",
                when {
                    isRejected -> "Ditolak"
                    currentStep >= 2 -> "Disetujui"
                    else -> "Menunggu Persetujuan"
                },
                "Penanggung jawab: ${loan.penanggungJawab.ifBlank { "Laboran" }}"
            ),
            Triple(
                "Barang Diambil & Digunakan",
                if (currentStep >= 3 && !isRejected) "Aktif (${formatDisplayDate(loan.tanggalPinjam)})" else "Menunggu Pengambilan",
                "Lokasi: $labText"
            ),
            Triple(
                "Pemeriksaan Pengembalian",
                if (currentStep >= 4 && !isRejected) "Dalam Pemeriksaan" else "Batas: ${formatDisplayDate(loan.tanggalKembali)}",
                "Pengecekan kondisi, kebersihan, dan kelengkapan instrumen."
            ),
            Triple(
                "Selesai",
                if (currentStep >= 5 && !isRejected) {
                    loan.returnedAt?.take(10)?.let { "Selesai (${formatDisplayDate(it)})" } ?: "Selesai"
                } else "Tahap Akhir",
                if (loan.denda > 0) "Denda: Rp ${loan.denda}" else "Peminjaman selesai tanpa tanggungan."
            )
        )

        steps.forEachIndexed { idx, (title, timeText, desc) ->
            val stepNumber = idx + 1
            val isCompleted = !isRejected && stepNumber < currentStep
            val isActive = !isRejected && stepNumber == currentStep
            val isLast = idx == steps.lastIndex

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val indicatorCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    (16 * dp).toInt(),
                    if (isLast) LinearLayout.LayoutParams.WRAP_CONTENT else LinearLayout.LayoutParams.MATCH_PARENT
                )
            }

            val dot = View(this).apply {
                val size = (10 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
                when {
                    isRejected && stepNumber == 2 -> setBackgroundResource(R.drawable.bg_circle_dot_red)
                    isCompleted -> setBackgroundResource(R.drawable.bg_circle_dot_green)
                    isActive -> setBackgroundResource(R.drawable.bg_circle_navy)
                    else -> setBackgroundColor(Color.parseColor("#CBD5E1"))
                }
            }
            indicatorCol.addView(dot)

            if (!isLast) {
                val line = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams((2 * dp).toInt(), LinearLayout.LayoutParams.MATCH_PARENT)
                    if (isCompleted) {
                        setBackgroundResource(R.drawable.bg_circle_dot_green)
                    } else {
                        setBackgroundColor(Color.parseColor("#E2E8F0"))
                    }
                }
                indicatorCol.addView(line)
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * dp).toInt()
                }
                if (!isLast) {
                    setPadding(0, 0, 0, (16 * dp).toInt())
                }
            }

            val titleTv = TextView(this).apply {
                text = title
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(if (isCompleted || isActive) "#0F172A" else "#94A3B8"))
            }

            val timeTv = TextView(this).apply {
                text = timeText
                textSize = 11f
                if (isActive) {
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#2563EB"))
                } else {
                    setTextColor(Color.parseColor(if (isCompleted) "#64748B" else "#94A3B8"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (2 * dp).toInt()
                }
            }

            val descTv = TextView(this).apply {
                text = desc
                textSize = 11.5f
                setLineSpacing(2 * dp, 1f)
                setTextColor(Color.parseColor(if (isCompleted || isActive) "#64748B" else "#94A3B8"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (3 * dp).toInt()
                }
            }

            textCol.addView(titleTv)
            textCol.addView(timeTv)
            textCol.addView(descTv)
            row.addView(indicatorCol)
            row.addView(textCol)
            container.addView(row)
        }
    }

    private fun renderLoanItems(loan: LabLoanDto) {
        val container = binding.layoutDetailItems
        container.removeAllViews()
        val dp = resources.displayMetrics.density

        loan.items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_equipment_item)
                val pad = (12 * dp).toInt()
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = ((if (index == 0) 12 else 8) * dp).toInt()
                }
            }

            val thumb = View(this).apply {
                setBackgroundResource(R.drawable.bg_item_thumb_soft_blue)
                val size = (46 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (12 * dp).toInt()
                }
            }

            val codeTv = TextView(this).apply {
                text = item.labItem?.kodeAlat?.takeIf { it.isNotBlank() } ?: "BRG-${item.labItemId}"
                setTextColor(Color.parseColor("#2563EB"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            }

            val nameTv = TextView(this).apply {
                text = item.labItem?.nama ?: "Barang #${item.labItemId}"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (2 * dp).toInt()
                }
            }

            val condRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (3 * dp).toInt()
                }
            }
            val condIcon = ImageView(this).apply {
                setImageResource(R.drawable.ic_check_circle_green)
                val size = (13 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
            }
            val kondisiText = item.kondisiKembali ?: item.labItem?.kondisi ?: "Baik"
            val condTv = TextView(this).apply {
                text = "Kondisi: $kondisiText"
                setTextColor(Color.parseColor("#475569"))
                textSize = 10.5f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = (4 * dp).toInt()
                }
            }
            condRow.addView(condIcon)
            condRow.addView(condTv)

            val satuan = item.labItem?.satuan ?: "Unit"
            val qtyTv = TextView(this).apply {
                text = "${item.jumlah} $satuan"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_badge_count_qty)
                setPadding((8 * dp).toInt(), (3 * dp).toInt(), (8 * dp).toInt(), (3 * dp).toInt())
            }

            textCol.addView(codeTv)
            textCol.addView(nameTv)
            textCol.addView(condRow)
            row.addView(thumb)
            row.addView(textCol)
            row.addView(qtyTv)
            container.addView(row)
        }
    }

    private fun formatDisplayDate(raw: String): String {
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw.take(10))
            if (parsed != null) {
                SimpleDateFormat("EEE, d MMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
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
     * Mengatur aksi klik pada halaman detail peminjaman, yaitu tombol kembali dan tombol ajukan pengembalian.
     */
    private fun setupActions() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnAjukanPengembalian.setOnClickListener {
            val intent = Intent(this, AjukanPengembalianActivity::class.java)
                .putExtra(AjukanPengembalianActivity.EXTRA_LOAN_ID, loanId)
            startActivity(intent)
        }
    }
}
