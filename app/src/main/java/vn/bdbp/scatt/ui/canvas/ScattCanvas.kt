package vn.bdbp.scatt.ui.canvas

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import vn.bdbp.scatt.data.AppConfig
import vn.bdbp.scatt.logic.ShotAnalyzer
import vn.bdbp.scatt.model.DryFireSession
import vn.bdbp.scatt.model.ShotRecord
import vn.bdbp.scatt.model.TracePoint
import vn.bdbp.scatt.ui.theme.AlertRed
import vn.bdbp.scatt.ui.theme.StarYellow
import vn.bdbp.scatt.ui.theme.TraceBlueGreen
import vn.bdbp.scatt.ui.theme.TraceRed
import vn.bdbp.scatt.ui.theme.TraceYellow
import kotlin.math.abs

@Composable
fun Bia4ScattCanvas(
    currentX: Float,
    currentY: Float,
    liveTrace: List<TracePoint>,
    frozenShot: ShotRecord?,
    isReplaying: Boolean,
    replayProgress: Float,
    modifier: Modifier = Modifier
) {
    val ringPaint = Paint().apply {
        color = android.graphics.Color.argb(180, 210, 230, 215)
        textSize = 24f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isAntiAlias = true
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val s = size.width / AppConfig.CANVAS_SIZE
        fun pt(wx: Float, wy: Float) = Offset(wx * s, wy * s)

        // Dark tactical background
        drawRect(Color(0xFF0A100D))

        // Bia số 4 silhouette
        val silColor = Color(0xFF15291E)
        drawRoundRect(
            color = silColor,
            topLeft = pt(410f, 110f),
            size = Size(180f * s, 195f * s),
            cornerRadius = CornerRadius(42f * s, 42f * s)
        )
        drawRoundRect(
            color = silColor,
            topLeft = pt(150f, 290f),
            size = Size(700f * s, 630f * s),
            cornerRadius = CornerRadius(75f * s, 75f * s)
        )

        val center = pt(ShotAnalyzer.BULLSEYE_X, ShotAnalyzer.BULLSEYE_Y)
        val rings = listOf(65f to "10", 125f to "9", 185f to "8", 245f to "7", 305f to "6")
        rings.forEachIndexed { idx, (r, lbl) ->
            drawCircle(
                color = Color(0xFF81C784).copy(alpha = 0.42f),
                radius = r * s,
                center = center,
                style = Stroke(width = 2f)
            )
            if (idx > 0) {
                val prevR = rings[idx - 1].first
                val mid = ((r + prevR) / 2f) * s
                drawContext.canvas.nativeCanvas.drawText(lbl, center.x, center.y - mid + 8f, ringPaint)
                drawContext.canvas.nativeCanvas.drawText(lbl, center.x, center.y + mid + 8f, ringPaint)
                drawContext.canvas.nativeCanvas.drawText(lbl, center.x - mid, center.y + 8f, ringPaint)
                drawContext.canvas.nativeCanvas.drawText(lbl, center.x + mid, center.y + 8f, ringPaint)
            }
        }
        drawCircle(color = StarYellow.copy(alpha = 0.8f), radius = 5f * s, center = center)
        drawContext.canvas.nativeCanvas.drawText("10", center.x, center.y - 26f * s, ringPaint)

        // Draw trace
        if (frozenShot != null && frozenShot.trace.isNotEmpty()) {
            val trace = frozenShot.trace
            val maxIdx = if (isReplaying) {
                (trace.size * replayProgress).toInt().coerceIn(1, trace.size)
            } else {
                trace.size
            }
            val sub = trace.take(maxIdx)
            val fireMs = frozenShot.fireTimestampMs

            for (i in 1 until sub.size) {
                val p1 = sub[i - 1]
                val p2 = sub[i]
                val dt = p2.timestampMs - fireMs
                val segColor = when {
                    dt < -500L -> TraceBlueGreen
                    dt <= 0L -> TraceYellow
                    else -> TraceRed
                }
                val segWidth = if (dt > 0L) 6.5f else if (dt >= -500L) 5f else 3.5f
                drawLine(
                    color = segColor,
                    start = pt(p1.x, p1.y),
                    end = pt(p2.x, p2.y),
                    strokeWidth = segWidth,
                    cap = StrokeCap.Round
                )
            }

            if (!isReplaying || sub.last().timestampMs >= fireMs) {
                val imp = pt(frozenShot.impactX, frozenShot.impactY)
                drawCircle(color = Color.White, radius = 14f * s, center = imp)
                drawCircle(color = TraceRed, radius = 10f * s, center = imp)
            } else {
                val cur = sub.last()
                val curP = pt(cur.x, cur.y)
                drawCircle(color = StarYellow, radius = 11f * s, center = curP, style = Stroke(3f))
            }
        } else {
            // Live trace (last 3 seconds)
            if (liveTrace.size >= 2) {
                val nowMs = liveTrace.last().timestampMs
                for (i in 1 until liveTrace.size) {
                    val p1 = liveTrace[i - 1]
                    val p2 = liveTrace[i]
                    val age = nowMs - p2.timestampMs
                    val col = if (age <= 500L) TraceYellow else TraceBlueGreen.copy(alpha = 0.7f)
                    drawLine(
                        color = col,
                        start = pt(p1.x, p1.y),
                        end = pt(p2.x, p2.y),
                        strokeWidth = if (age <= 500L) 4.5f else 3f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Live crosshair
            val cur = pt(currentX, currentY)
            val arm = 22f * s
            drawCircle(color = TraceBlueGreen, radius = 12f * s, center = cur, style = Stroke(width = 3f))
            drawLine(TraceBlueGreen, Offset(cur.x - arm, cur.y), Offset(cur.x + arm, cur.y), strokeWidth = 2.5f)
            drawLine(TraceBlueGreen, Offset(cur.x, cur.y - arm), Offset(cur.x, cur.y + arm), strokeWidth = 2.5f)
            drawCircle(color = StarYellow, radius = 4f * s, center = cur)
        }
    }
}

@Composable
fun CantSpiritLevel(
    rollDeg: Float,
    isWarning: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f

        // Track
        drawRoundRect(
            color = Color(0xFF16201B),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(14f, 14f)
        )

        // Safe zone (-2° to +2° out of -10°..+10° full scale)
        val safeHalfW = w * 0.2f
        drawRect(
            color = Color(0xFF10B981).copy(alpha = 0.28f),
            topLeft = Offset(w / 2f - safeHalfW, 2f),
            size = Size(safeHalfW * 2f, h - 4f)
        )

        // Center 0° tick & ±2° ticks
        drawLine(Color.White.copy(alpha = 0.6f), Offset(w / 2f, 2f), Offset(w / 2f, h - 2f), strokeWidth = 2f)
        drawLine(StarYellow.copy(alpha = 0.7f), Offset(w / 2f - safeHalfW, 4f), Offset(w / 2f - safeHalfW, h - 4f), strokeWidth = 2f)
        drawLine(StarYellow.copy(alpha = 0.7f), Offset(w / 2f + safeHalfW, 4f), Offset(w / 2f + safeHalfW, h - 4f), strokeWidth = 2f)

        // Bubble position
        val clamped = rollDeg.coerceIn(-10f, 10f)
        val bubbleX = w / 2f + (clamped / 10f) * (w / 2f - 16f)
        val bubbleColor = if (isWarning) AlertRed else Color(0xFF00E676)
        drawCircle(color = Color.White, radius = 10f, center = Offset(bubbleX, cy))
        drawCircle(color = bubbleColor, radius = 8f, center = Offset(bubbleX, cy))
    }
}

@Composable
fun VibrationWaveform(
    samples: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        drawRoundRect(
            color = Color(0xFF0A100D),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(12f, 12f)
        )
        if (samples.size < 2) return@Canvas

        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        samples.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = (v / 8f).coerceIn(0f, 1f)
            val y = size.height - 6f - norm * (size.height - 12f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = TraceBlueGreen,
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun StabilityProgressChart(
    sessionsNewestFirst: List<DryFireSession>,
    modifier: Modifier = Modifier
) {
    val chronological = sessionsNewestFirst.sortedBy { it.timestampMillis }.takeLast(12)
    val lblPaint = Paint().apply {
        color = android.graphics.Color.LTGRAY
        textSize = 23f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isAntiAlias = true
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        val leftPad = 48f
        val rightPad = 24f
        val topPad = 26f
        val bottomPad = 34f
        val w = (size.width - leftPad - rightPad).coerceAtLeast(10f)
        val h = (size.height - topPad - bottomPad).coerceAtLeast(10f)

        // 85% target line
        val y85 = topPad + h * (1f - 0.85f)
        drawLine(
            color = StarYellow.copy(alpha = 0.55f),
            start = Offset(leftPad, y85),
            end = Offset(leftPad + w, y85),
            strokeWidth = 2f
        )
        drawContext.canvas.nativeCanvas.drawText("85%", leftPad - 22f, y85 + 7f, lblPaint)

        if (chronological.isEmpty()) return@Canvas

        val pts = chronological.mapIndexed { idx, ses ->
            val x = if (chronological.size == 1) leftPad + w / 2f else leftPad + (idx.toFloat() / (chronological.size - 1)) * w
            val y = topPad + h * (1f - (ses.avgStabilityPercent.coerceIn(0, 100) / 100f))
            Offset(x, y) to ses
        }

        if (pts.size >= 2) {
            val p = Path().apply {
                moveTo(pts.first().first.x, pts.first().first.y)
                pts.drop(1).forEach { lineTo(it.first.x, it.first.y) }
            }
            drawPath(p, color = TraceBlueGreen, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
        }

        pts.forEachIndexed { idx, (pos, ses) ->
            val dotCol = if (ses.avgStabilityPercent >= 85) TraceBlueGreen else if (ses.avgStabilityPercent >= 65) StarYellow else AlertRed
            drawCircle(Color.White, radius = 10f, center = pos)
            drawCircle(dotCol, radius = 7.5f, center = pos)
            drawContext.canvas.nativeCanvas.drawText("${ses.avgStabilityPercent}%", pos.x, pos.y - 14f, lblPaint)
            drawContext.canvas.nativeCanvas.drawText("B${idx + 1}", pos.x, topPad + h + 24f, lblPaint)
        }
    }
}
