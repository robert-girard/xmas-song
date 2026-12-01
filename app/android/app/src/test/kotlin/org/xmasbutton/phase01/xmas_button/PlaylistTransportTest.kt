package org.xmasbutton.phase01.xmas_button

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaylistTransportTest {
    @Test
    fun startingANewPreparationClearsOnlyTheSupersededTrackError() {
        assertNull(
            PlayerErrorProjection.forPhase(
                PlaylistTransport.Phase.PREPARING,
                "previous track failed",
            ),
        )
        assertEquals(
            "current track failed",
            PlayerErrorProjection.forPhase(
                PlaylistTransport.Phase.IDLE,
                "current track failed",
            ),
        )
    }

    @Test
    fun nativeCatalogIsAvailableBeforeSetupAndTransportRejectsAnEmptyCatalog() {
        assertEquals(
            listOf("Jingle Bells", "Deck the Halls"),
            BundledPlaylistCatalog.snapshot().map { it["title"] },
        )
        assertThrows(IllegalArgumentException::class.java) {
            PlaylistTransport(0, FakeFactory())
        }
    }

    @Test
    fun disposedPlayReturnsUnavailableWithoutCreatingAPlayer() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        transport.dispose()

        assertFalse(transport.play())
        assertEquals(1, factory.players.size)
        assertFalse(transport.snapshot().wantsPlayback)
    }

    @Test
    fun selectingPausedTrackWaitsForPlayAndPauseResumesAtCurrentPosition() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()

        assertTrue(transport.select(1)) // D-01: cue while paused.
        assertEquals(1, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        val selected = factory.players[1]
        selected.callbacks.prepared()
        assertEquals(0, selected.starts)

        assertTrue(transport.acceptCommand(byteArrayOf(0x01))) // Connected button short press.
        assertEquals(1, selected.starts)
        selected.positionMs = 8_765
        transport.pause()
        assertEquals(8_765L, transport.snapshot().positionMs) // D-07.
        assertEquals(1, transport.snapshot().trackIndex)
        assertTrue(transport.acceptCommand(byteArrayOf(0x01))) // Locked short press resumes this player.
        assertEquals(2, selected.starts)
        assertEquals(8_765L, transport.snapshot().positionMs)
        assertEquals(2, factory.players.size)
    }

    @Test
    fun systemPlayActionAndButtonCommandEachReachOneTransportTransition() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        var transitions = 0

        assertTrue(MediaCommandRouter.route(
            "org.xmasbutton.phase01.media.PLAY", "media-publication-7", "media-publication-7",
        ) { action ->
            assertEquals(MediaCommandRouter.Action.PLAY, action)
            transitions++
            transport.play()
        })
        assertEquals(1, transitions)
        assertEquals(1, factory.players[0].starts)

        transport.acceptCommand(byteArrayOf(0x01))
        assertEquals(1, factory.players[0].pauses)
        assertEquals(1, transitions)
    }

    @Test
    fun selectingDuringPlaybackContinuesFromSelectedSongBeginning() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.play()

        assertTrue(transport.select(1)) // D-02.
        assertTrue(transport.snapshot().wantsPlayback)
        val selected = factory.players[1]
        selected.callbacks.prepared()
        assertTrue(transport.snapshot().confirmedPlaying)
        assertEquals(1, selected.starts)
        assertEquals(0L, transport.snapshot().positionMs)
    }

    @Test
    fun selectingTheCurrentSongDuringPlaybackRestartsItFromTheBeginning() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.play()

        assertTrue(transport.select(0)) // D-02 also applies to the already selected row.
        assertEquals(0, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)
        val restarted = factory.players[1]
        restarted.callbacks.prepared()
        assertEquals(1, restarted.starts)
        assertEquals(0L, transport.snapshot().positionMs)
    }

    @Test
    fun stalePreparedCallbackCannotReplaceNewerSelectionOrPlayIntent() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val retired = factory.players[0]
        transport.select(1)
        val current = factory.players[1]

        retired.callbacks.prepared()
        assertEquals(1, transport.snapshot().trackIndex)
        assertEquals(0, retired.starts)
        current.callbacks.prepared()
        assertEquals(1, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(0, current.starts)
    }

    @Test
    fun legacyAndSessionActionsDispatchOnlyForCurrentMediaSession() {
        val dispatched = mutableListOf<MediaCommandRouter.Action>()
        val dispatch: (MediaCommandRouter.Action) -> Unit = { dispatched.add(it) }

        assertTrue(MediaCommandRouter.route(
            "org.xmasbutton.phase01.media.PLAY", "old-publication", "new-publication", dispatch,
        )) // API 28-32 explicit action is recognized before setup-attempt checks.
        assertTrue(dispatched.isEmpty()) // Stale notification must be ignored.
        assertTrue(MediaCommandRouter.route(
            "org.xmasbutton.phase01.media.NEXT", "new-publication", "new-publication", dispatch,
        ))
        assertEquals(listOf(MediaCommandRouter.Action.NEXT), dispatched)
        assertFalse(MediaCommandRouter.route("unknown", "new-publication", "new-publication", dispatch))
        assertEquals(1, dispatched.size) // One transition per accepted event.
    }

    @Test
    fun mediaProjectionPublishesPlayPauseAndNextButNeverStop() {
        assertEquals(
            listOf(MediaCommandRouter.Action.PAUSE, MediaCommandRouter.Action.NEXT),
            MediaControlProjection.notificationActions(playing = true),
        ) // API 28-32 MediaStyle actions.
        assertEquals(
            listOf(MediaCommandRouter.Action.PLAY, MediaCommandRouter.Action.NEXT),
            MediaControlProjection.notificationActions(playing = false),
        )
        assertEquals(setOf(MediaControlProjection.SessionAction.PAUSE, MediaControlProjection.SessionAction.NEXT), MediaControlProjection.sessionActions(playing = true)) // API 33+ production projection.
        assertEquals(setOf(MediaControlProjection.SessionAction.PLAY, MediaControlProjection.SessionAction.NEXT), MediaControlProjection.sessionActions(playing = false))
        assertEquals(MediaControlProjection.Playback.PLAYING, MediaControlProjection.playback(true))
        assertEquals(MediaControlProjection.Playback.INACTIVE, MediaControlProjection.playback(false))
    }

    @Test
    fun audioFocusLossPausesThroughTheTransportButGainDoesNotInventAPlay() {
        assertFalse(AudioFocusPolicy.shouldPause(AudioFocusPolicy.Change.GAIN))
        assertFalse(AudioFocusPolicy.shouldPause(AudioFocusPolicy.Change.OTHER))
        listOf(
            AudioFocusPolicy.Change.LOSS,
            AudioFocusPolicy.Change.TRANSIENT_LOSS,
            AudioFocusPolicy.Change.TRANSIENT_LOSS_CAN_DUCK,
        ).forEach { assertTrue(AudioFocusPolicy.shouldPause(it)) }
    }

    @Test
    fun retiredAudioFocusLossCannotPausePlaybackFromANewerRequest() {
        val identity = AudioFocusIdentity()
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val oldRequest = identity.begin()
        assertTrue(transport.play()) // Pending intent while the track prepares.
        identity.retire()
        val currentRequest = identity.begin()

        assertFalse(identity.dispatch(oldRequest) { transport.pause() })
        assertTrue(transport.snapshot().wantsPlayback)
        assertTrue(identity.isCurrent(currentRequest))
        assertTrue(identity.dispatch(currentRequest) { transport.pause() })
        assertFalse(transport.snapshot().wantsPlayback)
    }

    @Test
    fun sharedGattDecoderAndRouterDriveTheFocusAwareTransportTransition() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val expected = UUID.fromString("2206a557-99b7-4176-98f4-d066c053335e")
        var focusRequests = 0
        val dispatcher = GattCommandDispatcher(expected, { true }) { command ->
            ButtonCommandRouter.dispatch(command, transport) {
                focusRequests++
                transport.play()
            }
        }

        assertTrue(dispatcher.onNotification(expected, byteArrayOf(0x01)))
        assertEquals(1, focusRequests)
        assertTrue(transport.snapshot().wantsPlayback)
        assertEquals(ButtonCommand.NEXT, ButtonCommandDecoder.decode(byteArrayOf(0x02)))
        assertNull(ButtonCommandDecoder.decode(byteArrayOf(0x02, 0x00)))
    }

    @Test
    fun supportedCommandsToggleAdvanceAndStopExactlyOnce() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()

        assertTrue(transport.acceptCommand(byteArrayOf(0x01)))
        assertTrue(transport.snapshot().wantsPlayback)
        assertEquals(1, factory.players[0].starts)
        assertTrue(transport.acceptCommand(byteArrayOf(0x01)))
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(1, factory.players[0].pauses)

        assertTrue(transport.acceptCommand(byteArrayOf(0x02)))
        assertEquals(1, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        factory.players[1].callbacks.prepared()
        assertEquals(0, factory.players[1].starts)

        assertTrue(transport.acceptCommand(byteArrayOf(0x04)))
        assertEquals(0, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(3, factory.players.size)
    }

    @Test
    fun malformedUnknownAndRetiredPayloadsDoNotMutateTransport() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val before = transport.snapshot()

        listOf(
            byteArrayOf(),
            byteArrayOf(0x01, 0x02),
            byteArrayOf(0x03),
            byteArrayOf(0x05),
            byteArrayOf(0x7f),
        ).forEach { payload ->
            assertFalse(transport.acceptCommand(payload))
            assertEquals(before, transport.snapshot())
        }
        assertEquals(1, factory.players.size)
    }

    @Test
    fun nextWhilePlayingStartsSelectedTrackAndWrapsInOrder() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.acceptCommand(byteArrayOf(0x01))

        transport.acceptCommand(byteArrayOf(0x02))
        assertEquals(1, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)
        factory.players[1].callbacks.prepared()
        assertEquals(1, factory.players[1].starts)

        transport.acceptCommand(byteArrayOf(0x02))
        assertEquals(0, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)
        factory.players[2].callbacks.prepared()
        assertEquals(1, factory.players[2].starts)
    }

    @Test
    fun stopDuringPreparationWinsAndRetiredCallbacksCannotRestart() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val first = factory.players[0]
        transport.acceptCommand(byteArrayOf(0x02))
        val next = factory.players[1]
        transport.acceptCommand(byteArrayOf(0x04))
        val stopped = factory.players[2]

        first.callbacks.prepared()
        next.callbacks.prepared()
        next.callbacks.completed()
        assertEquals(0, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(0, first.starts)
        assertEquals(0, next.starts)
        assertEquals(3, factory.players.size)

        stopped.callbacks.prepared()
        assertEquals(0, stopped.starts)
        transport.acceptCommand(byteArrayOf(0x01))
        assertEquals(1, stopped.starts)
    }

    @Test
    fun repeatedNextDuringPreparationPreservesOrderAndLatestIntent() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(3, factory)
        transport.cueFirst()
        transport.acceptCommand(byteArrayOf(0x01))
        transport.acceptCommand(byteArrayOf(0x02))
        val firstNext = factory.players[1]
        transport.acceptCommand(byteArrayOf(0x02))
        val secondNext = factory.players[2]
        transport.acceptCommand(byteArrayOf(0x02))
        val thirdNext = factory.players[3]

        firstNext.callbacks.prepared()
        secondNext.callbacks.prepared()
        assertEquals(0, firstNext.starts)
        assertEquals(0, secondNext.starts)
        assertEquals(0, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)

        thirdNext.callbacks.prepared()
        assertEquals(1, thirdNext.starts)
        thirdNext.callbacks.completed()
        assertEquals(1, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)
    }

    @Test
    fun naturalCompletionAdvancesAndLastTrackCuesFirstSilently() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.acceptCommand(byteArrayOf(0x01))
        factory.players[0].callbacks.completed()
        assertEquals(1, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().wantsPlayback)
        factory.players[1].callbacks.prepared()
        assertEquals(1, factory.players[1].starts)

        factory.players[1].callbacks.completed()
        assertEquals(0, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        val firstCueAgain = factory.players[2]
        firstCueAgain.callbacks.prepared()
        assertEquals(0, firstCueAgain.starts)
    }

    @Test
    fun delayedCompletionAfterPauseKeepsNextTrackSilent() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.acceptCommand(byteArrayOf(0x01))
        transport.acceptCommand(byteArrayOf(0x01))

        factory.players[0].callbacks.completed()

        assertEquals(1, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        factory.players[1].callbacks.prepared()
        assertEquals(0, factory.players[1].starts)
    }

    @Test
    fun gattDispatcherRejectsStaleSessionAndWrongCharacteristic() {
        val expected = UUID.fromString("2206a557-99b7-4176-98f4-d066c053335e")
        val other = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        var current = true
        val dispatcher = GattCommandDispatcher(expected, { current }) {
            ButtonCommandRouter.dispatch(it, transport) { transport.play() }
        }

        assertFalse(dispatcher.onNotification(other, byteArrayOf(0x01)))
        current = false
        assertFalse(dispatcher.onNotification(expected, byteArrayOf(0x01)))
        assertEquals(PlaylistTransport.Snapshot(0, false, PlaylistTransport.Phase.PREPARING), transport.snapshot())
        assertEquals(1, factory.players.size)
    }

    @Test
    fun gattDispatcherUsesProductionDecoderForCurrentCharacteristic() {
        val expected = UUID.fromString("2206a557-99b7-4176-98f4-d066c053335e")
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        var current = true
        val dispatcher = GattCommandDispatcher(expected, { current }) {
            ButtonCommandRouter.dispatch(it, transport) { transport.play() }
        }
        val payload = byteArrayOf(0x02)

        assertTrue(dispatcher.onNotification(expected, payload))
        assertEquals(1, transport.snapshot().trackIndex)
        assertEquals(2, factory.players.size)
    }

    @Test
    fun failedAsyncPreparationReleasesThePlayer() {
        val factory = FakeFactory().apply { failNextPrepare = true }
        val transport = PlaylistTransport(2, factory)

        transport.cueFirst()

        assertEquals(1, factory.players.single().releases)
        assertEquals(PlaylistTransport.Snapshot(0, false, PlaylistTransport.Phase.IDLE), transport.snapshot())
    }

    @Test
    fun synchronousPreparationFailureReturnsRejectedPlayAndPreservesSelectedTrack() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        factory.players.single().callbacks.prepared()
        assertTrue(transport.select(1))
        factory.players.last().callbacks.failed("initial decoder failure")
        factory.failNextPrepare = true

        assertFalse(transport.play())
        assertEquals(1, transport.snapshot().trackIndex)
        assertEquals(PlaylistTransport.Phase.IDLE, transport.snapshot().phase)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(1, factory.players.last().releases)
    }

    @Test
    fun thrownStartRetiresBrokenPlayerAndPlayCanCreateAReplacement() {
        val factory = FakeFactory()
        val errors = mutableListOf<String>()
        val transport = PlaylistTransport(2, factory, onError = errors::add)
        transport.cueFirst()
        val failed = factory.players.single()
        failed.callbacks.prepared()
        failed.failOnStart = true

        assertFalse(transport.play())
        assertEquals(1, failed.releases)
        assertEquals(PlaylistTransport.Phase.IDLE, transport.snapshot().phase)
        assertFalse(transport.snapshot().wantsPlayback)
        assertTrue(errors.any { it.startsWith("Could not start bundled track") })

        assertTrue(transport.play())
        val retry = factory.players.last()
        retry.callbacks.prepared()
        assertTrue(transport.snapshot().confirmedPlaying)
        assertEquals(1, retry.starts)
    }

    @Test
    fun positionReadFailureDoesNotSkipPauseCall() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        val player = factory.players.single()
        player.callbacks.prepared()
        assertTrue(transport.play())
        player.failOnPositionRead = true

        transport.pause()

        assertEquals(1, player.pauses)
        assertFalse(transport.snapshot().confirmedPlaying)
        assertEquals(PlaylistTransport.Phase.PREPARED, transport.snapshot().phase)
    }

    @Test
    fun failedSelectedTrackRetainsIdentityAndDetailThenPlayCreatesFreshPlayerAtBeginning() {
        val factory = FakeFactory()
        val errors = mutableListOf<String>()
        val transport = PlaylistTransport(2, factory, onError = errors::add)
        transport.cueFirst()
        factory.players[0].callbacks.prepared()
        transport.select(1)
        val failed = factory.players[1]
        failed.callbacks.failed("decoder rejected track")

        assertEquals(1, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(PlaylistTransport.Phase.IDLE, transport.snapshot().phase)
        assertEquals(1, failed.releases)
        assertEquals(listOf("decoder rejected track"), errors)

        assertTrue(transport.play())
        val retry = factory.players[2]
        assertEquals(1, retry.trackIndex)
        assertEquals(0L, transport.snapshot().positionMs)
        retry.callbacks.prepared()
        assertEquals(1, retry.starts)
        assertTrue(transport.snapshot().confirmedPlaying)
    }

    @Test
    fun staleFailureAndCompletionCallbacksCannotReplaceNewerPlayingSelection() {
        val factory = FakeFactory()
        val errors = mutableListOf<String>()
        val transport = PlaylistTransport(2, factory, onError = errors::add)
        transport.cueFirst()
        val retired = factory.players[0]
        transport.select(1)
        val selected = factory.players[1]
        transport.play()
        selected.callbacks.prepared()

        retired.callbacks.failed("stale decoder failure")
        retired.callbacks.completed()

        assertEquals(1, transport.snapshot().trackIndex)
        assertTrue(transport.snapshot().confirmedPlaying)
        assertEquals(1, selected.starts)
        assertTrue(errors.isEmpty())
        assertEquals(2, factory.players.size)
    }

    @Test
    fun stopAndFinalCompletionReturnToFirstTrackWithoutChangingReadinessOwnership() {
        val factory = FakeFactory()
        val transport = PlaylistTransport(2, factory)
        transport.cueFirst()
        transport.select(1)
        val lastTrack = factory.players[1]
        lastTrack.callbacks.prepared()
        transport.play()
        lastTrack.callbacks.completed()

        assertEquals(0, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(MediaControlProjection.Playback.INACTIVE,
            MediaControlProjection.playback(transport.snapshot().confirmedPlaying))
        assertEquals(PlaylistTransport.Phase.PREPARING, transport.snapshot().phase)

        transport.stopAndCueFirst()
        assertEquals(0, transport.snapshot().trackIndex)
        assertFalse(transport.snapshot().wantsPlayback)
        assertEquals(PlaylistTransport.Phase.PREPARING, transport.snapshot().phase)
    }

    @Test
    fun releaseFailureThatDisposesTransportDoesNotCreateReplacement() {
        val factory = FakeFactory()
        lateinit var transport: PlaylistTransport
        transport = PlaylistTransport(2, factory, onError = { transport.dispose() })
        transport.cueFirst()
        factory.players.single().failOnRelease = true

        transport.next()

        assertEquals(1, factory.players.size)
        assertEquals(PlaylistTransport.Snapshot(1, false, PlaylistTransport.Phase.IDLE), transport.snapshot())
    }

    private class FakeFactory : PlaylistTransport.PlayerFactory {
        val players = mutableListOf<FakePlayer>()
        var failNextPrepare = false

        override fun create(
            trackIndex: Int,
            callbacks: PlaylistTransport.PlayerCallbacks,
        ): PlaylistTransport.Player {
            return FakePlayer(trackIndex, callbacks, failNextPrepare).also {
                failNextPrepare = false
                players.add(it)
            }
        }
    }

    private class FakePlayer(
        val trackIndex: Int,
        val callbacks: PlaylistTransport.PlayerCallbacks,
        private val failOnPrepare: Boolean,
    ) : PlaylistTransport.Player {
        var starts = 0
        var pauses = 0
        var releases = 0
        var positionMs = 0L
        var failOnRelease = false
        var failOnStart = false
        var failOnPause = false
        var failOnPositionRead = false

        override fun prepareAsync() {
            if (failOnPrepare) throw IllegalStateException("prepare failed")
        }
        override fun start() {
            if (failOnStart) throw IllegalStateException("start failed")
            starts++
        }
        override fun pause() {
            pauses++
            if (failOnPause) throw IllegalStateException("pause failed")
        }
        override fun currentPositionMs(): Long {
            if (failOnPositionRead) throw IllegalStateException("position unavailable")
            return positionMs
        }
        override fun release() {
            releases++
            if (failOnRelease) throw IllegalStateException("release failed")
        }
    }
}
