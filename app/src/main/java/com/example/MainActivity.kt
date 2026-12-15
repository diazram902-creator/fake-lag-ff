package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.screens.ActivationScreen
import com.example.ui.screens.MainDashboardScreen
import com.example.ui.theme.FakeLagProTheme
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.SpartanBlack
import com.example.vpn.LagSimulationManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        LagSimulationManager.ensureInitialized(applicationContext)

        setContent {
            FakeLagProTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val viewModel: MainViewModel = viewModel(
                    factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application),
                )

                val isKeyActivated by viewModel.isKeyActivated.collectAsStateWithLifecycle()
                val unlockAnimating by viewModel.unlockSuccessAnimating.collectAsStateWithLifecycle()
                val keyError by viewModel.keyErrorMessage.collectAsStateWithLifecycle()
                val config by viewModel.config.collectAsStateWithLifecycle()
                val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
                val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
                val hasVpnConsent by viewModel.hasVpnConsent.collectAsStateWithLifecycle()
                val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
                val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

                val overlaySettingsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) {
                    viewModel.refreshPermissions(context)
                }

                val vpnConsentLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) { result ->
                    viewModel.refreshPermissions(context)
                    if (result.resultCode == Activity.RESULT_OK) {
                        LagSimulationManager.onVpnPermissionResult(context, true)
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) {
                    viewModel.refreshPermissions(context)
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                fun requestOverlay() {
                    runCatching {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            "package:${context.packageName}".toUri(),
                        )
                        overlaySettingsLauncher.launch(intent)
                    }
                }

                fun requestVpn() {
                    runCatching {
                        val prepareIntent = VpnService.prepare(context)
                        if (prepareIntent != null) {
                            vpnConsentLauncher.launch(prepareIntent)
                        } else {
                            viewModel.refreshPermissions(context)
                        }
                    }
                }

                fun requestNotifications() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                when (isKeyActivated) {
                    null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SpartanBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NeonGreen)
                        }
                    }

                    false -> {
                        ActivationScreen(
                            errorMessage = keyError,
                            unlockAnimating = unlockAnimating,
                            onSubmitKey = { viewModel.submitActivationKey(it) },
                            onClearError = { viewModel.clearKeyError() },
                        )
                    }

                    true -> {
                        LaunchedEffect(Unit) {
                            viewModel.probeAllRoutes()
                        }
                        MainDashboardScreen(
                            config = config,
                            runtimeState = runtimeState,
                            hasOverlayPermission = hasOverlayPermission,
                            hasVpnConsent = hasVpnConsent,
                            hasNotificationPermission = hasNotificationPermission,
                            installedApps = installedApps,
                            onToggleBothBubbles = {
                                viewModel.toggleBothBubbles(
                                    context = context,
                                    onNeedsOverlayPermission = ::requestOverlay,
                                )
                            },
                            onToggleFlBubble = {
                                viewModel.toggleFlBubble(
                                    context = context,
                                    onNeedsOverlayPermission = ::requestOverlay,
                                )
                            },
                            onToggleVpnBubble = {
                                viewModel.toggleVpnBubble(
                                    context = context,
                                    onNeedsOverlayPermission = ::requestOverlay,
                                )
                            },
                            onRequestOverlayPermission = ::requestOverlay,
                            onRequestVpnConsent = ::requestVpn,
                            onRequestNotificationPermission = ::requestNotifications,
                            onStartLag = { viewModel.startSimulation(context) },
                            onStopLag = { viewModel.stopSimulation(context) },
                            onConnectVpn = { viewModel.connectVpn(context) },
                            onDisconnectVpn = { viewModel.disconnectVpn(context) },
                            onSelectVpnRoute = { viewModel.selectVpnRoute(context, it) },
                            onProbeRoutes = { viewModel.probeAllRoutes() },
                            onSelectMode = { viewModel.selectMode(it) },
                            onIntensityChange = { viewModel.setIntensity(it) },
                            onSelectDuration = { viewModel.setDurationSeconds(it) },
                            onPingChange = { viewModel.setBasePingMs(it) },
                            onJitterChange = { viewModel.setJitterMs(it) },
                            onLossChange = { viewModel.setPacketLossPercent(it) },
                            onToggleEffect = { viewModel.toggleEffect(it) },
                            onPreCountdownChange = { viewModel.setPreCountdownEnabled(it) },
                            onTrafficScopeChange = { viewModel.setTrafficScope(it) },
                            onToggleTargetApp = { viewModel.toggleTargetPackage(it) },
                            onDismissError = { viewModel.clearError() },
                        )
                    }
                }
            }
        }
    }
}
