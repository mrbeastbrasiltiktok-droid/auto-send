package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import com.example.MainActivity
import com.example.R
import com.example.automation.AutoPasteAccessibilityService
import com.example.automation.AutomationPhase
import com.example.automation.AutomationState
import com.example.automation.AutomationStateManager
import com.example.capture.ScreenCaptureStore
import com.example.data.AppPreferencesRepository
import com.example.data.TargetConfig
import com.example.util.ScreenMetricsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.coroutines.resume
import kotlin.math.abs

class FloatingOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.example.overlay.ACTION_START"
        const val ACTION_STOP_SERVICE = "com.example.overlay.ACTION_STOP_SERVICE"
        private const val CHANNEL_ID = "floating_overlay_channel"
        private const val NOTIFICATION_ID = 1088
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: AppPreferencesRepository

    private var overlayRoot: LinearLayout? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private var currentConfig = TargetConfig()
    private var loopJob: Job? = null

    private lateinit var pillContainer: LinearLayout
    private lateinit var btnPlayStop: ImageView
    private lateinit var cycleCounterText: TextView
    private lateinit var btnClose: ImageView

    private var monoFont: Typeface? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = AppPreferencesRepository(applicationContext)
        monoFont = ResourcesCompat.getFont(this, R.font.jetbrains_mono)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        if (!ScreenMetricsHelper.hasOverlayPermission(this)) {
            AutomationStateManager.setError("Permissão de sobreposição não concedida.")
            AutomationStateManager.setOverlayRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (overlayRoot == null) {
            createOverlayPill()
            observeState()
        }
        AutomationStateManager.setOverlayRunning(true)
        return START_STICKY
    }

    private fun observeState() {
        serviceScope.launch {
            repository.configFlow.collectLatest { config ->
                currentConfig = config
            }
        }
        serviceScope.launch {
            AutomationStateManager.state.collectLatest { state ->
                renderState(state)
            }
        }
        serviceScope.launch {
            ScreenCaptureStore.captureCountdownSeconds.collectLatest { sec ->
                if (sec != null) {
                    cycleCounterText.text = "${sec}s"
                    cycleCounterText.setTextColor(Color.parseColor("#38BDF8"))
                }
            }
        }
    }

    private fun createOverlayPill() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentConfig.panelOffsetX
            y = currentConfig.panelOffsetY
        }
        overlayParams = params

        pillContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isFocusableInTouchMode = true
            setPadding(dp(8), dp(8), dp(10), dp(8))
            background = pillBackground(
                fillColor = Color.parseColor("#F20D111A"),
                strokeColor = Color.parseColor("#2A354B"),
                radiusDp = 32f
            )
            elevation = dp(12).toFloat()
        }

        // Single Play/Stop Icon Button (NO text, NO pause button)
        btnPlayStop = ImageView(this).apply {
            val size = dp(46)
            layoutParams = LinearLayout.LayoutParams(size, size)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(11), dp(11), dp(11), dp(11))
            setImageResource(R.drawable.ic_play_arrow)
            setColorFilter(Color.parseColor("#090B10"))
            contentDescription = "Iniciar"
            background = circleBackground(Color.parseColor("#38BDF8"))
            setOnClickListener { onPlayStopClicked() }
        }

        // Compact numeric cycle counter (acts as drag handle too)
        cycleCounterText = TextView(this).apply {
            text = "0"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = monoFont ?: Typeface.MONOSPACE
            gravity = Gravity.CENTER
            minWidth = dp(28)
            setPadding(dp(10), dp(6), dp(6), dp(6))
        }

        // Discreet close button to dismiss the floating pill
        btnClose = ImageView(this).apply {
            val size = dp(30)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = dp(2)
            }
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageResource(R.drawable.ic_close_small)
            setColorFilter(Color.parseColor("#64748B"))
            contentDescription = "Fechar painel"
            background = circleBackground(Color.parseColor("#182030"))
            setOnClickListener { stopOverlayAndSelf() }
        }

        pillContainer.addView(btnPlayStop)
        pillContainer.addView(cycleCounterText)
        pillContainer.addView(btnClose)

        attachDragTouchListener(pillContainer)
        attachDragTouchListener(cycleCounterText)

        overlayRoot = pillContainer
        windowManager.addView(pillContainer, params)
    }

    private fun onPlayStopClicked() {
        if (loopJob?.isActive == true) {
            stopLoop()
        } else {
            startLoop()
        }
    }

    private fun startLoop() {
        val accessibility = AutoPasteAccessibilityService.instance
        if (accessibility == null) {
            AutomationStateManager.setError("Ative o Serviço de Acessibilidade.")
            openAccessibilitySettingsSafe()
            return
        }

        val config = currentConfig
        if (!config.isFieldConfigured) {
            AutomationStateManager.setError("Defina X/Y do campo de mensagem.")
            return
        }

        loopJob?.cancel()
        AutomationStateManager.setRunning("Enviando em loop...")
        loopJob = serviceScope.launch {
            runContinuousLoop()
        }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
        AutomationStateManager.setStopped("Parado")
    }

    private suspend fun runContinuousLoop() {
        val cachedClipboard = readClipboardWithBriefFocus()
        val initialDelay = (AutomationStateManager.liveDelayMs ?: currentConfig.pasteDelayMs)
            .toLong()
            .coerceIn(0L, 800L)
        if (initialDelay > 0L) delay(initialDelay.coerceAtMost(50L)) else yield()

        var isFirstCycle = true
        while (currentCoroutineContext().isActive) {
            val accessibility = AutoPasteAccessibilityService.instance
            if (accessibility == null) {
                AutomationStateManager.setError("Acessibilidade desconectada.")
                break
            }

            val config = currentConfig
            val stepDelay = (AutomationStateManager.liveDelayMs ?: config.pasteDelayMs)
                .toLong()
                .coerceIn(0L, 800L)
            val strokeDuration = when {
                stepDelay == 0L -> 1L
                stepDelay <= 20L -> 3L
                stepDelay <= 60L -> 8L
                else -> (stepDelay / 10L).coerceIn(10L, 25L)
            }
            val settleDelay = (stepDelay / 2L).coerceIn(0L, 400L)

            // 1. Abre: If field isn't already open & focused, tap configured coordinates to open it
            var editableNode = accessibility.findFocusedEditableAt(config.fieldX, config.fieldY)
            if (editableNode == null) {
                val tappedField = accessibility.tapAt(config.fieldX, config.fieldY, strokeDuration)
                if (!tappedField) {
                    if (stepDelay > 0L) delay(stepDelay) else delay(16L)
                    continue
                }
                if (stepDelay > 0L) delay(stepDelay) else yield()
                if (!currentCoroutineContext().isActive) break
                editableNode = accessibility.findEditableNodeAt(config.fieldX, config.fieldY)
                if (editableNode == null) {
                    delay(if (stepDelay > 0L) stepDelay else 16L)
                    continue
                }
                accessibility.focusAndRequestKeyboard(editableNode)
                if (settleDelay > 0L) delay(settleDelay) else yield()
                if (!currentCoroutineContext().isActive) break
            } else if (stepDelay > 0L) {
                delay(stepDelay)
                if (!currentCoroutineContext().isActive) break
            }

            // 2. Cola: Insert clipboard content immediately into active field
            val pasteResult = accessibility.insertClipboardText(
                node = editableNode,
                fallbackClipboardText = cachedClipboard,
                verifyFirstCycle = isFirstCycle
            )
            if (!pasteResult.success) {
                AutomationStateManager.setError(
                    pasteResult.errorReason ?: "Copie um texto antes de iniciar."
                )
                break
            }

            if (settleDelay > 0L) delay(settleDelay) else yield()
            if (!currentCoroutineContext().isActive) break

            // 3. Manda: Immediately trigger Send without confirmation
            val sendResult = accessibility.executeSend(
                sendX = config.sendX,
                sendY = config.sendY,
                hasSendTarget = config.isSendConfigured,
                strokeDurationMs = strokeDuration
            )
            if (sendResult.triggered) {
                isFirstCycle = false
                AutomationStateManager.incrementCycle()
            } else {
                AutomationStateManager.setError(sendResult.message)
                break
            }

            // 4. Loop interval before next message
            if (stepDelay > 0L) delay(stepDelay) else yield()
        }

        loopJob = null
    }

    private suspend fun readClipboardWithBriefFocus(): String {
        val root = overlayRoot ?: return readClipboardDirect()
        val params = overlayParams ?: return readClipboardDirect()

        params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        try {
            windowManager.updateViewLayout(root, params)
            root.requestFocus()
        } catch (_: Exception) {
            return readClipboardDirect()
        }

        withTimeoutOrNull(200L) {
            if (!root.hasWindowFocus()) {
                suspendCancellableCoroutine { cont ->
                    val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
                        override fun onWindowFocusChanged(hasFocus: Boolean) {
                            if (hasFocus) {
                                root.viewTreeObserver.removeOnWindowFocusChangeListener(this)
                                if (cont.isActive) cont.resume(Unit)
                            }
                        }
                    }
                    root.viewTreeObserver.addOnWindowFocusChangeListener(listener)
                    cont.invokeOnCancellation {
                        root.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
                    }
                }
            }
        }

        val clipText = readClipboardDirect()

        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        try {
            windowManager.updateViewLayout(root, params)
        } catch (_: Exception) {
        }

        return clipText
    }

    private fun readClipboardDirect(): String {
        return try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip ?: return ""
            if (clip.itemCount == 0) return ""
            clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun openAccessibilitySettingsSafe() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun renderState(state: AutomationState) {
        val isRunning = state.phase == AutomationPhase.RUNNING
        val isError = state.phase == AutomationPhase.ERROR

        if (isRunning) {
            btnPlayStop.setImageResource(R.drawable.ic_stop)
            btnPlayStop.setColorFilter(Color.parseColor("#FFFFFF"))
            btnPlayStop.background = circleBackground(Color.parseColor("#EF4444"))
            btnPlayStop.contentDescription = "Parar"
            pillContainer.background = pillBackground(
                fillColor = Color.parseColor("#F50D111A"),
                strokeColor = Color.parseColor("#10B981"),
                radiusDp = 32f
            )
        } else {
            btnPlayStop.setImageResource(R.drawable.ic_play_arrow)
            btnPlayStop.setColorFilter(Color.parseColor("#090B10"))
            btnPlayStop.background = circleBackground(Color.parseColor("#38BDF8"))
            btnPlayStop.contentDescription = "Iniciar"
            pillContainer.background = pillBackground(
                fillColor = Color.parseColor("#F20D111A"),
                strokeColor = if (isError) Color.parseColor("#EF4444") else Color.parseColor("#2A354B"),
                radiusDp = 32f
            )
        }

        if (ScreenCaptureStore.captureCountdownSeconds.value == null) {
            cycleCounterText.text = if (isError) "!" else "${state.cycleCount}"
            cycleCounterText.setTextColor(
                when {
                    isError -> Color.parseColor("#EF4444")
                    isRunning -> Color.parseColor("#10B981")
                    else -> Color.parseColor("#94A3B8")
                }
            )
        }
    }

    private fun attachDragTouchListener(view: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            val params = overlayParams ?: return@setOnTouchListener false
            val root = overlayRoot ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 5 || abs(dy) > 5) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager.updateViewLayout(root, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        serviceScope.launch {
                            repository.savePanelOffset(params.x, params.y)
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun pillBackground(fillColor: Int, strokeColor: Int, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(radiusDp)
            setColor(fillColor)
            setStroke(dpF(1.2f).toInt().coerceAtLeast(1), strokeColor)
        }
    }

    private fun circleBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun stopOverlayAndSelf() {
        loopJob?.cancel()
        loopJob = null
        removeOverlayView()
        AutomationStateManager.setOverlayRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun removeOverlayView() {
        overlayRoot?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayRoot = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_overlay),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_overlay_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply {
                action = ACTION_STOP_SERVICE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.overlay_action_stop), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private fun dpF(value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )

    override fun onDestroy() {
        loopJob?.cancel()
        serviceScope.cancel()
        removeOverlayView()
        AutomationStateManager.setOverlayRunning(false)
        super.onDestroy()
    }
}
