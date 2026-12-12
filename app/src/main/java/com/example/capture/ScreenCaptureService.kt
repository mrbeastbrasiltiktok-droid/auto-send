package com.example.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.util.ScreenMetricsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_CAPTURE = "com.example.capture.ACTION_CAPTURE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA = "extra_data"
        const val EXTRA_DELAY_SECONDS = "extra_delay_seconds"
        private const val CHANNEL_ID = "screen_capture_channel"
        private const val NOTIFICATION_ID = 2042
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var captureJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_CAPTURE) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_DATA)
        }
        val delaySeconds = intent.getIntExtra(EXTRA_DELAY_SECONDS, 3).coerceIn(0, 10)

        if (resultCode != Activity.RESULT_OK || data == null) {
            ScreenCaptureStore.setCaptureError("Permissão de captura não concedida.")
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        captureJob?.cancel()
        captureJob = serviceScope.launch {
            runCapture(resultCode, data, delaySeconds)
        }
        return START_NOT_STICKY
    }

    private suspend fun runCapture(resultCode: Int, data: Intent, delaySeconds: Int) {
        try {
            for (sec in delaySeconds downTo 1) {
                ScreenCaptureStore.setCountdown(sec)
                delay(1000L)
            }
            ScreenCaptureStore.setCountdown(null)

            val projectionManager =
                getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = projectionManager.getMediaProjection(resultCode, data)
            if (projection == null) {
                ScreenCaptureStore.setCaptureError("Não foi possível iniciar a captura de tela.")
                cleanupAndStop()
                return
            }
            mediaProjection = projection

            val bounds = ScreenMetricsHelper.getRealScreenBounds(this)
            val width = bounds.widthPx
            val height = bounds.heightPx
            val dpi = bounds.densityDpi

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    cleanupProjection()
                }
            }, Handler(Looper.getMainLooper()))

            virtualDisplay = projection.createVirtualDisplay(
                "AutoPasteFullCapture",
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                null
            )

            // Wait briefly for the VirtualDisplay to render a valid frame
            var capturedBitmap: Bitmap? = null
            repeat(15) {
                delay(100L)
                val image = reader.acquireLatestImage()
                if (image != null) {
                    try {
                        val plane = image.planes[0]
                        val buffer = plane.buffer
                        val pixelStride = plane.pixelStride
                        val rowStride = plane.rowStride
                        val rowPadding = rowStride - pixelStride * width
                        val paddedBitmap = Bitmap.createBitmap(
                            width + rowPadding / pixelStride,
                            height,
                            Bitmap.Config.ARGB_8888
                        )
                        paddedBitmap.copyPixelsFromBuffer(buffer)
                        capturedBitmap = if (paddedBitmap.width != width) {
                            val exact = Bitmap.createBitmap(paddedBitmap, 0, 0, width, height)
                            paddedBitmap.recycle()
                            exact
                        } else {
                            paddedBitmap
                        }
                    } finally {
                        image.close()
                    }
                    if (capturedBitmap != null) return@repeat
                }
            }

            val finalBitmap = capturedBitmap
            if (finalBitmap != null) {
                ScreenCaptureStore.saveBitmap(this, finalBitmap, openPickerImmediately = true)
                finalBitmap.recycle()
                bringAppToForeground()
            } else {
                ScreenCaptureStore.setCaptureError("Tempo esgotado ao capturar frame da tela.")
            }
        } catch (e: Exception) {
            ScreenCaptureStore.setCountdown(null)
            ScreenCaptureStore.setCaptureError("Erro na captura: ${e.localizedMessage ?: "desconhecido"}")
        } finally {
            cleanupAndStop()
        }
    }

    private fun bringAppToForeground() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_VISUAL_PICKER
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // If background activity launch is blocked (when overlay isn't granted),
            // pendingOpenPicker in ScreenCaptureStore will open it when user returns.
        }
    }

    private fun cleanupProjection() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
    }

    private fun cleanupAndStop() {
        ScreenCaptureStore.setCountdown(null)
        cleanupProjection()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_capture),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_capture_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.capture_notification_title))
            .setContentText(getString(R.string.capture_notification_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        captureJob?.cancel()
        serviceScope.cancel()
        cleanupProjection()
        super.onDestroy()
    }
}
