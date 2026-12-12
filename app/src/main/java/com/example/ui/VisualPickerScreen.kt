package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.capture.CapturedScreenshot
import com.example.data.TargetConfig
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.util.ScreenBounds
import kotlin.math.min
import kotlin.math.roundToInt

private enum class PickerTargetMode {
    MESSAGE_FIELD,
    SEND_BUTTON
}

@Composable
fun VisualPickerScreen(
    screenshot: CapturedScreenshot,
    screenBounds: ScreenBounds,
    currentConfig: TargetConfig,
    onSaveFieldPosition: (Int, Int) -> Unit,
    onSaveSendPosition: (Int, Int) -> Unit,
    onClearSendPosition: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val bitmap = remember(screenshot.filePath) {
        BitmapFactory.decodeFile(screenshot.filePath)
    }

    if (bitmap == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Não foi possível abrir a captura.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onClose) {
                    Text("Voltar")
                }
            }
        }
        return
    }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    var activeMode by remember { mutableStateOf(PickerTargetMode.MESSAGE_FIELD) }

    var fieldNormX by remember(currentConfig.fieldX, screenBounds.widthPx) {
        mutableStateOf(
            if (currentConfig.isFieldConfigured) {
                (currentConfig.fieldX.toFloat() / screenBounds.widthPx).coerceIn(0f, 1f)
            } else {
                0.5f
            }
        )
    }
    var fieldNormY by remember(currentConfig.fieldY, screenBounds.heightPx) {
        mutableStateOf(
            if (currentConfig.isFieldConfigured) {
                (currentConfig.fieldY.toFloat() / screenBounds.heightPx).coerceIn(0f, 1f)
            } else {
                0.85f
            }
        )
    }

    var sendNormX by remember(currentConfig.sendX, screenBounds.widthPx) {
        mutableStateOf(
            if (currentConfig.isSendConfigured) {
                (currentConfig.sendX.toFloat() / screenBounds.widthPx).coerceIn(0f, 1f)
            } else {
                0.91f
            }
        )
    }
    var sendNormY by remember(currentConfig.sendY, screenBounds.heightPx) {
        mutableStateOf(
            if (currentConfig.isSendConfigured) {
                (currentConfig.sendY.toFloat() / screenBounds.heightPx).coerceIn(0f, 1f)
            } else {
                0.85f
            }
        )
    }
    var sendEnabled by remember(currentConfig.hasSendTarget) {
        mutableStateOf(currentConfig.isSendConfigured)
    }

    val activeNormY = if (activeMode == PickerTargetMode.MESSAGE_FIELD) fieldNormY else sendNormY
    val hudAtTop = activeNormY > 0.45f

    val selectedFieldX = (fieldNormX * screenBounds.widthPx).roundToInt().coerceIn(0, screenBounds.widthPx)
    val selectedFieldY = (fieldNormY * screenBounds.heightPx).roundToInt().coerceIn(0, screenBounds.heightPx)
    val selectedSendX = (sendNormX * screenBounds.widthPx).roundToInt().coerceIn(0, screenBounds.widthPx)
    val selectedSendY = (sendNormY * screenBounds.heightPx).roundToInt().coerceIn(0, screenBounds.heightPx)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
        val fitScale = min(containerW / bmpW, containerH / bmpH)
        val renderedW = bmpW * fitScale
        val renderedH = bmpH * fitScale
        val offsetX = (containerW - renderedW) / 2f
        val offsetY = (containerH - renderedH) / 2f

        fun updateSelectionFromTouch(pos: Offset) {
            val nx = ((pos.x - offsetX) / renderedW).coerceIn(0f, 1f)
            val ny = ((pos.y - offsetY) / renderedH).coerceIn(0f, 1f)
            if (activeMode == PickerTargetMode.MESSAGE_FIELD) {
                fieldNormX = nx
                fieldNormY = ny
            } else {
                sendEnabled = true
                sendNormX = nx
                sendNormY = ny
            }
        }

        // Full uncropped screenshot
        Image(
            bitmap = imageBitmap,
            contentDescription = "Captura de tela inteira para seleção de coordenadas",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(activeMode, renderedW, renderedH, offsetX, offsetY) {
                    detectTapGestures { pos ->
                        updateSelectionFromTouch(pos)
                    }
                }
                .pointerInput(activeMode, renderedW, renderedH, offsetX, offsetY) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateSelectionFromTouch(change.position)
                    }
                }
        )

        // Precision crosshair overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fx = offsetX + fieldNormX * renderedW
            val fy = offsetY + fieldNormY * renderedH

            // Crosshair guide lines for Message Field
            drawLine(
                color = ElectricCyan.copy(alpha = 0.4f),
                start = Offset(offsetX, fy),
                end = Offset(offsetX + renderedW, fy),
                strokeWidth = 1.5f
            )
            drawLine(
                color = ElectricCyan.copy(alpha = 0.4f),
                start = Offset(fx, offsetY),
                end = Offset(fx, offsetY + renderedH),
                strokeWidth = 1.5f
            )
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.2f),
                radius = 36f,
                center = Offset(fx, fy)
            )
            drawCircle(
                color = ElectricCyan,
                radius = 22f,
                center = Offset(fx, fy),
                style = Stroke(width = 3.5f)
            )
            drawCircle(
                color = ElectricCyan,
                radius = 5f,
                center = Offset(fx, fy)
            )

            // Optional Send Button target reticle
            if (sendEnabled) {
                val sx = offsetX + sendNormX * renderedW
                val sy = offsetY + sendNormY * renderedH
                drawCircle(
                    color = EmeraldMint.copy(alpha = 0.22f),
                    radius = 30f,
                    center = Offset(sx, sy)
                )
                drawCircle(
                    color = EmeraldMint,
                    radius = 18f,
                    center = Offset(sx, sy),
                    style = Stroke(width = 3f)
                )
                drawCircle(
                    color = EmeraldMint,
                    radius = 4.5f,
                    center = Offset(sx, sy)
                )
            }
        }

        // Floating HUD Control Pill (auto-flips between Top and Bottom so nothing is obstructed)
        val hudPaddingTop by animateDpAsState(if (hudAtTop) 12.dp else 0.dp, label = "hudTop")
        val hudPaddingBottom by animateDpAsState(if (hudAtTop) 0.dp else 12.dp, label = "hudBottom")

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = if (hudAtTop) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(top = hudPaddingTop, bottom = hudPaddingBottom),
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurfaceVariant)
                                    .testTag("picker_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Toque na captura para posicionar",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tela real: ${screenBounds.widthPx} × ${screenBounds.heightPx} px (sem recortes)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Mode Switcher: Message Field vs Optional Send Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TargetModeChip(
                            label = "Campo ($selectedFieldX, $selectedFieldY)",
                            selected = activeMode == PickerTargetMode.MESSAGE_FIELD,
                            accent = ElectricCyan,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.GpsFixed,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("picker_mode_field"),
                            onClick = { activeMode = PickerTargetMode.MESSAGE_FIELD }
                        )

                        TargetModeChip(
                            label = if (sendEnabled) "Enviar ($selectedSendX, $selectedSendY)" else "Botão Enviar (Opc.)",
                            selected = activeMode == PickerTargetMode.SEND_BUTTON,
                            accent = EmeraldMint,
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            trailingClear = if (sendEnabled) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remover posição do botão Enviar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                sendEnabled = false
                                                onClearSendPosition()
                                                activeMode = PickerTargetMode.MESSAGE_FIELD
                                            }
                                    )
                                }
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("picker_mode_send"),
                            onClick = {
                                sendEnabled = true
                                activeMode = PickerTargetMode.SEND_BUTTON
                            }
                        )
                    }

                    Button(
                        onClick = {
                            onSaveFieldPosition(selectedFieldX, selectedFieldY)
                            if (sendEnabled) {
                                onSaveSendPosition(selectedSendX, selectedSendY)
                            } else {
                                onClearSendPosition()
                            }
                            onClose()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("picker_confirm_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianBackground
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Confirmar Posição",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingClear: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bgColor = if (selected) accent.copy(alpha = 0.14f) else ObsidianSurfaceVariant
    val borderColor = if (selected) accent else ObsidianBorder
    val contentColor = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.padding(end = 2.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides contentColor
            ) {
                icon()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        trailingClear?.invoke()
    }
}
