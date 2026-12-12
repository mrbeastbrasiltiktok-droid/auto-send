package com.example.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

data class CapturedScreenshot(
    val filePath: String,
    val widthPx: Int,
    val heightPx: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

object ScreenCaptureStore {
    private const val SCREENSHOT_FILENAME = "full_screen_target.png"

    private val _latestScreenshot = MutableStateFlow<CapturedScreenshot?>(null)
    val latestScreenshot: StateFlow<CapturedScreenshot?> = _latestScreenshot.asStateFlow()

    private val _pendingOpenPicker = MutableStateFlow(false)
    val pendingOpenPicker: StateFlow<Boolean> = _pendingOpenPicker.asStateFlow()

    private val _captureCountdownSeconds = MutableStateFlow<Int?>(null)
    val captureCountdownSeconds: StateFlow<Int?> = _captureCountdownSeconds.asStateFlow()

    private val _captureError = MutableStateFlow<String?>(null)
    val captureError: StateFlow<String?> = _captureError.asStateFlow()

    fun setCountdown(seconds: Int?) {
        _captureCountdownSeconds.value = seconds
    }

    fun setCaptureError(message: String?) {
        _captureError.value = message
    }

    fun consumePendingOpenPicker() {
        _pendingOpenPicker.value = false
    }

    fun saveBitmap(context: Context, bitmap: Bitmap, openPickerImmediately: Boolean) {
        val file = File(context.cacheDir, SCREENSHOT_FILENAME)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        _latestScreenshot.value = CapturedScreenshot(
            filePath = file.absolutePath,
            widthPx = bitmap.width,
            heightPx = bitmap.height
        )
        _captureError.value = null
        if (openPickerImmediately) {
            _pendingOpenPicker.value = true
        }
    }

    fun importFromUri(context: Context, uri: Uri): CapturedScreenshot? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null

            val file = File(context.cacheDir, SCREENSHOT_FILENAME)
            FileOutputStream(file).use { it.write(bytes) }

            val captured = CapturedScreenshot(
                filePath = file.absolutePath,
                widthPx = options.outWidth,
                heightPx = options.outHeight
            )
            _latestScreenshot.value = captured
            _captureError.value = null
            captured
        } catch (e: Exception) {
            _captureError.value = "Falha ao carregar imagem: ${e.localizedMessage ?: "erro desconhecido"}"
            null
        }
    }

    fun loadExistingIfPresent(context: Context) {
        if (_latestScreenshot.value != null) return
        val file = File(context.cacheDir, SCREENSHOT_FILENAME)
        if (file.exists() && file.length() > 0) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                _latestScreenshot.value = CapturedScreenshot(
                    filePath = file.absolutePath,
                    widthPx = options.outWidth,
                    heightPx = options.outHeight
                )
            }
        }
    }
}
