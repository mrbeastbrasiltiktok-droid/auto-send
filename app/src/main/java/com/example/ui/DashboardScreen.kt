package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationState
import com.example.capture.CapturedScreenshot
import com.example.data.TargetConfig
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.util.ScreenBounds

@Composable
fun DashboardScreen(
    config: TargetConfig,
    automationState: AutomationState,
    permissions: PermissionStatus,
    screenBounds: ScreenBounds,
    latestScreenshot: CapturedScreenshot?,
    captureCountdownSeconds: Int?,
    captureError: String?,
    onToggleOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSaveFieldCoordinates: (Int, Int) -> Unit,
    onClearSendCoordinates: () -> Unit,
    onDelayChanged: (Int) -> Unit,
    onCaptureScreenClick: () -> Unit,
    onPickScreenshotClick: () -> Unit,
    onOpenVisualPickerClick: () -> Unit,
    onDismissCaptureError: () -> Unit
) {
    var xInput by remember(config.fieldX) {
        mutableStateOf(if (config.fieldX >= 0) config.fieldX.toString() else "")
    }
    var yInput by remember(config.fieldY) {
        mutableStateOf(if (config.fieldY >= 0) config.fieldY.toString() else "")
    }
    var showManualCoordinates by remember { mutableStateOf(false) }
    var coordinateError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricCyan.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.05f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.85f, size.height * 0.05f)
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderBar(automationState = automationState)

            AnimatedVisibility(
                visible = captureCountdownSeconds != null,
                enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ElectricCyanContainer,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Screenshot,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Abra o app alvo • Captura em ${captureCountdownSeconds ?: 0}s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = captureError != null || automationState.errorMessage != null,
                enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                val msg = captureError ?: automationState.errorMessage.orEmpty()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CoralDangerContainer,
                    border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CoralDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        if (captureError != null) {
                            IconButton(
                                onClick = onDismissCaptureError,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Fechar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            HeroPanelCard(
                config = config,
                permissions = permissions,
                automationState = automationState,
                onToggleOverlay = onToggleOverlay
            )

            PermissionsCard(
                permissions = permissions,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenAppInfoSettings = onOpenAppInfoSettings,
                onRequestNotificationPermission = onRequestNotificationPermission
            )

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Posição dos Alvos",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${screenBounds.widthPx}×${screenBounds.heightPx}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoordinatePill(
                            label = "Campo",
                            value = if (config.isFieldConfigured) "${config.fieldX}, ${config.fieldY}" else "Definir",
                            accent = if (config.isFieldConfigured) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.Rounded.GpsFixed,
                            modifier = Modifier.weight(1f)
                        )
                        CoordinatePill(
                            label = "Enviar",
                            value = if (config.isSendConfigured) "${config.sendX}, ${config.sendY}" else "Auto",
                            accent = if (config.isSendConfigured) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.AutoMirrored.Rounded.Send,
                            trailingAction = if (config.isSendConfigured) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Limpar botão Enviar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable(onClick = onClearSendCoordinates)
                                    )
                                }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onCaptureScreenClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("capture_screen_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyanContainer,
                                contentColor = ElectricCyan
                            ),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Screenshot,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Capturar Tela", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = onPickScreenshotClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_screenshot_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Screenshot", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showManualCoordinates = !showManualCoordinates },
                            modifier = Modifier.testTag("toggle_manual_xy_button")
                        ) {
                            Text(
                                text = if (showManualCoordinates) "Ocultar X/Y" else "Digitar X/Y",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (latestScreenshot != null) {
                            TextButton(
                                onClick = onOpenVisualPickerClick,
                                modifier = Modifier.testTag("reopen_picker_button")
                            ) {
                                Text(
                                    text = "Ajustar captura",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showManualCoordinates,
                        enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val fieldColors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = ObsidianBorder,
                                    focusedLabelColor = ElectricCyan,
                                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )

                                OutlinedTextField(
                                    value = xInput,
                                    onValueChange = {
                                        xInput = it.filter { ch -> ch.isDigit() }
                                        coordinateError = null
                                    },
                                    label = { Text("X") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_x_field")
                                )

                                OutlinedTextField(
                                    value = yInput,
                                    onValueChange = {
                                        yInput = it.filter { ch -> ch.isDigit() }
                                        coordinateError = null
                                    },
                                    label = { Text("Y") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_y_field")
                                )

                                IconButton(
                                    onClick = {
                                        val px = xInput.toIntOrNull()
                                        val py = yInput.toIntOrNull()
                                        if (px == null || py == null) {
                                            coordinateError = "Informe X e Y"
                                        } else {
                                            onSaveFieldCoordinates(px, py)
                                            coordinateError = null
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ElectricCyan)
                                        .testTag("apply_xy_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Aplicar coordenadas",
                                        tint = ObsidianBackground
                                    )
                                }
                            }
                            if (coordinateError != null) {
                                Text(
                                    text = coordinateError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralDanger
                                )
                            }
                        }
                    }
                }
            }

            SpeedControlCard(
                delayMs = config.pasteDelayMs,
                onDelayChanged = onDelayChanged
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
