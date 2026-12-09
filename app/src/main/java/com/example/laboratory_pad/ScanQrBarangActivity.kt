package com.example.laboratory_pad

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.ui.applySystemBarsAndImeInsets
import com.example.laboratory_pad.databinding.ActivityScanQrBarangBinding
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

class ScanQrBarangActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanQrBarangBinding
    private var isLookingUp = false
    private var isTorchOn = false
    private var hasCameraPermission = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            startScanner()
        } else {
            Toast.makeText(
                this,
                "Izin kamera ditolak. Anda tetap dapat memasukkan kode barang secara manual.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val barcodeCallback = object : BarcodeCallback {
        override fun barcodeResult(result: BarcodeResult?) {
            val raw = result?.text?.trim().orEmpty()
            if (raw.isBlank() || isLookingUp) return
            lookupAndOpenItem(extractCode(raw))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityScanQrBarangBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.scanQrRoot.applySystemBarsAndImeInsets()

        binding.barcodeScanner.setStatusText("")
        setupActions()
        checkCameraPermission()
    }

    /**
     * Mengatur aksi pada halaman pemindaian QR barang, meliputi tombol kembali, kontrol lampu flash,
     * serta pencarian kode barang secara manual.
     */
    private fun setupActions() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnFlash.setOnClickListener {
            if (!hasCameraPermission) {
                Toast.makeText(this, "Kamera belum aktif", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            isTorchOn = !isTorchOn
            if (isTorchOn) {
                binding.barcodeScanner.setTorchOn()
                binding.btnFlash.text = "Flash: On"
            } else {
                binding.barcodeScanner.setTorchOff()
                binding.btnFlash.text = "Flash: Off"
            }
        }

        binding.btnSearchCode.setOnClickListener {
            val manualCode = binding.etManualCode.text?.toString().orEmpty().trim()
            if (manualCode.isEmpty()) {
                Toast.makeText(this, "Masukkan kode barang atau barcode", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            lookupAndOpenItem(extractCode(manualCode))
        }

        binding.etManualCode.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                binding.btnSearchCode.performClick()
                true
            } else {
                false
            }
        }
    }

    private fun checkCameraPermission() {
        hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCameraPermission) {
            startScanner()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startScanner() {
        binding.barcodeScanner.decodeContinuous(barcodeCallback)
        binding.barcodeScanner.resume()
    }

    private fun lookupAndOpenItem(code: String) {
        if (isLookingUp) return
        isLookingUp = true
        binding.layoutLookupLoading.visibility = View.VISIBLE
        binding.barcodeScanner.pause()

        val repo = (application as LaboratoryPadApp).container.labApiRepository
        lifecycleScope.launch {
            val res = repo.findLabItemByCode(code)
            binding.layoutLookupLoading.visibility = View.GONE
            when (res) {
                is Resource.Success -> {
                    val item = res.data
                    startActivity(
                        Intent(this@ScanQrBarangActivity, DetailBarangActivity::class.java)
                            .putExtra(DetailBarangActivity.EXTRA_LAB_ITEM_ID, item.id)
                    )
                    finish()
                }
                is Resource.Error -> {
                    Toast.makeText(this@ScanQrBarangActivity, res.message, Toast.LENGTH_LONG).show()
                    delay(1200)
                    isLookingUp = false
                    if (hasCameraPermission && !isFinishing) {
                        binding.barcodeScanner.resume()
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun extractCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            runCatching { JSONObject(trimmed) }.getOrNull()?.let { obj ->
                val candidate = obj.optString("barcode").ifBlank {
                    obj.optString("kode_barang").ifBlank {
                        obj.optString("kode_alat").ifBlank {
                            obj.optString("id")
                        }
                    }
                }
                if (candidate.isNotBlank()) return candidate.trim()
            }
        }
        val inventarisQrRegex = Regex(".*/inventaris/qr/([^/?#]+)(?:[?#].*)?$", RegexOption.IGNORE_CASE)
        inventarisQrRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        val barangPathRegex = Regex(".*/barang/([0-9]+)(?:\\?.*)?$")
        barangPathRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return trimmed
    }

    override fun onResume() {
        super.onResume()
        if (hasCameraPermission && !isLookingUp) {
            binding.barcodeScanner.resume()
        }
    }

    override fun onPause() {
        super.onPause()
        binding.barcodeScanner.pause()
    }
}
