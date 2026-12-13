package com.quyetbkhoa.qcyrust.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.KeyGestureDef
import com.quyetbkhoa.qcyrust.core.OverrideAction
import com.quyetbkhoa.qcyrust.core.QcyTouchCatalog
import com.quyetbkhoa.qcyrust.ui.theme.FlatBadge
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme

private sealed interface TouchEditSheet {
    data class HardwareKey(val title: String, val keyId: Int) : TouchEditSheet
    data class LongPressOverride(val isLeft: Boolean) : TouchEditSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchControlsScreen(
    keyMappings: Map<Int, Int>,
    overridesEnabled: Boolean,
    leftLongPressOverride: OverrideAction,
    rightLongPressOverride: OverrideAction,
    onToggleOverrides: (Boolean) -> Unit,
    onSetLeftLongPress: (OverrideAction) -> Unit,
    onSetRightLongPress: (OverrideAction) -> Unit,
    onUpdateKey: (keyId: Int, funcId: Int) -> Unit,
    onBack: () -> Unit,
) {
    val colors = FlatTheme.colors
    var sheet by remember { mutableStateOf<TouchEditSheet?>(null) }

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
                    text = "Touch Controls",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Hardware taps + App BLE Intercept overrides",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // App-Level Long Press Overrides (BLE Intercept)
        FlatSectionLabel("Long Press Overrides (BLE Intercept)")
        Spacer(Modifier.height(8.dp))
        FlatCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Background Override Engine",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlatBadge(if (overridesEnabled) "Active" else "Off")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Keeps BLE alive in background, intercepts firmware-locked Long Press events (0x09 / 0x17), auto-reverts them, and runs your custom action.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = overridesEnabled,
                    onCheckedChange = onToggleOverrides,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val leftActive = overridesEnabled && leftLongPressOverride != OverrideAction.DEFAULT
                FlatCard(
                    modifier = Modifier.weight(1f),
                    backgroundColor = if (leftActive) colors.accentSurface else colors.surfaceMuted,
                    borderColor = if (leftActive) colors.accent else colors.border,
                    padding = 12.dp,
                    onClick = { sheet = TouchEditSheet.LongPressOverride(isLeft = true) },
                ) {
                    Text(
                        text = "LEFT LONG PRESS",
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = leftLongPressOverride.label,
                        color = if (leftActive) colors.accent else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                val rightActive = overridesEnabled && rightLongPressOverride != OverrideAction.DEFAULT
                FlatCard(
                    modifier = Modifier.weight(1f),
                    backgroundColor = if (rightActive) colors.accentSurface else colors.surfaceMuted,
                    borderColor = if (rightActive) colors.accent else colors.border,
                    padding = 12.dp,
                    onClick = { sheet = TouchEditSheet.LongPressOverride(isLeft = false) },
                ) {
                    Text(
                        text = "RIGHT LONG PRESS",
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = rightLongPressOverride.label,
                        color = if (rightActive) colors.accent else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Hardware Taps (Stored directly in earbud chip 0000000D)
        FlatSectionLabel("Hardware Taps (Saved on Earbuds)")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("LEFT", color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("RIGHT", color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QcyTouchCatalog.STANDARD_GESTURES.forEach { gesture ->
                GestureRow(
                    gesture = gesture,
                    leftFuncId = keyMappings[gesture.leftKeyId] ?: 0,
                    rightFuncId = keyMappings[gesture.rightKeyId] ?: 0,
                    onClickLeft = { sheet = TouchEditSheet.HardwareKey("Left · ${gesture.name}", gesture.leftKeyId) },
                    onClickRight = { sheet = TouchEditSheet.HardwareKey("Right · ${gesture.name}", gesture.rightKeyId) },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    // Flat Bottom Sheet Picker
    when (val currentSheet = sheet) {
        is TouchEditSheet.HardwareKey -> {
            val currentFunc = keyMappings[currentSheet.keyId] ?: 0
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { sheet = null },
                sheetState = sheetState,
                containerColor = colors.surface,
                scrimColor = colors.background.copy(alpha = 0.6f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = currentSheet.title,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    QcyTouchCatalog.OPTIONS.forEach { option ->
                        val selected = option.cmdId == currentFunc
                        PickerRow(
                            title = option.label,
                            subtitle = null,
                            selected = selected,
                            onClick = {
                                onUpdateKey(currentSheet.keyId, option.cmdId)
                                sheet = null
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        is TouchEditSheet.LongPressOverride -> {
            val options = if (currentSheet.isLeft) OverrideAction.LEFT_OPTIONS else OverrideAction.RIGHT_OPTIONS
            val selectedAction = if (currentSheet.isLeft) leftLongPressOverride else rightLongPressOverride
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { sheet = null },
                sheetState = sheetState,
                containerColor = colors.surface,
                scrimColor = colors.background.copy(alpha = 0.6f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (currentSheet.isLeft) "Left Long Press Override" else "Right Long Press Override",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (currentSheet.isLeft) {
                            "Intercepts Gaming Mode (0x09) and reverts it automatically."
                        } else {
                            "Intercepts ANC switch (0x17) and restores previous ANC automatically."
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    options.forEach { action ->
                        PickerRow(
                            title = action.label,
                            subtitle = action.subtitle,
                            selected = action == selectedAction,
                            onClick = {
                                if (currentSheet.isLeft) onSetLeftLongPress(action)
                                else onSetRightLongPress(action)
                                sheet = null
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        null -> Unit
    }
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FlatTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accentSurface else colors.surfaceMuted)
            .border(
                1.dp,
                if (selected) colors.accent else colors.border,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accent,
            )
        }
    }
}

@Composable
private fun GestureRow(
    gesture: KeyGestureDef,
    leftFuncId: Int,
    rightFuncId: Int,
    onClickLeft: () -> Unit,
    onClickRight: () -> Unit,
) {
    val colors = FlatTheme.colors
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
        ) {
            Text(
                text = gesture.name,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "· ${gesture.subtitle}",
                color = colors.textSecondary,
                fontSize = 11.sp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlatCard(
                modifier = Modifier.weight(1f),
                padding = 14.dp,
                onClick = onClickLeft,
            ) {
                Text(
                    text = "L",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = QcyTouchCatalog.labelForFunc(leftFuncId),
                    color = if (leftFuncId == 0) colors.textSecondary else colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FlatCard(
                modifier = Modifier.weight(1f),
                padding = 14.dp,
                onClick = onClickRight,
            ) {
                Text(
                    text = "R",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = QcyTouchCatalog.labelForFunc(rightFuncId),
                    color = if (rightFuncId == 0) colors.textSecondary else colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
