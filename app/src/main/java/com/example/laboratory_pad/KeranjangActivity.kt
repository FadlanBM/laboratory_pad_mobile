package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.laboratory_pad.databinding.ActivityKeranjangBinding

class KeranjangActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKeranjangBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityKeranjangBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.keranjangRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupActions()
    }

    /**
     * Mengatur aksi klik pada halaman keranjang, meliputi tombol katalog, kartu kategori,
     * badge jumlah item menuju form peminjaman, serta navigasi bawah.
     */
    private fun setupActions() {
        binding.btnKatalog.setOnClickListener {
            val intent = Intent(this, BarangActivity::class.java)
            startActivity(intent)
        }

        binding.cardKategoriMikroskop.setOnClickListener {
            val intent = Intent(this, DetailBarangActivity::class.java)
            startActivity(intent)
        }

        binding.cardKategoriMikropipet.setOnClickListener {
            val intent = Intent(this, BarangActivity::class.java)
            startActivity(intent)
        }

        binding.tvBadgeItemCount.setOnClickListener {
            startActivity(Intent(this, FormPeminjamanActivity::class.java))
        }

        binding.navHome.setOnClickListener { goToTab(MainActivity.TAB_BERANDA) }
        binding.navBarang.setOnClickListener { goToTab(MainActivity.TAB_BARANG) }
        binding.navKeranjang.setOnClickListener { }
        binding.navRiwayat.setOnClickListener { goToTab(MainActivity.TAB_RIWAYAT) }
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
