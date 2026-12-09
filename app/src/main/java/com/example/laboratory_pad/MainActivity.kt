package com.example.laboratory_pad

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.laboratory_pad.core.ui.applySystemBarsAndImeInsets
import com.example.laboratory_pad.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTab = -1
    private var userName: String? = null

    companion object {
        const val TAB_BERANDA = 0
        const val TAB_BARANG = 1
        const val TAB_KERANJANG = 2
        const val TAB_RIWAYAT = 3
        const val TAB_PROFIL = 4
        const val EXTRA_TARGET_TAB = "EXTRA_TARGET_TAB"
        const val EXTRA_USER_NAME = "EXTRA_USER_NAME"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.mainRoot.applySystemBarsAndImeInsets()

        userName = intent.getStringExtra(EXTRA_USER_NAME)
        val initialTab = intent.getIntExtra(EXTRA_TARGET_TAB, TAB_BERANDA)

        setupBottomNavigationListeners()
        switchTab(initialTab)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val targetTab = intent.getIntExtra(EXTRA_TARGET_TAB, currentTab)
        if (targetTab != currentTab) {
            switchTab(targetTab)
        }
    }

    /**
     * Mengatur listener pada menu navigasi bawah untuk berpindah antar tab utama.
     */
    private fun setupBottomNavigationListeners() {
        binding.bottomNavigation.navHome.setOnClickListener { switchTab(TAB_BERANDA) }
        binding.bottomNavigation.navBarang.setOnClickListener { switchTab(TAB_BARANG) }
        binding.bottomNavigation.navKeranjang.setOnClickListener { switchTab(TAB_KERANJANG) }
        binding.bottomNavigation.navRiwayat.setOnClickListener { switchTab(TAB_RIWAYAT) }
        binding.bottomNavigation.navProfil.setOnClickListener { switchTab(TAB_PROFIL) }
    }

    fun switchTab(tabIndex: Int) {
        if (tabIndex == currentTab) return

        val fragment: Fragment = when (tabIndex) {
            TAB_BERANDA -> BerandaFragment().apply {
                userName?.let { setUserName(it) }
            }
            TAB_BARANG -> BarangFragment()
            TAB_KERANJANG -> KeranjangFragment()
            TAB_RIWAYAT -> RiwayatFragment()
            TAB_PROFIL -> ProfilFragment()
            else -> BerandaFragment()
        }

        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.fade_in_fast, R.anim.fade_out_fast)
            .replace(R.id.fragment_container, fragment)
            .commit()

        currentTab = tabIndex
        updateBottomNavigationUI(tabIndex)
    }

    private fun updateBottomNavigationUI(activeTab: Int) {
        val activeColor = Color.parseColor("#2563EB")
        val inactiveColor = Color.parseColor("#94A3B8")

        val navItems = listOf(
            Triple(binding.bottomNavigation.ivNavHome, binding.bottomNavigation.tvNavHome, TAB_BERANDA),
            Triple(binding.bottomNavigation.ivNavBarang, binding.bottomNavigation.tvNavBarang, TAB_BARANG),
            Triple(binding.bottomNavigation.ivNavKeranjang, binding.bottomNavigation.tvNavKeranjang, TAB_KERANJANG),
            Triple(binding.bottomNavigation.ivNavRiwayat, binding.bottomNavigation.tvNavRiwayat, TAB_RIWAYAT),
            Triple(binding.bottomNavigation.ivNavProfil, binding.bottomNavigation.tvNavProfil, TAB_PROFIL)
        )

        navItems.forEach { (icon, text, tab) ->
            val isActive = tab == activeTab
            val color = if (isActive) activeColor else inactiveColor

            icon.imageTintList = ColorStateList.valueOf(color)
            text.setTextColor(color)
            text.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
        }

        binding.bottomNavigation.dotNavKeranjang.visibility =
            if (activeTab == TAB_KERANJANG) View.VISIBLE else View.GONE
    }
}
