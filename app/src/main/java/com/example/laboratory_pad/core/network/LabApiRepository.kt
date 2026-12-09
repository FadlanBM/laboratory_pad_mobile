package com.example.laboratory_pad.core.network

import android.util.Log
import com.example.laboratory_pad.core.common.DispatcherProvider
import com.example.laboratory_pad.core.common.Resource
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Repository utama yang mengelola seluruh komunikasi data ke API laboratorium serta fallback keranjang lokal.
 */
class LabApiRepository(
    private val apiClient: ApiClient,
    private val dispatchers: DispatcherProvider,
    private val localCartStore: LocalCartStore? = null,
    private val userNameProvider: () -> String? = { null }
) {

    private companion object {
        const val TAG = "LabApiRepository"
    }

    /**
     * Melakukan autentikasi pengguna menggunakan NISN dan kata sandi, lalu mengembalikan profil serta token akses.
     */
    suspend fun login(nisn: String, password: String): Resource<Pair<UserProfile, String>> =
        withContext(dispatchers.io) {
            Log.d(TAG, "login() started for nisn=$nisn")
            val body = JSONObject()
                .put("nisn", nisn)
                .put("password", password)
            when (val res = apiClient.post("login", body)) {
                is Resource.Success -> {
                    val payload = res.data.optJSONObject("data") ?: res.data
                    val userJson = payload.optJSONObject("user")
                    if (userJson == null) {
                        Log.e(TAG, "login() missing 'user' object in response: $payload")
                        return@withContext Resource.Error("Data pengguna tidak ditemukan")
                    }
                    val user = ApiJsonParser.parseUserProfile(userJson)
                    val token = payload.optString("token").ifBlank { payload.optString("access_token") }
                    Log.d(TAG, "login() parsed user id=${user.id}, role=${user.role}, status=${user.status}, hasToken=${token.isNotBlank()}")
                    when {
                        user.status != "aktif" -> {
                            Log.w(TAG, "login() rejected: status=${user.status}")
                            Resource.Error("Akun belum aktif")
                        }
                        token.isBlank() -> {
                            Log.e(TAG, "login() failed: empty token")
                            Resource.Error("Token login tidak valid")
                        }
                        else -> {
                            Log.i(TAG, "login() success for user=${user.nama}")
                            Resource.Success(user to token)
                        }
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "login() failed: ${res.message}", res.cause)
                    res
                }
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Mengakhiri sesi pengguna pada server (logout).
     */
    suspend fun logout(): Resource<Unit> = withContext(dispatchers.io) {
        when (val res = apiClient.post("logout")) {
            is Resource.Success -> Resource.Success(Unit)
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil profil pengguna yang sedang login beserta statistik peminjaman dari dashboard.
     */
    suspend fun getMe(): Resource<MeResponse> = withContext(dispatchers.io) {
        val userRes = when (val primary = apiClient.get("user")) {
            is Resource.Success -> primary
            else -> apiClient.get("profile")
        }
        when (userRes) {
            is Resource.Success -> {
                val root = userRes.data
                val userObj = root.optJSONObject("user")
                    ?: root.optJSONObject("data")?.optJSONObject("user")
                    ?: root.optJSONObject("data")
                    ?: root.takeIf { it.has("id") || it.has("nama") || it.has("email") }
                    ?: return@withContext Resource.Error("Data pengguna kosong")
                val dashObj = when (val dashRes = apiClient.get("dashboard")) {
                    is Resource.Success -> extractDashboardStats(dashRes.data)
                    else -> JSONObject()
                }
                Resource.Success(
                    MeResponse(
                        user = ApiJsonParser.parseUserProfile(userObj),
                        statistik = ProfileStats(
                            barangAktif = dashObj.optInt("peminjaman_aktif", 0),
                            totalRiwayat = dashObj.optInt("riwayat_selesai", dashObj.optInt("total_peminjaman", 0)),
                            totalDenda = dashObj.optInt("total_denda", 0)
                        )
                    )
                )
            }
            is Resource.Error -> userRes
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Memperbarui preferensi atau data profil pengguna pada server.
     */
    suspend fun updateProfile(
        notifikasiAktif: Boolean? = null,
        pengingatAktif: Boolean? = null,
        tema: String? = null,
        nama: String? = null,
        email: String? = null,
        telepon: String? = null
    ): Resource<UserProfile> = withContext(dispatchers.io) {
        val body = JSONObject().apply {
            notifikasiAktif?.let { put("notifikasi_aktif", it) }
            pengingatAktif?.let { put("pengingat_aktif", it) }
            tema?.let { put("tema", it) }
            nama?.let { put("nama", it) }
            email?.let { put("email", it) }
            telepon?.let {
                put("telepon", it)
                put("no_telp", it)
            }
        }
        when (val res = apiClient.put("profile", body)) {
            is Resource.Success -> {
                val root = res.data
                val userObj = root.optJSONObject("user")
                    ?: root.optJSONObject("data")?.optJSONObject("user")
                    ?: root.optJSONObject("data")
                    ?: root.takeIf { it.has("id") || it.has("nama") || it.has("email") }
                    ?: return@withContext Resource.Error("Respons profil tidak valid")
                Resource.Success(ApiJsonParser.parseUserProfile(userObj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengunggah foto profil baru ke server menggunakan multipart upload.
     */
    suspend fun uploadProfilePhoto(bytes: ByteArray, fileName: String, mimeType: String): Resource<UserProfile> =
        withContext(dispatchers.io) {
            when (val res = apiClient.postMultipart("profile/foto", "foto", fileName, mimeType, bytes)) {
                is Resource.Success -> {
                    val userObj = res.data.optJSONObject("user")
                    userObj?.let { Resource.Success(ApiJsonParser.parseUserProfile(it)) }
                        ?: Resource.Error("Respons foto profil tidak valid")
                }
                is Resource.Error -> res
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Mengubah kata sandi akun pengguna yang sedang login.
     */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Resource<String> = withContext(dispatchers.io) {
        val body = JSONObject()
            .put("current_password", currentPassword)
            .put("password", newPassword)
            .put("password_confirmation", confirmPassword)
        when (val res = apiClient.post("profile/password", body)) {
            is Resource.Success -> Resource.Success(res.data.optString("message", "Kata sandi berhasil diubah."))
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil ringkasan statistik beranda dan daftar peminjaman aktif pengguna.
     */
    suspend fun getBeranda(): Resource<BerandaData> = withContext(dispatchers.io) {
        when (val res = apiClient.get("dashboard")) {
            is Resource.Success -> {
                val root = res.data
                val statsObj = extractDashboardStats(root)
                val loansRes = apiClient.get("peminjaman")
                val allLoans = if (loansRes is Resource.Success) {
                    ApiJsonParser.parseLoanList(loansRes.data.optJSONArray("data"))
                } else {
                    ApiJsonParser.parseLoanList(root.optJSONArray("peminjaman_terbaru"))
                }
                val activeLoans = allLoans.filter {
                    it.status.lowercase() in setOf("approved", "dipinjam", "menunggu_pengembalian", "aktif", "disetujui")
                }
                val userFromDash = root.optJSONObject("user")?.let { ApiJsonParser.parseUserProfile(it) }
                val resolvedName = userFromDash?.nama?.takeIf { it.isNotBlank() }
                    ?: userNameProvider()?.takeIf { it.isNotBlank() }
                    ?: run {
                        when (val userRes = apiClient.get("user")) {
                            is Resource.Success -> ApiJsonParser.parseUserProfile(
                                userRes.data.optJSONObject("user") ?: userRes.data
                            ).nama
                            else -> "Pengguna"
                        }
                    }
                Resource.Success(
                    BerandaData(
                        userNama = resolvedName,
                        stats = BerandaStats(
                            sedangDipinjam = statsObj.optInt("peminjaman_aktif", 0),
                            menungguApproval = statsObj.optInt("menunggu_persetujuan", 0),
                            pengembalian = statsObj.optInt("peminjaman_terlambat", 0),
                            selesai = statsObj.optInt("riwayat_selesai", 0),
                            totalAlat = statsObj.optInt("total_alat", 0),
                            totalStokTersedia = statsObj.optInt("total_stok_tersedia", 0),
                            totalSiswa = statsObj.optInt("total_siswa", 0),
                            keranjangCount = statsObj.optInt("keranjang_count", 0),
                            notifikasiBelumDibaca = statsObj.optInt("notifikasi_belum_dibaca", 0)
                        ),
                        peminjamanAktif = activeLoans
                    )
                )
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar barang laboratorium tanpa paginasi berdasarkan filter opsional.
     */
    suspend fun getLabItems(
        kategori: String? = null,
        search: String? = null
    ): Resource<List<LabItemDto>> = withContext(dispatchers.io) {
        val params = buildList {
            if (!kategori.isNullOrBlank() && kategori != "Semua") {
                add("kategori=${encode(kategori)}")
            }
            if (!search.isNullOrBlank()) {
                add("search=${encode(search)}")
            }
        }
        val query = if (params.isEmpty()) "" else "?" + params.joinToString("&")
        when (val res = apiClient.get("barang$query")) {
            is Resource.Success -> {
                val arr = res.data.optJSONArray("data")
                Resource.Success(ApiJsonParser.parseLabItemList(arr))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar barang laboratorium secara berhalaman (paginated) beserta metadata paginasi.
     */
    suspend fun getLabItemsPage(
        page: Int = 1,
        perPage: Int = 15,
        kategoriId: Long? = null,
        search: String? = null
    ): Resource<PaginatedResult<LabItemDto>> = withContext(dispatchers.io) {
        val params = buildList {
            add("page=$page")
            add("per_page=$perPage")
            if (kategoriId != null && kategoriId > 0) {
                add("kategori_id=$kategoriId")
            }
            if (!search.isNullOrBlank()) {
                add("search=${encode(search)}")
            }
        }
        val query = "?" + params.joinToString("&")
        when (val res = apiClient.get("barang$query")) {
            is Resource.Success -> {
                val arr = res.data.optJSONArray("data")
                val items = ApiJsonParser.parseLabItemList(arr)
                val meta = ApiJsonParser.parsePaginationMeta(res.data.optJSONObject("meta"))
                Resource.Success(PaginatedResult(items = items, meta = meta))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar opsi kategori barang laboratorium dari server.
     */
    suspend fun getKategoriList(): Resource<List<MasterOptionDto>> = withContext(dispatchers.io) {
        when (val res = apiClient.get("kategori-barang")) {
            is Resource.Success -> {
                val arr = res.data.optJSONArray("data")
                val list = if (arr != null) {
                    List(arr.length()) { index ->
                        val obj = arr.getJSONObject(index)
                        MasterOptionDto(
                            id = obj.optLong("id"),
                            nama = obj.optString("nama_kategori")
                                .ifBlank { obj.optString("nama") }
                                .ifBlank { obj.optString("name") }
                        )
                    }.filter { it.id > 0 && it.nama.isNotBlank() }
                } else {
                    emptyList()
                }
                Resource.Success(list)
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil detail lengkap satu barang laboratorium berdasarkan [id].
     */
    suspend fun getLabItem(id: Long): Resource<LabItemDto> = withContext(dispatchers.io) {
        val res = when (val qrRes = apiClient.get("barang/qr?code=$id")) {
            is Resource.Success -> qrRes
            else -> apiClient.get("barang/$id")
        }
        when (res) {
            is Resource.Success -> {
                val obj = res.data.optJSONObject("data")
                    ?: return@withContext Resource.Error("Detail alat tidak ditemukan")
                Resource.Success(ApiJsonParser.parseLabItem(obj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mencari barang laboratorium berdasarkan kode alat atau barcode.
     */
    suspend fun findLabItemByCode(code: String): Resource<LabItemDto> = withContext(dispatchers.io) {
        val cleanCode = code.trim()
        if (cleanCode.isBlank()) {
            return@withContext Resource.Error("Kode QR / barcode tidak valid")
        }

        val qrBody = JSONObject().put("code", cleanCode)
        when (val byQr = apiClient.post("barang/qr", qrBody)) {
            is Resource.Success -> {
                val obj = byQr.data.optJSONObject("data")
                if (obj != null) {
                    return@withContext Resource.Success(ApiJsonParser.parseLabItem(obj))
                }
            }
            is Resource.Error -> Unit
            is Resource.Loading -> Unit
        }

        when (val byBarcode = apiClient.get("barang?barcode=${encode(cleanCode)}")) {
            is Resource.Success -> {
                val list = ApiJsonParser.parseLabItemList(byBarcode.data.optJSONArray("data"))
                list.firstOrNull()?.let { return@withContext Resource.Success(it) }
            }
            is Resource.Error -> return@withContext byBarcode
            is Resource.Loading -> Unit
        }

        when (val bySearch = apiClient.get("barang?search=${encode(cleanCode)}")) {
            is Resource.Success -> {
                val list = ApiJsonParser.parseLabItemList(bySearch.data.optJSONArray("data"))
                val exact = list.firstOrNull {
                    it.barcode.equals(cleanCode, ignoreCase = true) ||
                        it.kodeAlat.equals(cleanCode, ignoreCase = true)
                } ?: list.firstOrNull()
                exact?.let { return@withContext Resource.Success(it) }
            }
            is Resource.Error -> return@withContext bySearch
            is Resource.Loading -> Unit
        }

        Resource.Error("Barang dengan kode \"$cleanCode\" tidak ditemukan")
    }

    /**
     * Mengubah status bookmark/favorit pada barang laboratorium tertentu.
     */
    suspend fun toggleBookmark(id: Long): Resource<Pair<Boolean, String>> = withContext(dispatchers.io) {
        when (val res = apiClient.post("barang/$id/bookmark")) {
            is Resource.Success -> {
                val bookmarked = res.data.optJSONObject("data")?.optBoolean("bookmarked", false) ?: false
                val msg = res.data.optString("message", "Bookmark diperbarui")
                Resource.Success(bookmarked to msg)
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mendaftarkan pengguna ke daftar tunggu (waitlist) untuk barang yang stoknya sedang habis.
     */
    suspend fun joinWaitlist(id: Long): Resource<String> = withContext(dispatchers.io) {
        when (val res = apiClient.post("barang/$id/antre")) {
            is Resource.Success -> Resource.Success(res.data.optString("message", "Masuk antrean"))
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil isi keranjang peminjaman dari penyimpanan lokal atau endpoint keranjang server.
     */
    suspend fun getCart(): Resource<CartData> = withContext(dispatchers.io) {
        when (val res = apiClient.get("keranjang")) {
            is Resource.Success -> {
                val data = res.data.optJSONObject("data")
                    ?: return@withContext Resource.Error("Data keranjang kosong")
                Resource.Success(ApiJsonParser.parseCartData(data))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Menambahkan barang beserta jumlahnya ke keranjang peminjaman.
     */
    suspend fun addToCart(
        labItemId: Long,
        jumlah: Int = 1,
        @Suppress("UNUSED_PARAMETER") item: LabItemDto? = null
    ): Resource<String> = withContext(dispatchers.io) {
        val body = JSONObject()
            .put("barang_id", labItemId)
            .put("jumlah", jumlah)
        when (val res = apiClient.post("keranjang", body)) {
            is Resource.Success -> Resource.Success(res.data.optString("message", "Ditambahkan ke keranjang"))
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Memperbarui jumlah item tertentu di dalam keranjang peminjaman.
     */
    suspend fun updateCartItem(cartItemId: Long, jumlah: Int): Resource<CartItemDto> = withContext(dispatchers.io) {
        val body = JSONObject().put("jumlah", jumlah)
        when (val res = apiClient.put("keranjang/$cartItemId", body)) {
            is Resource.Success -> {
                val obj = res.data.optJSONObject("data") ?: res.data
                Resource.Success(ApiJsonParser.parseCartItem(obj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Menghapus satu item dari keranjang peminjaman.
     */
    suspend fun removeCartItem(cartItemId: Long): Resource<Unit> = withContext(dispatchers.io) {
        when (val res = apiClient.delete("keranjang/$cartItemId")) {
            is Resource.Success -> Resource.Success(Unit)
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengosongkan seluruh item di dalam keranjang peminjaman.
     */
    suspend fun clearCart(): Resource<Unit> = withContext(dispatchers.io) {
        when (val res = apiClient.delete("keranjang")) {
            is Resource.Success -> Resource.Success(Unit)
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar opsi laboratorium dari server.
     */
    suspend fun getLaboratoriumList(): Resource<List<MasterOptionDto>> = withContext(dispatchers.io) {
        when (val res = apiClient.get("laboratorium")) {
            is Resource.Success -> {
                val arr = res.data.optJSONArray("data")
                val list = if (arr != null) {
                    val parsed = List(arr.length()) { index ->
                        val obj = arr.getJSONObject(index)
                        val statusTersedia = obj.optString("status_tersedia")
                        val isReady = statusTersedia.isBlank() ||
                            statusTersedia.equals("Tersedia", ignoreCase = true) ||
                            statusTersedia.equals("Sedang digunakan", ignoreCase = true)
                        isReady to MasterOptionDto(
                            id = obj.optLong("id"),
                            nama = obj.optString("nama_lab").ifBlank { obj.optString("nama") }
                        )
                    }
                    val readyOnly = parsed.filter { it.first && it.second.id > 0 }.map { it.second }
                    readyOnly.ifEmpty { parsed.filter { it.second.id > 0 }.map { it.second } }
                } else {
                    emptyList()
                }
                Resource.Success(list)
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar riwayat peminjaman berdasarkan filter status dan kata kunci pencarian.
     */
    suspend fun getLoans(status: String? = null, search: String? = null): Resource<List<LabLoanDto>> =
        withContext(dispatchers.io) {
            val params = buildList {
                if (!status.isNullOrBlank() && status != "semua") {
                    add("status=${encode(status)}")
                }
                if (!search.isNullOrBlank()) {
                    add("search=${encode(search)}")
                }
            }
            val query = if (params.isEmpty()) "" else "?" + params.joinToString("&")
            when (val res = apiClient.get("peminjaman$query")) {
                is Resource.Success -> {
                    val arr = res.data.optJSONArray("data")
                    Resource.Success(ApiJsonParser.parseLoanList(arr))
                }
                is Resource.Error -> res
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Mengambil detail lengkap satu transaksi peminjaman berdasarkan [id].
     */
    suspend fun getLoanDetail(id: Long): Resource<LabLoanDto> = withContext(dispatchers.io) {
        when (val res = apiClient.get("peminjaman/$id")) {
            is Resource.Success -> {
                val obj = res.data.optJSONObject("data")
                    ?: return@withContext Resource.Error("Detail peminjaman tidak ditemukan")
                Resource.Success(ApiJsonParser.parseLoan(obj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar opsi guru pengampu/pembimbing untuk form peminjaman.
     */
    suspend fun getGuruOptions(search: String? = null): Resource<List<GuruOptionDto>> = withContext(dispatchers.io) {
        val query = if (!search.isNullOrBlank()) "?search=${encode(search)}" else ""
        val res = when (val primary = apiClient.get("siswa/guru$query")) {
            is Resource.Success -> primary
            else -> apiClient.get("booking-lab/guru-options")
        }
        when (res) {
            is Resource.Success -> {
                val arr = res.data.optJSONArray("data")
                val list = if (arr != null) {
                    List(arr.length()) { index ->
                        val obj = arr.getJSONObject(index)
                        GuruOptionDto(
                            id = obj.optLong("id"),
                            nama = obj.optString("nama").ifBlank { obj.optString("name") },
                            nomorInduk = obj.optString("nomor_induk").takeIf { it.isNotBlank() && it != "null" },
                            kelas = obj.optString("kelas").takeIf { it.isNotBlank() && it != "null" }
                        )
                    }.filter { it.id > 0 && it.nama.isNotBlank() }
                } else {
                    emptyList()
                }
                Resource.Success(list)
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengirimkan pengajuan peminjaman baru ke server menggunakan item yang ada di keranjang.
     */
    suspend fun createLoan(
        mataKuliah: String,
        tanggalPinjam: String,
        tanggalKembali: String,
        tujuan: String,
        penanggungJawab: String,
        studentId: Long? = null,
        laboratoriumId: Long? = null,
        guruPembimbingId: Long? = null,
        kelas: String? = null
    ): Resource<LabLoanDto> = withContext(dispatchers.io) {
        val cart = when (val cartRes = getCart()) {
            is Resource.Success -> cartRes.data
            is Resource.Error -> return@withContext cartRes
            is Resource.Loading -> return@withContext Resource.Error("Gagal memuat keranjang")
        }
        if (cart.items.isEmpty()) {
            return@withContext Resource.Error("Keranjang kosong. Tambahkan barang terlebih dahulu.")
        }

        val resolvedLabId = laboratoriumId?.takeIf { it > 0 }
            ?: cart.items.firstOrNull()?.labItem?.laboratoriumId?.takeIf { it > 0 }
            ?: when (val labsRes = getLaboratoriumList()) {
                is Resource.Success -> labsRes.data.firstOrNull()?.id ?: 1L
                else -> 1L
            }

        val itemsArr = JSONArray()
        cart.items.forEach { cartItem ->
            itemsArr.put(
                JSONObject()
                    .put("barang_id", cartItem.labItemId)
                    .put("jumlah", cartItem.jumlah)
                    .put("kondisi_awal", cartItem.labItem?.kondisi?.takeIf { it.isNotBlank() } ?: "Baik")
            )
        }

        val body = JSONObject()
            .put("laboratorium_id", resolvedLabId)
            .put("mata_pelajaran", mataKuliah)
            .put("tujuan", tujuan)
            .put("waktu_pinjam", "$tanggalPinjam 08:00:00")
            .put("batas_waktu_kembali", "$tanggalKembali 17:00:00")
            .put("from_keranjang", true)
            .put("items", itemsArr)
        guruPembimbingId?.takeIf { it > 0 }?.let { body.put("guru_pembimbing_id", it) }
        kelas?.takeIf { it.isNotBlank() }?.let { body.put("kelas", it) }
        if (penanggungJawab.isNotBlank()) {
            body.put("catatan_k3", "Penanggung jawab: $penanggungJawab")
        }
        studentId?.let { body.put("student_id", it) }

        when (val res = apiClient.post("peminjaman", body)) {
            is Resource.Success -> {
                localCartStore?.clearCart()
                val obj = res.data.optJSONObject("data") ?: res.data
                Resource.Success(ApiJsonParser.parseLoan(obj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Menyetujui pengajuan peminjaman tertentu (khusus peran admin/laboran).
     */
    suspend fun approveLoan(id: Long, catatanAdmin: String? = null): Resource<LabLoanDto> =
        withContext(dispatchers.io) {
            val body = JSONObject().apply {
                catatanAdmin?.let { put("catatan_admin", it) }
            }
            when (val res = apiClient.post("peminjaman/$id/approve", body)) {
                is Resource.Success -> {
                    val obj = res.data.optJSONObject("data")
                        ?: return@withContext Resource.Error("Respons approval tidak valid")
                    Resource.Success(ApiJsonParser.parseLoan(obj))
                }
                is Resource.Error -> res
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Menolak pengajuan peminjaman tertentu beserta alasan penolakannya.
     */
    suspend fun rejectLoan(id: Long, catatanAdmin: String? = null): Resource<LabLoanDto> =
        withContext(dispatchers.io) {
            val body = JSONObject().apply {
                catatanAdmin?.let { put("catatan_admin", it) }
            }
            when (val res = apiClient.post("peminjaman/$id/reject", body)) {
                is Resource.Success -> {
                    val obj = res.data.optJSONObject("data")
                        ?: return@withContext Resource.Error("Respons penolakan tidak valid")
                    Resource.Success(ApiJsonParser.parseLoan(obj))
                }
                is Resource.Error -> res
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Mengirimkan pengajuan pengembalian alat beserta kondisi masing-masing item ke server.
     */
    suspend fun submitReturn(
        loanId: Long,
        catatan: String?,
        items: List<ReturnItemInput>
    ): Resource<LabLoanDto> = withContext(dispatchers.io) {
        val body = JSONObject()
            .put("catatan", catatan ?: "")
        when (val res = apiClient.post("pengembalian/$loanId/ajukan", body)) {
            is Resource.Success -> {
                val obj = res.data.optJSONObject("data") ?: res.data
                Resource.Success(ApiJsonParser.parseLoan(obj))
            }
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengambil daftar notifikasi pengguna beserta jumlah notifikasi yang belum dibaca.
     */
    suspend fun getNotifications(): Resource<Pair<List<NotificationDto>, Int>> =
        withContext(dispatchers.io) {
            when (val res = apiClient.get("notifikasi")) {
                is Resource.Success -> {
                    val data = res.data.optJSONObject("data") ?: JSONObject()
                    val arr = data.optJSONArray("notifications")
                    val list = if (arr != null) {
                        List(arr.length()) { index -> ApiJsonParser.parseNotification(arr.getJSONObject(index)) }
                    } else {
                        emptyList()
                    }
                    val unread = data.optInt("unread_count", 0)
                    Resource.Success(list to unread)
                }
                is Resource.Error -> res
                is Resource.Loading -> Resource.Loading
            }
        }

    /**
     * Menandai seluruh notifikasi pengguna sebagai sudah dibaca.
     */
    suspend fun markAllNotificationsRead(): Resource<Unit> = withContext(dispatchers.io) {
        when (val res = apiClient.post("notifikasi/baca-semua")) {
            is Resource.Success -> Resource.Success(Unit)
            is Resource.Error -> res
            is Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Mengekstrak objek statistik dashboard dari struktur respons JSON yang bervariasi.
     */
    private fun extractDashboardStats(root: JSONObject): JSONObject =
        root.optJSONObject("stats")
            ?: root.optJSONObject("data")?.optJSONObject("stats")
            ?: root.optJSONObject("data")
            ?: root

    /**
     * Melakukan URL-encoding UTF-8 pada nilai parameter query.
     */
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
