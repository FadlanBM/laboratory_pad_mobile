package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.laboratory_pad.databinding.ActivityProfilBinding

class ProfilActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfilBinding
    private var isNotifikasiEnabled = true
    private var isPengingatEnabled = true
    private var isDarkMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProfilBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.profilRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupActions()
    }

    /**
     * Mengatur seluruh aksi klik pada halaman profil, termasuk pengaturan, statistik peminjaman,
     * menu akun, toggle notifikasi/pengingat/tema, pusat bantuan, serta tombol keluar akun.
     */
    private fun setupActions() {
        binding.btnSettings.setOnClickListener {
            Toast.makeText(this, "Pengaturan sistem lab", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditAvatar.setOnClickListener {
            Toast.makeText(this, "Ganti foto profil", Toast.LENGTH_SHORT).show()
        }

        binding.cardStatBarangAktif.setOnClickListener {
            startActivity(Intent(this, DetailPeminjamanActivity::class.java))
        }

        binding.cardStatRiwayat.setOnClickListener {
            startActivity(Intent(this, RiwayatActivity::class.java))
        }

        binding.cardStatDenda.setOnClickListener {
            Toast.makeText(this, "Tidak ada denda aktif (Rp 0)", Toast.LENGTH_SHORT).show()
        }

        binding.menuUbahSandi.setOnClickListener {
            Toast.makeText(this, "Ubah Kata Sandi", Toast.LENGTH_SHORT).show()
        }

        binding.menuDataKtm.setOnClickListener {
            Toast.makeText(this, "KTM Digital Terverifikasi Aktif", Toast.LENGTH_SHORT).show()
        }

        binding.toggleNotifikasi.setOnClickListener {
            isNotifikasiEnabled = !isNotifikasiEnabled
            updateToggleState(binding.toggleNotifikasi, binding.knobNotifikasi, isNotifikasiEnabled)
            Toast.makeText(
                this,
                if (isNotifikasiEnabled) "Notifikasi aplikasi diaktifkan" else "Notifikasi aplikasi dinonaktifkan",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.togglePengingat.setOnClickListener {
            isPengingatEnabled = !isPengingatEnabled
            updateToggleState(binding.togglePengingat, binding.knobPengingat, isPengingatEnabled)
            Toast.makeText(
                this,
                if (isPengingatEnabled) "Pengingat jatuh tempo aktif" else "Pengingat jatuh tempo nonaktif",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.menuModeTema.setOnClickListener {
            isDarkMode = !isDarkMode
            binding.tvTemaStatus.text = if (isDarkMode) "Gelap (Aktif)" else "Terang (Aktif)"
            Toast.makeText(this, "Tema diubah ke mode ${if (isDarkMode) "Gelap" else "Terang"}", Toast.LENGTH_SHORT).show()
        }

        binding.menuPusatBantuan.setOnClickListener {
            Toast.makeText(this, "Membuka kontak WhatsApp Laboran", Toast.LENGTH_SHORT).show()
        }

        binding.menuSopLab.setOnClickListener {
            Toast.makeText(this, "Dokumen SOP & Tata Tertib Laboratorium", Toast.LENGTH_SHORT).show()
        }

        binding.menuKebijakanPrivasi.setOnClickListener {
            Toast.makeText(this, "Kebijakan Privasi SIMLAB", Toast.LENGTH_SHORT).show()
        }

        binding.btnKeluarAkun.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }

        setupBottomNavigation()
    }

    private fun updateToggleState(track: FrameLayout, knob: android.view.View, isEnabled: Boolean) {
        track.setBackgroundResource(
            if (isEnabled) R.drawable.bg_toggle_track_on else R.drawable.bg_toggle_track_off
        )
        val params = knob.layoutParams as FrameLayout.LayoutParams
        params.gravity = if (isEnabled) (Gravity.CENTER_VERTICAL or Gravity.END) else (Gravity.CENTER_VERTICAL or Gravity.START)
        knob.layoutParams = params
    }

    /**
     * Mengatur listener navigasi bawah untuk berpindah antar tab utama aplikasi.
     */
    private fun setupBottomNavigation() {
        binding.navHome.setOnClickListener { goToTab(MainActivity.TAB_BERANDA) }
        binding.navBarang.setOnClickListener { goToTab(MainActivity.TAB_BARANG) }
        binding.navKeranjang.setOnClickListener { goToTab(MainActivity.TAB_KERANJANG) }
        binding.navRiwayat.setOnClickListener { goToTab(MainActivity.TAB_RIWAYAT) }
        binding.navProfil.setOnClickListener { }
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
