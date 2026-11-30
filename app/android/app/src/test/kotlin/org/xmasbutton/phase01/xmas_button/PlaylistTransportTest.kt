package org.xmasbutton.phase01.xmas_button

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTransportTest {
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
        val dispatcher = GattCommandDispatcher(expected, { current }, transport::acceptCommand)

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
        val dispatcher = GattCommandDispatcher(expected, { current }, transport::acceptCommand)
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
        var failOnRelease = false

        override fun prepareAsync() {
            if (failOnPrepare) throw IllegalStateException("prepare failed")
        }
        override fun start() { starts++ }
        override fun pause() { pauses++ }
        override fun release() {
            releases++
            if (failOnRelease) throw IllegalStateException("release failed")
        }
    }
}
