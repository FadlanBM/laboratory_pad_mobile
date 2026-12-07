package com.example.laboratory_pad.core.ui

import android.view.View
import androidx.annotation.DrawableRes
import androidx.fragment.app.Fragment
import com.example.laboratory_pad.MainActivity
import com.example.laboratory_pad.R
import com.example.laboratory_pad.databinding.ViewTopHeaderBinding

object HeaderHelper {

    fun bind(
        header: ViewTopHeaderBinding,
        title: String = "SIMLAB",
        subtitle: String? = null,
        @DrawableRes iconRes: Int = R.drawable.ic_microscope,
        onBellClick: () -> Unit,
        onProfileClick: () -> Unit
    ) {
        header.tvHeaderTitle.text = title
        if (subtitle.isNullOrBlank()) {
            header.tvHeaderSubtitle.visibility = View.GONE
        } else {
            header.tvHeaderSubtitle.text = subtitle
            header.tvHeaderSubtitle.visibility = View.VISIBLE
        }
        header.ivHeaderIcon.setImageResource(iconRes)
        header.btnTopBell.setOnClickListener { onBellClick() }
        header.btnTopProfile.setOnClickListener { onProfileClick() }
    }

    fun bindForTabFragment(
        fragment: Fragment,
        header: ViewTopHeaderBinding,
        title: String = "SIMLAB",
        subtitle: String? = null,
        @DrawableRes iconRes: Int = R.drawable.ic_microscope
    ) {
        bind(
            header = header,
            title = title,
            subtitle = subtitle,
            iconRes = iconRes,
            onBellClick = { NotificationDialogHelper.show(fragment) },
            onProfileClick = { (fragment.activity as? MainActivity)?.switchTab(MainActivity.TAB_PROFIL) }
        )
    }
}
