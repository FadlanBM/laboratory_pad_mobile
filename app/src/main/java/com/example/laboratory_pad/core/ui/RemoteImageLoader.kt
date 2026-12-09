package com.example.laboratory_pad.core.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Loader gambar ringan tanpa dependensi eksternal: cache memori + 2 thread download.
 * `fotoUrl` selalu URL absolut hasil [com.example.laboratory_pad.core.network.ApiJsonParser].
 */
object RemoteImageLoader {

    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** URL yang terakhir diminta per View; mencegah bitmap lama menimpa baris RecyclerView hasil recycle. */
    private val pendingTags = HashMap<ImageView, String>()

    fun load(view: ImageView, url: String?, placeholder: Int) {
        val target = url?.takeIf { it.isNotBlank() }
        if (target == null) {
            pendingTags.remove(view)
            view.setImageResource(placeholder)
            return
        }
        pendingTags[view] = target
        cache.get(target)?.let {
            view.setImageBitmap(it)
            return
        }
        view.setImageResource(placeholder)
        executor.execute {
            val bitmap = runCatching { fetch(target) }.getOrNull()
            if (bitmap == null) return@execute
            cache.put(target, bitmap)
            mainHandler.post {
                if (pendingTags[view] == target) view.setImageBitmap(bitmap)
            }
        }
    }

    private fun fetch(url: String): Bitmap? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = true
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            connection.disconnect()
        }
    }
}
