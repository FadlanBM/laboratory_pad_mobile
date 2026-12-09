package com.example.laboratory_pad.core.network

import com.example.laboratory_pad.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

data class UserProfile(
    val id: Long,
    val nama: String,
    val email: String,
    val role: String,
    val status: String,
    val nis: String?,
    val kelas: String?,
    val institusi: String?,
    val telepon: String?,
    val ktmTerverifikasi: Boolean,
    val notifikasiAktif: Boolean,
    val pengingatAktif: Boolean,
    val tema: String,
    val fotoUrl: String? = null,
    val jenisKelamin: String? = null
)

data class ProfileStats(
    val barangAktif: Int,
    val totalRiwayat: Int,
    val totalDenda: Int
)

data class MeResponse(
    val user: UserProfile,
    val statistik: ProfileStats
)

data class BerandaStats(
    val sedangDipinjam: Int,
    val menungguApproval: Int,
    val pengembalian: Int,
    val selesai: Int,
    val totalAlat: Int,
    val totalStokTersedia: Int,
    val totalSiswa: Int,
    val keranjangCount: Int,
    val notifikasiBelumDibaca: Int
)

data class BerandaData(
    val userNama: String,
    val stats: BerandaStats,
    val peminjamanAktif: List<LabLoanDto>
)

data class LabItemDto(
    val id: Long,
    val laboratoriumId: Long = 0L,
    val kategoriId: Long = 0L,
    val kodeAlat: String,
    val nama: String,
    val kategori: String,
    val laboratorium: String,
    val lokasi: String?,
    val deskripsi: String?,
    val spesifikasi: Map<String, String>,
    val stokTotal: Int,
    val stokTersedia: Int,
    val satuan: String,
    val kondisi: String,
    val status: String,
    val gambarUrl: String?,
    val isBookmarked: Boolean,
    val inWaitlist: Boolean,
    val jenis: String = "alat",
    val merkModel: String? = null,
    val barcode: String? = null
)

data class MasterOptionDto(
    val id: Long,
    val nama: String
)

data class GuruOptionDto(
    val id: Long,
    val nama: String,
    val nomorInduk: String? = null,
    val kelas: String? = null
)

data class PaginationMeta(
    val currentPage: Int,
    val lastPage: Int,
    val perPage: Int,
    val total: Int,
    val hasMore: Boolean
)

data class PaginatedResult<T>(
    val items: List<T>,
    val meta: PaginationMeta?
)

data class CartItemDto(
    val id: Long,
    val labItemId: Long,
    val jumlah: Int,
    val labItem: LabItemDto?
)

data class CartData(
    val items: List<CartItemDto>,
    val totalJenis: Int,
    val totalUnit: Int
)

data class LabLoanItemDto(
    val id: Long,
    val labLoanId: Long,
    val labItemId: Long,
    val jumlah: Int,
    val dikembalikan: Boolean,
    val kondisiKembali: String?,
    val catatanKembali: String?,
    val labItem: LabItemDto?
)

data class LabLoanDto(
    val id: Long,
    val nomorReferensi: String,
    val userId: Long,
    val studentId: Long?,
    val mataKuliah: String,
    val tanggalPinjam: String,
    val tanggalKembali: String,
    val tujuan: String,
    val penanggungJawab: String,
    val status: String,
    val catatanAdmin: String?,
    val catatanPengembalian: String?,
    val denda: Int,
    val approvedAt: String?,
    val borrowedAt: String?,
    val returnedAt: String?,
    val items: List<LabLoanItemDto>,
    val studentName: String?,
    val userName: String?,
    val laboratoriumNama: String? = null,
    val lokasiLab: String? = null,
    val totalDurasiHari: Int? = null,
    val stepProgressCurrent: Int? = null,
    val stepProgressTotal: Int? = null,
    val stepProgressLabel: String? = null,
    val hasCatatanLaboran: Boolean? = null,
    val canAjukanPengembalian: Boolean? = null
)

