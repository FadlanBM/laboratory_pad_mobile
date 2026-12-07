package com.example.laboratory_pad.core.ui

import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.LaboratoryPadApp
import com.example.laboratory_pad.core.common.Resource
import kotlinx.coroutines.launch

object NotificationDialogHelper {
    fun show(fragment: Fragment) {
        val context = fragment.context ?: return
        val repo = (fragment.requireActivity().application as LaboratoryPadApp).container.labApiRepository
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.getNotifications()) {
                is Resource.Success -> {
                    val (notifications, unreadCount) = res.data
                    if (notifications.isEmpty()) {
                        Toast.makeText(context, "Tidak ada notifikasi baru", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val items = notifications.map { notif ->
                        val prefix = if (notif.readAt == null) "[Baru] " else ""
                        "$prefix${notif.title}\n${notif.message}"
                    }.toTypedArray()
                    val builder = AlertDialog.Builder(context)
                        .setTitle("Notifikasi ($unreadCount belum dibaca)")
                        .setItems(items, null)
                        .setNegativeButton("Tutup", null)
                    if (unreadCount > 0) {
                        builder.setPositiveButton("Tandai Semua Dibaca") { _, _ ->
                            fragment.viewLifecycleOwner.lifecycleScope.launch {
                                when (val markRes = repo.markAllNotificationsRead()) {
                                    is Resource.Success -> Toast.makeText(context, "Semua notifikasi ditandai dibaca", Toast.LENGTH_SHORT).show()
                                    is Resource.Error -> Toast.makeText(context, markRes.message, Toast.LENGTH_SHORT).show()
                                    is Resource.Loading -> Unit
                                }
                            }
                        }
                    }
                    builder.show()
                }
                is Resource.Error -> {
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                }
                is Resource.Loading -> Unit
            }
        }
    }
}
