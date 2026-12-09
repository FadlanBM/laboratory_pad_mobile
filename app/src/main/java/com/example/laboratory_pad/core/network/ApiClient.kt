package com.example.laboratory_pad.core.network

import android.util.Log
import com.example.laboratory_pad.BuildConfig
import com.example.laboratory_pad.core.common.Resource
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Klien HTTP berbasis [HttpURLConnection] untuk berkomunikasi dengan API backend menggunakan token autentikasi.
 */
class ApiClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL,
    private val tokenProvider: () -> String?
) {

    private companion object {
        const val TAG = "ApiClient"
    }

    /**
     * Mengirim permintaan HTTP GET ke [path] relatif terhadap base URL.
     */
    fun get(path: String): Resource<JSONObject> = request("GET", path, null)

    /**
     * Mengirim permintaan HTTP POST ke [path] dengan payload JSON opsional.
     */
    fun post(path: String, body: JSONObject? = null): Resource<JSONObject> = request("POST", path, body)

    /**
     * Mengirim permintaan HTTP PUT ke [path] dengan payload JSON.
     */
    fun put(path: String, body: JSONObject): Resource<JSONObject> = request("PUT", path, body)

    /**
     * Mengirim permintaan HTTP DELETE ke [path].
     */
    fun delete(path: String): Resource<JSONObject> = request("DELETE", path, null)

    /**
     * Mengunggah file menggunakan permintaan HTTP POST multipart/form-data ke [path].
     */
    fun postMultipart(path: String, fieldName: String, fileName: String, mimeType: String, bytes: ByteArray): Resource<JSONObject> {
        val cleanPath = path.trimStart('/')
        val fullUrl = baseUrl + cleanPath
        val boundary = "----LabPadBoundary" + System.currentTimeMillis()
        return try {
            val connection = URL(fullUrl).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.doOutput = true
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                tokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
                    connection.setRequestProperty("Authorization", "Bearer $token")
                }

                connection.outputStream.use { output ->
                    val writer = output.bufferedWriter(Charsets.UTF_8)
                    writer.write("--$boundary\r\n")
                    writer.write("Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$fileName\"\r\n")
                    writer.write("Content-Type: $mimeType\r\n\r\n")
                    writer.flush()
                    output.write(bytes)
                    output.flush()
                    writer.write("\r\n--$boundary--\r\n")
                    writer.flush()
                }

                Log.d(TAG, "--> POST $fullUrl (multipart, ${bytes.size} bytes)")
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
                Log.d(TAG, "<-- POST $fullUrl status=$status bodyLength=${raw.length}")

                if (raw.isBlank() || !raw.startsWith("{")) {
                    Resource.Error("HTTP $status: Respons server tidak valid")
                } else {
                    val json = JSONObject(raw)
                    if (status in 200..299 && json.optString("status") != "error") {
                        Resource.Success(json)
                    } else {
                        Resource.Error(extractErrorMessage(json, status))
                    }
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            Log.e(TAG, "Multipart IOException for $fullUrl: $detail", e)
            Resource.Error("Tidak dapat mengunggah foto: $detail", e)
        } catch (e: Exception) {
            Log.e(TAG, "Multipart error for $fullUrl", e)
            Resource.Error(e.localizedMessage ?: "Gagal mengunggah foto", e)
        }
    }

    /**
     * Menjalankan permintaan HTTP ke URL utama, serta melakukan fallback ke `10.0.2.2` untuk emulator jika `127.0.0.1` gagal.
     */
    private fun request(method: String, path: String, body: JSONObject?): Resource<JSONObject> {
        val cleanPath = path.trimStart('/')
        val primaryUrl = baseUrl + cleanPath
        val primaryResult = executeRequest(method, primaryUrl, body)
        if (primaryResult is Resource.Error && primaryResult.cause is IOException && baseUrl.contains("127.0.0.1")) {
            val emulatorUrl = baseUrl.replace("127.0.0.1", "10.0.2.2") + cleanPath
            val fallbackResult = executeRequest(method, emulatorUrl, body)
            if (fallbackResult is Resource.Success || fallbackResult !is Resource.Error || fallbackResult.cause !is IOException) {
                return fallbackResult
            }
        }
        return primaryResult
    }

    /**
     * Mengeksekusi koneksi HTTP, menyisipkan header otorisasi, lalu mem-parsing respons JSON menjadi [Resource].
     */
    private fun executeRequest(method: String, fullUrl: String, body: JSONObject?): Resource<JSONObject> {
        return try {
            val connection = URL(fullUrl).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("User-Agent", "LaboratoryPad-Android/1.0")

                tokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
                    connection.setRequestProperty("Authorization", "Bearer $token")
                }

                if (body != null || method == "POST" || method == "PUT") {
                    connection.doOutput = true
                    val payload = (body ?: JSONObject()).toString()
                    connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                }

                Log.d(TAG, "--> $method $fullUrl")
                val status = connection.responseCode
                if (status !in 100..599) {
                    Log.e(TAG, "<-- $method $fullUrl invalid status=$status")
                    return Resource.Error("Response code tidak valid dari server ($status) pada $fullUrl")
                }

                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
                Log.d(TAG, "<-- $method $fullUrl status=$status bodyLength=${raw.length}")

                if (raw.isBlank()) {
                    return if (status in 200..299) {
                        Resource.Success(JSONObject().put("success", true))
                    } else {
                        Resource.Error("HTTP $status: Server tidak mengembalikan respons")
                    }
                }

                if (!raw.startsWith("{")) {
                    Log.e(TAG, "<-- Non-JSON response ($status): ${raw.take(300)}")
                    return Resource.Error("HTTP $status: Respons server bukan JSON yang valid")
                }

                val json = JSONObject(raw)
                val isSuccess = status in 200..299 &&
                    json.optBoolean("success", true) &&
                    json.optString("status") != "error"
                if (!isSuccess) {
                    val message = extractErrorMessage(json, status)
                    Log.w(TAG, "<-- API error ($status): $message")
                    Resource.Error(message)
                } else {
                    Resource.Success(json)
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            Log.e(TAG, "Network IOException for $fullUrl: $detail", e)
            Resource.Error("Tidak dapat terhubung ke server ($fullUrl): $detail", e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error for $fullUrl", e)
            Resource.Error(e.localizedMessage ?: "Respons server tidak valid", e)
        }
    }

    /**
     * Mengekstrak pesan error yang paling relevan dari objek JSON respons API.
     */
    private fun extractErrorMessage(json: JSONObject, status: Int): String {
        val errorsObj = json.optJSONObject("errors")
        if (errorsObj != null) {
            val keys = errorsObj.keys()
            if (keys.hasNext()) {
                val firstKey = keys.next()
                val arr = errorsObj.optJSONArray(firstKey)
                if (arr != null && arr.length() > 0) {
                    return arr.optString(0)
                }
            }
        }
        return json.optString("message").ifBlank { "Permintaan gagal (HTTP $status)" }
    }
}
