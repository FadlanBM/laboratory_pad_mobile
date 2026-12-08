package com.example.laboratory_pad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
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
            pickProfilePhoto()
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
        binding.tvProfileTelepon.text = user.telepon?.takeIf { it.isNotBlank() } ?: "Belum diisi"
        binding.tvProfileGender.text = when (user.jenisKelamin?.lowercase()) {
            "l", "laki-laki", "pria", "male" -> "Laki-laki"
            "p", "perempuan", "wanita", "female" -> "Perempuan"
            else -> "Belum diisi"
        }
        binding.tvProfileStatus.text = when (user.status.lowercase()) {
            "aktif", "active" -> "Aktif"
            "nonaktif", "inactive" -> "Nonaktif"
            "pending" -> "Menunggu verifikasi"
            else -> user.status.ifBlank { "-" }
        }
        loadAvatar(user.fotoUrl)
    }

    private val photoPicker = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) uploadProfilePhoto(uri)
    }

    private fun pickProfilePhoto() {
        photoPicker.launch("image/*")
    }

    private fun uploadProfilePhoto(uri: android.net.Uri) {
        val ctx = context ?: return
        val resolver = ctx.contentResolver
        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()

        if (bytes == null) {
            Toast.makeText(ctx, "Gagal membaca gambar", Toast.LENGTH_SHORT).show()
            return
        }
        if (bytes.size > 2 * 1024 * 1024) {
            Toast.makeText(ctx, "Ukuran gambar maksimal 2 MB", Toast.LENGTH_SHORT).show()
            return
        }

        val mimeType = resolver.getType(uri) ?: "image/*"
        val fileName = "avatar." + (mimeType.substringAfterLast('/', "jpg"))
        Toast.makeText(ctx, "Mengunggah foto profil...", Toast.LENGTH_SHORT).show()

        val app = requireActivity().application as LaboratoryPadApp
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = app.container.labApiRepository.uploadProfilePhoto(bytes, fileName, mimeType)) {
                is Resource.Success -> {
                    currentProfile = res.data
                    saveAvatarLocally(bytes)
                    if (_binding != null) bindProfile(res.data)
                    Toast.makeText(ctx, "Foto profil berhasil diperbarui", Toast.LENGTH_SHORT).show()
                }
                is Resource.Error -> Toast.makeText(ctx, res.message, Toast.LENGTH_LONG).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun avatarCacheFile(): java.io.File =
        java.io.File(requireContext().filesDir, "avatar_cache.jpg")

    private fun saveAvatarLocally(bytes: ByteArray) {
        runCatching { avatarCacheFile().writeBytes(bytes) }
    }

    private fun readCachedAvatar(): android.graphics.Bitmap? =
        runCatching {
            val file = avatarCacheFile()
            if (!file.exists()) null
            else android.graphics.BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()

    private fun loadAvatar(url: String?) {
        if (_binding == null) return
        val target = binding.ivAvatar
        val sizePx = (68 * resources.displayMetrics.density).toInt()
        val fallbackName = currentProfile?.nama.orEmpty()

        if (url.isNullOrBlank()) {
            target.setImageDrawable(buildInitialAvatar(fallbackName, sizePx))
            return
        }

        val cached = readCachedAvatar()
        if (cached != null) {
            val roundedCache = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(resources, cached)
            roundedCache.cornerRadius = sizePx * 0.28f
            target.setImageDrawable(roundedCache)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 15_000
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        connection.disconnect()
                        return@runCatching null
                    }
                    val decoded = android.graphics.BitmapFactory.decodeStream(
                        connection.inputStream, null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                    )
                    connection.disconnect()
                    decoded
                }.getOrNull()
            }
            if (_binding == null) return@launch
            if (bitmap == null) {
                if (readCachedAvatar() == null) {
                    target.setImageDrawable(buildInitialAvatar(fallbackName, sizePx))
                }
                return@launch
            }
            saveAvatarLocally(
                java.io.ByteArrayOutputStream().also { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }.toByteArray()
            )
            val rounded = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(resources, bitmap)
            rounded.cornerRadius = sizePx * 0.28f
            target.setImageDrawable(rounded)
        }
    }

    private fun buildInitialAvatar(name: String, sizePx: Int): android.graphics.drawable.Drawable {
        val initials = name.split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "?" }

        val bitmap = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.parseColor("#DBEAFE")
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
        paint.color = Color.parseColor("#2563EB")
        paint.textSize = sizePx * 0.38f
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        val metrics = paint.fontMetrics
        canvas.drawText(initials, sizePx / 2f, sizePx / 2f - (metrics.ascent + metrics.descent) / 2f, paint)

        return android.graphics.drawable.BitmapDrawable(resources, bitmap)
    }

    private fun showEditProfileDialog() {
        val ctx = requireContext()
        val user = currentProfile
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val view = layoutInflater.inflate(R.layout.dialog_edit_student_data, null)
        sheet.setContentView(view)

        val etName = view.findViewById<EditText>(R.id.et_profile_name)
        val etEmail = view.findViewById<EditText>(R.id.et_profile_email)
        val etPhone = view.findViewById<EditText>(R.id.et_profile_phone)
        val tvError = view.findViewById<TextView>(R.id.tv_error)
        val tvNisn = view.findViewById<TextView>(R.id.tv_nisn_value)
        val btnSubmit = view.findViewById<View>(R.id.btn_submit)
        val tvSubmit = view.findViewById<TextView>(R.id.tv_submit)
        val progress = view.findViewById<View>(R.id.progress_submit)

        tvNisn.text = user?.nis?.takeIf { it.isNotBlank() } ?: "-"
        etName.setText(user?.nama.orEmpty())
        etEmail.setText(user?.email.orEmpty())
        etPhone.setText(user?.telepon?.takeIf { it.isNotBlank() && it != "-" }.orEmpty())

        fun showError(message: String?) {
            tvError.text = message.orEmpty()
            tvError.visibility = if (message.isNullOrBlank()) View.GONE else View.VISIBLE
        }

        view.findViewById<View>(R.id.btn_cancel).setOnClickListener { sheet.dismiss() }

        btnSubmit.setOnClickListener {
            val nama = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val telepon = etPhone.text.toString().trim()
            val error = when {
                nama.isEmpty() -> "Nama lengkap wajib diisi"
                nama.length < 3 -> "Nama minimal 3 karakter"
                email.isEmpty() -> "Email wajib diisi"
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> "Format email tidak valid"
                telepon.isNotEmpty() && !telepon.matches(Regex("^[0-9+\\-\\s]{8,20}$")) -> "Nomor telepon tidak valid"
                else -> null
            }
            showError(error)
            if (error != null) return@setOnClickListener

            btnSubmit.isEnabled = false
            tvSubmit.visibility = View.INVISIBLE
            progress.visibility = View.VISIBLE

            val app = requireActivity().application as LaboratoryPadApp
            val repo = app.container.labApiRepository
            viewLifecycleOwner.lifecycleScope.launch {
                when (val res = repo.updateProfile(nama = nama, email = email, telepon = telepon.takeIf { it.isNotEmpty() })) {
                    is Resource.Success -> {
                        currentProfile = res.data
                        app.userName = res.data.nama
                        if (_binding != null) bindProfile(res.data)
                        sheet.dismiss()
                        Toast.makeText(ctx, "Profil berhasil diperbarui", Toast.LENGTH_SHORT).show()
                    }
                    is Resource.Error -> {
                        showError(res.message)
                        btnSubmit.isEnabled = true
                        tvSubmit.visibility = View.VISIBLE
                        progress.visibility = View.GONE
                    }
                    is Resource.Loading -> Unit
                }
            }
        }

        sheet.show()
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
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(context)
        val view = layoutInflater.inflate(R.layout.dialog_change_password, null)
        sheet.setContentView(view)
        sheet.behavior.isDraggable = true

        val etCurrent = view.findViewById<EditText>(R.id.et_current_password)
        val etNew = view.findViewById<EditText>(R.id.et_new_password)
        val etConfirm = view.findViewById<EditText>(R.id.et_confirm_password)
        val tvError = view.findViewById<TextView>(R.id.tv_error)
        val tvStrength = view.findViewById<TextView>(R.id.tv_strength_label)
        val btnSubmit = view.findViewById<View>(R.id.btn_submit)
        val tvSubmit = view.findViewById<TextView>(R.id.tv_submit)
        val progress = view.findViewById<View>(R.id.progress_submit)
        val strengthBars = listOf(
            view.findViewById<View>(R.id.bar_strength_1),
            view.findViewById<View>(R.id.bar_strength_2),
            view.findViewById<View>(R.id.bar_strength_3)
        )

        fun field(index: Int) = when (index) {
            0 -> etCurrent
            1 -> etNew
            else -> etConfirm
        }

        listOf(
            R.id.btn_toggle_current to 0,
            R.id.btn_toggle_new to 1,
            R.id.btn_toggle_confirm to 2
        ).forEach { (buttonId, index) ->
            view.findViewById<View>(buttonId).setOnClickListener { button ->
                val et = field(index)
                val toVisible = et.transformationMethod is android.text.method.PasswordTransformationMethod
                if (toVisible) {
                    et.transformationMethod = null
                    et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                } else {
                    et.transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
                    et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                et.setTypeface(et.typeface)
                et.setSelection(et.text.length)
                val icon = button as android.widget.ImageView
                icon.setImageResource(if (toVisible) R.drawable.ic_eye_off else R.drawable.ic_eye_blue)
                icon.contentDescription = if (toVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
            }
        }

        fun showError(message: String?) {
            tvError.text = message.orEmpty()
            tvError.visibility = if (message.isNullOrBlank()) View.GONE else View.VISIBLE
        }

        etNew.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val password = s?.toString().orEmpty()
                val score = when {
                    password.length < 6 -> 0
                    password.length >= 10 && password.any { !it.isLetterOrDigit() } -> 3
                    password.length >= 8 -> 3
                    password.length >= 6 && password.any { it.isDigit() } -> 2
                    else -> 1
                }
                val colors = listOf("#DC2626", "#D97706", "#2563EB", "#059669")
                strengthBars.forEachIndexed { index, bar ->
                    bar.setBackgroundColor(
                        if (index < score) Color.parseColor(colors[score]) else Color.parseColor("#E2E8F0")
                    )
                }
                tvStrength.text = when (score) {
                    0 -> "Minimal 6 karakter"
                    1 -> "Lemah — tambahkan angka atau simbol"
                    2 -> "Cukup kuat"
                    else -> "Kuat"
                }
                tvStrength.setTextColor(Color.parseColor(colors[score]))
            }
        })

        view.findViewById<View>(R.id.btn_cancel).setOnClickListener { sheet.dismiss() }

        btnSubmit.setOnClickListener {
            val current = etCurrent.text.toString()
            val next = etNew.text.toString()
            val confirm = etConfirm.text.toString()
            showError(
                when {
                    current.isBlank() -> "Kata sandi saat ini wajib diisi"
                    next.length < 6 -> "Kata sandi baru minimal 6 karakter"
                    next == current -> "Kata sandi baru harus berbeda dari yang lama"
                    next != confirm -> "Konfirmasi kata sandi tidak cocok"
                    else -> null
                }
            )
            if (tvError.visibility == View.VISIBLE) return@setOnClickListener

            btnSubmit.isEnabled = false
            tvSubmit.visibility = View.INVISIBLE
            progress.visibility = View.VISIBLE

            val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
            viewLifecycleOwner.lifecycleScope.launch {
                when (val res = repo.changePassword(current, next, confirm)) {
                    is Resource.Success -> {
                        sheet.dismiss()
                        Toast.makeText(context, res.data, Toast.LENGTH_SHORT).show()
                    }
                    is Resource.Error -> {
                        showError(res.message)
                        btnSubmit.isEnabled = true
                        tvSubmit.visibility = View.VISIBLE
                        progress.visibility = View.GONE
                    }
                    is Resource.Loading -> Unit
                }
            }
        }

        sheet.show()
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
