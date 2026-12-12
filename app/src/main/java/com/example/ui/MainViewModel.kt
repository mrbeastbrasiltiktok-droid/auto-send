package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.AutomationState
import com.example.automation.AutomationStateManager
import com.example.capture.CapturedScreenshot
import com.example.capture.ScreenCaptureService
import com.example.capture.ScreenCaptureStore
import com.example.data.AppPreferencesRepository
import com.example.data.TargetConfig
import com.example.overlay.FloatingOverlayService
import com.example.util.ScreenBounds
import com.example.util.ScreenMetricsHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionStatus(
    val hasOverlay: Boolean = false,
    val hasAccessibility: Boolean = false,
    val hasNotifications: Boolean = true
) {
    val allRequiredGranted: Boolean
        get() = hasOverlay && hasAccessibility && hasNotifications
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = AppPreferencesRepository(appContext)

    val config: StateFlow<TargetConfig> = repository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TargetConfig()
    )

    val automationState: StateFlow<AutomationState> = AutomationStateManager.state

    val latestScreenshot: StateFlow<CapturedScreenshot?> = ScreenCaptureStore.latestScreenshot
    val captureCountdownSeconds: StateFlow<Int?> = ScreenCaptureStore.captureCountdownSeconds
    val captureError: StateFlow<String?> = ScreenCaptureStore.captureError
    val pendingOpenPicker: StateFlow<Boolean> = ScreenCaptureStore.pendingOpenPicker

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    val screenBounds: ScreenBounds
        get() = ScreenMetricsHelper.getRealScreenBounds(appContext)

    private var delaySaveJob: Job? = null

    init {
        ScreenCaptureStore.loadExistingIfPresent(appContext)
        refreshPermissions()
    }

    fun refreshPermissions() {
        val status = readPermissions()
        _permissions.value = status
        AutomationStateManager.setAccessibilityConnected(status.hasAccessibility)
    }

    private fun readPermissions(): PermissionStatus {
        return PermissionStatus(
            hasOverlay = ScreenMetricsHelper.hasOverlayPermission(appContext),
            hasAccessibility = ScreenMetricsHelper.isAccessibilityServiceEnabled(appContext),
            hasNotifications = ScreenMetricsHelper.hasNotificationPermission(appContext)
        )
    }

    fun saveFieldPosition(x: Int, y: Int) {
        val bounds = screenBounds
        val clampedX = x.coerceIn(0, bounds.widthPx)
        val clampedY = y.coerceIn(0, bounds.heightPx)
        viewModelScope.launch {
            repository.saveFieldPosition(clampedX, clampedY)
        }
    }

    fun saveSendPosition(x: Int, y: Int) {
        val bounds = screenBounds
        val clampedX = x.coerceIn(0, bounds.widthPx)
        val clampedY = y.coerceIn(0, bounds.heightPx)
        viewModelScope.launch {
            repository.saveSendPosition(clampedX, clampedY)
        }
    }

    fun clearSendPosition() {
        viewModelScope.launch {
            repository.clearSendPosition()
        }
    }

    fun setPasteDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(0, 800)
        AutomationStateManager.setLiveDelayMs(clamped)
        delaySaveJob?.cancel()
        delaySaveJob = viewModelScope.launch {
            delay(40L)
            repository.setPasteDelayMs(clamped)
        }
    }

    fun toggleOverlayService(): Boolean {
        refreshPermissions()
        val running = automationState.value.overlayRunning
        if (running) {
            val stopIntent = Intent(appContext, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_STOP_SERVICE
            }
            appContext.startService(stopIntent)
            return true
        }

        if (!_permissions.value.hasOverlay) {
            AutomationStateManager.setError("Conceda a permissão de sobreposição para exibir o painel.")
            return false
        }

        val startIntent = Intent(appContext, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(startIntent)
        } else {
            appContext.startService(startIntent)
        }
        return true
    }

    fun importScreenshotUri(uri: Uri): Boolean {
        return ScreenCaptureStore.importFromUri(appContext, uri) != null
    }

    fun startScreenCapture(resultCode: Int, data: Intent, delaySeconds: Int = 3) {
        ScreenCaptureStore.setCaptureError(null)
        val captureIntent = Intent(appContext, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_CAPTURE
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_DATA, data)
            putExtra(ScreenCaptureService.EXTRA_DELAY_SECONDS, delaySeconds)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(captureIntent)
        } else {
            appContext.startService(captureIntent)
        }
    }

    fun consumePendingOpenPicker() {
        ScreenCaptureStore.consumePendingOpenPicker()
    }

    fun clearCaptureError() {
        ScreenCaptureStore.setCaptureError(null)
    }
}
