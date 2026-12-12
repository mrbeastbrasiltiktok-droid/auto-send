package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DashboardScreen
import com.example.ui.MainViewModel
import com.example.ui.VisualPickerScreen
import com.example.ui.theme.AutoPasteTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_VISUAL_PICKER = "com.example.ACTION_OPEN_VISUAL_PICKER"
    }

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AutoPasteTheme {
                val config by viewModel.config.collectAsStateWithLifecycle()
                val automationState by viewModel.automationState.collectAsStateWithLifecycle()
                val permissions by viewModel.permissions.collectAsStateWithLifecycle()
                val latestScreenshot by viewModel.latestScreenshot.collectAsStateWithLifecycle()
                val captureCountdown by viewModel.captureCountdownSeconds.collectAsStateWithLifecycle()
                val captureError by viewModel.captureError.collectAsStateWithLifecycle()
                val pendingOpenPicker by viewModel.pendingOpenPicker.collectAsStateWithLifecycle()

                var showVisualPicker by remember { mutableStateOf(false) }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(pendingOpenPicker, latestScreenshot) {
                    if (pendingOpenPicker && latestScreenshot != null) {
                        viewModel.consumePendingOpenPicker()
                        showVisualPicker = true
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissions()
                }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null && viewModel.importScreenshotUri(uri)) {
                        showVisualPicker = true
                    }
                }

                val mediaProjectionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val data = result.data
                    if (result.resultCode == Activity.RESULT_OK && data != null) {
                        val delaySec = if (permissions.hasOverlay) 3 else 0
                        viewModel.startScreenCapture(result.resultCode, data, delaySeconds = delaySec)
                    }
                }

                val activeScreenshot = latestScreenshot
                if (showVisualPicker && activeScreenshot != null) {
                    VisualPickerScreen(
                        screenshot = activeScreenshot,
                        screenBounds = viewModel.screenBounds,
                        currentConfig = config,
                        onSaveFieldPosition = viewModel::saveFieldPosition,
                        onSaveSendPosition = viewModel::saveSendPosition,
                        onClearSendPosition = viewModel::clearSendPosition,
                        onClose = { showVisualPicker = false }
                    )
                } else {
                    DashboardScreen(
                        config = config,
                        automationState = automationState,
                        permissions = permissions,
                        screenBounds = viewModel.screenBounds,
                        latestScreenshot = activeScreenshot,
                        captureCountdownSeconds = captureCountdown,
                        captureError = captureError,
                        onToggleOverlay = {
                            if (!viewModel.toggleOverlayService()) {
                                openOverlayPermissionSettings()
                            }
                        },
                        onRequestOverlayPermission = { openOverlayPermissionSettings() },
                        onOpenAccessibilitySettings = { openAccessibilitySettings() },
                        onOpenAppInfoSettings = { openAppInfoSettings() },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onSaveFieldCoordinates = viewModel::saveFieldPosition,
                        onClearSendCoordinates = viewModel::clearSendPosition,
                        onDelayChanged = viewModel::setPasteDelayMs,
                        onCaptureScreenClick = {
                            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
                        },
                        onPickScreenshotClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenVisualPickerClick = {
                            if (activeScreenshot != null) {
                                showVisualPicker = true
                            }
                        },
                        onDismissCaptureError = viewModel::clearCaptureError
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_OPEN_VISUAL_PICKER) {
            viewModel.refreshPermissions()
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openAppInfoSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }
}
