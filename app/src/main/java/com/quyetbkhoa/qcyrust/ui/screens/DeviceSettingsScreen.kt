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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.AppThemeMode
import com.quyetbkhoa.qcyrust.core.AutoOffCatalog
import com.quyetbkhoa.qcyrust.core.DeviceSession
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatSegmentedBar
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceSettingsScreen(
    session: DeviceSession,
    themeMode: AppThemeMode,
    autoReconnect: Boolean,
    soundFeedback: Boolean,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetSoundFeedback: (Boolean) -> Unit,
    onSetVolume: (Int, Int) -> Unit,
    onSetBalance: (Int) -> Unit,
    onSetAutoOff: (Int) -> Unit,
    onSetFindEarbuds: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onFactoryReset: () -> Unit,
    onForgetSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = FlatTheme.colors
    var volSlider by remember(session.volumeLeft) { mutableFloatStateOf(session.volumeLeft.toFloat()) }
    var balSlider by remember(session.channelBalance) { mutableFloatStateOf(session.channelBalance.toFloat()) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(session.name) { mutableStateOf(session.name) }
    var showFactoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconSquareButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Device & App Settings",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${session.productTitle} · FW ${session.firmwareVersion}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Appearance (3 Theme Options)
        FlatSectionLabel("Appearance")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            Text(
                text = "Theme Mode",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            val modes = AppThemeMode.entries
            FlatSegmentedBar(
                options = modes.map { it.label },
                selectedIndex = modes.indexOf(themeMode),
                onSelect = { idx -> onSetThemeMode(modes[idx]) },
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Touch Sound & Mode Voice", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Subtle tap clicks + ANC/Normal/Ambient voice without ducking music", color = colors.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = soundFeedback,
                    onCheckedChange = onSetSoundFeedback,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Audio
        FlatSectionLabel("Audio")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Earbud Volume", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("${volSlider.roundToInt()}%", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = volSlider,
                onValueChange = { volSlider = it },
                onValueChangeFinished = {
                    val v = volSlider.roundToInt()
                    onSetVolume(v, v)
                },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.surfaceMuted,
                ),
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Channel Balance", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                val balLabel = when {
                    balSlider.roundToInt() == 50 -> "Center"
                    balSlider < 50f -> "L +${50 - balSlider.roundToInt()}"
                    else -> "R +${balSlider.roundToInt() - 50}"
                }
                Text(balLabel, color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = balSlider,
                onValueChange = { balSlider = it },
                onValueChangeFinished = { onSetBalance(balSlider.roundToInt()) },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.surfaceMuted,
                ),
            )
        }

        Spacer(Modifier.height(18.dp))

        // Power & Find
        FlatSectionLabel("Power & Find")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            Text(
                text = "Auto Power-Off Timer",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoOffCatalog.PRESETS.forEach { mins ->
                    val active = session.autoOffMinutes == mins ||
                        (mins == AutoOffCatalog.DISABLED && (session.autoOffMinutes >= AutoOffCatalog.DISABLED || session.autoOffMinutes == 0))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.accent else colors.surfaceMuted)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(8.dp))
                            .clickable { onSetAutoOff(mins) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = AutoOffCatalog.label(mins),
                            color = if (active) colors.onAccent else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Find Earbuds (Beep / Flash)", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Triggers earbud alert signal", color = colors.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = session.findEarbudsActive,
                    onCheckedChange = onSetFindEarbuds,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Connection & Management
        FlatSectionLabel("Device Management")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Reconnect", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Reconnect automatically on launch or reboot", color = colors.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = autoReconnect,
                    onCheckedChange = onSetAutoReconnect,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }

            Spacer(Modifier.height(12.dp))
            FlatActionRow("Rename Earbuds", session.name) { showRenameDialog = true }
            Spacer(Modifier.height(8.dp))
            FlatActionRow("Forget Saved Device", session.address) { onForgetSaved() }
            Spacer(Modifier.height(8.dp))
            FlatActionRow("Reset Settings to Default", "Keeps Bluetooth pairing") { onResetDefaults() }
            Spacer(Modifier.height(8.dp))
            FlatActionRow(
                title = "Factory Reset Earbuds",
                subtitle = "Erases all settings & pairings",
                isDanger = true,
            ) { showFactoryDialog = true }
        }

        Spacer(Modifier.height(18.dp))

        // Hardware Info
        FlatSectionLabel("Hardware Info")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            InfoLine("Model", session.productTitle)
            InfoLine("Vendor ID", "${session.vendorId}")
            InfoLine("Firmware", session.firmwareVersion)
            InfoLine("BLE Address", session.address)
            if (session.controlMac.isNotEmpty()) {
                InfoLine("Control MAC", session.controlMac.uppercase())
            }
            InfoLine("Protocol Core", "Rust qcy-core (ARM64 JNI)")
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.surface,
            title = { Text("Rename Earbuds", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Bluetooth Name") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(renameText)
                    showRenameDialog = false
                }) { Text("Save", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }

    if (showFactoryDialog) {
        AlertDialog(
            onDismissRequest = { showFactoryDialog = false },
            containerColor = colors.surface,
            title = { Text("Factory Reset?", color = colors.danger) },
            text = {
                Text(
                    "This will wipe all custom EQ, touch controls, and Bluetooth pairings on your earbuds.",
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onFactoryReset()
                    showFactoryDialog = false
                }) { Text("Reset", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showFactoryDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun FlatActionRow(
    title: String,
    subtitle: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = FlatTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceMuted)
            .border(
                1.dp,
                if (isDanger) colors.danger.copy(alpha = 0.45f) else colors.border,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = title,
                color = if (isDanger) colors.danger else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val colors = FlatTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = colors.textSecondary, fontSize = 12.sp)
        Text(value, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
