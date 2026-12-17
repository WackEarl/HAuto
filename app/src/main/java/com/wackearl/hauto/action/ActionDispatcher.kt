package com.wackearl.hauto.action

import com.wackearl.hauto.model.BrowseTree
import com.wackearl.hauto.model.DummyMenuFactory
import com.wackearl.hauto.model.MenuItem
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

class ActionDispatcher(
    private val tree: BrowseTree,
    private val debouncer: ActionDebouncer = ActionDebouncer(),
    private val clock: Clock = Clock.systemDefaultZone(),
    /** Monotonic time source for debouncing; wall-clock changes must not affect it. */
    private val monotonicMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private val browseTriggerStats = ConcurrentHashMap<String, BrowseTriggerStats>()

    fun dispatchPlay(mediaId: String): DispatchResult {
        val item = tree.findById(mediaId)
            ?: return DispatchResult.Error(
                mediaId = mediaId,
                errorCode = ERROR_UNKNOWN_ITEM,
                message = "Unbekannter Eintrag",
            )

        return when (item) {
            is MenuItem.Folder -> DispatchResult.Error(
                mediaId = mediaId,
                errorCode = ERROR_NOT_PLAYABLE,
                message = "Ordner kann nicht direkt abgespielt werden",
            )

            is MenuItem.StatusItem -> {
                val stats = if (item.id == DummyMenuFactory.TEST_FOLDER_TRIGGER_INFO) {
                    browseTriggerStats[DummyMenuFactory.TEST_FOLDER_TRIGGER]
                } else {
                    null
                }
                val subtitle = stats?.formatSubtitle() ?: item.subtitle
                DispatchResult.Success(
                    mediaId = item.id,
                    title = item.title,
                    subtitle = subtitle,
                    icon = item.icon,
                )
            }

            is MenuItem.ActionItem -> {
                val nowMs = monotonicMs()
                when (val acquire = debouncer.tryAcquire(item.actionId, nowMs)) {
                    is ActionDebouncer.AcquireResult.Debounced -> DispatchResult.Debounced(
                        mediaId = item.id,
                        title = item.title,
                        remainingMs = acquire.remainingMs,
                        icon = item.icon,
                    )

                    ActionDebouncer.AcquireResult.Allowed -> {
                        if (item.actionId == DummyMenuFactory.TEST_ACTION_ERROR) {
                            DispatchResult.Error(
                                mediaId = item.id,
                                errorCode = ERROR_SIMULATED,
                                message = "Testfehler: Keine Verbindung zu HA (Dummy)",
                            )
                        } else {
                            val hhmm = HH_MM_FORMATTER.format(clock.instant().atZone(clock.zone))
                            DispatchResult.Success(
                                mediaId = item.id,
                                title = item.title,
                                subtitle = "ausgelöst $hhmm",
                                icon = item.icon,
                            )
                        }
                    }
                }
            }
        }
    }

    fun recordFolderBrowse(folderId: String): BrowseTriggerStats? {
        val folder = tree.findById(folderId) as? MenuItem.Folder ?: return null
        if (!folder.triggerOnBrowse) return null

        val hhmmss = HH_MM_SS_FORMATTER.format(clock.instant().atZone(clock.zone))
        return browseTriggerStats.compute(folderId) { _, prev ->
            BrowseTriggerStats(
                count = (prev?.count ?: 0) + 1,
                lastTriggeredTime = hhmmss,
            )
        }
    }

    fun getBrowseTriggerStats(folderId: String): BrowseTriggerStats? = browseTriggerStats[folderId]

    data class BrowseTriggerStats(
        val count: Int,
        val lastTriggeredTime: String,
    ) {
        fun formatSubtitle(): String = "onLoadChildren: ${count}x ($lastTriggeredTime)"
    }

    sealed interface DispatchResult {
        data class Success(
            val mediaId: String,
            val title: String,
            val subtitle: String,
            val icon: com.wackearl.hauto.model.MenuIcon,
        ) : DispatchResult

        data class Debounced(
            val mediaId: String,
            val title: String,
            val remainingMs: Long,
            val icon: com.wackearl.hauto.model.MenuIcon,
        ) : DispatchResult

        data class Error(
            val mediaId: String,
            val errorCode: Int,
            val message: String,
        ) : DispatchResult
    }

    companion object {
        const val ERROR_UNKNOWN_ITEM: Int = 1
        const val ERROR_NOT_PLAYABLE: Int = 2
        const val ERROR_SIMULATED: Int = 3

        private val HH_MM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private val HH_MM_SS_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}
