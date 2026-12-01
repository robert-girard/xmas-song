package org.xmasbutton.phase01.xmas_button

/** Platform-independent command and playlist state owner. All calls and player callbacks
 * are serialized by the owning service on its main looper. */
internal class PlaylistTransport(
    private val trackCount: Int,
    private val playerFactory: PlayerFactory,
    private val onChanged: (Snapshot) -> Unit = {},
    private val onError: (String) -> Unit = {},
) {
    init {
        require(trackCount > 0)
    }

    internal enum class Phase { IDLE, PREPARING, PREPARED }

    internal data class Snapshot(
        val trackIndex: Int,
        val wantsPlayback: Boolean,
        val phase: Phase,
        val confirmedPlaying: Boolean = false,
        val positionMs: Long = 0L,
    )

    internal interface Player {
        fun prepareAsync()
        fun start()
        fun pause()
        fun release()
        fun currentPositionMs(): Long = 0L
    }

    internal interface PlayerCallbacks {
        fun prepared()
        fun completed()
        fun failed(message: String)
    }

    internal fun interface PlayerFactory {
        fun create(trackIndex: Int, callbacks: PlayerCallbacks): Player
    }

    private var trackIndex = 0
    private var wantsPlayback = false
    private var phase = Phase.IDLE
    private var player: Player? = null
    private var generation = 0L
    private var confirmedPlaying = false
    private var lastPositionMs = 0L
    private var disposed = false

    fun snapshot(): Snapshot {
        val position = if (confirmedPlaying) {
            runCatching { player?.currentPositionMs() ?: lastPositionMs }.getOrDefault(lastPositionMs)
        } else lastPositionMs
        return Snapshot(trackIndex, wantsPlayback, phase, confirmedPlaying, position)
    }

    fun cueFirst() {
        trackIndex = 0
        wantsPlayback = false
        prepareCurrent()
    }

    /** Returns false without changing state for malformed, unknown, or retired values. */
    fun acceptCommand(bytes: ByteArray): Boolean {
        if (disposed || bytes.size != 1) return false
        when (bytes[0]) {
            PLAY_PAUSE -> toggle()
            NEXT -> next()
            STOP -> stopAndCueFirst()
            else -> return false
        }
        return true
    }

    fun toggle() {
        if (wantsPlayback) pause() else play()
    }

    fun play(): Boolean {
        if (disposed) return false
        wantsPlayback = true
        val current = player
        if (phase == Phase.PREPARED && current != null) {
            try {
                current.start()
                confirmedPlaying = true
            } catch (e: Exception) {
                wantsPlayback = false
                confirmedPlaying = false
                onError("Could not apply playback command: ${e.message}")
            }
        } else if (phase == Phase.IDLE || current == null && phase != Phase.PREPARING) {
            prepareCurrent()
            return true
        }
        publish()
        return wantsPlayback
    }

    fun pause() {
        wantsPlayback = false
        val current = player
        if (confirmedPlaying && current != null) {
            try {
                lastPositionMs = current.currentPositionMs()
                current.pause()
            } catch (e: Exception) {
                onError("Could not apply playback command: ${e.message}")
            }
        }
        confirmedPlaying = false
        publish()
    }

    fun select(index: Int): Boolean {
        if (disposed || index !in 0 until trackCount) return false
        trackIndex = index
        lastPositionMs = 0L
        confirmedPlaying = false
        prepareCurrent()
        return true
    }

    fun next() {
        trackIndex = (trackIndex + 1) % trackCount
        lastPositionMs = 0L
        confirmedPlaying = false
        prepareCurrent()
    }

    fun stopAndCueFirst() {
        trackIndex = 0
        wantsPlayback = false
        lastPositionMs = 0L
        confirmedPlaying = false
        prepareCurrent()
    }

    fun dispose() {
        generation++
        disposed = true
        val retired = player
        player = null
        phase = Phase.IDLE
        wantsPlayback = false
        confirmedPlaying = false
        lastPositionMs = 0L
        if (retired != null) safelyRelease(retired)
        publish()
    }

    private fun prepareCurrent() {
        if (disposed) return
        generation++
        val currentGeneration = generation
        val retired = player
        player = null
        phase = Phase.PREPARING
        confirmedPlaying = false
        if (retired != null && !safelyRelease(retired)) {
            if (currentGeneration == generation) {
                phase = Phase.IDLE
                wantsPlayback = false
                publish()
            }
            return
        }
        if (currentGeneration != generation) return
        publish()

        var candidate: Player? = null
        try {
            val replacement = playerFactory.create(trackIndex, object : PlayerCallbacks {
                override fun prepared() {
                    if (!isCurrent(currentGeneration)) return
                    phase = Phase.PREPARED
                    if (wantsPlayback) {
                        try {
                            player?.start()
                            confirmedPlaying = true
                        } catch (e: Exception) {
                            wantsPlayback = false
                            confirmedPlaying = false
                            onError("Could not start bundled track: ${e.message}")
                        }
                    }
                    publish()
                }

                override fun completed() {
                    if (!isCurrent(currentGeneration)) return
                    val finishedLastTrack = trackIndex == trackCount - 1
                    val completedPlayer = player
                    player = null
                    phase = Phase.IDLE
                    confirmedPlaying = false
                    lastPositionMs = 0L
                    if (!safelyRelease(completedPlayer)) {
                        publish()
                        return
                    }
                    if (currentGeneration != generation) return
                    if (finishedLastTrack) {
                        trackIndex = 0
                        wantsPlayback = false
                    } else {
                        trackIndex++
                    }
                    prepareCurrent()
                }

                override fun failed(message: String) {
                    if (!isCurrent(currentGeneration)) return
                    val failedPlayer = player
                    player = null
                    phase = Phase.IDLE
                    wantsPlayback = false
                    confirmedPlaying = false
                    safelyRelease(failedPlayer)
                    publish()
                    onError(message)
                }
            })
            candidate = replacement
            player = replacement
            replacement.prepareAsync()
        } catch (e: Exception) {
            val failedPlayer = candidate
            player = null
            if (!safelyRelease(failedPlayer)) return
            if (currentGeneration != generation) return
            phase = Phase.IDLE
            wantsPlayback = false
            confirmedPlaying = false
            publish()
            onError("Could not prepare bundled track: ${e.message}")
        }
    }

    private fun isCurrent(expectedGeneration: Long): Boolean =
        expectedGeneration == generation && player != null

    private fun safelyRelease(retired: Player?): Boolean {
        try {
            retired?.release()
            return true
        } catch (e: Exception) {
            onError("Could not release bundled track: ${e.message}")
            return false
        }
    }

    private fun publish() = onChanged(snapshot())

    private companion object {
        const val PLAY_PAUSE = 0x01.toByte()
        const val NEXT = 0x02.toByte()
        const val STOP = 0x04.toByte()
    }
}

