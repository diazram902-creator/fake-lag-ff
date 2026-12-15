package com.example.model

enum class LagMode(
    val displayName: String,
    val subtitle: String,
    val defaultIntensity: Int,
    val defaultPingMs: Int,
    val defaultJitterMs: Int,
    val defaultLossPercent: Int,
    val pingAlto: Boolean,
    val packetLoss: Boolean,
    val connectionFreeze: Boolean,
    val jitter: Boolean,
    val microCuts: Boolean,
    val fullFreeze: Boolean,
) {
    LOW_LAG(
        displayName = "LOW LAG",
        subtitle = "Modo Normal • Latencia suave",
        defaultIntensity = 30,
        defaultPingMs = 160,
        defaultJitterMs = 45,
        defaultLossPercent = 6,
        pingAlto = true,
        packetLoss = false,
        connectionFreeze = false,
        jitter = true,
        microCuts = false,
        fullFreeze = false,
    ),
    MEDIUM_LAG(
        displayName = "MEDIUM LAG",
        subtitle = "Inestabilidad media y micro cortes",
        defaultIntensity = 60,
        defaultPingMs = 380,
        defaultJitterMs = 130,
        defaultLossPercent = 22,
        pingAlto = true,
        packetLoss = true,
        connectionFreeze = false,
        jitter = true,
        microCuts = true,
        fullFreeze = false,
    ),
    EXTREME_LAG(
        displayName = "EXTREME LAG",
        subtitle = "Modo Extremo • Congelación agresiva",
        defaultIntensity = 95,
        defaultPingMs = 850,
        defaultJitterMs = 280,
        defaultLossPercent = 48,
        pingAlto = true,
        packetLoss = true,
        connectionFreeze = true,
        jitter = true,
        microCuts = true,
        fullFreeze = false,
    ),
    RANDOM_LAG(
        displayName = "RANDOM LAG",
        subtitle = "Picos aleatorios y pérdida variable",
        defaultIntensity = 70,
        defaultPingMs = 450,
        defaultJitterMs = 340,
        defaultLossPercent = 30,
        pingAlto = true,
        packetLoss = true,
        connectionFreeze = true,
        jitter = true,
        microCuts = true,
        fullFreeze = false,
    ),
    CUSTOM_LAG(
        displayName = "CUSTOM LAG",
        subtitle = "Modo Personalizado • Control total",
        defaultIntensity = 55,
        defaultPingMs = 300,
        defaultJitterMs = 120,
        defaultLossPercent = 18,
        pingAlto = true,
        packetLoss = true,
        connectionFreeze = false,
        jitter = true,
        microCuts = false,
        fullFreeze = false,
    ),
}

enum class SimulationVisualState(val label: String) {
    DISABLED("DESACTIVADO"),
    ACTIVATING("ACTIVANDO"),
    ACTIVE("ACTIVO"),
    COUNTDOWN("CUENTA ATRÁS"),
    STOPPED("DETENIDO"),
}

enum class TrafficScope(val label: String, val description: String) {
    SELECTED_APPS(
        label = "Apps seleccionadas",
        description = "Aplica la gestión local únicamente a las apps elegidas.",
    ),
    ALL_EXCEPT_SELF(
        label = "Todo el dispositivo",
        description = "Aplica la gestión local al tráfico de red del dispositivo.",
    ),
}

enum class BubblePanelMode {
    NONE,
    FAKE_LAG_PANEL,
    FAKE_LAG_DURATION_MENU,
    VPN_PANEL,
}

