package com.quyetbkhoa.qcyrust.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.AncMode
import com.quyetbkhoa.qcyrust.core.ConnectionStatus
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.core.EqParams
import com.quyetbkhoa.qcyrust.ui.AppScreen
import com.quyetbkhoa.qcyrust.ui.theme.FlatBadge
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatSegmentedBar
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    session: DeviceSession,
    status: ConnectionStatus,
    onRefreshBattery: () -> Unit,
    onSetAnc: (AncMode, Int) -> Unit,
    onToggleGaming: (Boolean) -> Unit,
    onToggleInEar: (Boolean) -> Unit,
    onToggleDualDevice: (Boolean) -> Unit,
    onToggleSleep: (Boolean) -> Unit,
    onToggleLdac: (Boolean) -> Unit,
    onToggleSpatial: (Boolean) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onDisconnect: () -> Unit,
) {
    val colors = FlatTheme.colors
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.name,
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val dotColor = when (status) {
                        ConnectionStatus.CONNECTED -> colors.positive
                        ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> colors.warning
                        ConnectionStatus.DISCONNECTED -> colors.danger
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = when (status) {
                            ConnectionStatus.CONNECTED -> "Connected · FW ${session.firmwareVersion}"
                            ConnectionStatus.CONNECTING -> "Connecting…"
                            ConnectionStatus.RECONNECTING -> "Reconnecting…"
                            ConnectionStatus.DISCONNECTED -> "Disconnected"
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            IconSquareButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh battery",
                onClick = onRefreshBattery,
            )
            Spacer(Modifier.width(8.dp))
            IconSquareButton(
                icon = Icons.Rounded.LinkOff,
                contentDescription = "Disconnect",
                tint = colors.danger,
                onClick = onDisconnect,
            )
        }

        Spacer(Modifier.height(18.dp))

        // Battery Strip: L | Case | R
        FlatSectionLabel("Battery")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BatteryBlock(
                label = "LEFT",
                percent = session.leftBattery,
                charging = session.leftCharging,
                modifier = Modifier.weight(1f),
            )
            BatteryBlock(
                label = "CASE",
                percent = session.boxBattery,
                charging = session.boxCharging,
                modifier = Modifier.weight(1f),
            )
            BatteryBlock(
                label = "RIGHT",
                percent = session.rightBattery,
                charging = session.rightCharging,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(20.dp))

        // Noise Control Card
        FlatSectionLabel("Noise Control")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            val topIndex = when {
                session.ancMode.isAncGroup -> 0
                session.ancMode == AncMode.OFF -> 1
                else -> 2
            }
            FlatSegmentedBar(
                options = listOf("ANC", "Off", "Transparency"),
                selectedIndex = topIndex,
                onSelect = { idx ->
                    when (idx) {
                        0 -> onSetAnc(session.lastAncSubMode, session.lastAncSubMode.defaultLevel)
                        1 -> onSetAnc(AncMode.OFF, 0)
                        2 -> onSetAnc(AncMode.TRANSPARENCY, AncMode.TRANSPARENCY.defaultLevel)
                    }
                },
            )

            // ANC sub-modes
            if (session.ancMode.isAncGroup) {
                Spacer(Modifier.height(12.dp))
                val ancSubModes = listOf(
                    AncMode.INDOOR,
                    AncMode.COMMUTING,
                    AncMode.NOISY,
                    AncMode.ANTI_WIND,
                    AncMode.ADAPTIVE,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ancSubModes.forEach { mode ->
                        val active = session.ancMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.accentSurface else colors.surfaceMuted)
                                .border(
                                    1.dp,
                                    if (active) colors.accent else colors.border,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { onSetAnc(mode, mode.defaultLevel) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) colors.accent else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Discrete flat level bar for modes with >1 level
            if (session.ancMode.levels > 1) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (session.ancMode == AncMode.TRANSPARENCY) "Ambient Level" else "ANC Strength",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${session.ancLevel + 1} / ${session.ancMode.levels}",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (lvl in 0 until session.ancMode.levels) {
                        val filled = lvl <= session.ancLevel
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (filled) colors.accent else colors.surfaceMuted)
                                .border(
                                    1.dp,
                                    if (filled) colors.accent else colors.border,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onSetAnc(session.ancMode, lvl) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${lvl + 1}",
                                color = if (filled) colors.onAccent else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Quick Toggles Grid (2 columns)
        FlatSectionLabel("Quick Modes")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickToggleTile(
                    title = "Gaming Mode",
                    subtitle = "Low latency",
                    icon = Icons.Rounded.SportsEsports,
                    active = session.gamingMode,
                    onClick = { onToggleGaming(!session.gamingMode) },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    title = "In-Ear Detect",
                    subtitle = "Auto pause",
                    icon = Icons.Rounded.Hearing,
                    active = session.inEarDetection,
                    onClick = { onToggleInEar(!session.inEarDetection) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickToggleTile(
                    title = "Dual Device",
                    subtitle = "Reboots buds",
                    icon = Icons.Rounded.Devices,
                    active = session.dualDevice,
                    onClick = { onToggleDualDevice(!session.dualDevice) },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    title = "LDAC Codec",
                    subtitle = "Reboots buds",
                    icon = Icons.Rounded.HighQuality,
                    active = session.ldac,
                    onClick = { onToggleLdac(!session.ldac) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickToggleTile(
                    title = "Sleep Mode",
                    subtitle = "Disable touch",
                    icon = Icons.Rounded.Bedtime,
                    active = session.sleepMode,
                    onClick = { onToggleSleep(!session.sleepMode) },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    title = "Spatial Audio",
                    subtitle = "3D soundstage",
                    icon = Icons.Rounded.SurroundSound,
                    active = session.spatialAudio,
                    onClick = { onToggleSpatial(!session.spatialAudio) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Navigation Cards
        FlatSectionLabel("Customize")
        Spacer(Modifier.height(8.dp))
        val activePresetName = EqParams.MELOBUDS_PRO_PRESETS.getOrElse(session.eqParams.presetIndex) { "Custom" }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NavCard(
                title = "EQ Studio",
                subtitle = "10-band parametric · Active: $activePresetName",
                icon = Icons.Rounded.Equalizer,
                onClick = { onNavigate(AppScreen.EQ_STUDIO) },
            )
            NavCard(
                title = "Touch Controls",
                subtitle = "Tap & experimental Long Press mapping",
                icon = Icons.Rounded.TouchApp,
                onClick = { onNavigate(AppScreen.TOUCH_CONTROLS) },
            )
            NavCard(
                title = "Device & App Settings",
                subtitle = "Theme, Volume, Balance, Auto-Off, Find, Reset",
                icon = Icons.Rounded.Settings,
                onClick = { onNavigate(AppScreen.SETTINGS) },
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BatteryBlock(
    label: String,
    percent: Int,
    charging: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FlatTheme.colors
    val valid = percent in 1..100
    val barColor = when {
        !valid -> colors.border
        percent <= 20 -> colors.danger
        percent <= 40 -> colors.warning
        else -> colors.accent
    }

    FlatCard(modifier = modifier, padding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            if (charging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Charging",
                    tint = colors.positive,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (valid) "$percent%" else "—",
            color = colors.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.surfaceMuted),
        ) {
            if (valid) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = (percent / 100f).coerceIn(0.05f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun QuickToggleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlatTheme.colors
    FlatCard(
        modifier = modifier,
        backgroundColor = if (active) colors.accentSurface else colors.surface,
        borderColor = if (active) colors.accent else colors.border,
        padding = 14.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) colors.accent else colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            FlatBadge(
                text = if (active) "ON" else "OFF",
                color = if (active) colors.onAccent else colors.textSecondary,
                backgroundColor = if (active) colors.accent else colors.surfaceMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun NavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = FlatTheme.colors
    FlatCard(padding = 14.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }
    }
}

@Composable
fun IconSquareButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = FlatTheme.colors.textPrimary,
    onClick: () -> Unit,
) {
    val colors = FlatTheme.colors
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}
