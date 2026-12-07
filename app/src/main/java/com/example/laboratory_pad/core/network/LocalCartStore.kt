package com.example.laboratory_pad.core.network

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalCartStore(
    context: Context,
    private val tokenProvider: () -> String?
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getCart(): CartData {
        val items = readItems()
        return CartData(
            items = items,
            totalJenis = items.size,
            totalUnit = items.sumOf { it.jumlah }
        )
    }

    @Synchronized
    fun addToCart(item: LabItemDto, jumlah: Int = 1): String {
        val list = readItems().toMutableList()
        val index = list.indexOfFirst { it.labItemId == item.id }
        val maxStock = item.stokTersedia.takeIf { it > 0 } ?: Int.MAX_VALUE
        if (index >= 0) {
            val existing = list[index]
            val nextQty = (existing.jumlah + jumlah).coerceAtMost(maxStock)
            list[index] = existing.copy(jumlah = nextQty, labItem = item)
        } else {
            val nextQty = jumlah.coerceIn(1, maxStock)
            list.add(
                CartItemDto(
                    id = item.id,
                    labItemId = item.id,
                    jumlah = nextQty,
                    labItem = item
                )
            )
        }
        saveItems(list)
        return "${item.nama} ditambahkan ke keranjang"
    }

    @Synchronized
    fun updateCartItem(cartItemId: Long, jumlah: Int): CartItemDto? {
        val list = readItems().toMutableList()
        val index = list.indexOfFirst { it.id == cartItemId || it.labItemId == cartItemId }
        if (index < 0) return null
        if (jumlah <= 0) {
            list.removeAt(index)
            saveItems(list)
            return null
        }
        val existing = list[index]
        val maxStock = existing.labItem?.stokTersedia?.takeIf { it > 0 } ?: Int.MAX_VALUE
        val updated = existing.copy(jumlah = jumlah.coerceAtMost(maxStock))
        list[index] = updated
        saveItems(list)
        return updated
    }

    @Synchronized
    fun removeCartItem(cartItemId: Long) {
        val list = readItems().filterNot { it.id == cartItemId || it.labItemId == cartItemId }
        saveItems(list)
    }

    @Synchronized
    fun clearCart() {
        prefs.edit().remove(storageKey()).apply()
    }

    private fun readItems(): List<CartItemDto> {
        val raw = prefs.getString(storageKey(), null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val labObj = obj.optJSONObject("barang") ?: obj.optJSONObject("lab_item")
                val labItem = labObj?.let { ApiJsonParser.parseLabItem(it) }
                val labItemId = obj.optLong("barang_id", obj.optLong("lab_item_id", labItem?.id ?: 0L))
                val id = obj.optLong("id", labItemId)
                val jumlah = obj.optInt("jumlah", 1).coerceAtLeast(1)
                if (labItemId > 0) {
                    add(CartItemDto(id = id, labItemId = labItemId, jumlah = jumlah, labItem = labItem))
                }
            }
        }
    }

    private fun saveItems(items: List<CartItemDto>) {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
                .put("id", item.id)
                .put("barang_id", item.labItemId)
                .put("jumlah", item.jumlah)
            item.labItem?.let { obj.put("barang", ApiJsonParser.labItemToJson(it)) }
            arr.put(obj)
        }
        prefs.edit().putString(storageKey(), arr.toString()).apply()
    }

    private fun storageKey(): String {
        val token = tokenProvider()?.trim().orEmpty()
        return if (token.isEmpty()) "cart_guest" else "cart_${token.hashCode()}"
    }

    private companion object {
        const val PREFS_NAME = "laboratory_pad_cart"
    }
}
