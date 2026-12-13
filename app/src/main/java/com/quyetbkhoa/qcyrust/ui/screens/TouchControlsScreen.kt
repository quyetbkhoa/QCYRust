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
import com.quyetbkhoa.qcyrust.core.QcyTouchCatalog
import com.quyetbkhoa.qcyrust.ui.theme.FlatBadge
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchControlsScreen(
    keyMappings: Map<Int, Int>,
    experimentalEnabled: Boolean,
    deviceReportedExtended: Boolean,
    onToggleExperimental: (Boolean) -> Unit,
    onUpdateKey: (keyId: Int, funcId: Int) -> Unit,
    onBack: () -> Unit,
) {
    val colors = FlatTheme.colors
    var editingTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val showExtended = experimentalEnabled || deviceReportedExtended
    val gestures = if (showExtended) {
        QcyTouchCatalog.STANDARD_GESTURES + QcyTouchCatalog.EXPERIMENTAL_GESTURES
    } else {
        QcyTouchCatalog.STANDARD_GESTURES
    }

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
                    text = "Hardware gesture mapping (0x000D)",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Column labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlatSectionLabel("Left Earbud", Modifier.weight(1f))
            FlatSectionLabel("Right Earbud", Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            gestures.forEach { gesture ->
                GestureRow(
                    gesture = gesture,
                    leftFuncId = keyMappings[gesture.leftKeyId] ?: 0,
                    rightFuncId = keyMappings[gesture.rightKeyId] ?: 0,
                    onClickLeft = { editingTarget = "Left · ${gesture.name}" to gesture.leftKeyId },
                    onClickRight = { editingTarget = "Right · ${gesture.name}" to gesture.rightKeyId },
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Experimental Long Press / Quad Tap Card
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
                            text = "Long Press & Quad Tap",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlatBadge("Experimental")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Exposes QCY protocol keys 0x09/0x0A (Long Press) and 0x07/0x08 (Quad Tap). On QCY MeloBuds Pro firmware, Left Long Press is factory-locked to Gaming Mode and Right Long Press to ANC Mode.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = showExtended,
                    onCheckedChange = onToggleExperimental,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    // Flat Bottom Sheet Picker
    val target = editingTarget
    if (target != null) {
        val (title, keyId) = target
        val currentFunc = keyMappings[keyId] ?: 0
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { editingTarget = null },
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
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                QcyTouchCatalog.FUNCTIONS.forEachIndexed { funcId, label ->
                    val selected = funcId == currentFunc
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
                            .clickable {
                                onUpdateKey(keyId, funcId)
                                editingTarget = null
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.accent else colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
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
