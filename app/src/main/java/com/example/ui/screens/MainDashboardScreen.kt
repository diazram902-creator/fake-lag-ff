package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.LagRuntimeState
import com.example.model.SimulationVisualState
import com.example.model.TargetAppInfo
import com.example.model.TrafficScope
import com.example.model.VpnRouteOption
import com.example.overlay.SpartanBubbleVisual
import com.example.overlay.SpartanVpnBubbleVisual
import com.example.overlay.formatBytesCompact
import com.example.overlay.formatMmSs
import com.example.overlay.formatSpeedCompact
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.CyberPurpleContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenContainer
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SpartanBlack
import com.example.ui.theme.SpartanBorder
import com.example.ui.theme.SpartanSurface
import com.example.ui.theme.SpartanSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VpnBlue
import com.example.ui.theme.VpnBlueContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainDashboardScreen(
    config: LagConfig,
    runtimeState: LagRuntimeState,
    hasOverlayPermission: Boolean,
    hasVpnConsent: Boolean,
    hasNotificationPermission: Boolean,
    installedApps: List<TargetAppInfo>,
    onToggleBothBubbles: () -> Unit,
    onToggleFlBubble: () -> Unit,
    onToggleVpnBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestVpnConsent: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStartLag: () -> Unit,
    onStopLag: () -> Unit,
    onConnectVpn: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onSelectVpnRoute: (String) -> Unit,
    onProbeRoutes: () -> Unit,
    onSelectMode: (LagMode) -> Unit,
    onIntensityChange: (Int) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onPingChange: (Int) -> Unit,
    onJitterChange: (Int) -> Unit,
    onLossChange: (Int) -> Unit,
    onToggleEffect: (String) -> Unit,
    onPreCountdownChange: (Boolean) -> Unit,
    onTrafficScopeChange: (TrafficScope) -> Unit,
    onToggleTargetApp: (String) -> Unit,
    onDismissError: () -> Unit,
) {
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var appSearchQuery by remember { mutableStateOf("") }

    val infiniteTransition = rememberInfiniteTransition(label = "dashboard_led")
    val ledPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "led_alpha",
    )

    Scaffold(
        containerColor = SpartanBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_spartan_hero_1797328555492),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .alpha(0.32f),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, SpartanBlack)
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 1. Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_spartan_emblem_1797328555027),
                                contentDescription = "Logo Fake Lag Pro",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, NeonGreen, CircleShape),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.brand_spartan_title),
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "SISTEMA DE DOS BURBUJAS • FAKE LAG PRO",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = NeonGreen,
                                )
                            }
                        }
                    }

                    // Error Banner
                    AnimatedVisibility(visible = runtimeState.lastError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AlertRedContainer)
                                .border(1.dp, AlertRed, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AlertRed)
                                Text(
                                    text = runtimeState.lastError.orEmpty(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                )
                            }
                            TextButton(onClick = onDismissError) {
                                Text("OK", color = AlertRed, fontFamily = OrbitronFontFamily)
                            }
                        }
                    }

                    // 2. Dual Bubble Launcher & Permissions Card
                    SpartanCard(borderBrush = Brush.linearGradient(listOf(NeonGreen, VpnBlue, CyberPurple))) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpartanBubbleVisual(
                                    visualState = runtimeState.visualState,
                                    remainingSeconds = runtimeState.remainingSeconds,
                                    totalDurationSeconds = config.durationSeconds,
                                    preCountdownSeconds = runtimeState.preCountdownSeconds,
                                    isFreezeHolding = runtimeState.isFreezeHoldingNow,
                                    size = 62.dp,
                                )
                                SpartanVpnBubbleVisual(
                                    isConnected = runtimeState.isVpnConnected,
                                    realPingMs = runtimeState.realPingMs,
                                    size = 62.dp,
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f).padding(start = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "BURBUJAS FLOTANTES",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Activa ambas o controla FL y VPN por separado sobre Free Fire.",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        val bothActive = runtimeState.isFlBubbleActive && runtimeState.isVpnBubbleActive
                        Button(
                            onClick = onToggleBothBubbles,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("activate_bubble_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (bothActive) CyberPurple else NeonGreen,
                                contentColor = if (bothActive) TextPrimary else SpartanBlack,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = if (bothActive) Icons.Default.VisibilityOff else Icons.Default.BubbleChart,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (bothActive) "OCULTAR BURBUJAS" else "ACTIVAR BURBUJA",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Live Global Telemetry Strip (Ping Real, Ping Simulado, Loss, ↓/↑)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TelemetryBox(
                                title = "PING REAL",
                                value = runtimeState.realPingMs?.let { "${it} ms" } ?: "-- ms",
                                accent = VpnBlue,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "PING SIM.",
                                value = if (runtimeState.isRunning) "${runtimeState.currentSimulatedPingMs} ms" else "0 ms",
                                accent = NeonGreen,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "DESCARGA ↓",
                                value = formatSpeedCompact(runtimeState.downloadSpeedBytesPerSec),
                                accent = CyberPurple,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "SUBIDA ↑",
                                value = formatSpeedCompact(runtimeState.uploadSpeedBytesPerSec),
                                accent = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PermissionBadge(
                                label = if (hasOverlayPermission) "Superposición OK" else "Dar Superposición",
                                granted = hasOverlayPermission,
                                icon = Icons.Default.Layers,
                                onClick = onRequestOverlayPermission,
                            )
                            PermissionBadge(
                                label = if (hasVpnConsent) "VPN Local OK" else "Autorizar VPN",
                                granted = hasVpnConsent,
                                icon = Icons.Default.VpnKey,
                                onClick = onRequestVpnConsent,
                            )
                            PermissionBadge(
                                label = if (hasNotificationPermission) "Notificaciones OK" else "Dar Notificaciones",
                                granted = hasNotificationPermission,
                                icon = Icons.Default.Notifications,
                                onClick = onRequestNotificationPermission,
                            )
                        }
                    }

                    // 3. INDEPENDENT CARD 1: SPARTAN FAKE LAG
                    val flStatusColor = if (runtimeState.isRunning) NeonGreen else AlertRed
                    SpartanCard(borderBrush = Brush.linearGradient(listOf(AlertRed, NeonGreen))) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SpartanBubbleVisual(
                                    visualState = runtimeState.visualState,
                                    remainingSeconds = runtimeState.remainingSeconds,
                                    totalDurationSeconds = config.durationSeconds,
                                    preCountdownSeconds = runtimeState.preCountdownSeconds,
                                    isFreezeHolding = runtimeState.isFreezeHoldingNow,
                                    size = 54.dp,
                                )
                                Column {
                                    Text(
                                        text = "SPARTAN FAKE LAG",
                                        fontFamily = OrbitronFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextPrimary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    flStatusColor.copy(
                                                        alpha = if (runtimeState.isRunning) ledPulse else 1f
                                                    )
                                                ),
                                        )
                                        Text(
                                            text = "Estado: ${if (runtimeState.isRunning) "ACTIVADO" else "DESACTIVADO"}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = flStatusColor,
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onToggleFlBubble,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("toggle_fl_bubble_button"),
                            ) {
                                Text(
                                    text = if (runtimeState.isFlBubbleActive) "Ocultar FL" else "Burbuja FL",
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 10.sp,
                                    color = if (runtimeState.isFlBubbleActive) AlertRed else NeonGreen,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TelemetryBox(
                                title = "PING SIMULADO",
                                value = if (runtimeState.isRunning) "${runtimeState.currentSimulatedPingMs} ms" else "${config.basePingMs} ms",
                                accent = NeonGreen,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "PÉRDIDA PAQ.",
                                value = if (runtimeState.isRunning) "${runtimeState.currentPacketLossPercent}%" else "${config.packetLossPercent}%",
                                accent = AlertRed,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "ACTIVO / REST.",
                                value = "${formatMmSs(runtimeState.elapsedSeconds)} / ${formatMmSs(runtimeState.remainingSeconds)}",
                                accent = TextPrimary,
                                modifier = Modifier.weight(1.2f),
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onStartLag,
                                enabled = !runtimeState.isRunning &&
                                    runtimeState.visualState != SimulationVisualState.ACTIVATING,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("start_lag_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonGreen,
                                    contentColor = SpartanBlack,
                                    disabledContainerColor = NeonGreenContainer,
                                    disabledContentColor = NeonGreen.copy(alpha = 0.5f),
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "START FAKE LAG",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }

                            Button(
                                onClick = onStopLag,
                                enabled = runtimeState.isRunning ||
                                    runtimeState.visualState == SimulationVisualState.ACTIVATING,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("stop_lag_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlertRed,
                                    contentColor = TextPrimary,
                                    disabledContainerColor = SpartanSurfaceVariant,
                                    disabledContentColor = TextMuted,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "STOP FAKE LAG",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    // 4. INDEPENDENT CARD 2: SPARTAN VPN
                    val vpnStatusColor = if (runtimeState.isVpnConnected) VpnBlue else TextMuted
                    val selectedRoute = runtimeState.routes.firstOrNull { it.id == config.selectedVpnRouteId }
                        ?: runtimeState.routes.firstOrNull()
                        ?: VpnRouteOption.defaultRoutes.first()

                    SpartanCard(borderBrush = Brush.linearGradient(listOf(VpnBlue, CyberPurple))) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SpartanVpnBubbleVisual(
                                    isConnected = runtimeState.isVpnConnected,
                                    realPingMs = runtimeState.realPingMs,
                                    size = 54.dp,
                                )
                                Column {
                                    Text(
                                        text = "SPARTAN VPN",
                                        fontFamily = OrbitronFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextPrimary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    vpnStatusColor.copy(
                                                        alpha = if (runtimeState.isVpnConnected) ledPulse else 1f
                                                    )
                                                ),
                                        )
                                        Text(
                                            text = "Estado: ${if (runtimeState.isVpnConnected) "CONECTADA" else "DESCONECTADA"}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = vpnStatusColor,
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onToggleVpnBubble,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("toggle_vpn_bubble_button"),
                            ) {
                                Text(
                                    text = if (runtimeState.isVpnBubbleActive) "Ocultar VPN" else "Burbuja VPN",
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 10.sp,
                                    color = if (runtimeState.isVpnBubbleActive) CyberPurple else VpnBlue,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TelemetryBox(
                                title = "PING REAL MEDIDO",
                                value = runtimeState.realPingMs?.let { "$it ms" } ?: "-- ms",
                                accent = VpnBlue,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryBox(
                                title = "TX / RX TOTAL",
                                value = "${formatBytesCompact(runtimeState.totalTxBytes)} / ${formatBytesCompact(runtimeState.totalRxBytes)}",
                                accent = CyberPurple,
                                modifier = Modifier.weight(1.25f),
                            )
                            TelemetryBox(
                                title = "TIEMPO VPN",
                                value = formatMmSs(runtimeState.vpnElapsedSeconds),
                                accent = TextPrimary,
                                modifier = Modifier.weight(0.95f),
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SERVIDOR Y RUTA SELECCIONADA",
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 10.sp,
                                    color = TextSecondary,
                                )
                                Text(
                                    text = "${selectedRoute.name} (${selectedRoute.dnsPrimary})",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = VpnBlue,
                                )
                            }
                            TextButton(onClick = onProbeRoutes) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = VpnBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (runtimeState.isProbingRoutes) "MIDIENDO..." else "COMPARAR",
                                    fontFamily = OrbitronFontFamily,
                                    fontSize = 10.sp,
                                    color = VpnBlue,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            runtimeState.routes.forEach { route ->
                                val selected = route.id == config.selectedVpnRouteId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) VpnBlueContainer else SpartanSurfaceVariant)
                                        .border(
                                            1.dp,
                                            if (selected) VpnBlue else SpartanBorder,
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onSelectVpnRoute(route.id) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = route.name,
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (selected) VpnBlue else TextPrimary,
                                        )
                                        Text(
                                            text = route.serverLabel,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        text = route.measuredPingMs?.let { "$it ms" }
                                            ?: if (route.isReachable) "--" else "Sin resp.",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (route.measuredPingMs != null) VpnBlue else TextSecondary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onConnectVpn,
                                enabled = !runtimeState.isVpnConnected,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("connect_vpn_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VpnBlue,
                                    contentColor = SpartanBlack,
                                    disabledContainerColor = VpnBlueContainer,
                                    disabledContentColor = VpnBlue.copy(alpha = 0.5f),
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "CONNECT VPN",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }

                            Button(
                                onClick = onDisconnectVpn,
                                enabled = runtimeState.isVpnConnected,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("disconnect_vpn_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyberPurple,
                                    contentColor = TextPrimary,
                                    disabledContainerColor = SpartanSurfaceVariant,
                                    disabledContentColor = TextMuted,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "DISCONNECT VPN",
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    // 5. Modes, Intensity & Duration Card
                    SpartanCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                            Text(
                                text = "MODOS E INTENSIDAD FAKE LAG",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LagMode.entries.forEach { mode ->
                                val selected = config.mode == mode
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) NeonGreenContainer else SpartanSurfaceVariant)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (selected) NeonGreen else SpartanBorder,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onSelectMode(mode) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        fontFamily = OrbitronFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (selected) NeonGreen else TextPrimary,
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontSize = 10.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "INTENSIDAD DEL LAG",
                                fontFamily = OrbitronFontFamily,
                                fontSize = 12.sp,
                                color = TextSecondary,
                            )
                            Text(
                                text = "${config.intensityPercent}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = NeonGreen,
                            )
                        }

                        Slider(
                            value = config.intensityPercent.toFloat(),
                            onValueChange = { onIntensityChange(it.roundToInt().coerceIn(1, 100)) },
                            valueRange = 1f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = NeonGreen,
                                activeTrackColor = NeonGreen,
                                inactiveTrackColor = SpartanSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("intensity_slider"),
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(18.dp))
                            Text(
                                text = "DURACIÓN AUTOMÁTICA (${formatMmSs(config.durationSeconds)})",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val presets = listOf(5, 10, 15, 30, 60, 120)
                            presets.forEach { sec ->
                                val selected = config.durationSeconds == sec
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) CyberPurpleContainer else SpartanSurfaceVariant)
                                        .border(
                                            1.dp,
                                            if (selected) CyberPurple else SpartanBorder,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onSelectDuration(sec) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                ) {
                                    Text(
                                        text = "${sec}s",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (selected) CyberPurple else TextPrimary,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SpartanSurfaceVariant)
                                    .border(1.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .clickable { showCustomDurationDialog = true }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = "Personalizado",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = NeonGreen,
                                )
                            }
                        }
                    }

                    // 6. Artificial Lag Engine Effects Matrix
                    SpartanCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(18.dp))
                            Text(
                                text = "MOTOR DE FAKE LAG ARTIFICIAL",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        EffectSwitchRow(
                            title = "PING ALTO",
                            subtitle = "Retraso base configurable (${config.basePingMs} ms)",
                            checked = config.enablePingAlto,
                            onCheckedChange = { onToggleEffect("ping") },
                        )
                        if (config.enablePingAlto) {
                            Slider(
                                value = config.basePingMs.toFloat(),
                                onValueChange = { onPingChange(it.roundToInt()) },
                                valueRange = 40f..1500f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NeonGreen,
                                    activeTrackColor = NeonGreen,
                                    inactiveTrackColor = SpartanSurfaceVariant,
                                ),
                            )
                        }

                        EffectSwitchRow(
                            title = "PACKET LOSS",
                            subtitle = "Descarte controlado de paquetes (${config.packetLossPercent}%)",
                            checked = config.enablePacketLoss,
                            onCheckedChange = { onToggleEffect("loss") },
                        )
                        if (config.enablePacketLoss) {
                            Slider(
                                value = config.packetLossPercent.toFloat(),
                                onValueChange = { onLossChange(it.roundToInt()) },
                                valueRange = 0f..90f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyberPurple,
                                    activeTrackColor = CyberPurple,
                                    inactiveTrackColor = SpartanSurfaceVariant,
                                ),
                            )
                        }

                        EffectSwitchRow(
                            title = "JITTER",
                            subtitle = "Variación aleatoria de respuesta (±${config.jitterMs} ms)",
                            checked = config.enableJitter,
                            onCheckedChange = { onToggleEffect("jitter") },
                        )
                        if (config.enableJitter) {
                            Slider(
                                value = config.jitterMs.toFloat(),
                                onValueChange = { onJitterChange(it.roundToInt()) },
                                valueRange = 0f..600f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NeonGreen,
                                    activeTrackColor = NeonGreen,
                                    inactiveTrackColor = SpartanSurfaceVariant,
                                ),
                            )
                        }

                        EffectSwitchRow(
                            title = "CONNECTION FREEZE",
                            subtitle = "Pausa temporal del tráfico y reanudación automática",
                            checked = config.enableConnectionFreeze,
                            onCheckedChange = { onToggleEffect("freeze") },
                        )
                        EffectSwitchRow(
                            title = "MICRO CORTES",
                            subtitle = "Interrupciones breves y repetidas de conectividad",
                            checked = config.enableMicroCuts,
                            onCheckedChange = { onToggleEffect("micro") },
                        )
                        EffectSwitchRow(
                            title = "FULL FREEZE",
                            subtitle = "Bloqueo temporal reversible del tráfico seleccionado",
                            checked = config.enableFullFreeze,
                            onCheckedChange = { onToggleEffect("full") },
                        )
                        EffectSwitchRow(
                            title = "CUENTA ATRÁS AL INICIAR",
                            subtitle = "Animación de carga 3..2..1 antes de activar el efecto",
                            checked = config.preActivationCountdownEnabled,
                            onCheckedChange = onPreCountdownChange,
                        )
                    }

                    // 7. Per-App Traffic Scope Selector
                    SpartanCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                            Text(
                                text = "ALCANCE DEL TRÁFICO (COORDINADOR ÚNICO)",
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TextPrimary,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TrafficScope.entries.forEach { scopeOption ->
                                val selected = config.trafficScope == scopeOption
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) NeonGreenContainer else SpartanSurfaceVariant)
                                        .border(
                                            1.dp,
                                            if (selected) NeonGreen else SpartanBorder,
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onTrafficScopeChange(scopeOption) }
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        text = scopeOption.label,
                                        fontFamily = OrbitronFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) NeonGreen else TextPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = scopeOption.description,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontSize = 10.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = config.trafficScope == TrafficScope.SELECTED_APPS) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = appSearchQuery,
                                    onValueChange = { appSearchQuery = it },
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            "Buscar app (ej. Free Fire)...",
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontSize = 12.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = NeonGreen)
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonGreen,
                                        unfocusedBorderColor = SpartanBorder,
                                        focusedContainerColor = SpartanBlack,
                                        unfocusedContainerColor = SpartanBlack,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                val filteredApps = remember(installedApps, appSearchQuery) {
                                    if (appSearchQuery.isBlank()) {
                                        installedApps
                                    } else {
                                        installedApps.filter {
                                            it.appName.contains(appSearchQuery, ignoreCase = true) ||
                                                it.packageName.contains(appSearchQuery, ignoreCase = true)
                                        }
                                    }
                                }

                                if (filteredApps.isEmpty()) {
                                    Text(
                                        text = "No se encontraron apps instaladas con ese filtro. Si no seleccionas ninguna, se aplicará con exclusión segura de Fake Lag Pro.",
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SpartanBlack)
                                            .border(1.dp, SpartanBorder, RoundedCornerShape(12.dp)),
                                        contentPadding = PaddingValues(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(filteredApps, key = { it.packageName }) { app ->
                                            val checked = config.selectedPackages.contains(app.packageName)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (checked) NeonGreenContainer.copy(alpha = 0.55f)
                                                        else Color.Transparent
                                                    )
                                                    .clickable { onToggleTargetApp(app.packageName) }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { onToggleTargetApp(app.packageName) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = NeonGreen,
                                                        checkmarkColor = SpartanBlack,
                                                        uncheckedColor = TextSecondary,
                                                    ),
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = app.appName,
                                                            fontFamily = SpaceGroteskFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            color = TextPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        if (app.isRecommendedGame) {
                                                            Text(
                                                                text = "JUEGO",
                                                                fontFamily = OrbitronFontFamily,
                                                                fontSize = 9.sp,
                                                                color = NeonGreen,
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(NeonGreenContainer)
                                                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = app.packageName,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 10.sp,
                                                        color = TextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = VpnBlue, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Motor VPN único coordinador: puedes detener Fake Lag o VPN por separado sin bloquear Internet.",
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 11.sp,
                                color = TextSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showCustomDurationDialog) {
        var customText by remember { mutableStateOf(config.durationSeconds.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            containerColor = SpartanSurface,
            title = {
                Text(
                    text = "DURACIÓN PERSONALIZADA",
                    fontFamily = OrbitronFontFamily,
                    fontSize = 15.sp,
                    color = TextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ingresa los segundos (entre 3 y 3600):",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondary,
                    )
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { value ->
                            customText = value.filter { it.isDigit() }.take(4)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonGreen,
                            unfocusedBorderColor = SpartanBorder,
                        ),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = customText.toIntOrNull()?.coerceIn(3, 3600) ?: 30
                        onSelectDuration(parsed)
                        showCustomDurationDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = SpartanBlack,
                    ),
                ) {
                    Text("APLICAR", fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) {
                    Text("CANCELAR", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun SpartanCard(
    borderBrush: Brush = Brush.linearGradient(listOf(SpartanBorder, SpartanBorder)),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderBrush, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = SpartanSurface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
private fun PermissionBadge(
    label: String,
    granted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val borderColor = if (granted) NeonGreen.copy(alpha = 0.6f) else AmberWarning
    val bgColor = if (granted) NeonGreenContainer else AmberContainer
    val textColor = if (granted) NeonGreen else AmberWarning

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.Check else icon,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = textColor,
        )
    }
}

@Composable
private fun TelemetryBox(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SpartanBlack)
            .border(1.dp, SpartanBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            fontFamily = OrbitronFontFamily,
            fontSize = 7.5.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EffectSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (checked) NeonGreen else TextPrimary,
            )
            Text(
                text = subtitle,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SpartanBlack,
                checkedTrackColor = NeonGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SpartanSurfaceVariant,
                uncheckedBorderColor = SpartanBorder,
            ),
        )
    }
}
