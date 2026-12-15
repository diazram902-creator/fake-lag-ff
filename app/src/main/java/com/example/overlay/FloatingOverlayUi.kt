package com.example.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BubblePanelMode
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.LagRuntimeState
import com.example.model.SimulationVisualState
import com.example.model.VpnRouteOption
import com.example.ui.theme.AlertRed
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VpnBlue
import com.example.ui.theme.VpnBlueContainer
import kotlin.math.roundToInt

@Composable
fun FloatingOverlayPanelHost(
    config: LagConfig,
    runtimeState: LagRuntimeState,
    onStartLag: () -> Unit,
    onStopLag: () -> Unit,
    onSelectMode: (LagMode) -> Unit,
    onIntensityChange: (Int) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onToggleEffect: (String) -> Unit,
    onConnectVpn: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onSelectVpnRoute: (String) -> Unit,
    onProbeRoutes: () -> Unit,
    onSwitchPanel: (BubblePanelMode) -> Unit,
    onMinimize: () -> Unit,
    onCloseFlBubble: () -> Unit,
    onCloseVpnBubble: () -> Unit,
) {
    AnimatedVisibility(
        visible = runtimeState.panelMode != BubblePanelMode.NONE,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f),
    ) {
        when (runtimeState.panelMode) {
            BubblePanelMode.FAKE_LAG_PANEL -> FloatingControlPanel(
                config = config,
                runtimeState = runtimeState,
                onStartLag = onStartLag,
                onStopLag = onStopLag,
                onSelectMode = onSelectMode,
                onIntensityChange = onIntensityChange,
                onToggleEffect = onToggleEffect,
                onOpenDurationMenu = { onSwitchPanel(BubblePanelMode.FAKE_LAG_DURATION_MENU) },
                onMinimize = onMinimize,
                onCloseBubble = onCloseFlBubble,
            )

            BubblePanelMode.FAKE_LAG_DURATION_MENU -> FloatingDurationMenu(
                config = config,
                runtimeState = runtimeState,
                onSelectDuration = onSelectDuration,
                onStartLag = onStartLag,
                onStopLag = onStopLag,
                onOpenControlPanel = { onSwitchPanel(BubblePanelMode.FAKE_LAG_PANEL) },
                onMinimize = onMinimize,
                onClose = onMinimize,
            )

            BubblePanelMode.VPN_PANEL -> FloatingVpnPanel(
                config = config,
                runtimeState = runtimeState,
                onConnectVpn = onConnectVpn,
                onDisconnectVpn = onDisconnectVpn,
                onSelectRoute = onSelectVpnRoute,
                onProbeRoutes = onProbeRoutes,
                onMinimize = onMinimize,
                onCloseBubble = onCloseVpnBubble,
            )

            BubblePanelMode.NONE -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingControlPanel(
    config: LagConfig,
    runtimeState: LagRuntimeState,
    onStartLag: () -> Unit,
    onStopLag: () -> Unit,
    onSelectMode: (LagMode) -> Unit,
    onIntensityChange: (Int) -> Unit,
    onToggleEffect: (String) -> Unit,
    onOpenDurationMenu: () -> Unit,
    onMinimize: () -> Unit,
    onCloseBubble: () -> Unit,
) {
    val statusLedColor = when (runtimeState.visualState) {
        SimulationVisualState.ACTIVE,
        SimulationVisualState.COUNTDOWN -> NeonGreen
        SimulationVisualState.ACTIVATING -> AmberWarning
        SimulationVisualState.STOPPED -> AlertRed
        SimulationVisualState.DISABLED -> TextSecondary
    }

    Surface(
        modifier = Modifier
            .widthIn(min = 296.dp, max = 336.dp)
            .heightIn(max = 390.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(AlertRed, NeonGreen)),
                shape = RoundedCornerShape(20.dp),
            ),
        shape = RoundedCornerShape(20.dp),
        color = SpartanSurface.copy(alpha = 0.96f),
        shadowElevation = 16.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusLedColor),
                    )
                    Column {
                        Text(
                            text = "SPARTAN FAKE LAG",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (runtimeState.isRunning) "ACTIVADO • ${runtimeState.visualState.label}" else "DESACTIVADO",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = statusLedColor,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenDurationMenu, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Duración",
                            tint = NeonGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.size(34.dp).testTag("overlay_minimize_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Minimize,
                            contentDescription = "Minimizar panel",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onCloseBubble,
                        modifier = Modifier.size(34.dp).testTag("overlay_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar burbuja FL",
                            tint = AlertRed,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SpartanBlack)
                    .border(1.dp, SpartanBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OverlayMetric(
                    label = "PING SIM",
                    value = if (runtimeState.isRunning) "${runtimeState.currentSimulatedPingMs}ms" else "--",
                    valueColor = NeonGreen,
                )
                OverlayMetric(
                    label = "LOSS",
                    value = if (runtimeState.isRunning) "${runtimeState.currentPacketLossPercent}%" else "--",
                    valueColor = AlertRed,
                )
                OverlayMetric(
                    label = "TIMER",
                    value = formatMmSs(runtimeState.remainingSeconds),
                    valueColor = TextPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onStartLag,
                    enabled = !runtimeState.isRunning &&
                        runtimeState.visualState != SimulationVisualState.ACTIVATING,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("overlay_start_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = SpartanBlack,
                        disabledContainerColor = NeonGreenContainer,
                        disabledContentColor = NeonGreen.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "START",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                Button(
                    onClick = onStopLag,
                    enabled = runtimeState.isRunning ||
                        runtimeState.visualState == SimulationVisualState.ACTIVATING,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("overlay_stop_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = TextPrimary,
                        disabledContainerColor = SpartanSurfaceVariant,
                        disabledContentColor = TextSecondary.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "STOP",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
            }

            Text(
                text = "MODO",
                fontFamily = OrbitronFontFamily,
                fontSize = 10.sp,
                color = TextSecondary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LagMode.entries.forEach { mode ->
                    val selected = config.mode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) NeonGreenContainer else SpartanSurfaceVariant)
                            .border(
                                width = 1.dp,
                                color = if (selected) NeonGreen else SpartanBorder,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = mode.displayName,
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (selected) NeonGreen else TextSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "INTENSIDAD",
                    fontFamily = OrbitronFontFamily,
                    fontSize = 10.sp,
                    color = TextSecondary,
                )
                Text(
                    text = "${config.intensityPercent}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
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
                modifier = Modifier.height(28.dp),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EffectChip("Ping Alto", config.enablePingAlto, NeonGreen) { onToggleEffect("ping") }
                EffectChip("Packet Loss", config.enablePacketLoss, AlertRed) { onToggleEffect("loss") }
                EffectChip("Freeze", config.enableConnectionFreeze, CyberPurple) { onToggleEffect("freeze") }
                EffectChip("Jitter", config.enableJitter, NeonGreen) { onToggleEffect("jitter") }
                EffectChip("Micro Cortes", config.enableMicroCuts, AlertRed) { onToggleEffect("micro") }
                EffectChip("Full Freeze", config.enableFullFreeze, CyberPurple) { onToggleEffect("full") }
            }
        }
    }
}

@Composable
private fun FloatingVpnPanel(
    config: LagConfig,
    runtimeState: LagRuntimeState,
    onConnectVpn: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onProbeRoutes: () -> Unit,
    onMinimize: () -> Unit,
    onCloseBubble: () -> Unit,
) {
    val selectedRoute = runtimeState.routes.firstOrNull { it.id == config.selectedVpnRouteId }
        ?: runtimeState.routes.firstOrNull()
        ?: VpnRouteOption.defaultRoutes.first()

    Surface(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 340.dp)
            .heightIn(max = 390.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(VpnBlue, CyberPurple)),
                shape = RoundedCornerShape(20.dp),
            ),
        shape = RoundedCornerShape(20.dp),
        color = SpartanSurface.copy(alpha = 0.97f),
        shadowElevation = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (runtimeState.isVpnConnected) VpnBlue else TextSecondary),
                    )
                    Column {
                        Text(
                            text = "SPARTAN VPN",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (runtimeState.isVpnConnected) {
                                "CONECTADA • ${formatMmSs(runtimeState.vpnElapsedSeconds)}"
                            } else {
                                "DESCONECTADA"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = if (runtimeState.isVpnConnected) VpnBlue else TextSecondary,
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onProbeRoutes,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Medir latencia real",
                            tint = VpnBlue,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onMinimize, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Minimize,
                            contentDescription = "Minimizar panel VPN",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onCloseBubble, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar burbuja VPN",
                            tint = AlertRed,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Real latency & TX/RX metrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SpartanBlack)
                    .border(1.dp, SpartanBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OverlayMetric(
                    label = "PING REAL",
                    value = runtimeState.realPingMs?.let { "${it}ms" } ?: "Medir",
                    valueColor = VpnBlue,
                )
                OverlayMetric(
                    label = "TX ↑",
                    value = formatBytesCompact(runtimeState.totalTxBytes),
                    valueColor = CyberPurple,
                )
                OverlayMetric(
                    label = "RX ↓",
                    value = formatBytesCompact(runtimeState.totalRxBytes),
                    valueColor = TextPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Ruta: ${selectedRoute.name}",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary,
                )
                Text(
                    text = "↓ ${formatSpeedCompact(runtimeState.downloadSpeedBytesPerSec)} • ↑ ${formatSpeedCompact(runtimeState.uploadSpeedBytesPerSec)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = VpnBlue,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onConnectVpn,
                    enabled = !runtimeState.isVpnConnected,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("overlay_connect_vpn_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VpnBlue,
                        contentColor = SpartanBlack,
                        disabledContainerColor = VpnBlueContainer,
                        disabledContentColor = VpnBlue.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "CONNECT",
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
                        .height(48.dp)
                        .testTag("overlay_disconnect_vpn_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberPurple,
                        contentColor = TextPrimary,
                        disabledContainerColor = SpartanSurfaceVariant,
                        disabledContentColor = TextSecondary.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "DISCONNECT",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                }
            }

            Text(
                text = if (runtimeState.isProbingRoutes) {
                    "MIDIENDO LATENCIA REAL..."
                } else {
                    "RUTAS Y SERVIDORES (PING REAL)"
                },
                fontFamily = OrbitronFontFamily,
                fontSize = 10.sp,
                color = TextSecondary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                runtimeState.routes.forEach { route ->
                    val isSelected = route.id == config.selectedVpnRouteId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) VpnBlueContainer else SpartanSurfaceVariant)
                            .border(
                                1.dp,
                                if (isSelected) VpnBlue else SpartanBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onSelectRoute(route.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = route.name,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) VpnBlue else TextPrimary,
                            )
                            Text(
                                text = route.serverLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                color = TextSecondary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = route.measuredPingMs?.let { "${it} ms" }
                                    ?: if (route.isReachable) "--" else "N/A",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (route.measuredPingMs != null) VpnBlue else TextSecondary,
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionada",
                                    tint = VpnBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingDurationMenu(
    config: LagConfig,
    runtimeState: LagRuntimeState,
    onSelectDuration: (Int) -> Unit,
    onStartLag: () -> Unit,
    onStopLag: () -> Unit,
    onOpenControlPanel: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
) {
    var showCustomAdjuster by remember { mutableStateOf(false) }
    val presets = listOf(5, 10, 15, 30, 60, 120)

    Surface(
        modifier = Modifier
            .widthIn(min = 290.dp, max = 330.dp)
            .heightIn(max = 390.dp)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(AlertRed, NeonGreen)),
                shape = RoundedCornerShape(22.dp),
            ),
        shape = RoundedCornerShape(22.dp),
        color = SpartanSurface.copy(alpha = 0.97f),
        shadowElevation = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "HACK SPARTAN XMX",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary,
                    )
                    val estadoText = if (runtimeState.isRunning) "ACTIVADO" else "DESACTIVADO"
                    Text(
                        text = "Estado: $estadoText • Activo: ${formatMmSs(runtimeState.elapsedSeconds)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = if (runtimeState.isRunning) NeonGreen else TextSecondary,
                    )
                }

                Row {
                    IconButton(onClick = onMinimize, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Minimize,
                            contentDescription = "Minimizar",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar menú",
                            tint = AlertRed,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SpartanBlack)
                    .border(
                        1.dp,
                        if (runtimeState.isRunning) NeonGreen else AlertRed,
                        RoundedCornerShape(16.dp),
                    )
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatMmSs(
                        if (runtimeState.isRunning) runtimeState.remainingSeconds else config.durationSeconds
                    ),
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    color = if (runtimeState.isRunning) NeonGreen else TextPrimary,
                    letterSpacing = 3.sp,
                )
            }

            Text(
                text = "SELECTOR DE DURACIÓN",
                fontFamily = OrbitronFontFamily,
                fontSize = 10.sp,
                color = TextSecondary,
                modifier = Modifier.align(Alignment.Start),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { sec ->
                    val selected = config.durationSeconds == sec && !showCustomAdjuster
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) NeonGreenContainer else SpartanSurfaceVariant)
                            .border(
                                1.dp,
                                if (selected) NeonGreen else SpartanBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable {
                                showCustomAdjuster = false
                                onSelectDuration(sec)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "${sec}s",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (selected) NeonGreen else TextPrimary,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (showCustomAdjuster) CyberPurpleContainer else SpartanSurfaceVariant)
                        .border(
                            1.dp,
                            if (showCustomAdjuster) CyberPurple else SpartanBorder,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { showCustomAdjuster = !showCustomAdjuster }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Personalizado",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (showCustomAdjuster) CyberPurple else TextPrimary,
                    )
                }
            }

            if (showCustomAdjuster) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(-15, -5, 5, 15).forEach { delta ->
                        OutlinedButton(
                            onClick = {
                                onSelectDuration((config.durationSeconds + delta).coerceIn(3, 600))
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (delta > 0) "+${delta}s" else "${delta}s",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = NeonGreen,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (runtimeState.isRunning) onStopLag() else onStartLag()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (runtimeState.isRunning) AlertRed else NeonGreen,
                        contentColor = if (runtimeState.isRunning) TextPrimary else SpartanBlack,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = if (runtimeState.isRunning) Icons.Default.Stop else Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (runtimeState.isRunning) "STOP" else "START",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                OutlinedButton(
                    onClick = onOpenControlPanel,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "PANEL",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NeonGreen,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayMetric(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontFamily = OrbitronFontFamily,
            fontSize = 9.sp,
            color = TextSecondary,
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
        )
    }
}

@Composable
private fun EffectChip(
    label: String,
    enabled: Boolean,
    activeBorder: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) activeBorder.copy(alpha = 0.16f) else SpartanBlack)
            .border(
                1.dp,
                if (enabled) activeBorder else SpartanBorder,
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = if (enabled) TextPrimary else TextSecondary,
        )
    }
}
