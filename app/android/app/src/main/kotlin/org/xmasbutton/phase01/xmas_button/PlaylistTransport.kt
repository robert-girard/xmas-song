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
        if (disposed) return false
        when (ButtonCommandDecoder.decode(bytes)) {
            ButtonCommand.PLAY_PAUSE -> toggle()
            ButtonCommand.NEXT -> next()
            ButtonCommand.STOP -> stopAndCueFirst()
            null -> return false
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
                retireAfterCommandFailure(current, "Could not start bundled track: ${e.message}")
            }
        } else if (phase == Phase.IDLE || current == null && phase != Phase.PREPARING) {
            return prepareCurrent()
        }
        publish()
        return wantsPlayback
    }

    fun pause() {
        wantsPlayback = false
        val current = player
        if (confirmedPlaying && current != null) {
            lastPositionMs = runCatching { current.currentPositionMs() }.getOrDefault(lastPositionMs)
            try {
                current.pause()
            } catch (e: Exception) {
                retireAfterCommandFailure(current, "Could not pause bundled track: ${e.message}")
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

    private fun prepareCurrent(): Boolean {
        if (disposed) return false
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
            return false
        }
        if (currentGeneration != generation) return false
        publish()

        var candidate: Player? = null
        try {
            val replacement = playerFactory.create(trackIndex, object : PlayerCallbacks {
                override fun prepared() {
                    if (!isCurrent(currentGeneration)) return
                    phase = Phase.PREPARED
                    if (wantsPlayback) {
                        try {
                            player?.start() ?: throw IllegalStateException("Player was retired before playback started")
                            confirmedPlaying = true
                        } catch (e: Exception) {
                            retireAfterCommandFailure(player, "Could not start bundled track: ${e.message}")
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
            return currentGeneration == generation
        } catch (e: Exception) {
            val failedPlayer = candidate
            player = null
            phase = Phase.IDLE
            wantsPlayback = false
            confirmedPlaying = false
            safelyRelease(failedPlayer)
            if (currentGeneration != generation) return false
            publish()
            onError("Could not prepare bundled track: ${e.message}")
            return false
        }
    }

    private fun retireAfterCommandFailure(failed: Player?, message: String) {
        if (failed == null || player !== failed) return
        player = null
        phase = Phase.IDLE
        wantsPlayback = false
        confirmedPlaying = false
        safelyRelease(failed)
        publish()
        onError(message)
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
    private val dispatch: (ButtonCommand) -> Boolean,
) {
    fun onNotification(characteristic: java.util.UUID, value: ByteArray): Boolean {
        if (!isCurrentSession() || characteristic != expectedCharacteristic) return false
        val command = ButtonCommandDecoder.decode(value.copyOf()) ?: return false
        return dispatch(command)
    }
}

internal enum class ButtonCommand { PLAY_PAUSE, NEXT, STOP }

/** The same opcode decoder is used by the service's GATT path and transport tests. */
internal object ButtonCommandDecoder {
    fun decode(bytes: ByteArray): ButtonCommand? {
        if (bytes.size != 1) return null
        return when (bytes[0]) {
            0x01.toByte() -> ButtonCommand.PLAY_PAUSE
            0x02.toByte() -> ButtonCommand.NEXT
            0x04.toByte() -> ButtonCommand.STOP
            else -> null
        }
    }
}

/** Service and JVM tests share this focus-injected, serialized button transition. */
internal object ButtonCommandRouter {
    fun dispatch(
        command: ButtonCommand,
        transport: PlaylistTransport,
        play: () -> Boolean = transport::play,
    ): Boolean = when (command) {
        ButtonCommand.PLAY_PAUSE -> if (transport.snapshot().wantsPlayback) {
            transport.pause()
            true
        } else play()
        ButtonCommand.NEXT -> { transport.next(); true }
        ButtonCommand.STOP -> { transport.stopAndCueFirst(); true }
    }
}

/** Routes legacy service actions through the exact media publication that created them. */
internal object MediaCommandRouter {
    enum class Action { PLAY, PAUSE, NEXT }

    fun route(
        actionName: String?,
        eventSession: String?,
        currentSession: String?,
        dispatch: (Action) -> Unit,
    ): Boolean {
        val action = when (actionName) {
            "org.xmasbutton.phase01.media.PLAY" -> Action.PLAY
            "org.xmasbutton.phase01.media.PAUSE" -> Action.PAUSE
            "org.xmasbutton.phase01.media.NEXT" -> Action.NEXT
            else -> return false
        }
        if (eventSession != null && eventSession == currentSession) dispatch(action)
        return true
    }
}

/** Deterministic projection shared by legacy notification actions and API 33+ session state. */
internal object MediaControlProjection {
    enum class Playback { INACTIVE, PLAYING }
    enum class SessionAction { PLAY, PAUSE, NEXT }

    fun playback(playing: Boolean) = if (playing) Playback.PLAYING else Playback.INACTIVE

    fun notificationActions(playing: Boolean): List<MediaCommandRouter.Action> = listOf(
        if (playing) MediaCommandRouter.Action.PAUSE else MediaCommandRouter.Action.PLAY,
        MediaCommandRouter.Action.NEXT,
    )

    fun sessionActions(playing: Boolean): Set<SessionAction> = setOf(
        if (playing) SessionAction.PAUSE else SessionAction.PLAY,
        SessionAction.NEXT,
    )
}

/** Identity of the current audio-focus request; retired callbacks cannot stop newer playback. */
internal class AudioFocusIdentity {
    private var nextId = 0L
    var activeId: Long? = null
        private set

    fun begin(): Long = (++nextId).also { activeId = it }
    fun isCurrent(id: Long) = activeId == id
    fun dispatch(id: Long, callback: () -> Unit): Boolean {
        if (!isCurrent(id)) return false
        callback()
        return true
    }
    fun retire() { activeId = null }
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
