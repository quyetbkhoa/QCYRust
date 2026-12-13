package com.quyetbkhoa.qcyrust.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.core.DiscoveredQcyDevice
import com.quyetbkhoa.qcyrust.core.SavedDevice
import com.quyetbkhoa.qcyrust.ui.theme.FlatBadge
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme

@Composable
fun ScanScreen(
    scanning: Boolean,
    devices: List<DiscoveredQcyDevice>,
    savedDevice: SavedDevice?,
    themeMode: AppThemeMode,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onConnect: (DiscoveredQcyDevice) -> Unit,
    onReconnectSaved: () -> Unit,
    onCycleTheme: () -> Unit,
) {
    val colors = FlatTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "QCYRust",
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "Rust Core · Flat BLE Companion",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }

            // 3-way Theme quick switcher
            val themeIcon = when (themeMode) {
                AppThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                AppThemeMode.DARK -> Icons.Rounded.DarkMode
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .clickable { onCycleTheme() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "Theme",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = themeMode.label,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        if (!hasPermissions) {
            FlatCard(
                borderColor = colors.accent,
                backgroundColor = colors.accentSurface,
                onClick = onRequestPermissions,
            ) {
                Text(
                    text = "Bluetooth Permission Required",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap here to grant Nearby Devices (BLE) permission to discover your QCY earbuds.",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Saved device quick reconnect
        if (savedDevice != null) {
            FlatSectionLabel("Last Connected")
            Spacer(Modifier.height(8.dp))
            FlatCard(onClick = onReconnectSaved) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accentSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = savedDevice.name,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = savedDevice.address,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    FlatBadge("Reconnect")
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Scan bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlatSectionLabel("Nearby QCY Devices (0x521C)")
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (scanning) colors.accentSurface else colors.surface)
                    .border(
                        1.dp,
                        if (scanning) colors.accent else colors.border,
                        RoundedCornerShape(8.dp),
                    )
                    .clickable {
                        if (hasPermissions) onToggleScan() else onRequestPermissions()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (scanning) Icons.Rounded.BluetoothSearching else Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (scanning) colors.accent else colors.textPrimary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (scanning) "Stop" else "Scan",
                    color = if (scanning) colors.accent else colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (scanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = colors.accent,
                trackColor = colors.surfaceMuted,
            )
            Spacer(Modifier.height(12.dp))
        }

        if (devices.isEmpty()) {
            FlatCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceMuted),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (scanning) "Searching for QCY earbuds…" else "No earbuds found yet",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Open your MeloBuds Pro case and close the official QCY app if it's running in the background.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(devices, key = { it.address }) { dev ->
                    FlatCard(onClick = { onConnect(dev) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dev.name,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${dev.adv.productTitle} · ${dev.rssi} dBm",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            FlatBadge("Connect")
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniBatteryChip("L", dev.adv.leftBattery, dev.adv.leftCharging, Modifier.weight(1f))
                            MiniBatteryChip("Case", dev.adv.boxBattery, dev.adv.boxCharging, Modifier.weight(1f))
                            MiniBatteryChip("R", dev.adv.rightBattery, dev.adv.rightCharging, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBatteryChip(
    label: String,
    percent: Int,
    charging: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FlatTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceMuted)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "$label ",
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = if (percent in 1..100) "$percent%" else "—",
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        if (charging) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Charging",
                tint = colors.positive,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
