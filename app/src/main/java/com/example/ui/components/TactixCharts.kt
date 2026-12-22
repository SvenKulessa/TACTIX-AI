package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt
import com.example.data.analytics.ChemistryNetworkSummary
import com.example.data.model.FormationSlot
import com.example.data.model.MatchEventEntity
import com.example.data.model.PlayerCardEntity
import com.example.ui.theme.PitchBase
import com.example.ui.theme.PitchLine
import com.example.ui.theme.PitchStripe
import com.example.ui.theme.TactixAnalytics
import com.example.ui.theme.TactixMarket
import com.example.ui.theme.TactixOutline
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixSecondary
import com.example.ui.theme.TactixSurfaceVariant
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TacticalPitchCanvas(
    slots: List<FormationSlot>,
    playersBySlot: Map<Int, PlayerCardEntity>,
    showPassLinks: Boolean = true,
    selectedSlotIndex: Int? = null,
    onSlotTap: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pitchLinks = listOf(
        0 to 2, 0 to 3, 2 to 5, 3 to 5, 5 to 6, 5 to 7,
        1 to 6, 4 to 7, 6 to 8, 6 to 9, 7 to 10, 8 to 9, 10 to 9
    )
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(16.dp))
            .background(PitchBase)
            .border(1.dp, TactixOutline, RoundedCornerShape(16.dp))
            .testTag("tactical_pitch_canvas")
            .pointerInput(slots, onSlotTap) {
                if (onSlotTap == null) return@pointerInput
                detectTapGestures { tapOffset ->
                    val padPx = with(density) { 16.dp.toPx() }
                    val pw = size.width - padPx * 2
                    val ph = size.height - padPx * 2
                    val hitRadius = with(density) { 30.dp.toPx() }
                    val nearest = slots
                        .map { slot ->
                            val cx = padPx + slot.x * pw
                            val cy = padPx + slot.y * ph
                            slot to hypot(tapOffset.x - cx, tapOffset.y - cy)
                        }
                        .minByOrNull { it.second }
                    if (nearest != null && nearest.second <= hitRadius) {
                        onSlotTap(nearest.first.index)
                    }
                }
            }
    ) {
        val boxWpx = with(density) { maxWidth.toPx() }
        val boxHpx = with(density) { maxHeight.toPx() }
        val padPx = with(density) { 16.dp.toPx() }
        val pw = (boxWpx - padPx * 2).coerceAtLeast(1f)
        val ph = (boxHpx - padPx * 2).coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle mowing stripes
            val stripeCount = 10
            val stripeH = h / stripeCount
            for (i in 0 until stripeCount) {
                if (i % 2 == 0) {
                    drawRect(
                        color = PitchStripe,
                        topLeft = Offset(0f, i * stripeH),
                        size = Size(w, stripeH)
                    )
                }
            }

            // Outer boundary & markings
            val pad = 16.dp.toPx()
            val canvasPw = w - pad * 2
            val canvasPh = h - pad * 2
            drawRoundRect(
                color = PitchLine,
                topLeft = Offset(pad, pad),
                size = Size(canvasPw, canvasPh),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
            // Halfway line
            drawLine(PitchLine, Offset(pad, h / 2f), Offset(w - pad, h / 2f), 1.5.dp.toPx())
            drawCircle(PitchLine, radius = canvasPw * 0.14f, center = Offset(w / 2f, h / 2f), style = Stroke(1.5.dp.toPx()))
            drawCircle(TactixPrimary, radius = 3.dp.toPx(), center = Offset(w / 2f, h / 2f))

            // Penalty boxes
            val penW = canvasPw * 0.56f
            val penH = canvasPh * 0.16f
            drawRect(PitchLine, Offset((w - penW) / 2f, pad), Size(penW, penH), style = Stroke(1.5.dp.toPx()))
            drawRect(PitchLine, Offset((w - penW) / 2f, h - pad - penH), Size(penW, penH), style = Stroke(1.5.dp.toPx()))

            // Passing network links (highlighted if connected to selected slot)
            if (showPassLinks && slots.size >= 11) {
                pitchLinks.forEach { (a, b) ->
                    val sa = slots.find { it.index == a }
                    val sb = slots.find { it.index == b }
                    if (sa != null && sb != null) {
                        val isHighlighted = selectedSlotIndex != null && (a == selectedSlotIndex || b == selectedSlotIndex)
                        drawLine(
                            color = when {
                                isHighlighted -> TactixPrimary.copy(alpha = 0.92f)
                                selectedSlotIndex != null -> TactixSecondary.copy(alpha = 0.16f)
                                else -> TactixSecondary.copy(alpha = 0.36f)
                            },
                            start = Offset(pad + sa.x * canvasPw, pad + sa.y * canvasPh),
                            end = Offset(pad + sb.x * canvasPw, pad + sb.y * canvasPh),
                            strokeWidth = if (isHighlighted) 3.dp.toPx() else 2.dp.toPx()
                        )
                    }
                }
            }

            // Player nodes
            slots.forEach { slot ->
                val cx = pad + slot.x * canvasPw
                val cy = pad + slot.y * canvasPh
                val assigned = playersBySlot[slot.index]
                val isSelected = slot.index == selectedSlotIndex
                val isLinked = selectedSlotIndex != null && pitchLinks.any {
                    (it.first == selectedSlotIndex && it.second == slot.index) ||
                        (it.second == selectedSlotIndex && it.first == slot.index)
                }
                val nodeColor = when {
                    isSelected -> TactixMarket
                    assigned == null -> TactixTextMuted
                    slot.y < 0.32f -> TactixPrimary
                    slot.y < 0.62f -> TactixSecondary
                    slot.y < 0.85f -> TactixAnalytics
                    else -> TactixMarket
                }
                if (isSelected) {
                    drawCircle(TactixMarket.copy(alpha = 0.30f), radius = 26.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(TactixMarket, radius = 21.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
                } else if (isLinked) {
                    drawCircle(TactixPrimary.copy(alpha = 0.25f), radius = 22.dp.toPx(), center = Offset(cx, cy))
                }
                drawCircle(nodeColor.copy(alpha = 0.22f), radius = 19.dp.toPx(), center = Offset(cx, cy))
                drawCircle(Color(0xFF0B1626), radius = 14.dp.toPx(), center = Offset(cx, cy))
                drawCircle(nodeColor, radius = 14.dp.toPx(), center = Offset(cx, cy), style = Stroke(if (isSelected) 2.5.dp.toPx() else 2.dp.toPx()))
            }
        }

        // Crisp Compose position/OVR labels positioned over nodes
        slots.forEach { slot ->
            val assigned = playersBySlot[slot.index]
            val cx = padPx + slot.x * pw
            val cy = padPx + slot.y * ph
            val labelOffsetX = with(density) { (cx - 18.dp.toPx()).roundToInt() }
            val labelOffsetY = with(density) { (cy - 9.dp.toPx()).roundToInt() }
            val tagOffsetY = with(density) { (cy + 15.dp.toPx()).roundToInt() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(labelOffsetX, labelOffsetY) }
                    .width(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = assigned?.effectiveOvr?.toString() ?: slot.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (slot.index == selectedSlotIndex) TactixMarket else Color.White,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(with(density) { (cx - 28.dp.toPx()).roundToInt() }, tagOffsetY) }
                    .width(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = assigned?.name?.substringBefore(" ")?.take(7) ?: slot.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TactixTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Small corner tag
        StatusBadge(
            label = if (selectedSlotIndex != null) "TAUSCHEN: 2. SLOT TIPPEN" else if (onSlotTap != null) "ANTIPPEN: INSPEKT/TAUSCH" else "TAKTIK-FELD · LIVE-CANVAS",
            accent = if (selectedSlotIndex != null) TactixMarket else TactixPrimary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )
    }
}

@Composable
fun MatchEventPitchMap(
    events: List<MatchEventEntity>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.45f)
            .clip(RoundedCornerShape(14.dp))
            .background(PitchBase)
            .border(1.dp, TactixOutline, RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 14.dp.toPx()
            val pw = size.width - pad * 2
            val ph = size.height - pad * 2

            drawRoundRect(
                color = PitchLine,
                topLeft = Offset(pad, pad),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(1.3.dp.toPx())
            )
            drawLine(PitchLine, Offset(size.width / 2f, pad), Offset(size.width / 2f, size.height - pad), 1.3.dp.toPx())
            drawCircle(PitchLine, radius = ph * 0.19f, center = Offset(size.width / 2f, size.height / 2f), style = Stroke(1.3.dp.toPx()))
            // Left / right penalty areas
            val bw = pw * 0.16f
            val bh = ph * 0.56f
            drawRect(PitchLine, Offset(pad, (size.height - bh) / 2f), Size(bw, bh), style = Stroke(1.2.dp.toPx()))
            drawRect(PitchLine, Offset(size.width - pad - bw, (size.height - bh) / 2f), Size(bw, bh), style = Stroke(1.2.dp.toPx()))

            events.forEach { ev ->
                val sx = pad + ev.pitchX * pw
                val sy = pad + ev.pitchY * ph
                val tx = pad + ev.targetX * pw
                val ty = pad + ev.targetY * ph
                val color = when (ev.eventType) {
                    "GOAL" -> TactixPrimary
                    "SHOT" -> TactixMarket
                    "PASS", "COUNTER" -> TactixSecondary
                    "ERROR" -> TactixWarning
                    else -> TactixAnalytics
                }
                drawLine(color.copy(alpha = 0.7f), Offset(sx, sy), Offset(tx, ty), strokeWidth = 2.4.dp.toPx())
                drawCircle(color.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color, radius = 4.5.dp.toPx(), center = Offset(sx, sy))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.5.dp.toPx(), center = Offset(tx, ty))
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegendDot("Tor", TactixPrimary)
            LegendDot("Schuss", TactixMarket)
            LegendDot("Pass", TactixSecondary)
            LegendDot("Fehler", TactixWarning)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TactixTextSecondary)
    }
}

@Composable
fun AttributeRadarCanvas(
    left: PlayerCardEntity,
    right: PlayerCardEntity,
    modifier: Modifier = Modifier
) {
    val labels = listOf("TEM", "SCH", "PAS", "DRI", "DEF", "PHY")
    val leftVals = listOf(left.pace, left.shooting, left.passing, left.dribbling, left.defending, left.physical)
    val rightVals = listOf(right.pace, right.shooting, right.passing, right.dribbling, right.defending, right.physical)
    val maxStat = 140f

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.42f
                val sides = 6

                // Concentric grid rings
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { factor ->
                    val path = Path()
                    for (i in 0 until sides) {
                        val angle = -PI / 2.0 + 2.0 * PI * i / sides
                        val pt = Offset(
                            center.x + (radius * factor * cos(angle)).toFloat(),
                            center.y + (radius * factor * sin(angle)).toFloat()
                        )
                        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    path.close()
                    drawPath(path, color = TactixOutline.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
                }

                // Spokes
                for (i in 0 until sides) {
                    val angle = -PI / 2.0 + 2.0 * PI * i / sides
                    drawLine(
                        color = TactixOutline.copy(alpha = 0.5f),
                        start = center,
                        end = Offset(
                            center.x + (radius * cos(angle)).toFloat(),
                            center.y + (radius * sin(angle)).toFloat()
                        ),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun drawPlayerPolygon(values: List<Int>, color: Color) {
                    val path = Path()
                    values.forEachIndexed { idx, stat ->
                        val ratio = (stat / maxStat).coerceIn(0.1f, 1.0f)
                        val angle = -PI / 2.0 + 2.0 * PI * idx / sides
                        val pt = Offset(
                            center.x + (radius * ratio * cos(angle)).toFloat(),
                            center.y + (radius * ratio * sin(angle)).toFloat()
                        )
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    path.close()
                    drawPath(path, color = color.copy(alpha = 0.24f))
                    drawPath(path, color = color, style = Stroke(2.4.dp.toPx()))
                    values.forEachIndexed { idx, stat ->
                        val ratio = (stat / maxStat).coerceIn(0.1f, 1.0f)
                        val angle = -PI / 2.0 + 2.0 * PI * idx / sides
                        val pt = Offset(
                            center.x + (radius * ratio * cos(angle)).toFloat(),
                            center.y + (radius * ratio * sin(angle)).toFloat()
                        )
                        drawCircle(color, radius = 3.5.dp.toPx(), center = pt)
                    }
                }

                drawPlayerPolygon(rightVals, TactixSecondary)
                drawPlayerPolygon(leftVals, TactixPrimary)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendDot("${left.name} (${left.effectiveOvr})", TactixPrimary)
            LegendDot("${right.name} (${right.effectiveOvr})", TactixSecondary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEachIndexed { idx, lbl ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                    Text("${leftVals[idx]}", style = MaterialTheme.typography.labelSmall, color = TactixPrimary, fontWeight = FontWeight.Bold)
                    Text("${rightVals[idx]}", style = MaterialTheme.typography.labelSmall, color = TactixSecondary)
                }
            }
        }
    }
}

@Composable
fun TrendLineChart(
    values: List<Float>,
    labels: List<String>,
    accent: Color,
    unitSuffix: String = "",
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) return
    val minVal = (values.minOrNull() ?: 0f) * 0.9f
    val maxVal = ((values.maxOrNull() ?: 1f) * 1.08f).coerceAtLeast(minVal + 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val padX = 12.dp.toPx()
            val padY = 12.dp.toPx()
            val cw = size.width - padX * 2
            val ch = size.height - padY * 2

            // Grid lines
            listOf(0f, 0.5f, 1f).forEach { f ->
                drawLine(
                    color = TactixOutline.copy(alpha = 0.45f),
                    start = Offset(padX, padY + f * ch),
                    end = Offset(size.width - padX, padY + f * ch),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val pts = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) size.width / 2f else padX + cw * idx / (values.size - 1)
                val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                val y = padY + ch * (1f - norm)
                Offset(x, y)
            }

            if (pts.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(pts.first().x, size.height - padY)
                    pts.forEach { lineTo(it.x, it.y) }
                    lineTo(pts.last().x, size.height - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent))
                )

                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(linePath, color = accent, style = Stroke(2.5.dp.toPx()))
            }

            pts.forEach { pt ->
                drawCircle(Color(0xFF080E19), radius = 5.dp.toPx(), center = pt)
                drawCircle(accent, radius = 3.5.dp.toPx(), center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.zip(values).forEach { (lbl, v) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                    Text("${v.toInt()}$unitSuffix", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
        }
    }
}

@Composable
fun BalanceMatrixRow(
    label: String,
    score: Int,
    maxScore: Int = 135,
    accent: Color
) {
    val ratio = (score.toFloat() / maxScore).coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TactixTextSecondary,
            modifier = Modifier.width(68.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(TactixSurfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
fun ConfidenceIntervalRow(
    label: String,
    mean: Double,
    lower: Double,
    upper: Double,
    minScale: Double = 0.0,
    maxScale: Double = 100.0,
    unit: String = "%",
    accent: Color = TactixPrimary,
    note: String? = null
) {
    val span = (maxScale - minScale).coerceAtLeast(1.0)
    val fLow = ((lower - minScale) / span).toFloat().coerceIn(0f, 1f)
    val fHigh = ((upper - minScale) / span).toFloat().coerceIn(fLow, 1f)
    val fMean = ((mean - minScale) / span).toFloat().coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
            Text(
                text = String.format("%.1f%s (%.1f–%.1f)", mean, unit, lower, upper),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(TactixSurfaceVariant)
        ) {
            val h = size.height
            val w = size.width
            // 90% uncertainty interval band
            drawRoundRect(
                color = accent.copy(alpha = 0.30f),
                topLeft = Offset(w * fLow, h * 0.2f),
                size = Size((w * (fHigh - fLow)).coerceAtLeast(4.dp.toPx()), h * 0.6f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            // Posterior mean marker
            val cx = (w * fMean).coerceIn(5.dp.toPx(), w - 5.dp.toPx())
            drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(cx, h / 2f))
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(cx, h / 2f))
        }
        if (!note.isNullOrBlank()) {
            Text(note, style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
        }
    }
}

@Composable
fun EventHeatmapCanvas(
    events: List<MatchEventEntity>,
    accent: Color = TactixPrimary,
    modifier: Modifier = Modifier
) {
    val cols = 6
    val rows = 4
    val grid = Array(rows) { IntArray(cols) }
    events.forEach { ev ->
        val cx = (ev.pitchX * cols).toInt().coerceIn(0, cols - 1)
        val ry = (ev.pitchY * rows).toInt().coerceIn(0, rows - 1)
        grid[ry][cx] += 1
    }
    val maxCount = grid.maxOfOrNull { it.maxOrNull() ?: 0 }?.coerceAtLeast(1) ?: 1

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.55f)
            .clip(RoundedCornerShape(14.dp))
            .background(PitchBase)
            .border(1.dp, TactixOutline, RoundedCornerShape(14.dp))
            .testTag("event_heatmap_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val cw = (size.width - pad * 2) / cols
            val ch = (size.height - pad * 2) / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val count = grid[r][c]
                    if (count > 0) {
                        val intensity = (count.toFloat() / maxCount).coerceIn(0.18f, 0.90f)
                        drawRoundRect(
                            color = accent.copy(alpha = intensity * 0.65f),
                            topLeft = Offset(pad + c * cw + 2.dp.toPx(), pad + r * ch + 2.dp.toPx()),
                            size = Size(cw - 4.dp.toPx(), ch - 4.dp.toPx()),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            color = TactixOutline.copy(alpha = 0.22f),
                            topLeft = Offset(pad + c * cw + 2.dp.toPx(), pad + r * ch + 2.dp.toPx()),
                            size = Size(cw - 4.dp.toPx(), ch - 4.dp.toPx()),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(0.7.dp.toPx())
                        )
                    }
                }
            }
            // Pitch overlay lines
            drawRoundRect(
                color = PitchLine,
                topLeft = Offset(pad, pad),
                size = Size(size.width - pad * 2, size.height - pad * 2),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(1.2.dp.toPx())
            )
            drawLine(PitchLine, Offset(size.width / 2f, pad), Offset(size.width / 2f, size.height - pad), 1.2.dp.toPx())
        }
        StatusBadge(
            label = "${events.size} EVENTS · DICHTE",
            accent = accent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        )
    }
}

/**
 * Interactive node-link graph for the squad chemistry network computed by
 * DynamicPlayerIntelligence.computeChemistryNetwork. Tap a node to inspect links.
 */
@Composable
fun ChemistryNetworkCanvas(
    squadPlayers: List<PlayerCardEntity>,
    summary: ChemistryNetworkSummary,
    accent: Color = Color(0xFF22C55E),
    modifier: Modifier = Modifier
) {
    val ordered = remember(squadPlayers) { squadPlayers.sortedBy { it.squadSlotIndex } }
    var selectedPlayerId by remember(ordered) { mutableStateOf(ordered.firstOrNull()?.id) }
    val selectedPlayer = ordered.firstOrNull { it.id == selectedPlayerId }
    val connectedEdges = remember(summary, selectedPlayerId) {
        if (selectedPlayerId == null) emptyList()
        else summary.edges.filter { it.fromPlayerId == selectedPlayerId || it.toPlayerId == selectedPlayerId }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.38f)
                .clip(RoundedCornerShape(14.dp))
                .background(PitchBase)
                .border(1.dp, TactixOutline, RoundedCornerShape(14.dp))
                .testTag("chemistry_network_canvas")
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val positions = remember(ordered, widthPx, heightPx) {
                val cx = widthPx / 2f
                val cy = heightPx / 2f
                val rx = (widthPx * 0.37f).coerceAtLeast(1f)
                val ry = (heightPx * 0.34f).coerceAtLeast(1f)
                ordered.mapIndexed { idx, player ->
                    val angle = -PI / 2.0 + (2.0 * PI * idx / ordered.size.coerceAtLeast(1))
                    player.id to Offset(
                        x = cx + (rx * cos(angle)).toFloat(),
                        y = cy + (ry * sin(angle)).toFloat()
                    )
                }.toMap()
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(positions, ordered) {
                        detectTapGestures { tap ->
                            val hitRadius = 32.dp.toPx()
                            val hit = ordered.minByOrNull { p ->
                                val pt = positions[p.id] ?: Offset.Zero
                                hypot(tap.x - pt.x, tap.y - pt.y)
                            }
                            val hitPt = hit?.let { positions[it.id] }
                            if (hit != null && hitPt != null && hypot(tap.x - hitPt.x, tap.y - hitPt.y) <= hitRadius) {
                                selectedPlayerId = hit.id
                            }
                        }
                    }
            ) {
                // Subtle radar ring
                drawCircle(
                    color = TactixOutline.copy(alpha = 0.4f),
                    radius = size.minDimension * 0.35f,
                    style = Stroke(1.dp.toPx())
                )
                // Draw edges
                summary.edges.forEach { edge ->
                    val a = positions[edge.fromPlayerId] ?: return@forEach
                    val b = positions[edge.toPlayerId] ?: return@forEach
                    val isHighlighted = selectedPlayerId != null &&
                        (edge.fromPlayerId == selectedPlayerId || edge.toPlayerId == selectedPlayerId)
                    val edgeColor = if (isHighlighted) accent else TactixPrimary
                    val edgeAlpha = if (isHighlighted) (0.45f + 0.50f * edge.strength.toFloat()) else (0.14f + 0.22f * edge.strength.toFloat())
                    drawLine(
                        color = edgeColor.copy(alpha = edgeAlpha.coerceIn(0.1f, 0.95f)),
                        start = a,
                        end = b,
                        strokeWidth = if (isHighlighted) (1.8f + 2.2f * edge.strength.toFloat()).dp.toPx() else 1.2.dp.toPx()
                    )
                }
                // Draw player nodes
                ordered.forEach { p ->
                    val pt = positions[p.id] ?: return@forEach
                    val isSelected = p.id == selectedPlayerId
                    val isNeighbor = connectedEdges.any { it.fromPlayerId == p.id || it.toPlayerId == p.id }
                    val nodeRadius = if (isSelected) 13.dp.toPx() else if (isNeighbor) 10.dp.toPx() else 8.dp.toPx()
                    drawCircle(
                        color = if (isSelected) accent else if (isNeighbor) TactixPrimary else TactixSurfaceVariant,
                        radius = nodeRadius,
                        center = pt
                    )
                    drawCircle(
                        color = if (isSelected) Color(0xFFF8FAFC) else accent.copy(alpha = 0.85f),
                        radius = nodeRadius,
                        center = pt,
                        style = Stroke(if (isSelected) 2.2.dp.toPx() else 1.2.dp.toPx())
                    )
                }
            }

            // Compact position labels beside each node
            ordered.forEach { p ->
                val pt = positions[p.id] ?: return@forEach
                Text(
                    text = p.primaryPosition,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.id == selectedPlayerId) Color(0xFFF8FAFC) else Color(0xFFCBD5E1),
                    fontWeight = if (p.id == selectedPlayerId) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.offset {
                        IntOffset((pt.x - 10.dp.toPx()).roundToInt(), (pt.y + 13.dp.toPx()).roundToInt())
                    }
                )
            }

            StatusBadge(
                label = "${summary.edgeCount} KANTEN · Ø ${String.format("%.0f%%", summary.scorePct)}",
                accent = accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            )
        }

        if (selectedPlayer != null) {
            val avgLink = if (connectedEdges.isEmpty()) 0.0 else connectedEdges.map { it.strength }.average() * 100.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedPlayer.name} (${selectedPlayer.primaryPosition} · OVR ${selectedPlayer.effectiveOvr})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF8FAFC),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${connectedEdges.size} Links · Ø ${String.format("%.0f%%", avgLink)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}