data class NotificationDto(
    val id: String,
    val title: String,
    val message: String,
    val readAt: String?,
    val createdAt: String?
)

data class ReturnItemInput(
    val labLoanItemId: Long,
    val kondisiKembali: String,
    val catatanKembali: String? = null
)

/**
 * Utilitas untuk mengonversi respons JSON dari API menjadi objek DTO aplikasi dan sebaliknya.
 */
object ApiJsonParser {
    /**
     * Mem-parsing objek JSON menjadi [UserProfile].
     */
    fun parseUserProfile(obj: JSONObject): UserProfile {
        val roleFromList = obj.optJSONArray("roles_list")?.optString(0)?.takeIf { it.isNotBlank() }
        val roleFromRoles = obj.optJSONArray("roles")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
        val role = obj.optString("role").takeIf { it.isNotBlank() }
            ?: roleFromList
            ?: roleFromRoles
            ?: if (obj.optBoolean("is_admin", false)) "admin" else "siswa"

        return UserProfile(
            id = obj.optLong("id"),
            nama = obj.optString("nama").ifBlank { obj.optString("name") },
            email = obj.optString("email"),
            role = role,
            status = obj.optString("status", "aktif"),
            nis = obj.optNullableString("nis") ?: obj.optNullableString("nomor_induk"),
            kelas = obj.optNullableString("kelas"),
            institusi = obj.optNullableString("institusi"),
            telepon = (obj.optNullableString("telepon") ?: obj.optNullableString("no_telp"))
                ?.takeIf { it != "-" },
            ktmTerverifikasi = obj.optBoolean("ktm_terverifikasi", false),
            notifikasiAktif = obj.optBoolean("notifikasi_aktif", true),
            pengingatAktif = obj.optBoolean("pengingat_aktif", true),
            tema = obj.optString("tema", "terang"),
            jenisKelamin = obj.optNullableString("jenis_kelamin"),
            fotoUrl = resolveImageUrl(obj.optNullableString("image_url"))
                ?: resolveImageUrl(obj.optNullableString("foto_url"))
                ?: resolveImageUrl(obj.optNullableString("foto"))
        )
    }

    /**
     * Mengubah `foto_url` dari API menjadi URL absolut siap pakai (lihat ANDROID_API_DOCS §1.1).
     * URL absolut dipakai apa adanya; path `/...` digabung ke origin server (tanpa segmen `api/`).
     */
    private fun resolveImageUrl(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val origin = BuildConfig.API_BASE_URL.removeSuffix("api/")
        return when {
            value.startsWith("http://") || value.startsWith("https://") -> value
            value.startsWith("/") -> origin.removeSuffix("/") + value
            else -> origin + "storage/" + value
        }
    }

    /**
     * Mem-parsing objek JSON menjadi [LabItemDto] beserta spesifikasi dan status stoknya.
     */
    fun parseLabItem(obj: JSONObject): LabItemDto {
        val specMap = linkedMapOf<String, String>()
        val specObj = obj.optJSONObject("spesifikasi")
        if (specObj != null) {
            val keys = specObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                specMap[key] = specObj.optString(key)
            }
        }
        val labObj = obj.optJSONObject("laboratorium")
        val katObj = obj.optJSONObject("kategori")
        val jumlah = if (obj.has("jumlah")) obj.optInt("jumlah", 0) else obj.optInt("stok_total", 0)
        val stokDipinjam = obj.optInt("stok_dipinjam", 0)
        val stokTersedia = if (obj.has("stok_tersedia")) {
            obj.optInt("stok_tersedia", 0)
        } else {
            (jumlah - stokDipinjam).coerceAtLeast(0)
        }

