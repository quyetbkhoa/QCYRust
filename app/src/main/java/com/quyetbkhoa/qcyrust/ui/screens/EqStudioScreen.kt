package com.quyetbkhoa.qcyrust.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quyetbkhoa.qcyrust.core.EqParams
import com.quyetbkhoa.qcyrust.ui.theme.FlatCard
import com.quyetbkhoa.qcyrust.ui.theme.FlatSectionLabel
import com.quyetbkhoa.qcyrust.ui.theme.FlatTheme
import kotlin.math.roundToInt

@Composable
fun EqStudioScreen(
    eqParams: EqParams,
    activePresetName: String,
    onSelectPreset: (Int) -> Unit,
    onApplyCustomEq: (EqParams) -> Unit,
    onBack: () -> Unit,
) {
    val colors = FlatTheme.colors
    var draft by remember {
        mutableStateOf(eqParams.copy(bands = eqParams.bands.sortedBy { it.freqHz }))
    }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(eqParams) {
        if (!isDragging) {
            draft = eqParams.copy(bands = eqParams.bands.sortedBy { it.freqHz })
        }
    }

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
        // Top Bar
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EQ Studio",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "10-Band Parametric · ±8 dB",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            IconSquareButton(
                icon = Icons.Rounded.RestartAlt,
                contentDescription = "Reset Flat",
                onClick = {
                    val flat = EqParams.flat(draft.presetIndex)
                    draft = flat
                    onApplyCustomEq(flat)
                },
            )
        }

        Spacer(Modifier.height(18.dp))

        // Built-in Presets + Custom badge
        FlatSectionLabel("Presets")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqParams.PRESET_CATALOG.forEachIndexed { idx, preset ->
                val active = activePresetName == preset.name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.accent else colors.surface)
                        .border(
                            1.dp,
                            if (active) colors.accent else colors.border,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable {
                            val next = EqParams.forPreset(preset)
                            draft = next.copy(bands = next.bands.sortedBy { it.freqHz })
                            onSelectPreset(idx)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = preset.name,
                        color = if (active) colors.onAccent else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
            val customActive = activePresetName == "Custom"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (customActive) colors.accent else colors.surface)
                    .border(
                        1.dp,
                        if (customActive) colors.accent else colors.border,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable {
                        val custom10 = EqParams.flat(EqParams.CUSTOM_EQ_TYPE)
                        draft = custom10
                        onApplyCustomEq(custom10)
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Custom 10-Band",
                    color = if (customActive) colors.onAccent else colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (customActive) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Flat EQ Curve Visualizer
        FlatSectionLabel("Response Curve")
        Spacer(Modifier.height(8.dp))
        FlatCard(padding = 14.dp) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // Grid lines (+8, 0, -8 dB)
                drawLine(colors.border, Offset(0f, 10f), Offset(w, 10f), strokeWidth = 1.dp.toPx())
                drawLine(colors.borderStrong, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.dp.toPx())
                drawLine(colors.border, Offset(0f, h - 10f), Offset(w, h - 10f), strokeWidth = 1.dp.toPx())

                val bands = draft.bands
                if (bands.size >= 2) {
                    val stepX = w / (bands.size - 1).coerceAtLeast(1)
                    val path = Path()
                    val pts = bands.mapIndexed { i, b ->
                        val norm = (b.gainDb.coerceIn(-8f, 8f) / 8f)
                        val x = i * stepX
                        val y = midY - norm * (midY - 14f)
                        Offset(x, y)
                    }
                    path.moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        val cx = (prev.x + curr.x) / 2f
                        path.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                    drawPath(
                        path = path,
                        color = colors.accent,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                    pts.forEach { p ->
                        drawCircle(colors.background, radius = 5.dp.toPx(), center = p)
                        drawCircle(colors.accent, radius = 3.5.dp.toPx(), center = p)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Master Gain
        FlatCard(padding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Master Gain",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = formatDb(draft.masterGainDb),
                    color = colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = draft.masterGainDb.coerceIn(-8f, 8f),
                onValueChange = { v ->
                    isDragging = true
                    val snapped = (v * 2f).roundToInt() / 2f
                    draft = draft.copy(masterGainDb = snapped)
                },
                onValueChangeFinished = {
                    isDragging = false
                    onApplyCustomEq(draft)
                },
                valueRange = -8f..8f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.surfaceMuted,
                ),
            )
        }

        Spacer(Modifier.height(18.dp))

        // 10-Band Sliders
        FlatSectionLabel("Bands")
        Spacer(Modifier.height(8.dp))
        FlatCard(padding = 14.dp) {
            draft.bands.forEachIndexed { idx, band ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatFreq(band.freqHz),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(46.dp),
                    )
                    Slider(
                        value = band.gainDb.coerceIn(-8f, 8f),
                        onValueChange = { v ->
                            isDragging = true
                            val snapped = (v * 2f).roundToInt() / 2f
                            val updated = draft.bands.toMutableList()
                            updated[idx] = band.copy(gainDb = snapped)
                            draft = draft.copy(bands = updated)
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            onApplyCustomEq(draft)
                        },
                        valueRange = -8f..8f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.surfaceMuted,
                        ),
                    )
                    Text(
                        text = formatDb(band.gainDb),
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(48.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

private fun formatFreq(hz: Int): String =
    if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz"

private fun formatDb(db: Float): String {
    val sign = if (db > 0f) "+" else ""
    return "$sign${"%.1f".format(db)}dB"
}
