@file:Suppress("DEPRECATION") // Intentionally uses androidx.media compat APIs for direct MediaSession callbacks without a dummy player.

package com.wackearl.hauto.service

import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import androidx.media.MediaBrowserServiceCompat
import androidx.media.utils.MediaConstants
import com.wackearl.hauto.BuildConfig
import com.wackearl.hauto.action.ActionDispatcher
import com.wackearl.hauto.model.BrowseTree
import com.wackearl.hauto.model.DummyMenuFactory
import com.wackearl.hauto.model.MenuIcon
import com.wackearl.hauto.model.MenuItem
import com.wackearl.hauto.security.PackageValidator

class HAutoMediaBrowserService : MediaBrowserServiceCompat() {

    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var packageValidator: PackageValidator
    private lateinit var tree: BrowseTree
    private lateinit var dispatcher: ActionDispatcher
    private lateinit var mapper: MediaItemMapper

    override fun onCreate() {
        super.onCreate()

        tree = DummyMenuFactory.create()
        dispatcher = ActionDispatcher(tree = tree)
        mapper = MediaItemMapper(packageName = packageName)
        packageValidator = PackageValidator(applicationContext)

        mediaSession = MediaSessionCompat(this, TAG).apply {
            setCallback(SessionCallback())
            setPlaybackState(buildIdlePlaybackState())
            setMetadata(
                buildMetadata(
                    mediaId = BrowseTree.ROOT_ID,
                    title = "HAuto",
                    subtitle = "Bereit (M1 Dummy)",
                    icon = MenuIcon.GARAGE,
                ),
            )
            isActive = true
        }

        sessionToken = mediaSession.sessionToken
    }

    override fun onDestroy() {
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?,
    ): BrowserRoot? {
        if (!packageValidator.isCallerAllowed(clientPackageName, clientUid)) {
            return null
        }

        val extras = Bundle().apply {
            putBoolean(CONTENT_STYLE_SUPPORTED_KEY, true)
            putInt(
                MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
            putInt(
                MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
        }

        return BrowserRoot(BrowseTree.ROOT_ID, extras)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>,
    ) {
        val triggerStats = dispatcher.recordFolderBrowse(parentId)
        if (triggerStats != null && BuildConfig.DEBUG) {
            Log.d(TAG, "onLoadChildren trigger folder=$parentId count=${triggerStats.count} at=${triggerStats.lastTriggeredTime}")
        }

        val children = tree.childrenOf(parentId)
        if (children == null) {
            result.sendResult(mutableListOf())
            return
        }

        val mediaItems = children.map { item ->
            val subtitleOverride = resolveDynamicSubtitle(item)
            mapper.toMediaItem(item, subtitleOverride = subtitleOverride)
        }.toMutableList()

        result.sendResult(mediaItems)
    }

    private fun resolveDynamicSubtitle(item: MenuItem): String? {
        return when (item.id) {
            DummyMenuFactory.TEST_FOLDER_TRIGGER,
            DummyMenuFactory.TEST_FOLDER_TRIGGER_INFO ->
                dispatcher.getBrowseTriggerStats(DummyMenuFactory.TEST_FOLDER_TRIGGER)?.formatSubtitle()
            else -> null
        }
    }

    private inner class SessionCallback : MediaSessionCompat.Callback() {
        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            val id = mediaId?.trim().orEmpty()
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "onPlayFromMediaId mediaId=$id")
            }

            when (val result = dispatcher.dispatchPlay(id)) {
                is ActionDispatcher.DispatchResult.Success -> {
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = result.mediaId,
                            title = result.title,
                            subtitle = result.subtitle,
                            icon = result.icon,
                        ),
                    )
                    mediaSession.setPlaybackState(buildIdlePlaybackState())
                }

                is ActionDispatcher.DispatchResult.Debounced -> {
                    val seconds = ((result.remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = result.mediaId,
                            title = result.title,
                            subtitle = "Bereits ausgelöst (noch ${seconds}s)",
                            icon = result.icon,
                        ),
                    )
                    mediaSession.setPlaybackState(buildIdlePlaybackState())
                }

                is ActionDispatcher.DispatchResult.Error -> {
                    mediaSession.setPlaybackState(buildErrorPlaybackState(result.message))
                }
            }
        }

        override fun onPlay() {
            mediaSession.setPlaybackState(buildIdlePlaybackState())
        }

        override fun onPause() {
            mediaSession.setPlaybackState(buildIdlePlaybackState())
        }

        override fun onStop() {
            mediaSession.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setActions(SUPPORTED_ACTIONS)
                    .setState(PlaybackStateCompat.STATE_STOPPED, 0L, 0f)
                    .build(),
            )
        }
    }

    private fun buildIdlePlaybackState(): PlaybackStateCompat {
        return PlaybackStateCompat.Builder()
            .setActions(SUPPORTED_ACTIONS)
            .setState(PlaybackStateCompat.STATE_PAUSED, 0L, 0f)
            .build()
    }

    private fun buildErrorPlaybackState(message: String): PlaybackStateCompat {
        return PlaybackStateCompat.Builder()
            .setActions(SUPPORTED_ACTIONS)
            .setState(PlaybackStateCompat.STATE_ERROR, 0L, 0f)
            .setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR, message)
            .build()
    }

    private fun buildMetadata(
        mediaId: String,
        title: String,
        subtitle: String,
        icon: MenuIcon,
    ): MediaMetadataCompat {
        val iconUriString = mapper.iconUri(icon).toString()
        return MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, mediaId)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON_URI, iconUriString)
            .putString(MediaMetadataCompat.METADATA_KEY_ART_URI, iconUriString)
            .build()
    }

    companion object {
        private const val TAG = "HAutoMediaService"
        private const val CONTENT_STYLE_SUPPORTED_KEY = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val SUPPORTED_ACTIONS =
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_STOP
    }
}
