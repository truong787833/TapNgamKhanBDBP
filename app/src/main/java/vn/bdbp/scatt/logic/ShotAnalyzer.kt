package vn.bdbp.scatt.logic

import vn.bdbp.scatt.data.AppConfig
import vn.bdbp.scatt.model.ScattWeapon
import vn.bdbp.scatt.model.ShotRecord
import vn.bdbp.scatt.model.TracePoint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

object ShotAnalyzer {

    const val BULLSEYE_X = 500f
    const val BULLSEYE_Y = 560f

    fun scoreBia4(x: Float, y: Float): Int {
        val r = hypot(x - BULLSEYE_X, y - BULLSEYE_Y)
        return when {
            r <= 65f -> 10
            r <= 125f -> 9
            r <= 185f -> 8
            r <= 245f -> 7
            r <= 305f -> 6
            x in 150f..850f && y in 120f..920f -> 5
            else -> 0
        }
    }

    fun computeStabilityPercent(points: List<TracePoint>): Int {
        if (points.size < 4) return 100
        val meanX = points.map { it.x }.average().toFloat()
        val meanY = points.map { it.y }.average().toFloat()
        val rms = sqrt(points.map {
            val dx = it.x - meanX
            val dy = it.y - meanY
            dx * dx + dy * dy
        }.average()).toFloat()
        // rms = 0 -> 100%, rms >= 160 -> 0%
        return (100f - (rms / 1.6f)).toInt().coerceIn(0, 100)
    }

    fun analyzeShot(
        traceWindow: List<TracePoint>,
        fireTimestampMs: Long,
        weapon: ScattWeapon
    ): ShotRecord {
        val firePt = traceWindow.minByOrNull { abs(it.timestampMs - fireTimestampMs) }
            ?: TracePoint(BULLSEYE_X, BULLSEYE_Y, fireTimestampMs, 0f)

        val preWindow = traceWindow.filter { it.timestampMs in (fireTimestampMs - 2000L)..fireTimestampMs }
        val stability = computeStabilityPercent(preWindow)

        // 0.2s cuối trước khi bóp cò + 0.1s lúc nổ -> đo độ lệch giật cò
        val jerkStartPt = traceWindow.firstOrNull { it.timestampMs >= fireTimestampMs - 200L } ?: firePt
        val jerkEndPt = traceWindow.lastOrNull { it.timestampMs <= fireTimestampMs + 120L } ?: firePt
        val jerkDx = jerkEndPt.x - jerkStartPt.x
        val jerkDy = jerkEndPt.y - jerkStartPt.y
        val jerkWorld = hypot(jerkDx, jerkDy)
        val jerkCm = jerkWorld * (50f / AppConfig.CANVAS_SIZE)

        val score = scoreBia4(firePt.x, firePt.y)
        val cant = firePt.rollDeg
        val feedback = buildFeedback(stability, jerkDx, jerkDy, jerkWorld, cant, weapon)

        return ShotRecord(
            id = "sh_${fireTimestampMs}",
            score = score,
            impactX = firePt.x,
            impactY = firePt.y,
            stabilityPercent = stability,
            triggerJerkWorld = jerkWorld,
            triggerJerkCm = jerkCm,
            cantAtShotDeg = cant,
            feedback = feedback,
            trace = traceWindow,
            fireTimestampMs = fireTimestampMs
        )
    }

    private fun buildFeedback(
        stability: Int,
        jerkDx: Float,
        jerkDy: Float,
        jerkWorld: Float,
        cantDeg: Float,
        weapon: ScattWeapon
    ): String {
        val parts = mutableListOf<String>()
        val isHandgun = weapon == ScattWeapon.K54

        if (stability >= 85) {
            parts.add("Giữ súng ổn định tốt ($stability%)")
        } else if (stability >= 65) {
            parts.add("Độ ổn định trung bình ($stability%) — cần hít thở sâu và giữ chắc tay súng hơn")
        } else {
            parts.add(
                if (isHandgun) "Tay súng còn rung ($stability%) — kiểm tra lực nắm 3 ngón dưới và khóa cổ tay K54"
                else "Tay súng còn rung ($stability%) — kiểm tra lại điểm tỳ báng súng vào vai và tư thế nằm/quỳ"
            )
        }

        if (jerkWorld >= 28f) {
            val dirText = clockDirectionText(jerkDx, jerkDy)
            parts.add("Bị giật cò lệch hướng $dirText ở 0.2s cuối → Cần tập bóp cò đều, kéo thẳng dọc trục nòng")
        } else {
            parts.add("Bóp cò êm, không bị giật")
        }

        if (abs(cantDeg) > 2.0f) {
            val side = if (cantDeg > 0) "phải" else "trái"
            parts.add("Mặt súng bị nghiêng $side ${"%.1f".format(abs(cantDeg))}° (> 2°) tại thời điểm bóp cò")
        }

        return parts.joinToString(". ") + "."
    }

    private fun clockDirectionText(dx: Float, dy: Float): String {
        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        return when {
            deg in 112.5..157.5 -> "7–8 giờ (thấp trái)"
            deg in 67.5..112.5 -> "6 giờ (xuống dưới)"
            deg in 22.5..67.5 -> "4–5 giờ (thấp phải)"
            deg in -22.5..22.5 -> "3 giờ (sang phải)"
            deg in -67.5..-22.5 -> "1–2 giờ (cao phải)"
            deg in -112.5..-67.5 -> "12 giờ (lên trên)"
            deg in -157.5..-112.5 -> "10–11 giờ (cao trái)"
            else -> "9 giờ (sang trái)"
        }
    }

    fun evaluateGrade(totalScore: Int, maxScore: Int, avgStability: Int): String {
        val ratio = totalScore.toFloat() / maxScore.coerceAtLeast(1)
        return when {
            ratio >= 0.83f && avgStability >= 80 -> "GIỎI"
            ratio >= 0.66f -> "KHÁ"
            ratio >= 0.50f -> "ĐẠT"
            else -> "CẦN RÈN THÊM"
        }
    }
}