/** A new preparation attempt supersedes a previously displayed player failure. */
internal object PlayerErrorProjection {
    fun forPhase(phase: PlaylistTransport.Phase, currentError: String?): String? =
        if (phase == PlaylistTransport.Phase.PREPARING) null else currentError
}

/** Shared gate used by both Android notification callback overloads. */
internal class GattCommandDispatcher(
    private val expectedCharacteristic: java.util.UUID,
    private val isCurrentSession: () -> Boolean,
    private val dispatch: (ByteArray) -> Boolean,
) {
    fun onNotification(characteristic: java.util.UUID, value: ByteArray): Boolean {
        if (!isCurrentSession() || characteristic != expectedCharacteristic) return false
        return dispatch(value.copyOf())
    }
}

/** Routes API 28-32 service notification actions and MediaSession callbacks through one seam. */
internal object MediaCommandRouter {
    enum class Action { PLAY, PAUSE, NEXT }

    fun route(
        actionName: String?,
        eventSession: Int,
        currentSession: Int,
        dispatch: (Action) -> Unit,
    ): Boolean {
        val action = when (actionName) {
            "org.xmasbutton.phase01.media.PLAY" -> Action.PLAY
            "org.xmasbutton.phase01.media.PAUSE" -> Action.PAUSE
            "org.xmasbutton.phase01.media.NEXT" -> Action.NEXT
            else -> return false
        }
        if (eventSession == currentSession) dispatch(action)
        return true
    }
}

/** Deterministic projection shared by legacy notification actions and API 33+ session state. */
internal object MediaControlProjection {
    enum class Playback { INACTIVE, PLAYING }

    fun playback(playing: Boolean) = if (playing) Playback.PLAYING else Playback.INACTIVE

    fun notificationActions(playing: Boolean): List<MediaCommandRouter.Action> = listOf(
        if (playing) MediaCommandRouter.Action.PAUSE else MediaCommandRouter.Action.PLAY,
        MediaCommandRouter.Action.NEXT,
    )

    fun sessionActionNames(playing: Boolean): Set<String> = setOf(
        if (playing) "pause" else "play",
        "next",
    )
}

internal object AudioFocusPolicy {
    enum class Change { GAIN, LOSS, TRANSIENT_LOSS, TRANSIENT_LOSS_CAN_DUCK, OTHER }

    fun shouldPause(change: Change) = when (change) {
        Change.LOSS, Change.TRANSIENT_LOSS, Change.TRANSIENT_LOSS_CAN_DUCK -> true
        Change.GAIN, Change.OTHER -> false
    }
}

/** Native catalog is independent of BLE setup, so the app can render its ordered cue list first. */
internal object BundledPlaylistCatalog {
    val titles = listOf("Jingle Bells", "Deck the Halls")

    fun snapshot() = titles.mapIndexed { index, title -> mapOf("index" to index, "title" to title) }
}
