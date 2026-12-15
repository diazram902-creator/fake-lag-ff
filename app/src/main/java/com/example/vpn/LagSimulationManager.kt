package com.example.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.data.SettingsRepository
import com.example.data.spartanDataStore
import com.example.model.BubblePanelMode
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.LagRuntimeState
import com.example.model.SimulationVisualState
import com.example.model.TrafficScope
import com.example.model.VpnRouteOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

object LagSimulationManager {

    private enum class PendingVpnAction {
        NONE,
        START_FAKE_LAG,
        CONNECT_VPN,
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var dataStore: DataStore<Preferences>? = null
    private var initialized = false
    private var simulationJob: Job? = null
    private var stoppedResetJob: Job? = null
    private var vpnMonitorJob: Job? = null
    private var probeJob: Job? = null
    private var pendingVpnAction: PendingVpnAction = PendingVpnAction.NONE

    private val _config = MutableStateFlow(LagConfig())
    val config: StateFlow<LagConfig> = _config.asStateFlow()

    private val _runtimeState = MutableStateFlow(LagRuntimeState())
    val runtimeState: StateFlow<LagRuntimeState> = _runtimeState.asStateFlow()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val store = context.applicationContext.spartanDataStore
            dataStore = store
            initialized = true
            scope.launch {
                val saved = runCatching { SettingsRepository(store).configFlow.first() }
                    .getOrDefault(LagConfig())
                _config.value = saved
                _runtimeState.update { it.copy(remainingSeconds = saved.durationSeconds) }
            }
        }
    }

    fun updateConfig(transform: (LagConfig) -> LagConfig) {
        val next = transform(_config.value)
        _config.value = next
        if (!_runtimeState.value.isRunning) {
            _runtimeState.update { it.copy(remainingSeconds = next.durationSeconds) }
        }
        val store = dataStore ?: return
        scope.launch {
            runCatching { SettingsRepository(store).saveConfig(next) }
        }
    }

    fun toggleEffect(key: String) {
        updateConfig { cur ->
            val updated = when (key) {
                "ping" -> cur.copy(enablePingAlto = !cur.enablePingAlto)
                "loss" -> cur.copy(enablePacketLoss = !cur.enablePacketLoss)
                "freeze" -> cur.copy(enableConnectionFreeze = !cur.enableConnectionFreeze)
                "jitter" -> cur.copy(enableJitter = !cur.enableJitter)
                "micro" -> cur.copy(enableMicroCuts = !cur.enableMicroCuts)
                "full" -> cur.copy(enableFullFreeze = !cur.enableFullFreeze)
                else -> cur
            }
            updated.copy(mode = LagMode.CUSTOM_LAG)
        }
    }

    fun applyModePreset(mode: LagMode) {
        updateConfig { current ->
            current.copy(
                mode = mode,
                intensityPercent = mode.defaultIntensity,
                basePingMs = mode.defaultPingMs,
                jitterMs = mode.defaultJitterMs,
                packetLossPercent = mode.defaultLossPercent,
                enablePingAlto = mode.pingAlto,
                enablePacketLoss = mode.packetLoss,
                enableConnectionFreeze = mode.connectionFreeze,
                enableJitter = mode.jitter,
                enableMicroCuts = mode.microCuts,
                enableFullFreeze = mode.fullFreeze,
            )
        }
    }

    fun setDurationSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(3, 3600)
        updateConfig { it.copy(durationSeconds = clamped) }
        if (_runtimeState.value.isRunning) {
            _runtimeState.update { it.copy(remainingSeconds = clamped) }
        }
    }

    fun setTrafficScope(scopeType: TrafficScope) {
        updateConfig { it.copy(trafficScope = scopeType) }
    }

    fun toggleTargetPackage(packageName: String) {
        updateConfig { current ->
            val updated = current.selectedPackages.toMutableSet()
            if (updated.contains(packageName)) {
                updated.remove(packageName)
            } else {
                updated.add(packageName)
            }
            current.copy(selectedPackages = updated)
        }
    }

    fun selectVpnRoute(context: Context, routeId: String) {
        updateConfig { it.copy(selectedVpnRouteId = routeId) }
        val route = _runtimeState.value.routes.firstOrNull { it.id == routeId }
        if (route != null) {
            scope.launch {
                val rtt = RouteProbeEngine.measureSingleRouteLatencyMs(route.probeHost, route.probePort)
                _runtimeState.update { state ->
                    state.copy(
                        realPingMs = rtt ?: state.realPingMs,
                        routes = state.routes.map {
                            if (it.id == routeId) it.copy(measuredPingMs = rtt, isReachable = rtt != null) else it
                        },
                    )
                }
            }
        }
        if (_runtimeState.value.isAnyEngineActive) {
            reconfigureActiveVpn(context.applicationContext)
        }
    }

    fun getSelectedVpnRoute(): VpnRouteOption {
        val id = _config.value.selectedVpnRouteId
        return _runtimeState.value.routes.firstOrNull { it.id == id }
            ?: VpnRouteOption.defaultRoutes.first()
    }

    fun probeAllVpnRoutes() {
        if (probeJob?.isActive == true) return
        probeJob = scope.launch {
            _runtimeState.update { it.copy(isProbingRoutes = true) }
            val currentRoutes = _runtimeState.value.routes
            val measured = RouteProbeEngine.probeAllRoutes(currentRoutes)
            val selectedId = _config.value.selectedVpnRouteId
            val selectedPing = measured.firstOrNull { it.id == selectedId }?.measuredPingMs
            _runtimeState.update {
                it.copy(
                    routes = measured,
                    realPingMs = selectedPing ?: it.realPingMs,
                    isProbingRoutes = false,
                )
            }
        }
    }

    fun setFlBubbleActive(active: Boolean) {
        _runtimeState.update {
            val nextPanel = if (!active && (it.panelMode == BubblePanelMode.FAKE_LAG_PANEL ||
                    it.panelMode == BubblePanelMode.FAKE_LAG_DURATION_MENU)
            ) {
                BubblePanelMode.NONE
            } else {
                it.panelMode
            }
            it.copy(isFlBubbleActive = active, panelMode = nextPanel)
        }
    }

    fun setVpnBubbleActive(active: Boolean) {
        _runtimeState.update {
            val nextPanel = if (!active && it.panelMode == BubblePanelMode.VPN_PANEL) {
                BubblePanelMode.NONE
            } else {
                it.panelMode
            }
            it.copy(isVpnBubbleActive = active, panelMode = nextPanel)
        }
    }

    fun setPanelMode(mode: BubblePanelMode) {
        _runtimeState.update { it.copy(panelMode = mode) }
    }

    fun clearError() {
        _runtimeState.update { it.copy(lastError = null) }
    }

    fun startSimulation(context: Context) {
        ensureInitialized(context)
        val appContext = context.applicationContext
        val currentState = _runtimeState.value
        if (currentState.isRunning || currentState.visualState == SimulationVisualState.ACTIVATING) {
            return
        }

        val prepareIntent = VpnService.prepare(appContext)
        if (prepareIntent != null) {
            pendingVpnAction = PendingVpnAction.START_FAKE_LAG
            launchVpnConsentActivity(appContext)
            return
        }

        launchSimulationWithConsent(appContext)
    }

    fun connectVpn(context: Context) {
        ensureInitialized(context)
        val appContext = context.applicationContext
        if (_runtimeState.value.isVpnConnected) return

        val prepareIntent = VpnService.prepare(appContext)
        if (prepareIntent != null) {
            pendingVpnAction = PendingVpnAction.CONNECT_VPN
            launchVpnConsentActivity(appContext)
            return
        }

        launchVpnWithConsent(appContext)
    }

    private fun launchVpnConsentActivity(appContext: Context) {
        val permIntent = Intent(appContext, VpnPermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            appContext.startActivity(permIntent)
        }.onFailure {
            pendingVpnAction = PendingVpnAction.NONE
            _runtimeState.update {
                it.copy(lastError = "Abre la app para conceder el permiso VPN del sistema.")
            }
        }
    }

    fun onVpnPermissionResult(context: Context, granted: Boolean) {
        val action = pendingVpnAction
        pendingVpnAction = PendingVpnAction.NONE
        if (!granted) {
            _runtimeState.update {
                it.copy(
                    visualState = if (it.isRunning) it.visualState else SimulationVisualState.DISABLED,
                    lastError = "Permiso de VPN local denegado. Autoriza la VPN para activar el motor.",
                )
            }
            return
        }

        val appContext = context.applicationContext
        when (action) {
            PendingVpnAction.CONNECT_VPN -> launchVpnWithConsent(appContext)
            PendingVpnAction.START_FAKE_LAG,
            PendingVpnAction.NONE -> launchSimulationWithConsent(appContext)
        }
    }

    private fun launchVpnWithConsent(appContext: Context) {
        _runtimeState.update {
            it.copy(
                lastError = null,
                isVpnConnected = true,
                vpnElapsedSeconds = 0,
            )
        }

        if (!ensureVpnServiceRunning(appContext)) {
            _runtimeState.update {
                it.copy(
                    isVpnConnected = false,
                    lastError = "No se pudo iniciar el coordinador VPN local.",
                )
            }
            return
        }

        probeAllVpnRoutes()
        vpnMonitorJob?.cancel()
        vpnMonitorJob = scope.launch {
            var ticks = 0
            while (_runtimeState.value.isVpnConnected) {
                delay(1000L)
                if (!_runtimeState.value.isVpnConnected) break
                ticks++
                _runtimeState.update { it.copy(vpnElapsedSeconds = ticks) }
                if (ticks % 5 == 0) {
                    val selected = getSelectedVpnRoute()
                    val rtt = RouteProbeEngine.measureSingleRouteLatencyMs(
                        selected.probeHost,
                        selected.probePort,
                    )
                    _runtimeState.update { state ->
                        state.copy(
                            realPingMs = rtt ?: state.realPingMs,
                            routes = state.routes.map {
                                if (it.id == selected.id) {
                                    it.copy(measuredPingMs = rtt, isReachable = rtt != null)
                                } else {
                                    it
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    fun disconnectVpn(context: Context) {
        vpnMonitorJob?.cancel()
        vpnMonitorJob = null
        val appContext = context.applicationContext
        _runtimeState.update {
            it.copy(
                isVpnConnected = false,
                vpnElapsedSeconds = 0,
                uploadSpeedBytesPerSec = 0L,
                downloadSpeedBytesPerSec = 0L,
            )
        }
        syncTunnelAfterToggle(appContext)
    }

    private fun launchSimulationWithConsent(appContext: Context) {
        stoppedResetJob?.cancel()
        simulationJob?.cancel()
        val cfg = _config.value

        simulationJob = scope.launch {
            _runtimeState.update {
                it.copy(
                    lastError = null,
                    packetsProcessed = 0L,
                    packetsDelayed = 0L,
                    packetsDropped = 0L,
                    elapsedSeconds = 0,
                    remainingSeconds = cfg.durationSeconds,
                )
            }

            if (cfg.preActivationCountdownEnabled) {
                for (tick in 3 downTo 1) {
                    _runtimeState.update {
                        it.copy(
                            visualState = SimulationVisualState.ACTIVATING,
                            preCountdownSeconds = tick,
                            isRunning = false,
                        )
                    }
                    delay(500L)
                }
            }

            if (!ensureVpnServiceRunning(appContext)) {
                _runtimeState.update {
                    it.copy(
                        visualState = SimulationVisualState.DISABLED,
                        isRunning = false,
                        lastError = "Error al iniciar el motor VPN coordinador.",
                    )
                }
                return@launch
            }

            _runtimeState.update {
                it.copy(
                    visualState = SimulationVisualState.ACTIVE,
                    isRunning = true,
                    preCountdownSeconds = 0,
                    remainingSeconds = cfg.durationSeconds,
                    elapsedSeconds = 0,
                )
            }

            // Refresh real baseline ping once in background so dashboard shows Real vs Simulated ping
            launch {
                val route = getSelectedVpnRoute()
                val realRtt = RouteProbeEngine.measureSingleRouteLatencyMs(route.probeHost, route.probePort)
                if (realRtt != null) {
                    _runtimeState.update { it.copy(realPingMs = realRtt) }
                }
            }

            delay(750L)
            if (_runtimeState.value.isRunning) {
                _runtimeState.update {
                    it.copy(visualState = SimulationVisualState.COUNTDOWN)
                }
            }

            while (_runtimeState.value.isRunning && _runtimeState.value.remainingSeconds > 0) {
                delay(1000L)
                if (!_runtimeState.value.isRunning) break
                val nextRemaining = (_runtimeState.value.remainingSeconds - 1).coerceAtLeast(0)
                val nextElapsed = _runtimeState.value.elapsedSeconds + 1
                _runtimeState.update {
                    it.copy(
                        remainingSeconds = nextRemaining,
                        elapsedSeconds = nextElapsed,
                        visualState = if (nextRemaining > 0) {
                            SimulationVisualState.COUNTDOWN
                        } else {
                            it.visualState
                        },
                    )
                }
                if (nextRemaining <= 0) {
                    stopSimulation(appContext)
                    break
                }
            }
        }
    }

    fun stopSimulation(context: Context) {
        simulationJob?.cancel()
        simulationJob = null

        val appContext = context.applicationContext
        val currentDuration = _config.value.durationSeconds
        _runtimeState.update {
            it.copy(
                visualState = SimulationVisualState.STOPPED,
                isRunning = false,
                preCountdownSeconds = 0,
                isFreezeHoldingNow = false,
                currentSimulatedPingMs = 0,
                currentPacketLossPercent = 0,
                remainingSeconds = currentDuration,
            )
        }

        syncTunnelAfterToggle(appContext)

        stoppedResetJob?.cancel()
        stoppedResetJob = scope.launch {
            delay(900L)
            _runtimeState.update { state ->
                if (!state.isRunning && state.visualState == SimulationVisualState.STOPPED) {
                    state.copy(visualState = SimulationVisualState.DISABLED)
                } else {
                    state
                }
            }
        }
    }

    fun emergencyShutdownAll(context: Context) {
        simulationJob?.cancel()
        simulationJob = null
        vpnMonitorJob?.cancel()
        vpnMonitorJob = null
        FakeLagVpnService.stopNow(context.applicationContext)
        _runtimeState.update {
            it.copy(
                visualState = SimulationVisualState.DISABLED,
                isRunning = false,
                isVpnConnected = false,
                preCountdownSeconds = 0,
                isFreezeHoldingNow = false,
                currentSimulatedPingMs = 0,
                currentPacketLossPercent = 0,
                uploadSpeedBytesPerSec = 0L,
                downloadSpeedBytesPerSec = 0L,
                vpnElapsedSeconds = 0,
                remainingSeconds = _config.value.durationSeconds,
            )
        }
    }

    private fun ensureVpnServiceRunning(appContext: Context): Boolean {
        val vpnIntent = Intent(appContext, FakeLagVpnService::class.java).apply {
            action = FakeLagVpnService.ACTION_START
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(vpnIntent)
            } else {
                appContext.startService(vpnIntent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun reconfigureActiveVpn(appContext: Context) {
        val intent = Intent(appContext, FakeLagVpnService::class.java).apply {
            action = FakeLagVpnService.ACTION_RECONFIGURE
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    private fun syncTunnelAfterToggle(appContext: Context) {
        val state = _runtimeState.value
        if (!state.isRunning && !state.isVpnConnected) {
            FakeLagVpnService.stopNow(appContext)
            _runtimeState.update {
                it.copy(
                    uploadSpeedBytesPerSec = 0L,
                    downloadSpeedBytesPerSec = 0L,
                )
            }
        }
    }

    fun updateTelemetry(
        simulatedPingMs: Int,
        packetLossPercent: Int,
        isFreezeHolding: Boolean,
        processedDelta: Long = 0L,
        delayedDelta: Long = 0L,
        droppedDelta: Long = 0L,
        txDeltaBytes: Long = 0L,
        rxDeltaBytes: Long = 0L,
        uploadBps: Long = 0L,
        downloadBps: Long = 0L,
    ) {
        _runtimeState.update { state ->
            if (!state.isRunning && !state.isVpnConnected) return@update state
            state.copy(
                currentSimulatedPingMs = if (state.isRunning) simulatedPingMs else 0,
                currentPacketLossPercent = if (state.isRunning) packetLossPercent else 0,
                isFreezeHoldingNow = if (state.isRunning) isFreezeHolding else false,
                packetsProcessed = state.packetsProcessed + processedDelta,
                packetsDelayed = state.packetsDelayed + delayedDelta,
                packetsDropped = state.packetsDropped + droppedDelta,
                totalTxBytes = state.totalTxBytes + txDeltaBytes,
                totalRxBytes = state.totalRxBytes + rxDeltaBytes,
                uploadSpeedBytesPerSec = uploadBps,
                downloadSpeedBytesPerSec = downloadBps,
            )
        }
    }

    fun reportVpnError(message: String) {
        simulationJob?.cancel()
        simulationJob = null
        vpnMonitorJob?.cancel()
        vpnMonitorJob = null
        _runtimeState.update {
            it.copy(
                visualState = SimulationVisualState.DISABLED,
                isRunning = false,
                isVpnConnected = false,
                isFreezeHoldingNow = false,
                uploadSpeedBytesPerSec = 0L,
                downloadSpeedBytesPerSec = 0L,
                lastError = message,
            )
        }
    }
}
