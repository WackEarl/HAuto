@file:Suppress("DEPRECATION") // Intentionally uses androidx.media compat APIs for direct MediaSession callbacks without a dummy player.

package com.wackearl.hauto.service

import android.content.ContentResolver
import android.net.Uri
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import androidx.annotation.DrawableRes
import androidx.media.utils.MediaConstants
import com.wackearl.hauto.R
import com.wackearl.hauto.model.ContentStyle
import com.wackearl.hauto.model.MenuIcon
import com.wackearl.hauto.model.MenuItem

class MediaItemMapper(
    private val packageName: String,
) {
    fun toMediaItem(
        item: MenuItem,
        subtitleOverride: String? = null,
    ): MediaBrowserCompat.MediaItem {
        val extras = Bundle().apply {
            item.groupTitle?.let { group ->
                putString(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, group)
            }
            if (item is MenuItem.Folder) {
                val styleValue = item.contentStyle.toMediaConstant()
                putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, styleValue)
                putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, styleValue)
            }
        }

        val description = MediaDescriptionCompat.Builder()
            .setMediaId(item.id)
            .setTitle(item.title)
            .setSubtitle(subtitleOverride ?: item.subtitle)
            .setIconUri(iconUri(item.icon))
            .setExtras(extras)
            .build()

        val flags = when (item) {
            is MenuItem.Folder -> MediaBrowserCompat.MediaItem.FLAG_BROWSABLE
            is MenuItem.ActionItem,
            is MenuItem.StatusItem -> MediaBrowserCompat.MediaItem.FLAG_PLAYABLE
        }

        return MediaBrowserCompat.MediaItem(description, flags)
    }

    fun iconUri(icon: MenuIcon): Uri {
        val resId = icon.toDrawableRes()
        return Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(packageName)
            .appendPath(resId.toString())
            .build()
    }

    @DrawableRes
    private fun MenuIcon.toDrawableRes(): Int = when (this) {
        MenuIcon.GARAGE -> R.drawable.ic_tab_garage
        MenuIcon.STATUS -> R.drawable.ic_tab_status
        MenuIcon.TEST -> R.drawable.ic_tab_test
        MenuIcon.POWER_ON -> R.drawable.ic_power_on
        MenuIcon.POWER_OFF -> R.drawable.ic_power_off
        MenuIcon.SENSOR -> R.drawable.ic_sensor
        MenuIcon.FOLDER_TRIGGER -> R.drawable.ic_folder_trigger
        MenuIcon.ACTION -> R.drawable.ic_action_bolt
    }

    private fun ContentStyle.toMediaConstant(): Int = when (this) {
        ContentStyle.LIST -> MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
        ContentStyle.GRID -> MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
        ContentStyle.CATEGORY_LIST -> MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_LIST_ITEM
        ContentStyle.CATEGORY_GRID -> MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM
    }
}
