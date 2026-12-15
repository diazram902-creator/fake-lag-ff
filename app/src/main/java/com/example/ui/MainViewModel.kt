package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.LagRuntimeState
import com.example.model.TargetAppInfo
import com.example.model.TrafficScope
import com.example.overlay.FloatingBubbleService
import com.example.vpn.LagSimulationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val VALID_LICENSE_KEY = "SPARTAN10K"
        private val RECOMMENDED_GAME_PACKAGES = setOf(
            "com.dts.freefireth",
            "com.dts.freefiremax",
            "com.dts.freefireadv",
        )
    }

    private val repository = SettingsRepository(application.applicationContext)

    val isKeyActivated: StateFlow<Boolean?> = repository.isKeyActivatedFlow
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val config: StateFlow<LagConfig> = LagSimulationManager.config
    val runtimeState: StateFlow<LagRuntimeState> = LagSimulationManager.runtimeState

    private val _unlockSuccessAnimating = MutableStateFlow(false)
    val unlockSuccessAnimating: StateFlow<Boolean> = _unlockSuccessAnimating.asStateFlow()

    private val _keyErrorMessage = MutableStateFlow<String?>(null)
    val keyErrorMessage: StateFlow<String?> = _keyErrorMessage.asStateFlow()

    private val _hasOverlayPermission = MutableStateFlow(false)
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _hasVpnConsent = MutableStateFlow(false)
    val hasVpnConsent: StateFlow<Boolean> = _hasVpnConsent.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(true)
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _installedApps = MutableStateFlow<List<TargetAppInfo>>(emptyList())
    val installedApps: StateFlow<List<TargetAppInfo>> = _installedApps.asStateFlow()

    init {
        LagSimulationManager.ensureInitialized(application.applicationContext)
        refreshPermissions(application.applicationContext)
        loadInstalledApps(application.applicationContext)
    }

    fun submitActivationKey(rawInput: String) {
        val normalized = rawInput.trim()
        if (normalized == VALID_LICENSE_KEY) {
            _keyErrorMessage.value = null
            _unlockSuccessAnimating.value = true
            viewModelScope.launch {
                delay(1350L)
                repository.setKeyActivated(true)
                _unlockSuccessAnimating.value = false
            }
        } else {
            _keyErrorMessage.value = "KEY INVÁLIDA"
        }
    }

    fun clearKeyError() {
        _keyErrorMessage.value = null
    }

    fun refreshPermissions(context: Context) {
        _hasOverlayPermission.value = runCatching {
            Settings.canDrawOverlays(context)
        }.getOrDefault(false)

        _hasVpnConsent.value = runCatching {
            VpnService.prepare(context) == null
        }.getOrDefault(false)

        _hasNotificationPermission.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            true
        }
    }

    fun loadInstalledApps(context: Context) {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = context.packageManager
                    val intent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }
                    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            intent,
                            PackageManager.ResolveInfoFlags.of(0L),
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, 0)
                    }

                    resolveInfos
                        .mapNotNull { info ->
                            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                            if (pkg == context.packageName) return@mapNotNull null
                            val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                            TargetAppInfo(
                                packageName = pkg,
                                appName = label,
                                isRecommendedGame = RECOMMENDED_GAME_PACKAGES.contains(pkg) ||
                                    label.contains("free fire", ignoreCase = true),
                            )
                        }
                        .distinctBy { it.packageName }
                        .sortedWith(
                            compareByDescending<TargetAppInfo> { it.isRecommendedGame }
                                .thenBy { it.appName.lowercase() }
                        )
                }.getOrDefault(emptyList())
            }
            _installedApps.value = apps
        }
    }

    fun toggleBothBubbles(context: Context, onNeedsOverlayPermission: () -> Unit) {
        if (isKeyActivated.value != true) return
        if (!Settings.canDrawOverlays(context)) {
            onNeedsOverlayPermission()
            return
        }
        val state = runtimeState.value
        if (state.isFlBubbleActive && state.isVpnBubbleActive) {
            FloatingBubbleService.stopAll(context)
        } else {
            FloatingBubbleService.startBoth(context)
        }
    }

    fun toggleFlBubble(context: Context, onNeedsOverlayPermission: () -> Unit) {
        if (isKeyActivated.value != true) return
        if (!Settings.canDrawOverlays(context)) {
            onNeedsOverlayPermission()
            return
        }
        if (runtimeState.value.isFlBubbleActive) {
            FloatingBubbleService.hideFl(context)
        } else {
            FloatingBubbleService.showFl(context)
        }
    }

    fun toggleVpnBubble(context: Context, onNeedsOverlayPermission: () -> Unit) {
        if (isKeyActivated.value != true) return
        if (!Settings.canDrawOverlays(context)) {
            onNeedsOverlayPermission()
            return
        }
        if (runtimeState.value.isVpnBubbleActive) {
            FloatingBubbleService.hideVpn(context)
        } else {
            FloatingBubbleService.showVpn(context)
        }
    }

    fun startSimulation(context: Context) {
        if (isKeyActivated.value != true) return
        LagSimulationManager.startSimulation(context)
    }

    fun stopSimulation(context: Context) {
        LagSimulationManager.stopSimulation(context)
    }

    fun connectVpn(context: Context) {
        if (isKeyActivated.value != true) return
        LagSimulationManager.connectVpn(context)
    }

    fun disconnectVpn(context: Context) {
        LagSimulationManager.disconnectVpn(context)
    }

    fun selectVpnRoute(context: Context, routeId: String) {
        LagSimulationManager.selectVpnRoute(context, routeId)
    }

    fun probeAllRoutes() {
        LagSimulationManager.probeAllVpnRoutes()
    }

    fun selectMode(mode: LagMode) {
        LagSimulationManager.applyModePreset(mode)
    }

    fun setIntensity(percent: Int) {
        LagSimulationManager.updateConfig { it.copy(intensityPercent = percent.coerceIn(1, 100)) }
    }

    fun setDurationSeconds(seconds: Int) {
        LagSimulationManager.setDurationSeconds(seconds)
    }

    fun setBasePingMs(ms: Int) {
        LagSimulationManager.updateConfig {
            it.copy(basePingMs = ms.coerceIn(20, 1800), mode = LagMode.CUSTOM_LAG)
        }
    }

    fun setJitterMs(ms: Int) {
        LagSimulationManager.updateConfig {
            it.copy(jitterMs = ms.coerceIn(0, 700), mode = LagMode.CUSTOM_LAG)
        }
    }

    fun setPacketLossPercent(percent: Int) {
        LagSimulationManager.updateConfig {
            it.copy(packetLossPercent = percent.coerceIn(0, 95), mode = LagMode.CUSTOM_LAG)
        }
    }

    fun toggleEffect(key: String) {
        LagSimulationManager.toggleEffect(key)
    }

    fun setPreCountdownEnabled(enabled: Boolean) {
        LagSimulationManager.updateConfig { it.copy(preActivationCountdownEnabled = enabled) }
    }

    fun setTrafficScope(scope: TrafficScope) {
        LagSimulationManager.setTrafficScope(scope)
    }

    fun toggleTargetPackage(packageName: String) {
        LagSimulationManager.toggleTargetPackage(packageName)
    }

    fun clearError() {
        LagSimulationManager.clearError()
    }
}
