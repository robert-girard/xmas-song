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
    )

    internal interface Player {
        fun prepareAsync()
        fun start()
        fun pause()
        fun release()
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

    fun snapshot() = Snapshot(trackIndex, wantsPlayback, phase)

    fun cueFirst() {
        trackIndex = 0
        wantsPlayback = false
        prepareCurrent()
    }

    /** Returns false without changing state for malformed, unknown, or retired values. */
    fun acceptCommand(bytes: ByteArray): Boolean {
        if (bytes.size != 1) return false
        when (bytes[0]) {
            PLAY_PAUSE -> toggle()
            NEXT -> next()
            STOP -> stopAndCueFirst()
            else -> return false
        }
        return true
    }

    fun toggle() {
        wantsPlayback = !wantsPlayback
        val current = player
        if (phase == Phase.PREPARED && current != null) {
            try {
                if (wantsPlayback) current.start() else current.pause()
            } catch (e: Exception) {
                onError("Could not apply playback command: ${e.message}")
            }
        } else if (wantsPlayback && current == null) {
            prepareCurrent()
        }
        publish()
    }

    fun next() {
        trackIndex = (trackIndex + 1) % trackCount
        prepareCurrent()
    }

    fun stopAndCueFirst() {
        trackIndex = 0
        wantsPlayback = false
        prepareCurrent()
    }

    fun dispose() {
        generation++
        val retired = player
        player = null
        phase = Phase.IDLE
        wantsPlayback = false
        if (retired != null) safelyRelease(retired)
        publish()
    }

    private fun prepareCurrent() {
        generation++
        val currentGeneration = generation
        val retired = player
        player = null
        phase = Phase.PREPARING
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
                        } catch (e: Exception) {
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
                    if (!safelyRelease(completedPlayer)) return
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
