@file:Suppress("DEPRECATION") // Intentionally uses androidx.media compat APIs for direct MediaSession callbacks without a dummy player.

package com.wackearl.hauto.service

import com.wackearl.hauto.R
import com.wackearl.hauto.text.ResourceTextSource
import com.wackearl.hauto.text.TextSource
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media.MediaBrowserServiceCompat
import androidx.media.utils.MediaConstants
import com.wackearl.hauto.BuildConfig
import com.wackearl.hauto.action.ActionDispatcher
import com.wackearl.hauto.config.MenuConfigTreeBuilder
import com.wackearl.hauto.config.StatusFormatter
import com.wackearl.hauto.model.BrowseTree
import com.wackearl.hauto.model.DummyMenuFactory
import com.wackearl.hauto.model.MenuIcon
import com.wackearl.hauto.model.MenuItem
import com.wackearl.hauto.network.HaResult
import com.wackearl.hauto.network.HomeAssistantClient
import com.wackearl.hauto.security.PackageValidator
import com.wackearl.hauto.storage.EncryptedSettingsRepository
import com.wackearl.hauto.storage.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class HAutoMediaBrowserService : MediaBrowserServiceCompat() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var packageValidator: PackageValidator
    private lateinit var settingsStore: SettingsStore
    private lateinit var haClient: HomeAssistantClient
    private lateinit var dispatcher: ActionDispatcher
    private lateinit var mapper: MediaItemMapper
    private lateinit var texts: TextSource
    private lateinit var treeBuilder: MenuConfigTreeBuilder
    private lateinit var statusFormatter: StatusFormatter

    @Volatile
    private lateinit var currentTree: BrowseTree

    private val liveStatusSubtitles = ConcurrentHashMap<String, String>()
    private val lastFolderRefreshMs = ConcurrentHashMap<String, Long>()
    private val folderRefreshJobs = ConcurrentHashMap<String, Job>()

    private val settingsChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == EncryptedSettingsRepository.ACTION_SETTINGS_CHANGED) {
                reloadTreeFromSettings(notifyRoot = true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        settingsStore = EncryptedSettingsRepository(applicationContext)
        texts = ResourceTextSource(applicationContext)
        treeBuilder = MenuConfigTreeBuilder(texts)
        statusFormatter = StatusFormatter(texts)
        haClient = HomeAssistantClient(texts)
        mapper = MediaItemMapper(packageName = packageName)
        packageValidator = PackageValidator(applicationContext)
        dispatcher = ActionDispatcher(treeProvider = { currentTree }, texts = texts)

        reloadTreeFromSettings(notifyRoot = false)

        ContextCompat.registerReceiver(
            this,
            settingsChangedReceiver,
            IntentFilter(EncryptedSettingsRepository.ACTION_SETTINGS_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        mediaSession = MediaSessionCompat(this, TAG).apply {
            setCallback(SessionCallback())
            setPlaybackState(buildIdlePlaybackState())
            setMetadata(
                buildMetadata(
                    mediaId = BrowseTree.ROOT_ID,
                    title = "HAuto",
                    subtitle = texts.get(R.string.ready),
                    icon = MenuIcon.GARAGE,
                ),
            )
            isActive = true
        }

        sessionToken = mediaSession.sessionToken
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(settingsChangedReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was not registered.
        }
        serviceScope.cancel()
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

        reloadTreeFromSettings(notifyRoot = false)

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
            Log.d(
                TAG,
                "onLoadChildren trigger folder=$parentId count=${triggerStats.count} at=${triggerStats.lastTriggeredTime}",
            )
        }

        val children = currentTree.childrenOf(parentId)
        if (children == null) {
            result.sendResult(mutableListOf())
            return
        }

        val mediaItems = children.map { item ->
            val subtitleOverride = resolveDynamicSubtitle(item)
            mapper.toMediaItem(item, subtitleOverride = subtitleOverride)
        }.toMutableList()

        result.sendResult(mediaItems)

        val statusChildren = children.filterIsInstance<MenuItem.StatusItem>()
            .filter { it.haTarget != null }
        if (statusChildren.isNotEmpty()) {
            triggerStatusRefreshIfNeeded(parentId, statusChildren)
        }
    }

    private fun reloadTreeFromSettings(notifyRoot: Boolean) {
        val snapshot = settingsStore.loadSnapshot()
        currentTree = treeBuilder.build(
            config = snapshot.menuConfig,
            isConfigured = snapshot.isConfigured,
            showTestTab = snapshot.showTestTab,
        )
        if (notifyRoot) {
            lastFolderRefreshMs.clear()
            notifyChildrenChanged(BrowseTree.ROOT_ID)
        }
    }

    private fun triggerStatusRefreshIfNeeded(
        parentId: String,
        statusItems: List<MenuItem.StatusItem>,
    ) {
        val nowMs = SystemClock.elapsedRealtime()
        val lastMs = lastFolderRefreshMs[parentId] ?: 0L
        if (nowMs - lastMs < STATUS_REFRESH_COOLDOWN_MS) return

        val snapshot = settingsStore.loadSnapshot()
        val token = settingsStore.getToken().orEmpty()
        if (snapshot.primaryUrl.isBlank() || token.isBlank()) return

        lastFolderRefreshMs[parentId] = nowMs
        folderRefreshJobs[parentId]?.cancel()
        folderRefreshJobs[parentId] = serviceScope.launch {
            var changed = false
            val results = statusItems.map { item ->
                val target = item.haTarget!!
                async {
                    val res = haClient.getState(
                        primaryUrl = snapshot.primaryUrl,
                        fallbackUrl = snapshot.fallbackUrl,
                        token = token,
                        entityId = target.entityId,
                    )
                    item to res
                }
            }.awaitAll()

            for ((item, res) in results) {
                val target = item.haTarget ?: continue
                val formatted = when (res) {
                    is HaResult.Success -> statusFormatter.format(
                        rawState = res.data.state,
                        domain = res.data.domain,
                        deviceClass = target.deviceClass ?: res.data.deviceClass,
                        unit = target.unit ?: res.data.unit,
                        customMap = target.valueMap,
                    )

                    is HaResult.Error -> res.message
                }
                val previous = liveStatusSubtitles.put(item.id, formatted)
                if (previous != formatted) {
                    changed = true
                }
            }

            if (changed) {
                notifyChildrenChanged(parentId)
            }
        }
    }

    private fun resolveDynamicSubtitle(item: MenuItem): String? {
        return when (item.id) {
            DummyMenuFactory.TEST_FOLDER_TRIGGER,
            DummyMenuFactory.TEST_FOLDER_TRIGGER_INFO ->
                dispatcher.getBrowseTriggerStats(DummyMenuFactory.TEST_FOLDER_TRIGGER)?.formatSubtitle()

            else -> liveStatusSubtitles[item.id]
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

                is ActionDispatcher.DispatchResult.StatusInfo -> {
                    val currentSubtitle = liveStatusSubtitles[result.mediaId] ?: result.subtitle
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = result.mediaId,
                            title = result.title,
                            subtitle = currentSubtitle,
                            icon = result.icon,
                        ),
                    )
                    mediaSession.setPlaybackState(buildIdlePlaybackState())

                    val target = result.haTarget
                    if (target != null) {
                        refreshSingleStatus(result.mediaId, result.title, result.icon, target)
                    }
                }

                is ActionDispatcher.DispatchResult.HaAction -> {
                    executeHaAction(result)
                }

                is ActionDispatcher.DispatchResult.Debounced -> {
                    val seconds = ((result.remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = result.mediaId,
                            title = result.title,
                            subtitle = texts.get(R.string.status_debounced, seconds),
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

    private fun executeHaAction(action: ActionDispatcher.DispatchResult.HaAction) {
        val snapshot = settingsStore.loadSnapshot()
        val token = settingsStore.getToken().orEmpty()
        if (snapshot.primaryUrl.isBlank() || token.isBlank()) {
            mediaSession.setPlaybackState(
                buildErrorPlaybackState(texts.get(R.string.error_setup_first)),
            )
            return
        }

        mediaSession.setMetadata(
            buildMetadata(
                mediaId = action.mediaId,
                title = action.title,
                subtitle = texts.get(R.string.status_running),
                icon = action.icon,
            ),
        )
        mediaSession.setPlaybackState(buildIdlePlaybackState())

        serviceScope.launch {
            val res = haClient.callService(
                primaryUrl = snapshot.primaryUrl,
                fallbackUrl = snapshot.fallbackUrl,
                token = token,
                domain = action.target.domain,
                service = action.target.service,
                entityId = action.target.entityId,
            )
            when (res) {
                is HaResult.Success -> {
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = action.mediaId,
                            title = action.title,
                            subtitle = dispatcher.formatTriggeredNow(),
                            icon = action.icon,
                        ),
                    )
                    mediaSession.setPlaybackState(buildIdlePlaybackState())
                }

                is HaResult.Error -> {
                    mediaSession.setPlaybackState(buildErrorPlaybackState(res.message))
                }
            }
        }
    }

    private fun refreshSingleStatus(
        mediaId: String,
        title: String,
        icon: MenuIcon,
        target: com.wackearl.hauto.model.HaStatusTarget,
    ) {
        val snapshot = settingsStore.loadSnapshot()
        val token = settingsStore.getToken().orEmpty()
        if (snapshot.primaryUrl.isBlank() || token.isBlank()) return

        serviceScope.launch {
            when (
                val res = haClient.getState(
                    primaryUrl = snapshot.primaryUrl,
                    fallbackUrl = snapshot.fallbackUrl,
                    token = token,
                    entityId = target.entityId,
                )
            ) {
                is HaResult.Success -> {
                    val formatted = statusFormatter.format(
                        rawState = res.data.state,
                        domain = res.data.domain,
                        deviceClass = target.deviceClass ?: res.data.deviceClass,
                        unit = target.unit ?: res.data.unit,
                        customMap = target.valueMap,
                    )
                    liveStatusSubtitles[mediaId] = formatted
                    mediaSession.setMetadata(
                        buildMetadata(
                            mediaId = mediaId,
                            title = title,
                            subtitle = formatted,
                            icon = icon,
                        ),
                    )
                    mediaSession.setPlaybackState(buildIdlePlaybackState())
                }

                is HaResult.Error -> {
                    mediaSession.setPlaybackState(buildErrorPlaybackState(res.message))
                }
            }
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
        private const val STATUS_REFRESH_COOLDOWN_MS = 5_000L
        private const val SUPPORTED_ACTIONS =
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_STOP
    }
}