        return LabItemDto(
            id = obj.optLong("id"),
            laboratoriumId = obj.optLong("laboratorium_id", labObj?.optLong("id") ?: 0L),
            kategoriId = obj.optLong("kategori_id", katObj?.optLong("id") ?: 0L),
            kodeAlat = obj.optDisplayText("kode_barang").ifBlank { obj.optDisplayText("kode_alat") },
            nama = obj.optDisplayText("nama_barang").ifBlank { obj.optDisplayText("nama") },
            kategori = obj.optDisplayText("kategori"),
            laboratorium = obj.optDisplayText("laboratorium"),
            lokasi = obj.optNullableDisplayText("lokasi_simpan") ?: obj.optNullableDisplayText("lokasi"),
            deskripsi = obj.optNullableDisplayText("deskripsi")
                ?: if (specObj == null) obj.optNullableDisplayText("spesifikasi") else null,
            spesifikasi = specMap,
            stokTotal = jumlah,
            stokTersedia = stokTersedia,
            satuan = obj.optDisplayText("satuan", "Unit"),
            kondisi = obj.optDisplayText("kondisi", "Baik"),
            status = obj.optDisplayText("status", "aktif"),
            gambarUrl = resolveImageUrl(obj.optNullableString("foto_url"))
                ?: resolveImageUrl(obj.optNullableString("gambar_url")),
            isBookmarked = obj.optBoolean("is_bookmarked", false),
            inWaitlist = obj.optBoolean("in_waitlist", false),
            jenis = obj.optDisplayText("jenis", "alat"),
            merkModel = obj.optNullableDisplayText("merk_model"),
            barcode = obj.optNullableDisplayText("barcode")
        )
    }

    /**
     * Mengonversi objek [LabItemDto] kembali menjadi [JSONObject] untuk penyimpanan lokal.
     */
    fun labItemToJson(item: LabItemDto): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("laboratorium_id", item.laboratoriumId)
        put("kategori_id", item.kategoriId)
        put("kode_barang", item.kodeAlat)
        put("nama_barang", item.nama)
        put("kategori", item.kategori)
        put("laboratorium", item.laboratorium)
        item.lokasi?.let { put("lokasi_simpan", it) }
        item.deskripsi?.let { put("deskripsi", it) }
        put("jumlah", item.stokTotal)
        put("stok_tersedia", item.stokTersedia)
        put("satuan", item.satuan)
        put("kondisi", item.kondisi)
        put("status", item.status)
        item.gambarUrl?.let { put("foto", it) }
        put("jenis", item.jenis)
        item.merkModel?.let { put("merk_model", it) }
        item.barcode?.let { put("barcode", it) }
    }

    /**
     * Mem-parsing [JSONArray] menjadi daftar [LabItemDto].
     */
    fun parseLabItemList(arr: JSONArray?): List<LabItemDto> {
        if (arr == null) return emptyList()
        return List(arr.length()) { index -> parseLabItem(arr.getJSONObject(index)) }
    }

    /**
     * Mem-parsing metadata paginasi respons API menjadi [PaginationMeta].
     */
    fun parsePaginationMeta(obj: JSONObject?): PaginationMeta? {
        if (obj == null) return null
        val current = obj.optInt("current_page", 1)
        val last = obj.optInt("last_page", 1)
        return PaginationMeta(
            currentPage = current,
            lastPage = last,
            perPage = obj.optInt("per_page", 15),
            total = obj.optInt("total", 0),
            hasMore = if (obj.has("has_more")) obj.optBoolean("has_more", false) else current < last
        )
    }

    /**
     * Mem-parsing objek JSON menjadi [CartItemDto].
     */
    fun parseCartItem(obj: JSONObject): CartItemDto = CartItemDto(
        id = obj.optLong("id"),
        labItemId = if (obj.has("barang_id")) obj.optLong("barang_id") else obj.optLong("lab_item_id"),
        jumlah = obj.optInt("jumlah", 1),
        labItem = (obj.optJSONObject("barang") ?: obj.optJSONObject("lab_item"))?.let { parseLabItem(it) }
    )

    /**
     * Mem-parsing objek JSON keranjang menjadi [CartData].
     */
    fun parseCartData(data: JSONObject): CartData {
        val arr = data.optJSONArray("items")
        val items = if (arr != null) {
            List(arr.length()) { index -> parseCartItem(arr.getJSONObject(index)) }
        } else {
            emptyList()
        }
        return CartData(
            items = items,
            totalJenis = data.optInt("total_jenis", items.size),
            totalUnit = data.optInt("total_unit", items.sumOf { it.jumlah })
        )
    }

    /**
     * Mem-parsing objek JSON detail item peminjaman menjadi [LabLoanItemDto].
     */
    fun parseLoanItem(obj: JSONObject): LabLoanItemDto = LabLoanItemDto(
        id = obj.optLong("id"),
        labLoanId = if (obj.has("peminjaman_id")) obj.optLong("peminjaman_id") else obj.optLong("lab_loan_id"),
        labItemId = if (obj.has("barang_id")) obj.optLong("barang_id") else obj.optLong("lab_item_id"),
        jumlah = obj.optInt("jumlah", 1),
        dikembalikan = obj.optBoolean("dikembalikan", false),
        kondisiKembali = obj.optNullableString("kondisi_kembali") ?: obj.optNullableString("kondisi_awal"),
        catatanKembali = obj.optNullableString("catatan_kembali"),
        labItem = (obj.optJSONObject("barang") ?: obj.optJSONObject("lab_item"))?.let { parseLabItem(it) }
    )

    /**
     * Mem-parsing objek JSON peminjaman menjadi [LabLoanDto].
     */
    fun parseLoan(obj: JSONObject): LabLoanDto {
        val itemsArr = obj.optJSONArray("detail_peminjaman") ?: obj.optJSONArray("items")
        val items = if (itemsArr != null) {
            List(itemsArr.length()) { index -> parseLoanItem(itemsArr.getJSONObject(index)) }
        } else {
            emptyList()
        }
        val guruNama = obj.optJSONObject("guru_pembimbing")?.optNullableDisplayText("nama")
        val labObj = obj.optJSONObject("laboratorium")
        val labNama = labObj?.optNullableDisplayText("nama_lab")
        val stepObj = obj.optJSONObject("step_progress")
        return LabLoanDto(
            id = obj.optLong("id"),
            nomorReferensi = obj.optDisplayText("kode_peminjaman").ifBlank { obj.optDisplayText("nomor_referensi") },
            userId = obj.optLong("user_id"),
            studentId = if (obj.isNull("student_id")) null else obj.optLong("student_id"),
            mataKuliah = obj.optDisplayText("mata_pelajaran").ifBlank { obj.optDisplayText("mata_kuliah") },
            tanggalPinjam = (obj.optNullableString("waktu_pinjam") ?: obj.optString("tanggal_pinjam")).take(10),
            tanggalKembali = (obj.optNullableString("batas_waktu_kembali") ?: obj.optString("tanggal_kembali")).take(10),
            tujuan = obj.optDisplayText("tujuan"),
            penanggungJawab = obj.optNullableDisplayText("penanggung_jawab")
                ?: guruNama
                ?: labNama
                ?: "",
            status = obj.optDisplayText("status"),
            catatanAdmin = obj.optNullableString("catatan_penolakan") ?: obj.optNullableString("catatan_admin"),
            catatanPengembalian = obj.optNullableString("catatan_pengembalian"),
            denda = obj.optInt("denda", 0),
            approvedAt = obj.optNullableString("approved_at"),
            borrowedAt = obj.optNullableString("borrowed_at"),
            returnedAt = obj.optNullableString("waktu_dikembalikan") ?: obj.optNullableString("returned_at"),
            items = items,
            studentName = obj.optJSONObject("student")?.optNullableDisplayText("name"),
            userName = obj.optNullableDisplayText("nama_peminjam")
                ?: obj.optJSONObject("user")?.optNullableDisplayText("nama")
                ?: obj.optJSONObject("user")?.optNullableDisplayText("name"),
            laboratoriumNama = labNama,
            lokasiLab = obj.optNullableDisplayText("lokasi_lab") ?: labObj?.optNullableDisplayText("lokasi"),
            totalDurasiHari = if (obj.has("total_durasi_hari") && !obj.isNull("total_durasi_hari")) obj.optInt("total_durasi_hari") else null,
            stepProgressCurrent = stepObj?.optInt("current"),
            stepProgressTotal = stepObj?.optInt("total"),
            stepProgressLabel = stepObj?.optNullableDisplayText("label"),
            hasCatatanLaboran = if (obj.has("has_catatan_laboran")) obj.optBoolean("has_catatan_laboran") else null,
            canAjukanPengembalian = if (obj.has("can_ajukan_pengembalian")) obj.optBoolean("can_ajukan_pengembalian") else null
        )
    }

    /**
     * Mem-parsing [JSONArray] menjadi daftar [LabLoanDto].
     */
    fun parseLoanList(arr: JSONArray?): List<LabLoanDto> {
        if (arr == null) return emptyList()
        return List(arr.length()) { index -> parseLoan(arr.getJSONObject(index)) }
    }

    /**
     * Mem-parsing objek JSON notifikasi menjadi [NotificationDto].
     */
    fun parseNotification(obj: JSONObject): NotificationDto {
        val dataObj = obj.optJSONObject("data")
        val title = dataObj?.optString("title")?.takeIf { it.isNotBlank() }
            ?: dataObj?.optString("judul")?.takeIf { it.isNotBlank() }
            ?: obj.optString("type").substringAfterLast('\\').ifBlank { "Notifikasi" }
        val message = dataObj?.optString("message")?.takeIf { it.isNotBlank() }
            ?: dataObj?.optString("pesan")?.takeIf { it.isNotBlank() }
            ?: dataObj?.optString("nama")?.takeIf { it.isNotBlank() }?.let { "Pengguna baru: $it" }
            ?: "Notifikasi baru dari sistem laboratorium"
        return NotificationDto(
            id = obj.optString("id"),
            title = title,
            message = message,
            readAt = obj.optNullableString("read_at"),
            createdAt = obj.optNullableString("created_at")
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

    private fun JSONObject.optDisplayText(key: String, default: String = ""): String =
        optNullableDisplayText(key) ?: default

    private fun JSONObject.optNullableDisplayText(key: String): String? {
        if (isNull(key)) return null
        optJSONObject(key)?.let { return extractDisplayName(it) }
        optJSONArray(key)?.let { return extractDisplayFromArray(it) }
        val raw = optString(key).trim()
        if (raw.isBlank() || raw == "null") return null
        if (raw.startsWith("{") && raw.endsWith("}")) {
            runCatching { JSONObject(raw) }.getOrNull()?.let { obj ->
                return extractDisplayName(obj)
            }
        }
        if (raw.startsWith("[") && raw.endsWith("]")) {
            runCatching { JSONArray(raw) }.getOrNull()?.let { arr ->
                return extractDisplayFromArray(arr)
            }
        }
        return raw
    }

    private fun extractDisplayName(obj: JSONObject): String? {
        val preferredKeys = listOf(
            "nama",
            "name",
            "title",
            "judul",
            "label",
            "nama_kategori",
            "nama_lab",
            "nama_laboratorium",
            "value",
            "kode"
        )
        for (k in preferredKeys) {
            if (!obj.isNull(k)) {
                val v = obj.optString(k).trim()
                if (v.isNotBlank() && v != "null") return v
            }
        }
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "id" || k.endsWith("_id") || k.endsWith("_at")) continue
            val v = obj.opt(k)
            if (v is String && v.isNotBlank() && v != "null") return v.trim()
        }
        return null
    }

    private fun extractDisplayFromArray(arr: JSONArray): String? {
        val parts = buildList {
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is JSONObject -> extractDisplayName(item)?.let(::add)
                    is String -> item.trim().takeIf { it.isNotBlank() && it != "null" }?.let(::add)
                }
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
}
