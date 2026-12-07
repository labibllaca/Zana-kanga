package com.labix.navirom.data.api

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ServerConnectionState(
    val isConnected: Boolean = false,
    val isChecking: Boolean = false,
    val serverLabel: String = "",
    val latencyMs: Long? = null,
    val activeHost: String = "",
    val consecutiveFailures: Int = 0,
    val nextRetryInMs: Long? = null,
    val isOfflineOnly: Boolean = false
)

/**
 * Single source of truth for "is the Navidrome server reachable right now".
 *
 * Owned by the app (not a ViewModel): pings while playback is active, retries
 * with exponential backoff while down, wakes up immediately on network changes,
 * and debounces bursts of connectivity callbacks. Screens and the player observe
 * [state] instead of each running their own ping.
 */
object ConnectionMonitor {
    private const val MIN_PING_INTERVAL_MS = 1_500L
    private const val HEARTBEAT_PLAYING_MS = 45_000L
    private const val HEARTBEAT_IDLE_MS = 120_000L
    private const val BASE_BACKOFF_MS = 2_000L
    private const val MAX_BACKOFF_MS = 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    private val _state = MutableStateFlow(ServerConnectionState())
    val state: StateFlow<ServerConnectionState> = _state.asStateFlow()

    @Volatile
    private var client: NaviromSubsonicClient? = null

    @Volatile
    private var networkAvailable = true

    @Volatile
    private var playbackActive = false

    @Volatile
    private var lastPingAt = 0L

    @Volatile
    private var loopJob: Job? = null

    fun attach(client: NaviromSubsonicClient) {
        this.client = client
    }

    fun backoffMs(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= 0) return BASE_BACKOFF_MS
        val exponent = (consecutiveFailures - 1).coerceAtMost(5)
        return (BASE_BACKOFF_MS shl exponent).coerceAtMost(MAX_BACKOFF_MS)
    }

    fun start() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive) {
                if (networkAvailable && !_state.value.isOfflineOnly) {
                    ping()
                }
                val waitMs = when {
                    _state.value.isOfflineOnly -> HEARTBEAT_IDLE_MS
                    _state.value.isConnected -> if (playbackActive) HEARTBEAT_PLAYING_MS else HEARTBEAT_IDLE_MS
                    else -> backoffMs(_state.value.consecutiveFailures)
                }
                withTimeoutOrNull(waitMs) { wakeSignal.receive() }
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    fun setPlaybackActive(active: Boolean) {
        if (playbackActive == active) return
        playbackActive = active
        if (active) requestPing()
    }

    fun setOfflineOnly(enabled: Boolean) {
        _state.update {
            it.copy(
                isOfflineOnly = enabled,
                isConnected = if (enabled) false else it.isConnected
            )
        }
        if (!enabled) requestPing()
    }

    fun onNetworkAvailable() {
        networkAvailable = true
        requestPing()
    }

    fun onNetworkLost() {
        networkAvailable = false
        _state.update {
            it.copy(isConnected = false, isChecking = false, latencyMs = null)
        }
    }

    /** Asks for a ping now. Bursts (e.g. onCapabilitiesChanged) are debounced. */
    fun requestPing() {
        start()
        wakeSignal.trySend(Unit)
    }

    suspend fun pingNow() {
        ping()
    }

    private suspend fun ping() {
        val api = client ?: return
        // Not configured yet: pinging would only produce artificial failures.
        if (api.username.isBlank() || api.serverUrl.isBlank()) return
        val now = System.currentTimeMillis()
        if (now - lastPingAt < MIN_PING_INTERVAL_MS) return
        lastPingAt = now

        _state.update { it.copy(isChecking = true) }
        val startedAt = System.currentTimeMillis()
        val result = api.ping()
        val elapsed = System.currentTimeMillis() - startedAt

        if (result.isSuccess) {
            val label = result.getOrNull()?.let(::parseServerLabel).orEmpty()
            _state.update {
                it.copy(
                    isConnected = true,
                    isChecking = false,
                    serverLabel = label.ifBlank { it.serverLabel },
                    latencyMs = elapsed,
                    activeHost = api.activeServerUrl,
                    consecutiveFailures = 0,
                    nextRetryInMs = null
                )
            }
        } else {
            val failures = _state.value.consecutiveFailures + 1
            _state.update {
                it.copy(
                    isConnected = false,
                    isChecking = false,
                    latencyMs = null,
                    activeHost = api.activeServerUrl,
                    consecutiveFailures = failures,
                    nextRetryInMs = backoffMs(failures)
                )
            }
        }
    }

    /** "Connected (v1.16.1, Navidrome 0.54.2)" -> "Navidrome 0.54.2". */
    internal fun parseServerLabel(pingMessage: String): String {
        val inner = pingMessage.substringAfter('(', "").substringBefore(')')
        if (inner.isBlank()) return ""
        return inner.split(',').getOrNull(1)?.trim().orEmpty()
    }
}
