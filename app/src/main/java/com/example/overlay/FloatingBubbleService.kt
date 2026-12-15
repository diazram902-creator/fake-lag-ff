package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import com.example.model.BubblePanelMode
import com.example.ui.theme.FakeLagProTheme
import com.example.vpn.LagSimulationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

class FloatingBubbleService :
    Service(),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {

    companion object {
        const val ACTION_SHOW_BOTH = "com.example.overlay.ACTION_SHOW_BOTH"
        const val ACTION_SHOW_FL = "com.example.overlay.ACTION_SHOW_FL"
        const val ACTION_HIDE_FL = "com.example.overlay.ACTION_HIDE_FL"
        const val ACTION_SHOW_VPN = "com.example.overlay.ACTION_SHOW_VPN"
        const val ACTION_HIDE_VPN = "com.example.overlay.ACTION_HIDE_VPN"
        const val ACTION_HIDE = "com.example.overlay.ACTION_HIDE"

        private const val CHANNEL_ID = "spartan_bubble_channel"
        private const val NOTIFICATION_ID = 4001

        fun sendAction(context: Context, action: String) {
            if (action != ACTION_HIDE && action != ACTION_HIDE_FL && action != ACTION_HIDE_VPN) {
                if (!Settings.canDrawOverlays(context)) return
            }
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                this.action = action
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun startBoth(context: Context) = sendAction(context, ACTION_SHOW_BOTH)
        fun showFl(context: Context) = sendAction(context, ACTION_SHOW_FL)
        fun hideFl(context: Context) = sendAction(context, ACTION_HIDE_FL)
        fun showVpn(context: Context) = sendAction(context, ACTION_SHOW_VPN)
        fun hideVpn(context: Context) = sendAction(context, ACTION_HIDE_VPN)
        fun stopAll(context: Context) {
            LagSimulationManager.emergencyShutdownAll(context.applicationContext)
            runCatching { context.stopService(Intent(context, FloatingBubbleService::class.java)) }
        }
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: SettingsRepository

    private var flBubbleView: ComposeView? = null
    private var flBubbleParams: WindowManager.LayoutParams? = null

    private var vpnBubbleView: ComposeView? = null
    private var vpnBubbleParams: WindowManager.LayoutParams? = null

    private var panelView: ComposeView? = null
    private var panelObserverJob: Job? = null
    private var wantFlBubble = false
    private var wantVpnBubble = false

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = SettingsRepository(applicationContext)
        LagSimulationManager.ensureInitialized(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        val action = intent?.action ?: ACTION_SHOW_BOTH

        if (action == ACTION_HIDE) {
            wantFlBubble = false
            wantVpnBubble = false
            LagSimulationManager.emergencyShutdownAll(applicationContext)
            LagSimulationManager.setFlBubbleActive(false)
            LagSimulationManager.setVpnBubbleActive(false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            wantFlBubble = false
            wantVpnBubble = false
            LagSimulationManager.setFlBubbleActive(false)
            LagSimulationManager.setVpnBubbleActive(false)
            stopSelf()
            return START_NOT_STICKY
        }

        ensurePanelObserver()

        when (action) {
            ACTION_SHOW_BOTH -> {
                showFlBubble()
                showVpnBubble()
            }
            ACTION_SHOW_FL -> showFlBubble()
            ACTION_HIDE_FL -> removeFlBubble()
            ACTION_SHOW_VPN -> showVpnBubble()
            ACTION_HIDE_VPN -> removeVpnBubble()
        }

        return START_STICKY
    }

    private fun ensureForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        flBubbleView?.let { v ->
            flBubbleParams?.let { p -> updateWindowPosition(v, p, p.x, p.y) }
        }
        vpnBubbleView?.let { v ->
            vpnBubbleParams?.let { p -> updateWindowPosition(v, p, p.x, p.y) }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        LagSimulationManager.emergencyShutdownAll(applicationContext)
        stopSelf()
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun showFlBubble() {
        wantFlBubble = true
        if (flBubbleView != null) return
        serviceScope.launch {
            val (savedX, savedY) = runCatching { repository.flBubblePositionFlow.first() }
                .getOrDefault(24 to 260)
            if (wantFlBubble && flBubbleView == null) {
                attachFlBubbleView(savedX, savedY)
                LagSimulationManager.setFlBubbleActive(true)
            }
        }
    }

    private fun showVpnBubble() {
        wantVpnBubble = true
        if (vpnBubbleView != null) return
        serviceScope.launch {
            val (savedX, savedY) = runCatching { repository.vpnBubblePositionFlow.first() }
                .getOrDefault(24 to 490)
            if (wantVpnBubble && vpnBubbleView == null) {
                attachVpnBubbleView(savedX, savedY)
                LagSimulationManager.setVpnBubbleActive(true)
            }
        }
    }

    private fun removeFlBubble() {
        wantFlBubble = false
        flBubbleView?.let { runCatching { windowManager.removeView(it) } }
        flBubbleView = null
        flBubbleParams = null
        LagSimulationManager.setFlBubbleActive(false)
        stopIfNoBubblesLeft()
    }

    private fun removeVpnBubble() {
        wantVpnBubble = false
        vpnBubbleView?.let { runCatching { windowManager.removeView(it) } }
        vpnBubbleView = null
        vpnBubbleParams = null
        LagSimulationManager.setVpnBubbleActive(false)
        stopIfNoBubblesLeft()
    }

    private fun stopIfNoBubblesLeft() {
        if (!wantFlBubble && !wantVpnBubble && flBubbleView == null && vpnBubbleView == null) {
            stopSelf()
        }
    }

    private fun attachFlBubbleView(initialX: Int, initialY: Int) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        flBubbleParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)

            setContent {
                FakeLagProTheme {
                    val runtimeState by LagSimulationManager.runtimeState.collectAsStateWithLifecycle()
                    val config by LagSimulationManager.config.collectAsStateWithLifecycle()
                    val haptic = LocalHapticFeedback.current
                    var longPressProgress by remember { mutableFloatStateOf(0f) }
                    var enteredVisible by remember { mutableStateOf(false) }

                    LaunchedEffect(Unit) { enteredVisible = true }

                    SpartanBubbleVisual(
                        visualState = runtimeState.visualState,
                        remainingSeconds = runtimeState.remainingSeconds,
                        totalDurationSeconds = config.durationSeconds,
                        preCountdownSeconds = runtimeState.preCountdownSeconds,
                        longPressProgress = longPressProgress,
                        isFreezeHolding = runtimeState.isFreezeHoldingNow,
                        visible = enteredVisible,
                        size = 76.dp,
                        modifier = Modifier.pointerInput(Unit) {
                            val touchSlopPx = viewConfiguration.touchSlop
                            val loc = IntArray(2)
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                getLocationOnScreen(loc)
                                val downScreenX = loc[0] + down.position.x
                                val downScreenY = loc[1] + down.position.y
                                val initialWinX = params.x
                                val initialWinY = params.y
                                var dragged = false
                                var longPressTriggered = false

                                val holdJob = serviceScope.launch {
                                    val totalWaitMs = 900L
                                    val stepMs = 45L
                                    delay(160L)
                                    var elapsed = 160L
                                    while (elapsed < totalWaitMs && !dragged) {
                                        longPressProgress = (elapsed.toFloat() / totalWaitMs.toFloat()).coerceIn(0f, 1f)
                                        delay(stepMs)
                                        elapsed += stepMs
                                    }
                                    if (!dragged) {
                                        longPressTriggered = true
                                        longPressProgress = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        LagSimulationManager.setPanelMode(BubblePanelMode.FAKE_LAG_DURATION_MENU)
                                    }
                                }

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break

                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }

                                        getLocationOnScreen(loc)
                                        val curScreenX = loc[0] + change.position.x
                                        val curScreenY = loc[1] + change.position.y
                                        val totalDx = curScreenX - downScreenX
                                        val totalDy = curScreenY - downScreenY

                                        if (!dragged && hypot(totalDx, totalDy) > touchSlopPx) {
                                            dragged = true
                                            holdJob.cancel()
                                            longPressProgress = 0f
                                        }

                                        if (dragged && !longPressTriggered) {
                                            updateWindowPosition(
                                                this@apply,
                                                params,
                                                (initialWinX + totalDx).roundToInt(),
                                                (initialWinY + totalDy).roundToInt(),
                                            )
                                        }
                                        change.consume()
                                    }
                                } finally {
                                    holdJob.cancel()
                                    longPressProgress = 0f
                                }

                                if (dragged) {
                                    serviceScope.launch {
                                        repository.saveFlBubblePosition(params.x, params.y)
                                    }
                                } else if (!longPressTriggered) {
                                    val currentPanel = LagSimulationManager.runtimeState.value.panelMode
                                    val nextPanel = if (currentPanel == BubblePanelMode.FAKE_LAG_PANEL) {
                                        BubblePanelMode.NONE
                                    } else {
                                        BubblePanelMode.FAKE_LAG_PANEL
                                    }
                                    LagSimulationManager.setPanelMode(nextPanel)
                                }
                            }
                        },
                    )
                }
            }
        }

        flBubbleView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun attachVpnBubbleView(initialX: Int, initialY: Int) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        vpnBubbleParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)

            setContent {
                FakeLagProTheme {
                    val runtimeState by LagSimulationManager.runtimeState.collectAsStateWithLifecycle()
                    var enteredVisible by remember { mutableStateOf(false) }

                    LaunchedEffect(Unit) { enteredVisible = true }

                    SpartanVpnBubbleVisual(
                        isConnected = runtimeState.isVpnConnected,
                        realPingMs = runtimeState.realPingMs,
                        visible = enteredVisible,
                        size = 76.dp,
                        modifier = Modifier.pointerInput(Unit) {
                            val touchSlopPx = viewConfiguration.touchSlop
                            val loc = IntArray(2)
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                getLocationOnScreen(loc)
                                val downScreenX = loc[0] + down.position.x
                                val downScreenY = loc[1] + down.position.y
                                val initialWinX = params.x
                                val initialWinY = params.y
                                var dragged = false

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break

                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }

                                    getLocationOnScreen(loc)
                                    val curScreenX = loc[0] + change.position.x
                                    val curScreenY = loc[1] + change.position.y
                                    val totalDx = curScreenX - downScreenX
                                    val totalDy = curScreenY - downScreenY

                                    if (!dragged && hypot(totalDx, totalDy) > touchSlopPx) {
                                        dragged = true
                                    }

                                    if (dragged) {
                                        updateWindowPosition(
                                            this@apply,
                                            params,
                                            (initialWinX + totalDx).roundToInt(),
                                            (initialWinY + totalDy).roundToInt(),
                                        )
                                    }
                                    change.consume()
                                }

                                if (dragged) {
                                    serviceScope.launch {
                                        repository.saveVpnBubblePosition(params.x, params.y)
                                    }
                                } else {
                                    val currentPanel = LagSimulationManager.runtimeState.value.panelMode
                                    val nextPanel = if (currentPanel == BubblePanelMode.VPN_PANEL) {
                                        BubblePanelMode.NONE
                                    } else {
                                        BubblePanelMode.VPN_PANEL
                                    }
                                    LagSimulationManager.setPanelMode(nextPanel)
                                }
                            }
                        },
                    )
                }
            }
        }

        vpnBubbleView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun updateWindowPosition(
        view: ComposeView,
        params: WindowManager.LayoutParams,
        targetX: Int,
        targetY: Int,
    ) {
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - (80 * metrics.density).toInt()).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - (80 * metrics.density).toInt()).coerceAtLeast(0)
        params.x = targetX.coerceIn(0, maxX)
        params.y = targetY.coerceIn(0, maxY)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun ensurePanelObserver() {
        if (panelObserverJob?.isActive == true) return
        panelObserverJob = serviceScope.launch {
            LagSimulationManager.runtimeState.collect { state ->
                if (state.panelMode == BubblePanelMode.NONE) {
                    removePanelView()
                } else {
                    ensurePanelViewAttached()
                }
            }
        }
    }

    private fun ensurePanelViewAttached() {
        if (panelView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)

            setContent {
                FakeLagProTheme {
                    val config by LagSimulationManager.config.collectAsStateWithLifecycle()
                    val runtime by LagSimulationManager.runtimeState.collectAsStateWithLifecycle()

                    FloatingOverlayPanelHost(
                        config = config,
                        runtimeState = runtime,
                        onStartLag = { LagSimulationManager.startSimulation(applicationContext) },
                        onStopLag = { LagSimulationManager.stopSimulation(applicationContext) },
                        onSelectMode = { mode -> LagSimulationManager.applyModePreset(mode) },
                        onIntensityChange = { pct ->
                            LagSimulationManager.updateConfig { it.copy(intensityPercent = pct) }
                        },
                        onSelectDuration = { sec -> LagSimulationManager.setDurationSeconds(sec) },
                        onToggleEffect = { key -> LagSimulationManager.toggleEffect(key) },
                        onConnectVpn = { LagSimulationManager.connectVpn(applicationContext) },
                        onDisconnectVpn = { LagSimulationManager.disconnectVpn(applicationContext) },
                        onSelectVpnRoute = { id -> LagSimulationManager.selectVpnRoute(applicationContext, id) },
                        onProbeRoutes = { LagSimulationManager.probeAllVpnRoutes() },
                        onSwitchPanel = { mode -> LagSimulationManager.setPanelMode(mode) },
                        onMinimize = { LagSimulationManager.setPanelMode(BubblePanelMode.NONE) },
                        onCloseFlBubble = {
                            LagSimulationManager.stopSimulation(applicationContext)
                            LagSimulationManager.setPanelMode(BubblePanelMode.NONE)
                            removeFlBubble()
                        },
                        onCloseVpnBubble = {
                            LagSimulationManager.disconnectVpn(applicationContext)
                            LagSimulationManager.setPanelMode(BubblePanelMode.NONE)
                            removeVpnBubble()
                        },
                    )
                }
            }
        }

        panelView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removePanelView() {
        panelView?.let { view ->
            runCatching { windowManager.removeView(view) }
            panelView = null
        }
    }

    override fun onDestroy() {
        panelObserverJob?.cancel()
        removePanelView()
        flBubbleView?.let { runCatching { windowManager.removeView(it) } }
        flBubbleView = null
        vpnBubbleView?.let { runCatching { windowManager.removeView(it) } }
        vpnBubbleView = null

        LagSimulationManager.setFlBubbleActive(false)
        LagSimulationManager.setVpnBubbleActive(false)

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_bubble_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_bubble_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val closeBubbleIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FloatingBubbleService::class.java).apply { action = ACTION_HIDE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("HACK SPARTAN XMX • Sistema Dual Activo")
            .setContentText("Burbujas FL y VPN listas sobre tus aplicaciones")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_close_bubble), closeBubbleIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
