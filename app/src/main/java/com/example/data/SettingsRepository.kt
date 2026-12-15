package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.TrafficScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.spartanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "spartan_xmx_prefs"
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.spartanDataStore)

    private object Keys {
        val KEY_ACTIVATED = booleanPreferencesKey("key_activated")
        val MODE = stringPreferencesKey("lag_mode")
        val INTENSITY = intPreferencesKey("intensity_percent")
        val DURATION = intPreferencesKey("duration_seconds")
        val BASE_PING = intPreferencesKey("base_ping_ms")
        val JITTER = intPreferencesKey("jitter_ms")
        val PACKET_LOSS = intPreferencesKey("packet_loss_percent")
        val EN_PING_ALTO = booleanPreferencesKey("en_ping_alto")
        val EN_PACKET_LOSS = booleanPreferencesKey("en_packet_loss")
        val EN_CONN_FREEZE = booleanPreferencesKey("en_conn_freeze")
        val EN_JITTER = booleanPreferencesKey("en_jitter")
        val EN_MICRO_CUTS = booleanPreferencesKey("en_micro_cuts")
        val EN_FULL_FREEZE = booleanPreferencesKey("en_full_freeze")
        val PRE_COUNTDOWN = booleanPreferencesKey("pre_countdown_enabled")
        val TRAFFIC_SCOPE = stringPreferencesKey("traffic_scope")
        val SELECTED_PACKAGES = stringSetPreferencesKey("selected_packages")
        val SELECTED_VPN_ROUTE = stringPreferencesKey("selected_vpn_route")
        val FL_BUBBLE_X = intPreferencesKey("bubble_pos_x")
        val FL_BUBBLE_Y = intPreferencesKey("bubble_pos_y")
        val VPN_BUBBLE_X = intPreferencesKey("vpn_bubble_pos_x")
        val VPN_BUBBLE_Y = intPreferencesKey("vpn_bubble_pos_y")
    }

    val isKeyActivatedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.KEY_ACTIVATED] ?: false
    }

    val configFlow: Flow<LagConfig> = dataStore.data.map { prefs ->
        val mode = prefs[Keys.MODE]?.let { runCatching { LagMode.valueOf(it) }.getOrNull() }
            ?: LagMode.LOW_LAG
        val scope = prefs[Keys.TRAFFIC_SCOPE]?.let { runCatching { TrafficScope.valueOf(it) }.getOrNull() }
            ?: TrafficScope.SELECTED_APPS

        LagConfig(
            mode = mode,
            intensityPercent = (prefs[Keys.INTENSITY] ?: mode.defaultIntensity).coerceIn(1, 100),
            durationSeconds = (prefs[Keys.DURATION] ?: 30).coerceIn(3, 3600),
            basePingMs = (prefs[Keys.BASE_PING] ?: mode.defaultPingMs).coerceIn(20, 2000),
            jitterMs = (prefs[Keys.JITTER] ?: mode.defaultJitterMs).coerceIn(0, 800),
            packetLossPercent = (prefs[Keys.PACKET_LOSS] ?: mode.defaultLossPercent).coerceIn(0, 100),
            enablePingAlto = prefs[Keys.EN_PING_ALTO] ?: mode.pingAlto,
            enablePacketLoss = prefs[Keys.EN_PACKET_LOSS] ?: mode.packetLoss,
            enableConnectionFreeze = prefs[Keys.EN_CONN_FREEZE] ?: mode.connectionFreeze,
            enableJitter = prefs[Keys.EN_JITTER] ?: mode.jitter,
            enableMicroCuts = prefs[Keys.EN_MICRO_CUTS] ?: mode.microCuts,
            enableFullFreeze = prefs[Keys.EN_FULL_FREEZE] ?: mode.fullFreeze,
            preActivationCountdownEnabled = prefs[Keys.PRE_COUNTDOWN] ?: true,
            trafficScope = scope,
            selectedPackages = prefs[Keys.SELECTED_PACKAGES] ?: emptySet(),
            selectedVpnRouteId = prefs[Keys.SELECTED_VPN_ROUTE] ?: "cloudflare",
        )
    }

    val flBubblePositionFlow: Flow<Pair<Int, Int>> = dataStore.data.map { prefs ->
        val x = prefs[Keys.FL_BUBBLE_X] ?: 24
        val y = prefs[Keys.FL_BUBBLE_Y] ?: 260
        x to y
    }

    val vpnBubblePositionFlow: Flow<Pair<Int, Int>> = dataStore.data.map { prefs ->
        val x = prefs[Keys.VPN_BUBBLE_X] ?: 24
        val y = prefs[Keys.VPN_BUBBLE_Y] ?: 490
        x to y
    }

    suspend fun setKeyActivated(activated: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.KEY_ACTIVATED] = activated
        }
    }

    suspend fun saveConfig(config: LagConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.MODE] = config.mode.name
            prefs[Keys.INTENSITY] = config.intensityPercent.coerceIn(1, 100)
            prefs[Keys.DURATION] = config.durationSeconds.coerceIn(3, 3600)
            prefs[Keys.BASE_PING] = config.basePingMs.coerceIn(20, 2000)
            prefs[Keys.JITTER] = config.jitterMs.coerceIn(0, 800)
            prefs[Keys.PACKET_LOSS] = config.packetLossPercent.coerceIn(0, 100)
            prefs[Keys.EN_PING_ALTO] = config.enablePingAlto
            prefs[Keys.EN_PACKET_LOSS] = config.enablePacketLoss
            prefs[Keys.EN_CONN_FREEZE] = config.enableConnectionFreeze
            prefs[Keys.EN_JITTER] = config.enableJitter
            prefs[Keys.EN_MICRO_CUTS] = config.enableMicroCuts
            prefs[Keys.EN_FULL_FREEZE] = config.enableFullFreeze
            prefs[Keys.PRE_COUNTDOWN] = config.preActivationCountdownEnabled
            prefs[Keys.TRAFFIC_SCOPE] = config.trafficScope.name
            prefs[Keys.SELECTED_PACKAGES] = config.selectedPackages
            prefs[Keys.SELECTED_VPN_ROUTE] = config.selectedVpnRouteId
        }
    }

    suspend fun saveFlBubblePosition(x: Int, y: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.FL_BUBBLE_X] = x
            prefs[Keys.FL_BUBBLE_Y] = y
        }
    }

    suspend fun saveVpnBubblePosition(x: Int, y: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.VPN_BUBBLE_X] = x
            prefs[Keys.VPN_BUBBLE_Y] = y
        }
    }
}
