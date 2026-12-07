package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.UserProfile
import com.example.laboratory_pad.databinding.FragmentProfilBinding
import kotlinx.coroutines.launch

class ProfilFragment : Fragment() {

    private var _binding: FragmentProfilBinding? = null
    private val binding get() = _binding!!
    private var isNotifikasiEnabled = true
    private var isPengingatEnabled = true
    private var isDarkMode = false
    private var ktmVerified = false
    private var currentProfile: UserProfile? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSettings.setOnClickListener {
            Toast.makeText(requireContext(), "Pengaturan sistem lab", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditAvatar.setOnClickListener {
            showEditProfileDialog()
        }

        binding.cardStatBarangAktif.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        binding.cardStatRiwayat.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_RIWAYAT)
        }

        binding.cardStatDenda.setOnClickListener {
            val denda = binding.tvStatDenda.text
            Toast.makeText(requireContext(), "Total denda tagihan: Rp $denda", Toast.LENGTH_SHORT).show()
        }

        binding.menuUbahSandi.setOnClickListener {
            showChangePasswordDialog()
        }

        binding.menuDataKtm.setOnClickListener {
            showEditProfileDialog()
        }

        binding.toggleNotifikasi.setOnClickListener {
            val next = !isNotifikasiEnabled
            updatePreference(notifikasiAktif = next) {
                isNotifikasiEnabled = next
                updateToggleState(binding.toggleNotifikasi, binding.knobNotifikasi, isNotifikasiEnabled)
                Toast.makeText(
                    requireContext(),
                    if (isNotifikasiEnabled) "Notifikasi aplikasi diaktifkan" else "Notifikasi aplikasi dinonaktifkan",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.togglePengingat.setOnClickListener {
            val next = !isPengingatEnabled
            updatePreference(pengingatAktif = next) {
                isPengingatEnabled = next
                updateToggleState(binding.togglePengingat, binding.knobPengingat, isPengingatEnabled)
                Toast.makeText(
                    requireContext(),
                    if (isPengingatEnabled) "Pengingat jatuh tempo aktif" else "Pengingat jatuh tempo nonaktif",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.menuModeTema.setOnClickListener {
            val nextDark = !isDarkMode
            val tema = if (nextDark) "gelap" else "terang"
            updatePreference(tema = tema) {
                isDarkMode = nextDark
                binding.tvTemaStatus.text = if (isDarkMode) "Gelap (Aktif)" else "Terang (Aktif)"
                Toast.makeText(requireContext(), "Tema diubah ke mode ${if (isDarkMode) "Gelap" else "Terang"}", Toast.LENGTH_SHORT).show()
            }
        }

        binding.menuPusatBantuan.setOnClickListener {
            Toast.makeText(requireContext(), "Membuka kontak WhatsApp Laboran", Toast.LENGTH_SHORT).show()
        }

        binding.menuSopLab.setOnClickListener {
            Toast.makeText(requireContext(), "Dokumen SOP & Tata Tertib Laboratorium", Toast.LENGTH_SHORT).show()
        }

        binding.menuKebijakanPrivasi.setOnClickListener {
            Toast.makeText(requireContext(), "Kebijakan Privasi SIMLAB", Toast.LENGTH_SHORT).show()
        }

        binding.btnKeluarAkun.setOnClickListener {
            performLogout()
        }
    }

    override fun onResume() {
        super.onResume()
        loadProfile()
    }

    private fun loadProfile() {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.getMe()) {
                is Resource.Success -> {
                    val me = res.data
                    val user = me.user
                    currentProfile = user
                    bindProfile(user)

                    binding.tvStatBarangAktif.text = me.statistik.barangAktif.toString()
                    binding.tvStatRiwayat.text = me.statistik.totalRiwayat.toString()
                    binding.tvStatDenda.text = me.statistik.totalDenda.toString()

                    ktmVerified = user.ktmTerverifikasi
                    isNotifikasiEnabled = user.notifikasiAktif
                    isPengingatEnabled = user.pengingatAktif
                    isDarkMode = user.tema == "gelap"

                    updateToggleState(binding.toggleNotifikasi, binding.knobNotifikasi, isNotifikasiEnabled)
                    updateToggleState(binding.togglePengingat, binding.knobPengingat, isPengingatEnabled)
                    binding.tvTemaStatus.text = if (isDarkMode) "Gelap (Aktif)" else "Terang (Aktif)"
                }
                is Resource.Error -> {
                    context?.let {
                        Toast.makeText(it, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun bindProfile(user: UserProfile) {
        binding.tvProfileName.text = user.nama.ifBlank { "-" }
        val nisText = user.nis?.takeIf { it.isNotBlank() } ?: "-"
        binding.tvProfileNis.text = "NISN: $nisText"
        val kelasText = user.kelas?.takeIf { it.isNotBlank() } ?: user.institusi?.takeIf { it.isNotBlank() } ?: "Siswa"
        binding.tvProfileKelas.text = kelasText
        binding.tvProfileEmail.text = user.email.ifBlank { "-" }
        binding.tvProfileTelepon.text = user.telepon?.takeIf { it.isNotBlank() } ?: "-"
    }

    private fun showEditProfileDialog() {
        val ctx = context ?: return
        val user = currentProfile
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etNama = EditText(ctx).apply {
            hint = "Nama Lengkap"
            setText(user?.nama.orEmpty())
        }
        val etEmail = EditText(ctx).apply {
            hint = "Email"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(user?.email.orEmpty())
        }
        val etTelepon = EditText(ctx).apply {
            hint = "No. Telepon"
            inputType = InputType.TYPE_CLASS_PHONE
            setText(user?.telepon.orEmpty())
        }
        container.addView(etNama)
        container.addView(etEmail)
        container.addView(etTelepon)

        AlertDialog.Builder(ctx)
            .setTitle("Perbarui Data Siswa")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val nama = etNama.text.toString().trim()
                val email = etEmail.text.toString().trim()
                val telepon = etTelepon.text.toString().trim()
                if (nama.isEmpty() || email.isEmpty()) {
                    Toast.makeText(ctx, "Nama dan email wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val app = requireActivity().application as LaboratoryPadApp
                val repo = app.container.labApiRepository
                viewLifecycleOwner.lifecycleScope.launch {
                    when (val res = repo.updateProfile(nama = nama, email = email, telepon = telepon)) {
                        is Resource.Success -> {
                            currentProfile = res.data
                            app.userName = res.data.nama
                            if (_binding != null) {
                                bindProfile(res.data)
                            }
                            Toast.makeText(ctx, "Profil berhasil diperbarui", Toast.LENGTH_SHORT).show()
                        }
                        is Resource.Error -> {
                            Toast.makeText(ctx, res.message, Toast.LENGTH_LONG).show()
                        }
                        is Resource.Loading -> Unit
                    }
                }
            }
            .show()
    }

    private fun updatePreference(
        notifikasiAktif: Boolean? = null,
        pengingatAktif: Boolean? = null,
        tema: String? = null,
        onUpdated: () -> Unit
    ) {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.updateProfile(notifikasiAktif, pengingatAktif, tema)) {
                is Resource.Success -> onUpdated()
                is Resource.Error -> Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun showChangePasswordDialog() {
        val context = requireContext()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etCurrent = EditText(context).apply {
            hint = "Kata sandi saat ini"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etNew = EditText(context).apply {
            hint = "Kata sandi baru (min. 6 karakter)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etConfirm = EditText(context).apply {
            hint = "Konfirmasi kata sandi baru"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(etCurrent)
        layout.addView(etNew)
        layout.addView(etConfirm)

        AlertDialog.Builder(context)
            .setTitle("Ubah Kata Sandi")
            .setView(layout)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val current = etCurrent.text.toString()
                val next = etNew.text.toString()
                val confirm = etConfirm.text.toString()
                if (current.isBlank() || next.length < 6 || next != confirm) {
                    Toast.makeText(context, "Pastikan sandi baru minimal 6 karakter dan cocok", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
                viewLifecycleOwner.lifecycleScope.launch {
                    when (val res = repo.changePassword(current, next, confirm)) {
                        is Resource.Success -> Toast.makeText(context, res.data, Toast.LENGTH_SHORT).show()
                        is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                        is Resource.Loading -> Unit
                    }
                }
            }
            .show()
    }

    private fun performLogout() {
        val app = requireActivity().application as LaboratoryPadApp
        viewLifecycleOwner.lifecycleScope.launch {
            app.container.labApiRepository.logout()
            app.clearSession()
            val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            activity?.finish()
        }
    }

    private fun updateToggleState(track: FrameLayout, knob: View, isEnabled: Boolean) {
        track.setBackgroundResource(
            if (isEnabled) R.drawable.bg_toggle_track_on else R.drawable.bg_toggle_track_off
        )
        val params = knob.layoutParams as FrameLayout.LayoutParams
        params.gravity = if (isEnabled) (Gravity.CENTER_VERTICAL or Gravity.END) else (Gravity.CENTER_VERTICAL or Gravity.START)
        knob.layoutParams = params
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
