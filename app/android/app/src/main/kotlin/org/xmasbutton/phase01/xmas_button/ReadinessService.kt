package org.xmasbutton.phase01.xmas_button

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelUuid
import android.os.PowerManager
import android.util.Log
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ReadinessService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private val trackResourceIds = intArrayOf(R.raw.track_01, R.raw.track_02)
    private val trackTitles = BundledPlaylistCatalog.titles
    private lateinit var transport: PlaylistTransport
    private var mediaSession: MediaSession? = null
    private var mediaPublicationId: String? = null
    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private val audioFocusIdentity = AudioFocusIdentity()
    private var session = 0
    private var started = false
    private var foregroundPromoted = false
    private var activeAttemptId = INVALID_ATTEMPT_ID
    private var scanCallback: ScanCallback? = null
    private var timeout: Runnable? = null
    private var readinessStatus = "Inactive"
    private var readinessDetail = "Tap Set up button to begin"
    private var playerError: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        transport = PlaylistTransport(
            trackCount = trackResourceIds.size,
            playerFactory = PlaylistTransport.PlayerFactory { trackIndex, callbacks ->
                val mediaPlayer = MediaPlayer()
                try {
                    mediaPlayer.setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                    mediaPlayer.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                    mediaPlayer.setOnErrorListener { _, what, extra ->
                        callbacks.failed("Audio preparation failed ($what/$extra)")
                        true
                    }
                    mediaPlayer.setOnPreparedListener { callbacks.prepared() }
                    mediaPlayer.setOnCompletionListener { callbacks.completed() }
                    resources.openRawResourceFd(trackResourceIds[trackIndex]).use { fd ->
                        mediaPlayer.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    }
                    object : PlaylistTransport.Player {
                        override fun prepareAsync() = mediaPlayer.prepareAsync()
                        override fun start() = mediaPlayer.start()
                        override fun pause() = mediaPlayer.pause()
                        override fun release() = mediaPlayer.release()
                        override fun currentPositionMs() = mediaPlayer.currentPosition.toLong()
                    }
                } catch (failure: Exception) {
                    try {
                        mediaPlayer.release()
                    } catch (_: Exception) {
                        // Preserve the setup exception so the service reports its cause.
                    }
                    throw failure
                }
            },
            onChanged = ::onTransportChanged,
            onError = { message ->
                playerError = message
                Log.w(TAG, message)
                publishSnapshot()
            },
        )
        transport.cueFirst()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (MediaCommandRouter.route(
                actionName = intent?.action,
                eventSession = intent?.getStringExtra(EXTRA_MEDIA_SESSION),
                currentSession = mediaPublicationId,
                dispatch = ::dispatchMediaAction,
            )) {
            if (!started) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val attemptId = intent?.getLongExtra(EXTRA_ATTEMPT_ID, INVALID_ATTEMPT_ID)
            ?: INVALID_ATTEMPT_ID
        if (attemptId == INVALID_ATTEMPT_ID) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        if (started) {
            if (activeAttemptId == attemptId && foregroundPromoted) {
                startAcknowledger?.invoke(attemptId, null)
            } else if (activeAttemptId != attemptId) {
                startAcknowledger?.invoke(attemptId, "Another readiness session is already active")
            }
            return START_NOT_STICKY
        }

        activeAttemptId = attemptId
        try {
            createNotificationChannel()
            promoteConnectedDevice()
            foregroundPromoted = true
            Log.i(TAG, "Foreground promotion succeeded")
            if (cancelledAttempts.remove(attemptId)) {
                Log.i(TAG, "Expired start promoted then stopped before scanning")
                disposeSession()
                state("Inactive", "Setup request expired")
                stopSelfResult(startId)
                return START_NOT_STICKY
            }

            started = true
            session++
            state("Starting", "Starting Bluetooth readiness service")
            startAcknowledger?.invoke(attemptId, null)
            scan()
        } catch (e: Exception) {
            Log.e(TAG, "Foreground promotion failed", e)
            startAcknowledger?.invoke(attemptId, e.message ?: "Foreground promotion failed")
            disposeSession()
            state("Error", "Could not start background readiness: ${e.message}")
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    private fun promoteConnectedDevice() {
        promoteConnectedForeground(notification("Setting up button"))
    }

    private fun scan() {
        if (checkSelfPermission(if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_SCAN else Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            fail("Bluetooth permission was revoked before scanning")
            return
        }
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter = manager.adapter ?: run { fail("Bluetooth is unavailable"); return }
        if (!adapter.isEnabled) { fail("Turn on Bluetooth, then retry setup"); return }
        val bleScanner = adapter.bluetoothLeScanner ?: run { fail("BLE scanning is unavailable"); return }
        scanner = bleScanner
        state("Scanning", "Looking for Xmas Button")
        val scanSession = session
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (scanSession != session || gatt != null) return
                val ids = result.scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList()
                if (SERVICE_UUID !in ids) return
                Log.i(TAG, "Matched advertisement name=${result.scanRecord?.deviceName ?: ""} service=$SERVICE_UUID")
                stopScan()
                connect(result.device, scanSession)
            }
            override fun onScanFailed(errorCode: Int) { if (scanSession == session) fail("BLE scan failed ($errorCode)") }
        }
        scanCallback = cb
        try {
            val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).setLegacy(true).build()
            bleScanner.startScan(listOf(filter), settings, cb)
            armTimeout(scanSession, 15000, "Button not found before scan timeout")
        } catch (e: SecurityException) { fail("Bluetooth scan permission is missing") }
        catch (e: Exception) { fail("Could not start BLE scan: ${e.message}") }
    }

    private fun connect(device: BluetoothDevice, token: Int) {
        state("Connecting", "Connecting to Xmas Button")
        try {
            gatt = device.connectGatt(
                this,
                false,
                callback(token),
                BluetoothDevice.TRANSPORT_LE,
                BluetoothDevice.PHY_LE_1M_MASK,
                main,
            )
            if (gatt == null) { fail("Could not create BLE connection"); return }
            armTimeout(token, 15000, "BLE connection timed out")
        } catch (e: SecurityException) { fail("Bluetooth connect permission is missing") }
        catch (e: Exception) { fail("Could not connect: ${e.message}") }
    }

    private fun callback(token: Int) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (!current(token, g)) return
            if (status != BluetoothGatt.GATT_SUCCESS) { fail("BLE connection failed ($status)"); return }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                state("Discovering", "Checking button service")
                if (!g.discoverServices()) fail("Could not start service discovery")
                else armTimeout(token, 10000, "Service discovery timed out")
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) fail("Button disconnected")
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (!current(token, g)) return
            if (status != BluetoothGatt.GATT_SUCCESS) { fail("Service discovery failed ($status)"); return }
            val service = g.getService(SERVICE_UUID)
            val characteristic = service?.getCharacteristic(CHARACTERISTIC_UUID)
            if (characteristic == null || (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0) {
                fail("Expected notify-only command characteristic was not found"); return
            }
            if (!g.setCharacteristicNotification(characteristic, true)) { fail("Could not enable local notification delivery"); return }
            val cccd = characteristic.getDescriptor(CCCD_UUID) ?: run { fail("Command CCCD is missing"); return }
            state("Subscribing", "Confirming button notifications")
            val accepted = if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(cccd)
            }
            if (!accepted) { fail("Could not queue CCCD subscription"); return }
            armTimeout(token, 10000, "CCCD confirmation timed out")
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (!current(token, g) || descriptor.uuid != CCCD_UUID || descriptor.characteristic.uuid != CHARACTERISTIC_UUID) return
            if (status != BluetoothGatt.GATT_SUCCESS) { fail("CCCD subscription failed ($status)"); return }
            clearTimeout()
            Log.i(TAG, "CCCD subscription succeeded")
            state("Ready", "Button connected")
            if (foregroundPromoted && mediaPublicationId == null) {
                promoteConnectedForeground(notification(readinessDetail))
            }
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            handleCommand(token, g, characteristic.uuid, characteristic.value?.clone() ?: byteArrayOf())
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            handleCommand(token, g, characteristic.uuid, value.clone())
        }
    }

    private fun handleCommand(
        token: Int,
        sourceGatt: BluetoothGatt,
        characteristicUuid: UUID,
        value: ByteArray,
    ) {
        val dispatcher = GattCommandDispatcher(
            expectedCharacteristic = CHARACTERISTIC_UUID,
            isCurrentSession = { current(token, sourceGatt) },
            dispatch = ::dispatchButtonCommand,
        )
        if (dispatcher.onNotification(characteristicUuid, value)) {
            Log.i(TAG, "Handled command 0x%02x".format(value.firstOrNull() ?: 0))
        }
    }

    private fun dispatchButtonCommand(command: ButtonCommand): Boolean {
        return ButtonCommandRouter.dispatch(command, transport, ::playWithAudioFocus)
    }

    private fun dispatchMediaAction(action: MediaCommandRouter.Action) {
        when (action) {
            MediaCommandRouter.Action.PLAY -> playWithAudioFocus()
            MediaCommandRouter.Action.PAUSE -> transport.pause()
            MediaCommandRouter.Action.NEXT -> transport.next()
        }
    }

    private fun playWithAudioFocus(): Boolean {
        if (!requestAudioFocus()) {
            playerError = "Audio focus is unavailable. Try Play again."
            publishSnapshot()
            return false
        }
        val accepted = transport.play()
        if (!accepted) abandonAudioFocus()
        return accepted
    }

    private fun appCommand(method: String, trackIndex: Int?): Map<String, Any?> {
        if (!started || !::transport.isInitialized) {
            return compositeSnapshot() + mapOf("available" to false, "accepted" to false)
        }
        val accepted = when (method) {
            "select" -> trackIndex?.let(transport::select) ?: false
            "play" -> if (transport.snapshot().confirmedPlaying) true else playWithAudioFocus()
            "pause" -> { transport.pause(); true }
            "stop" -> { transport.stopAndCueFirst(); true }
            else -> false
        }
        return compositeSnapshot() + mapOf("available" to true, "accepted" to accepted)
    }

    private fun requestAudioFocus(): Boolean {
        if (audioFocusRequest != null && audioFocusIdentity.activeId != null) return true
        val requestId = audioFocusIdentity.begin()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build())
            .setOnAudioFocusChangeListener({ focusChange -> handleAudioFocusChange(requestId, focusChange) }, main)
            .setAcceptsDelayedFocusGain(false)
            .build()
        audioFocusRequest = request
        val result = audioManager.requestAudioFocus(request)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            audioFocusIdentity.retire()
            audioFocusRequest = null
            return false
        }
        playerError = null
        return true
    }

    private fun abandonAudioFocus() {
        val request = audioFocusRequest ?: return
        audioFocusIdentity.retire()
        audioFocusRequest = null
        audioManager.abandonAudioFocusRequest(request)
    }

    private fun handleAudioFocusChange(requestId: Long, change: Int) {
        val transition = when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> AudioFocusPolicy.Change.GAIN
            AudioManager.AUDIOFOCUS_LOSS -> AudioFocusPolicy.Change.LOSS
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> AudioFocusPolicy.Change.TRANSIENT_LOSS
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> AudioFocusPolicy.Change.TRANSIENT_LOSS_CAN_DUCK
            else -> AudioFocusPolicy.Change.OTHER
        }
        audioFocusIdentity.dispatch(requestId) {
            if (AudioFocusPolicy.shouldPause(transition)) {
                transport.pause()
                abandonAudioFocus()
            }
        }
    }

    private fun onTransportChanged(snapshot: PlaylistTransport.Snapshot) {
        playerError = PlayerErrorProjection.forPhase(snapshot.phase, playerError)
        if (snapshot.confirmedPlaying) {
            playerError = null
            try {
                publishMediaSurface(snapshot)
            } catch (e: Exception) {
                Log.e(TAG, "Could not publish Android media state", e)
                playerError = "Could not update Android media controls: ${e.message}"
            }
        } else {
            hideMediaSurface(snapshot)
            if (!snapshot.wantsPlayback) abandonAudioFocus()
        }
        publishSnapshot()
    }

    private fun publishMediaSurface(snapshot: PlaylistTransport.Snapshot) {
        val title = trackTitles[snapshot.trackIndex]
        val actions = MediaControlProjection.notificationActions(snapshot.confirmedPlaying)
        val activeSession = ensureMediaSession()
        activeSession.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Xmas Button")
            .build())
        val playbackActions = MediaControlProjection.sessionActions(snapshot.confirmedPlaying).fold(0L) { flags, action ->
            flags or when (action) {
                MediaControlProjection.SessionAction.PLAY -> PlaybackState.ACTION_PLAY
                MediaControlProjection.SessionAction.PAUSE -> PlaybackState.ACTION_PAUSE
                MediaControlProjection.SessionAction.NEXT -> PlaybackState.ACTION_SKIP_TO_NEXT
            }
        }
        activeSession.setPlaybackState(PlaybackState.Builder()
            .setActions(playbackActions)
            .setState(when (MediaControlProjection.playback(snapshot.confirmedPlaying)) {
                MediaControlProjection.Playback.PLAYING -> PlaybackState.STATE_PLAYING
                MediaControlProjection.Playback.INACTIVE -> PlaybackState.STATE_PAUSED
            }, snapshot.positionMs, 1f)
            .build())
        activeSession.isActive = true
        val mediaNotification = mediaNotification(title, actions)
        if (foregroundPromoted) promoteMediaForeground(mediaNotification)
        mediaPublicationId?.let { getSystemService(NOTIFICATION_SERVICE).let { manager ->
            (manager as NotificationManager).cancel(READINESS_NOTIFICATION_ID)
        } }
    }

    private fun hideMediaSurface(snapshot: PlaylistTransport.Snapshot) {
        val oldSession = mediaSession
        oldSession?.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_SKIP_TO_NEXT)
            .setState(PlaybackState.STATE_PAUSED, snapshot.positionMs, 0f)
            .build())
        oldSession?.isActive = false
        oldSession?.release()
        mediaSession = null
        mediaPublicationId = null
        if (foregroundPromoted) {
            promoteConnectedForeground(notification(readinessDetail))
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(MEDIA_NOTIFICATION_ID)
        }
    }

    private fun ensureMediaSession(): MediaSession {
        mediaSession?.let { return it }
        val publicationId = UUID.randomUUID().toString()
        mediaPublicationId = publicationId
        return MediaSession(this, "Xmas Button").also { created ->
            created.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
            created.setCallback(object : MediaSession.Callback() {
                private fun dispatchIfCurrent(action: MediaCommandRouter.Action) {
                    if (mediaPublicationId == publicationId && mediaSession === created && transport.snapshot().confirmedPlaying) {
                        dispatchMediaAction(action)
                    }
                }
                override fun onPlay() = dispatchIfCurrent(MediaCommandRouter.Action.PLAY)
                override fun onPause() = dispatchIfCurrent(MediaCommandRouter.Action.PAUSE)
                override fun onSkipToNext() = dispatchIfCurrent(MediaCommandRouter.Action.NEXT)
            }, main)
            mediaSession = created
        }
    }

    private fun promoteMediaForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(MEDIA_NOTIFICATION_ID, notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(MEDIA_NOTIFICATION_ID, notification)
        }
    }

    private fun promoteConnectedForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(READINESS_NOTIFICATION_ID, notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(READINESS_NOTIFICATION_ID, notification)
        }
    }

    private fun armTimeout(token: Int, millis: Long, message: String) {
        clearTimeout()
        timeout = Runnable { if (token == session) fail(message) }.also { main.postDelayed(it, millis) }
    }
    private fun clearTimeout() { timeout?.let(main::removeCallbacks); timeout = null }
    private fun current(token: Int, g: BluetoothGatt) = token == session && g === gatt

    private fun stopScan() {
        val cb = scanCallback ?: return
        try { scanner?.stopScan(cb) } catch (_: SecurityException) { }
        scanCallback = null
        clearTimeout()
    }

    private fun fail(message: String) {
        if (!started) return
        Log.w(TAG, message)
        disposeSession()
        state("Error", message)
        stopSelf()
    }

    private fun disposeSession() {
        session++
        clearTimeout()
        stopScan()
        val old = gatt
        gatt = null
        try { old?.disconnect() } catch (_: SecurityException) { }
        try { old?.close() } catch (_: Exception) { }
        if (::transport.isInitialized) transport.dispose()
        if (foregroundPromoted) stopForeground(STOP_FOREGROUND_REMOVE)
        foregroundPromoted = false
        started = false
        activeAttemptId = INVALID_ATTEMPT_ID
    }

    private fun cancelAttempt(attemptId: Long) {
        if (activeAttemptId == attemptId) {
            disposeSession()
            state("Inactive", "Setup request expired")
            stopSelf()
        } else {
            cancelledAttempts.add(attemptId)
        }
    }

    override fun onDestroy() {
        val previousStatus = currentState["status"]
        disposeSession()
        if (previousStatus != "Error") state("Inactive", "Readiness service stopped")
        mediaSession?.release()
        mediaSession = null
        mediaPublicationId = null
        abandonAudioFocus()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun state(status: String, detail: String) {
        readinessStatus = status
        readinessDetail = detail
        currentState = mapOf("status" to status, "detail" to detail)
        publishSnapshot()
    }

    private fun publishSnapshot() {
        observer?.invoke(compositeSnapshot())
    }

    private fun compositeSnapshot(): Map<String, Any?> {
        val player = if (::transport.isInitialized) transport.snapshot() else null
        return mapOf(
            "status" to readinessStatus,
            "detail" to readinessDetail,
            "catalog" to catalog(),
            "transportAvailable" to (player != null && started),
            "trackIndex" to (player?.trackIndex ?: 0),
            "playerPhase" to (player?.phase?.name ?: "UNAVAILABLE"),
            "playing" to (player?.confirmedPlaying ?: false),
            "positionMs" to (player?.positionMs ?: 0L),
            "trackError" to playerError,
        )
    }

    private fun catalog() = BundledPlaylistCatalog.snapshot()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Button readiness", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(text: String): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pending = intent?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Xmas Button")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
    }

    private fun mediaNotification(
        title: String,
        actions: List<MediaCommandRouter.Action>,
    ): Notification {
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText("Xmas Button")
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        actions.forEach { action ->
            val (label, icon) = when (action) {
                MediaCommandRouter.Action.PLAY -> "Play" to android.R.drawable.ic_media_play
                MediaCommandRouter.Action.PAUSE -> "Pause" to android.R.drawable.ic_media_pause
                MediaCommandRouter.Action.NEXT -> "Next" to android.R.drawable.ic_media_next
            }
            builder.addAction(Notification.Action.Builder(icon, label, mediaActionPendingIntent(action)).build())
        }
        builder.setStyle(Notification.MediaStyle()
            .setMediaSession(checkNotNull(mediaSession).sessionToken)
            .setShowActionsInCompactView(0, 1))
        return builder.build()
    }

    private fun mediaActionPendingIntent(action: MediaCommandRouter.Action): PendingIntent {
        val actionName = when (action) {
            MediaCommandRouter.Action.PLAY -> ACTION_MEDIA_PLAY
            MediaCommandRouter.Action.PAUSE -> ACTION_MEDIA_PAUSE
            MediaCommandRouter.Action.NEXT -> ACTION_MEDIA_NEXT
        }
        val intent = Intent(this, ReadinessService::class.java)
            .setAction(actionName)
            .putExtra(EXTRA_MEDIA_SESSION, mediaPublicationId)
            .setData(android.net.Uri.parse("xmasbutton://media/$mediaPublicationId/$actionName"))
        return PendingIntent.getService(this, action.ordinal + 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        private const val TAG = "XmasReadiness"
        private const val CHANNEL_ID = "xmas_button_readiness"
        private const val READINESS_NOTIFICATION_ID = 42
        private const val MEDIA_NOTIFICATION_ID = 43
        private const val INVALID_ATTEMPT_ID = -1L
        const val EXTRA_ATTEMPT_ID = "org.xmasbutton.phase01.extra.ATTEMPT_ID"
        const val EXTRA_MEDIA_SESSION = "org.xmasbutton.phase01.extra.MEDIA_SESSION"
        const val ACTION_START = "org.xmasbutton.phase01.action.START"
        const val ACTION_MEDIA_PLAY = "org.xmasbutton.phase01.media.PLAY"
        const val ACTION_MEDIA_PAUSE = "org.xmasbutton.phase01.media.PAUSE"
        const val ACTION_MEDIA_NEXT = "org.xmasbutton.phase01.media.NEXT"
        private val TRACK_TITLES = BundledPlaylistCatalog.titles
        private val SERVICE_UUID = UUID.fromString("55f93b80-da2b-42f4-bad6-a4ec40e3ea7c")
        private val CHARACTERISTIC_UUID = UUID.fromString("2206a557-99b7-4176-98f4-d066c053335e")
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        @Volatile private var currentState: Map<String, Any?> = mapOf("status" to "Inactive", "detail" to "Tap Set up button to begin")
        @Volatile var observer: ((Map<String, Any?>) -> Unit)? = null
        @Volatile var startAcknowledger: ((Long, String?) -> Unit)? = null
        @Volatile private var instance: ReadinessService? = null
        private val cancelledAttempts = ConcurrentHashMap.newKeySet<Long>()
        fun snapshot(): Map<String, Any?> = instance?.compositeSnapshot() ?: currentState + mapOf(
            "catalog" to BundledPlaylistCatalog.snapshot(),
            "transportAvailable" to false,
            "trackIndex" to 0,
            "playerPhase" to "UNAVAILABLE",
            "playing" to false,
            "positionMs" to 0L,
            "trackError" to null,
        )
        fun command(method: String, trackIndex: Int? = null): Map<String, Any?> =
            instance?.appCommand(method, trackIndex)
                ?: snapshot() + mapOf("available" to false, "accepted" to false)
        fun catalogSize() = TRACK_TITLES.size
        fun isStartingOrReady() = currentState["status"] in setOf("Starting", "Scanning", "Connecting", "Discovering", "Subscribing", "Preparing", "Ready")
        fun cancelStartAttempt(attemptId: Long) {
            val service = instance
            if (service != null && service.activeAttemptId == attemptId) {
                if (Looper.myLooper() == service.main.looper) service.cancelAttempt(attemptId)
                else service.main.post { service.cancelAttempt(attemptId) }
            } else {
                cancelledAttempts.add(attemptId)
            }
        }
    }
}
