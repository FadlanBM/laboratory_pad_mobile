package com.example.laboratory_pad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.laboratory_pad.databinding.ActivityBarangBinding

class BarangActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBarangBinding
    private var basketCount = 3

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityBarangBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.barangRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupViews()
    }

    /**
     * Mengatur listener pada filter chip kategori, kartu barang, tombol pinjam/antre,
     * tombol keranjang di header, serta navigasi bawah.
     */
    private fun setupViews() {
        binding.navHome.setOnClickListener {
            goToTab(MainActivity.TAB_BERANDA)
        }

        val chips = listOf(
            binding.chipSemua,
            binding.chipElektronik,
            binding.chipAlatUkur,
            binding.chipKimiaKaca
        )

        chips.forEach { chip ->
            chip.setOnClickListener {
                selectChip(chip, chips)
            }
        }

        binding.cardItem1.setOnClickListener {
            startActivity(Intent(this, DetailBarangActivity::class.java))
        }

        binding.btnPinjam1.setOnClickListener { addToBasket("Mikroskop Binokuler CX23") }
        binding.btnPinjam2.setOnClickListener { addToBasket("Digital Oscilloscope DS1054Z") }
        binding.btnPinjam4.setOnClickListener { addToBasket("Digital Multimeter Fluke") }
        binding.btnPinjam5.setOnClickListener { addToBasket("Analytical Balance 0.1mg") }

        binding.btnAntre3.setOnClickListener {
            Toast.makeText(this, "Masuk antrean: Micro Centrifuge 15K RPM", Toast.LENGTH_SHORT).show()
        }
        binding.btnAntre6.setOnClickListener {
            Toast.makeText(this, "Masuk antrean: UV-Vis Spectro 1200", Toast.LENGTH_SHORT).show()
        }

        binding.btnHeaderBasket.setOnClickListener {
            startActivity(Intent(this, KeranjangActivity::class.java))
        }

        binding.navKeranjang.setOnClickListener {
            goToTab(MainActivity.TAB_KERANJANG)
        }

        binding.navRiwayat.setOnClickListener {
            goToTab(MainActivity.TAB_RIWAYAT)
        }

        binding.navProfil.setOnClickListener {
            goToTab(MainActivity.TAB_PROFIL)
        }
    }

    private fun goToTab(tabIndex: Int) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TARGET_TAB, tabIndex)
        }
        startActivity(intent)
        finish()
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

    private fun addToBasket(itemName: String) {
        basketCount++
        binding.tvBasketBadge.text = basketCount.toString()
        Toast.makeText(this, "$itemName ditambahkan ke keranjang", Toast.LENGTH_SHORT).show()
    }
}
