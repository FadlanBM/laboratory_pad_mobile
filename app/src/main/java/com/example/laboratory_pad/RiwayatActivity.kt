package com.example.laboratory_pad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.laboratory_pad.databinding.ActivityRiwayatBinding

class RiwayatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRiwayatBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityRiwayatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.riwayatRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupViews()
        setupBottomNavigation()
    }

    /**
     * Mengatur filter chip status riwayat (Semua, Aktif, Menunggu, Selesai) serta aksi klik pada kartu riwayat.
     */
    private fun setupViews() {
        val chips = listOf(
            binding.chipSemua,
            binding.chipAktif,
            binding.chipMenunggu,
            binding.chipSelesai
        )

        binding.chipSemua.setOnClickListener {
            selectChip(binding.chipSemua, chips)
            binding.cardHistory1.visibility = View.VISIBLE
            binding.cardHistory2.visibility = View.VISIBLE
            binding.cardHistory3.visibility = View.VISIBLE
            binding.cardHistory4.visibility = View.VISIBLE
        }

        binding.chipAktif.setOnClickListener {
            selectChip(binding.chipAktif, chips)
            binding.cardHistory1.visibility = View.VISIBLE
            binding.cardHistory2.visibility = View.GONE
            binding.cardHistory3.visibility = View.GONE
            binding.cardHistory4.visibility = View.GONE
        }

        binding.chipMenunggu.setOnClickListener {
            selectChip(binding.chipMenunggu, chips)
            binding.cardHistory1.visibility = View.GONE
            binding.cardHistory2.visibility = View.VISIBLE
            binding.cardHistory3.visibility = View.GONE
            binding.cardHistory4.visibility = View.GONE
        }

        binding.chipSelesai.setOnClickListener {
            selectChip(binding.chipSelesai, chips)
            binding.cardHistory1.visibility = View.GONE
            binding.cardHistory2.visibility = View.GONE
            binding.cardHistory3.visibility = View.VISIBLE
            binding.cardHistory4.visibility = View.VISIBLE
        }

        binding.cardHistory1.setOnClickListener {
            startActivity(Intent(this, DetailPeminjamanActivity::class.java))
        }

        binding.cardHistory2.setOnClickListener {
            startActivity(Intent(this, DetailPeminjamanActivity::class.java))
        }

        binding.cardHistory3.setOnClickListener {
            startActivity(Intent(this, DetailPeminjamanActivity::class.java))
        }

        binding.cardHistory4.setOnClickListener {
            startActivity(Intent(this, DetailPeminjamanActivity::class.java))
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

    /**
     * Mengatur listener navigasi bawah untuk berpindah antar tab utama aplikasi.
     */
    private fun setupBottomNavigation() {
        binding.navHome.setOnClickListener { goToTab(MainActivity.TAB_BERANDA) }
        binding.navBarang.setOnClickListener { goToTab(MainActivity.TAB_BARANG) }
        binding.navKeranjang.setOnClickListener { goToTab(MainActivity.TAB_KERANJANG) }
        binding.navRiwayat.setOnClickListener { }
        binding.navProfil.setOnClickListener { goToTab(MainActivity.TAB_PROFIL) }
    }

    private fun goToTab(tabIndex: Int) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TARGET_TAB, tabIndex)
        }
        startActivity(intent)
        finish()
    }
}