data class VpnRouteOption(
    val id: String,
    val name: String,
    val serverLabel: String,
    val dnsPrimary: String,
    val dnsSecondary: String,
    val probeHost: String,
    val probePort: Int,
    val measuredPingMs: Int? = null,
    val isReachable: Boolean = true,
) {
    companion object {
        val defaultRoutes: List<VpnRouteOption> = listOf(
            VpnRouteOption(
                id = "cloudflare",
                name = "Ruta Cloudflare Edge",
                serverLabel = "1.1.1.1 • DNS/TCP Edge",
                dnsPrimary = "1.1.1.1",
                dnsSecondary = "1.0.0.1",
                probeHost = "1.1.1.1",
                probePort = 443,
            ),
            VpnRouteOption(
                id = "google",
                name = "Ruta Google Anycast",
                serverLabel = "8.8.8.8 • Global Anycast",
                dnsPrimary = "8.8.8.8",
                dnsSecondary = "8.8.4.4",
                probeHost = "8.8.8.8",
                probePort = 443,
            ),
            VpnRouteOption(
                id = "quad9",
                name = "Ruta Quad9 Baja Carga",
                serverLabel = "9.9.9.9 • Ruta Filtrada",
                dnsPrimary = "9.9.9.9",
                dnsSecondary = "149.112.112.112",
                probeHost = "9.9.9.9",
                probePort = 443,
            ),
            VpnRouteOption(
                id = "opendns",
                name = "Ruta Cisco OpenDNS",
                serverLabel = "208.67.222.222 • Ruta Estándar",
                dnsPrimary = "208.67.222.222",
                dnsSecondary = "208.67.220.220",
                probeHost = "208.67.222.222",
                probePort = 443,
            ),
        )
    }
}

data class TargetAppInfo(
    val packageName: String,
    val appName: String,
    val isRecommendedGame: Boolean,
)

data class LagConfig(
    val mode: LagMode = LagMode.LOW_LAG,
    val intensityPercent: Int = 45,
    val durationSeconds: Int = 30,
    val basePingMs: Int = 260,
    val jitterMs: Int = 90,
    val packetLossPercent: Int = 15,
    val enablePingAlto: Boolean = true,
    val enablePacketLoss: Boolean = true,
    val enableConnectionFreeze: Boolean = false,
    val enableJitter: Boolean = true,
    val enableMicroCuts: Boolean = false,
    val enableFullFreeze: Boolean = false,
    val preActivationCountdownEnabled: Boolean = true,
    val trafficScope: TrafficScope = TrafficScope.SELECTED_APPS,
    val selectedPackages: Set<String> = emptySet(),
    val selectedVpnRouteId: String = "cloudflare",
)

data class LagRuntimeState(
    // Fake Lag state
    val visualState: SimulationVisualState = SimulationVisualState.DISABLED,
    val isRunning: Boolean = false,
    val preCountdownSeconds: Int = 0,
    val remainingSeconds: Int = 30,
    val elapsedSeconds: Int = 0,
    val currentSimulatedPingMs: Int = 0,
    val currentPacketLossPercent: Int = 0,
    val packetsProcessed: Long = 0L,
    val packetsDelayed: Long = 0L,
    val packetsDropped: Long = 0L,
    val isFreezeHoldingNow: Boolean = false,

    // Spartan VPN state
    val isVpnConnected: Boolean = false,
    val vpnElapsedSeconds: Int = 0,
    val realPingMs: Int? = null,
    val isProbingRoutes: Boolean = false,
    val routes: List<VpnRouteOption> = VpnRouteOption.defaultRoutes,
    val totalTxBytes: Long = 0L,
    val totalRxBytes: Long = 0L,
    val uploadSpeedBytesPerSec: Long = 0L,
    val downloadSpeedBytesPerSec: Long = 0L,

    // Dual Bubble Overlay state
    val isFlBubbleActive: Boolean = false,
    val isVpnBubbleActive: Boolean = false,
    val panelMode: BubblePanelMode = BubblePanelMode.NONE,
    val lastError: String? = null,
) {
    val isAnyBubbleActive: Boolean
        get() = isFlBubbleActive || isVpnBubbleActive

    val isAnyEngineActive: Boolean
        get() = isRunning || isVpnConnected
}
