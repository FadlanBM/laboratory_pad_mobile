package com.example.laboratory_pad

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.CartData
import com.example.laboratory_pad.core.network.GuruOptionDto
import com.example.laboratory_pad.core.ui.applySystemBarsAndImeInsets
import com.example.laboratory_pad.databinding.ActivityFormPeminjamanBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FormPeminjamanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFormPeminjamanBinding
    private var isAgreementChecked = true
    private var isEquipmentExpanded = true
    private val displayDateFormat = SimpleDateFormat("EEEE, d MMM yyyy", Locale.forLanguageTag("id-ID"))
    private val apiDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private var pinjamCalendar: Calendar? = null
    private var kembaliCalendar: Calendar? = null
    private var hasCartItems = false
    private var guruOptions: List<GuruOptionDto> = emptyList()
    private var selectedGuru: GuruOptionDto? = null
    private var isSubmitting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityFormPeminjamanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.formRoot.applySystemBarsAndImeInsets()

        setupViews()
        setupListeners()
        loadCartItems()
        loadGuruOptions()
    }

    private fun loadGuruOptions() {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getGuruOptions()) {
                is Resource.Success -> guruOptions = res.data
                else -> Unit
            }
        }
    }

    /**
     * Menginisialisasi tampilan awal form peminjaman, termasuk menampilkan jumlah karakter
     * pada kolom tujuan dan memperbarui status tombol kirim.
     */
    private fun setupViews() {
        val initialLength = binding.etTujuan.text?.length ?: 0
        binding.tvCharCount.text = "$initialLength/300"
        updateSubmitButtonState()
    }

    private fun loadCartItems() {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getCart()) {
                is Resource.Success -> {
                    hasCartItems = res.data.items.isNotEmpty()
                    renderEquipmentSummary(res.data)
                    updateSubmitButtonState()
                }
                is Resource.Error -> Toast.makeText(this@FormPeminjamanActivity, res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun renderEquipmentSummary(cart: CartData) {
        binding.tvEquipmentCountLabel.text = "${cart.totalJenis} Instrumen Laboratorium"
        binding.tvEquipmentBadge.text = "${cart.totalUnit} Unit Siap"
        binding.layoutEquipmentItems.removeAllViews()
        if (cart.items.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Keranjang kosong. Tambahkan alat terlebih dahulu."
                setTextColor(0xFFDC2626.toInt())
                textSize = 12.5f
            }
            binding.layoutEquipmentItems.addView(tv)
            return
        }

        cart.items.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_equipment_item)
                setPadding(32, 24, 32, 24)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = 16
                layoutParams = lp
            }
            val title = TextView(this).apply {
                text = item.labItem?.nama ?: "Alat #${item.labItemId}"
                setTextColor(0xFF0F172A.toInt())
                textSize = 13f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            val sub = TextView(this).apply {
                text = "${item.jumlah} ${item.labItem?.satuan ?: "Unit"} • ${item.labItem?.laboratorium ?: "Lab"}"
                setTextColor(0xFF64748B.toInt())
                textSize = 11.5f
            }
            row.addView(title)
            row.addView(sub)
            binding.layoutEquipmentItems.addView(row)
        }
    }

    /**
     * Mengatur seluruh event listener pada komponen form peminjaman, seperti tombol kembali,
     * toggle ringkasan alat, pemilihan tanggal pinjam/kembali, validasi input teks,
     * pemilihan guru pengampu, persetujuan syarat, dan pengiriman pengajuan peminjaman.
     */
    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnToggleEquipment.setOnClickListener {
            isEquipmentExpanded = !isEquipmentExpanded
            binding.layoutEquipmentItems.visibility = if (isEquipmentExpanded) View.VISIBLE else View.GONE
            binding.ivChevronEquipment.rotation = if (isEquipmentExpanded) 0f else 180f
        }

        binding.btnSelectTanggalPinjam.setOnClickListener {
            showDatePicker(pinjamCalendar, minDateMillis = System.currentTimeMillis() - 1_000L) { selected ->
                pinjamCalendar = selected
                binding.tvTanggalPinjam.text = displayDateFormat.format(selected.time)
                updateDurationBadge()
                updateSubmitButtonState()
            }
        }

        binding.btnSelectTanggalKembali.setOnClickListener {
            val minKembali = pinjamCalendar?.timeInMillis ?: (System.currentTimeMillis() - 1_000L)
            showDatePicker(kembaliCalendar ?: pinjamCalendar, minDateMillis = minKembali) { selected ->
                kembaliCalendar = selected
                binding.tvTanggalKembali.text = displayDateFormat.format(selected.time)
                updateDurationBadge()
                updateSubmitButtonState()
            }
        }

        binding.etMataKuliah.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateSubmitButtonState()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.etTujuan.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tvCharCount.text = "${s?.length ?: 0}/300"
                updateSubmitButtonState()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.cardSupervisor.setOnClickListener {
            if (guruOptions.isEmpty()) {
                val repo = (application as LaboratoryPadApp).container.labApiRepository
                lifecycleScope.launch {
                    when (val res = repo.getGuruOptions()) {
                        is Resource.Success -> {
                            guruOptions = res.data
                            if (guruOptions.isNotEmpty()) {
                                showGuruDropdown()
                            } else {
                                Toast.makeText(
                                    this@FormPeminjamanActivity,
                                    "Daftar guru pengampu kosong",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        is Resource.Error -> {
                            Toast.makeText(this@FormPeminjamanActivity, res.message, Toast.LENGTH_SHORT).show()
                        }
                        is Resource.Loading -> Unit
                    }
                }
                return@setOnClickListener
            }
            showGuruDropdown()
        }

        binding.btnToggleAgreement.setOnClickListener {
            isAgreementChecked = !isAgreementChecked
            binding.ivCheckbox.setImageResource(
                if (isAgreementChecked) R.drawable.ic_checkbox_checked
                else R.drawable.ic_checkbox_unchecked
            )
            updateSubmitButtonState()
        }

        binding.btnKirimPengajuan.setOnClickListener {
            if (isSubmitting) return@setOnClickListener
            if (!hasCartItems) {
                Toast.makeText(this, "Keranjang kosong. Tambahkan alat terlebih dahulu.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isAgreementChecked) {
                Toast.makeText(this, "Harap setujui syarat & ketentuan terlebih dahulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val tujuan = binding.etTujuan.text?.toString().orEmpty().trim()
            if (tujuan.isEmpty()) {
                Toast.makeText(this, "Tujuan peminjaman wajib diisi", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val pinjam = pinjamCalendar
            val kembali = kembaliCalendar
            if (pinjam == null || kembali == null) {
                Toast.makeText(this, "Tanggal pinjam dan tanggal kembali wajib dipilih", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (kembali.before(pinjam)) {
                Toast.makeText(this, "Tanggal kembali harus setelah tanggal pinjam", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val mataKuliah = binding.etMataKuliah.text?.toString().orEmpty().trim()
            if (mataKuliah.isEmpty()) {
                Toast.makeText(this, "Mata pelajaran / kategori kegiatan wajib diisi", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val penanggungJawab = binding.tvSupervisorName.text?.toString().orEmpty().trim()
            val tglPinjam = apiDateFormat.format(pinjam.time)
            val tglKembali = apiDateFormat.format(kembali.time)

            isSubmitting = true
            updateSubmitButtonState()
            val repo = (application as LaboratoryPadApp).container.labApiRepository
            lifecycleScope.launch {
                val res = repo.createLoan(
                    mataKuliah = mataKuliah,
                    tanggalPinjam = tglPinjam,
                    tanggalKembali = tglKembali,
                    tujuan = tujuan,
                    penanggungJawab = penanggungJawab,
                    guruPembimbingId = selectedGuru?.id,
                    kelas = selectedGuru?.kelas
                )
                isSubmitting = false
                updateSubmitButtonState()
                when (res) {
                    is Resource.Success -> {
                        val loan = res.data
                        val intent = Intent(this@FormPeminjamanActivity, PengajuanTerkirimActivity::class.java)
                            .putExtra(PengajuanTerkirimActivity.EXTRA_LOAN_ID, loan.id)
                            .putExtra(PengajuanTerkirimActivity.EXTRA_NOMOR_REFERENSI, loan.nomorReferensi)
                        startActivity(intent)
                        finish()
                    }
                    is Resource.Error -> {
                        Toast.makeText(this@FormPeminjamanActivity, res.message, Toast.LENGTH_LONG).show()
                    }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    private fun updateSubmitButtonState() {
        if (isSubmitting) {
            binding.btnKirimPengajuan.isEnabled = false
            binding.btnKirimPengajuan.setBackgroundResource(R.drawable.bg_primary_button_navy)
            binding.btnKirimPengajuan.alpha = 0.8f
            binding.pbSubmitLoading.visibility = View.VISIBLE
            binding.ivSubmitIcon.visibility = View.GONE
            binding.tvSubmitLabel.text = "Mengirim Pengajuan..."
            binding.tvSubmitLabel.setTextColor(Color.WHITE)
            return
        }

        val pinjam = pinjamCalendar
        val kembali = kembaliCalendar
        val isReady = hasCartItems &&
            isAgreementChecked &&
            binding.etMataKuliah.text?.toString().orEmpty().trim().isNotEmpty() &&
            pinjam != null &&
            kembali != null &&
            !kembali.before(pinjam) &&
            binding.etTujuan.text?.toString().orEmpty().trim().isNotEmpty()

        binding.pbSubmitLoading.visibility = View.GONE
        binding.ivSubmitIcon.visibility = View.VISIBLE
        binding.tvSubmitLabel.text = "Kirim Pengajuan"
        binding.btnKirimPengajuan.alpha = 1f
        binding.btnKirimPengajuan.isEnabled = isReady

        if (isReady) {
            binding.btnKirimPengajuan.setBackgroundResource(R.drawable.bg_primary_button_navy)
            binding.ivSubmitIcon.clearColorFilter()
            binding.tvSubmitLabel.setTextColor(Color.WHITE)
        } else {
            binding.btnKirimPengajuan.setBackgroundResource(R.drawable.bg_primary_button_disabled)
            binding.ivSubmitIcon.setColorFilter(Color.parseColor("#64748B"))
            binding.tvSubmitLabel.setTextColor(Color.parseColor("#64748B"))
        }
    }

    private fun showGuruDropdown() {
        val labels = listOf("Tanpa Guru Pembimbing") + guruOptions.map { guru ->
            val info = listOfNotNull(guru.kelas, guru.nomorInduk).joinToString(" • ")
            if (info.isNotBlank()) "${guru.nama} ($info)" else guru.nama
        }
        AlertDialog.Builder(this)
            .setTitle("Pilih Guru / Penanggung Jawab")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == 0) {
                    selectedGuru = null
                    binding.tvSupervisorName.text = ""
                    binding.tvSupervisorSubtitle.text = "Langsung diverifikasi oleh Laboran"
                } else {
                    val chosen = guruOptions[which - 1]
                    selectedGuru = chosen
                    binding.tvSupervisorName.text = chosen.nama
                    val info = listOfNotNull(
                        chosen.nomorInduk?.let { "NIP: $it" },
                        chosen.kelas
                    ).joinToString(" • ")
                    binding.tvSupervisorSubtitle.text = info.ifBlank { "Guru Pembimbing Terpilih" }
                }
            }
            .show()
    }

    private fun updateDurationBadge() {
        val start = pinjamCalendar
        val end = kembaliCalendar
        if (start == null || end == null || end.before(start)) {
            binding.tvDurationBadge.text = "- Hari"
            return
        }
        val diffMillis = end.timeInMillis - start.timeInMillis
        val days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(diffMillis).coerceAtLeast(0) + 1
        binding.tvDurationBadge.text = "$days Hari"
    }

    private fun showDatePicker(
        initial: Calendar?,
        minDateMillis: Long? = null,
        onDateSelected: (Calendar) -> Unit
    ) {
        val base = initial ?: Calendar.getInstance()
        val year = base.get(Calendar.YEAR)
        val month = base.get(Calendar.MONTH)
        val day = base.get(Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val cal = Calendar.getInstance().apply {
                set(selectedYear, selectedMonth, selectedDay)
            }
            onDateSelected(cal)
        }, year, month, day).apply {
            minDateMillis?.let { datePicker.minDate = it }
        }.show()
    }
}
