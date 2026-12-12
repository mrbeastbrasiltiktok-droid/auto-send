package com.example.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationPhase
import com.example.automation.AutomationState
import com.example.data.TargetConfig
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.AmberWarmContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldMintContainer
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianSurfaceVariant
import kotlin.math.roundToInt

@Composable
internal fun HeaderBar(automationState: AutomationState) {
    val isRunning = automationState.phase == AutomationPhase.RUNNING
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val pillColor by animateColorAsState(
        targetValue = when {
            isRunning -> EmeraldMint
            automationState.overlayRunning -> ElectricCyan
            automationState.phase == AutomationPhase.ERROR -> CoralDanger
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillColor"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Auto Paste & Send",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(ObsidianSurfaceVariant)
                .border(1.dp, pillColor.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(if (isRunning) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(pillColor)
            )
            Text(
                text = when {
                    isRunning -> "Loop • ${automationState.cycleCount}"
                    automationState.overlayRunning -> "Ativo"
                    automationState.phase == AutomationPhase.ERROR -> "Erro"
                    else -> "Inativo"
                },
                style = MaterialTheme.typography.labelSmall,
                color = pillColor
            )
        }
    }
}

@Composable
internal fun HeroPanelCard(
    config: TargetConfig,
    permissions: PermissionStatus,
    automationState: AutomationState,
    onToggleOverlay: () -> Unit
) {
    val isOverlayOn = automationState.overlayRunning
    val isLoopRunning = automationState.phase == AutomationPhase.RUNNING
    val borderColor by animateColorAsState(
        targetValue = when {
            isLoopRunning -> EmeraldMint.copy(alpha = 0.65f)
            isOverlayOn -> ElectricCyan.copy(alpha = 0.55f)
            else -> ObsidianBorder
        },
        label = "heroBorder"
    )

    val buttonBg by animateColorAsState(
        targetValue = if (isOverlayOn) CoralDangerContainer else ElectricCyan,
        label = "heroBtnBg"
    )
    val buttonContent by animateColorAsState(
        targetValue = if (isOverlayOn) CoralDanger else ObsidianBackground,
        label = "heroBtnContent"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = if (isOverlayOn) "Painel Flutuante Ativo" else "Painel Flutuante",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        isLoopRunning -> "Enviando em loop (${automationState.cycleCount})"
                        isOverlayOn -> "Toque em ▶ no painel para iniciar o loop"
                        !permissions.allRequiredGranted -> "Libere as permissões abaixo"
                        !config.isFieldConfigured -> "Defina a posição do campo"
                        else -> "Pronto para operar em outros apps"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onToggleOverlay,
                enabled = isOverlayOn || permissions.hasOverlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("toggle_overlay_button"),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonBg,
                    contentColor = buttonContent,
                    disabledContainerColor = ObsidianSurfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = if (isOverlayOn) BorderStroke(1.dp, CoralDanger.copy(alpha = 0.5f)) else null
            ) {
                AnimatedContent(
                    targetState = isOverlayOn,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "heroBtnLabel"
                ) { active ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (active) "Desativar Painel" else "Ativar Painel",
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
internal fun PermissionsCard(
    permissions: PermissionStatus,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    AnimatedContent(
        targetState = permissions.allRequiredGranted,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "permCard"
    ) { allGranted ->
        if (allGranted) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldMintContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldMint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Permissões e Acessibilidade ativas",
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldMint
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Permissões",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PermissionChip(
                            label = "Sobreposição",
                            icon = Icons.Rounded.Layers,
                            granted = permissions.hasOverlay,
                            testTag = "permission_overlay_button",
                            modifier = Modifier.weight(1f),
                            onClick = onRequestOverlayPermission
                        )
                        PermissionChip(
                            label = "Acessibilidade",
                            icon = Icons.Rounded.AccessibilityNew,
                            granted = permissions.hasAccessibility,
                            testTag = "permission_accessibility_button",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAccessibilitySettings
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionChip(
                                label = "Alertas",
                                icon = Icons.Outlined.Notifications,
                                granted = permissions.hasNotifications,
                                testTag = "permission_notifications_button",
                                modifier = Modifier.weight(1f),
                                onClick = onRequestNotificationPermission
                            )
                        }
                    }

                    if (!permissions.hasAccessibility && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AmberWarmContainer.copy(alpha = 0.5f))
                                .border(1.dp, AmberWarm.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenAppInfoSettings)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("open_app_info_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Acesso negado? Toque para liberar em ⋮ Config. restritas",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarm,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Abrir",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberWarm
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChip(
    label: String,
    icon: ImageVector,
    granted: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (granted) EmeraldMintContainer.copy(alpha = 0.6f) else ObsidianSurfaceVariant
    val border = if (granted) EmeraldMint.copy(alpha = 0.5f) else ObsidianBorder
    val tint = if (granted) EmeraldMint else ElectricCyan

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) EmeraldMint else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
internal fun CoordinatePill(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianSurfaceVariant)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1
            )
        }
        trailingAction?.invoke()
    }
}

@Composable
internal fun SpeedControlCard(
    delayMs: Int,
    onDelayChanged: (Int) -> Unit
) {
    var localDelay by remember(delayMs) { mutableIntStateOf(delayMs.coerceIn(0, 800)) }
    val isMax = localDelay == 0
    val isTurbo = localDelay in 1..40
    val accent by animateColorAsState(
        targetValue = when {
            isMax -> EmeraldMint
            isTurbo -> ElectricCyan
            else -> ElectricCyan
        },
        label = "speedAccent"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isMax || isTurbo) Icons.Rounded.Bolt else Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Velocidade",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = when {
                            isMax -> "MÁXIMO • 0ms"
                            isTurbo -> "TURBO • ${localDelay}ms"
                            else -> "${localDelay}ms"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedPresetChip(
                    label = "Máx",
                    ms = 0,
                    selected = localDelay == 0,
                    accent = EmeraldMint,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        localDelay = 0
                        onDelayChanged(0)
                    }
                )
                SpeedPresetChip(
                    label = "Turbo",
                    ms = 20,
                    selected = localDelay in 1..40,
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        localDelay = 20
                        onDelayChanged(20)
                    }
                )
                SpeedPresetChip(
                    label = "Rápido",
                    ms = 120,
                    selected = localDelay > 40,
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        localDelay = 120
                        onDelayChanged(120)
                    }
                )
            }

            Slider(
                value = localDelay.toFloat(),
                onValueChange = { raw ->
                    val snapped = when {
                        raw < 20f -> raw.roundToInt()
                        raw < 100f -> (raw / 5f).roundToInt() * 5
                        else -> (raw / 10f).roundToInt() * 10
                    }.coerceIn(0, 800)
                    localDelay = snapped
                    onDelayChanged(snapped)
                },
                valueRange = 0f..800f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = ObsidianSurfaceHigh
                ),
                modifier = Modifier.testTag("delay_slider")
            )
        }
    }
}

@Composable
private fun SpeedPresetChip(
    label: String,
    ms: Int,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) accent.copy(alpha = 0.15f) else ObsidianSurfaceVariant
    val border = if (selected) accent else ObsidianBorder
    val color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label · ${ms}ms",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}
