package com.example.laboratory_pad

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.LabLoanItemDto
import com.example.laboratory_pad.core.network.ReturnItemInput
import com.example.laboratory_pad.core.ui.applySystemBarsAndImeInsets
import com.example.laboratory_pad.databinding.ActivityAjukanPengembalianBinding
import com.example.laboratory_pad.databinding.ItemReturnInstrumentBinding
import kotlinx.coroutines.launch

class AjukanPengembalianActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LOAN_ID = "EXTRA_LOAN_ID"
    }

    private lateinit var binding: ActivityAjukanPengembalianBinding
    private var loanId: Long = -1L
    private var loanItems: List<LabLoanItemDto> = emptyList()

    private val checkedState = linkedMapOf<Long, Boolean>()
    private val conditionState = linkedMapOf<Long, String>()
    private val itemBindings = linkedMapOf<Long, ItemReturnInstrumentBinding>()
    private var isSelectAll = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAjukanPengembalianBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.ajukanPengembalianRoot.applySystemBarsAndImeInsets()

        loanId = intent.getLongExtra(EXTRA_LOAN_ID, -1L)
        setupViews()
        setupListeners()
        if (loanId > 0) {
            loadLoanItems(loanId)
        }
    }

    /**
     * Menginisialisasi tampilan awal halaman pengajuan pengembalian, termasuk penghitung karakter catatan.
     */
    private fun setupViews() {
        binding.tvCharCountCatatan.text = "${binding.etCatatan.text?.length ?: 0}/200"
    }

    private fun loadLoanItems(id: Long) {
        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            when (val res = repo.getLoanDetail(id)) {
                is Resource.Success -> {
                    val loan = res.data
                    binding.tvReturnLoanRef.text = "NO. ${loan.nomorReferensi.ifBlank { "#${loan.id}" }}"
                    loanItems = loan.items.filter { !it.dikembalikan }
                    if (loanItems.isEmpty()) {
                        Toast.makeText(this@AjukanPengembalianActivity, "Semua alat sudah dikembalikan", Toast.LENGTH_SHORT).show()
                        finish()
                        return@launch
                    }
                    binding.tvReturnItemCount.text = "${loanItems.size} Barang"
                    renderReturnItems()
                }
                is Resource.Error -> Toast.makeText(this@AjukanPengembalianActivity, res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun renderReturnItems() {
        val container = binding.layoutReturnItems
        container.removeAllViews()
        checkedState.clear()
        conditionState.clear()
        itemBindings.clear()

        val inflater = LayoutInflater.from(this)
        loanItems.forEach { item ->
            val rowBinding = ItemReturnInstrumentBinding.inflate(inflater, container, false)
            val labItem = item.labItem
            rowBinding.tvItemCode.text = labItem?.kodeAlat?.takeIf { it.isNotBlank() } ?: "BRG-${item.labItemId}"
            rowBinding.tvItemName.text = labItem?.nama ?: "Barang #${item.labItemId}"
            val labText = listOfNotNull(
                labItem?.laboratorium?.takeIf { it.isNotBlank() },
                labItem?.lokasi?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            rowBinding.tvItemLab.text = labText.ifBlank { "Laboratorium" }
            val satuan = labItem?.satuan ?: "Unit"
            rowBinding.tvItemQty.text = "${item.jumlah} $satuan"

            checkedState[item.id] = true
            conditionState[item.id] = "baik"
            itemBindings[item.id] = rowBinding

            rowBinding.ivCheckItem.setOnClickListener {
                val next = !(checkedState[item.id] ?: true)
                checkedState[item.id] = next
                syncCheckboxes()
            }

            setupConditionButtons(
                baikBtn = rowBinding.btnKondisiBaik,
                rusakRinganBtn = rowBinding.btnKondisiRusakRingan,
                rusakBeratBtn = rowBinding.btnKondisiRusakBerat,
                initialIndex = 0
            ) { condition ->
                conditionState[item.id] = condition
            }

            container.addView(rowBinding.root)
        }
        syncCheckboxes()
    }

    /**
     * Mengatur listener pada tombol kembali/batal, pilih semua barang, penghitung karakter catatan,
     * serta tombol konfirmasi pengiriman pengembalian.
     */
    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnBatal.setOnClickListener { finish() }

        binding.layoutSelectAll.setOnClickListener {
            isSelectAll = !isSelectAll
            loanItems.forEach { item ->
                checkedState[item.id] = isSelectAll
            }
            syncCheckboxes()
        }

        binding.etCatatan.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tvCharCountCatatan.text = "${s?.length ?: 0}/200"
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnKonfirmasiPengembalian.setOnClickListener {
            if (loanId <= 0 || loanItems.isEmpty()) {
                Toast.makeText(this, "Data peminjaman tidak tersedia", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedInputs = loanItems.mapNotNull { item ->
                if (checkedState[item.id] != true) null
                else ReturnItemInput(
                    labLoanItemId = item.id,
                    kondisiKembali = conditionState[item.id] ?: "baik"
                )
            }
            if (selectedInputs.isEmpty()) {
                Toast.makeText(this, "Pilih minimal 1 instrumen untuk dikembalikan", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val catatan = binding.etCatatan.text?.toString()?.trim()
            val repo = (application as LaboratoryPadApp).container.labApiRepository
            binding.btnKonfirmasiPengembalian.isEnabled = false
            binding.btnKonfirmasiPengembalian.alpha = 0.7f
            lifecycleScope.launch {
                val res = repo.submitReturn(loanId, catatan, selectedInputs)
                binding.btnKonfirmasiPengembalian.isEnabled = true
                binding.btnKonfirmasiPengembalian.alpha = 1f
                when (res) {
                    is Resource.Success -> {
                        Toast.makeText(
                            this@AjukanPengembalianActivity,
                            "Pengajuan pengembalian berhasil dikirim ke Laboran!",
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                    }
                    is Resource.Error -> {
                        Toast.makeText(this@AjukanPengembalianActivity, res.message, Toast.LENGTH_LONG).show()
                    }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    private fun syncCheckboxes() {
        isSelectAll = loanItems.isNotEmpty() && loanItems.all { checkedState[it.id] == true }
        val checkedRes = R.drawable.ic_checkbox_checked
        val uncheckedRes = R.drawable.ic_checkbox_unchecked
        binding.ivCheckAll.setImageResource(if (isSelectAll) checkedRes else uncheckedRes)
        itemBindings.forEach { (id, rowBinding) ->
            val checked = checkedState[id] == true
            rowBinding.ivCheckItem.setImageResource(if (checked) checkedRes else uncheckedRes)
        }
    }

    /**
     * Mengatur tombol pilihan kondisi barang (Baik, Rusak Ringan, Rusak Berat) beserta tampilan status aktifnya.
     */
    private fun setupConditionButtons(
        baikBtn: LinearLayout,
        rusakRinganBtn: LinearLayout,
        rusakBeratBtn: LinearLayout,
        initialIndex: Int,
        onConditionChanged: (String) -> Unit
    ) {
        val buttons = listOf(baikBtn, rusakRinganBtn, rusakBeratBtn)
        val conditionKeys = listOf("baik", "rusak_ringan", "rusak_berat")

        fun applySelection(selectedIndex: Int) {
            onConditionChanged(conditionKeys[selectedIndex])
            buttons.forEachIndexed { index, button ->
                val textView = button.getChildAt(1) as? TextView
                val icon = button.getChildAt(0) as? ImageView

                when (index) {
                    0 -> {
                        if (index == selectedIndex) {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_baik_selected)
                            textView?.setTextColor(Color.parseColor("#059669"))
                            icon?.setImageResource(R.drawable.ic_check_circle_green)
                        } else {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_unselected)
                            textView?.setTextColor(Color.parseColor("#64748B"))
                            icon?.setImageResource(R.drawable.ic_check_circle_green)
                        }
                    }
                    1 -> {
                        if (index == selectedIndex) {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_rusak_ringan_selected)
                            textView?.setTextColor(Color.parseColor("#92400E"))
                            icon?.setImageResource(R.drawable.ic_warning_circle_orange)
                        } else {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_unselected)
                            textView?.setTextColor(Color.parseColor("#64748B"))
                            icon?.setImageResource(R.drawable.ic_warning_circle_orange)
                        }
                    }
                    2 -> {
                        if (index == selectedIndex) {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_rusak_ringan_selected)
                            textView?.setTextColor(Color.parseColor("#DC2626"))
                            icon?.setImageResource(R.drawable.ic_danger_circle_red)
                        } else {
                            button.setBackgroundResource(R.drawable.bg_condition_btn_unselected)
                            textView?.setTextColor(Color.parseColor("#64748B"))
                            icon?.setImageResource(R.drawable.ic_danger_circle_red)
                        }
                    }
                }
            }
        }

        applySelection(initialIndex)

        buttons.forEachIndexed { index, button ->
            button.setOnClickListener {
                applySelection(index)
            }
        }
    }
}
