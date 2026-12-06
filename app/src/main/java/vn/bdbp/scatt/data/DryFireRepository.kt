package vn.bdbp.scatt.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import vn.bdbp.scatt.logic.ShotAnalyzer
import vn.bdbp.scatt.model.DryFireSession
import vn.bdbp.scatt.model.ScattWeapon
import vn.bdbp.scatt.model.ShotRecord
import vn.bdbp.scatt.model.SimDistance
import vn.bdbp.scatt.model.TracePoint
import kotlin.math.cos
import kotlin.math.sin

object DryFireRepository {

    private const val FILE_NAME = "dryfire_history.json"
    private const val PREFS_NAME = "scatt_prefs"
    private const val KEY_OTA_URL = "ota_version_url"

    fun getOtaUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_OTA_URL, AppConfig.DEFAULT_OTA_VERSION_URL)
            ?: AppConfig.DEFAULT_OTA_VERSION_URL
    }

    fun saveOtaUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_OTA_URL, url.trim()).apply()
    }

    fun loadSessions(context: Context): List<DryFireSession> {
        val file = context.filesDir.resolve(FILE_NAME)
        if (!file.exists()) {
            val seed = createSeedSessions()
            saveSessions(context, seed)
            return seed
        }
        return try {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val list = mutableListOf<DryFireSession>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val shots = mutableListOf<ShotRecord>()
                val sArr = o.optJSONArray("shots") ?: JSONArray()
                for (j in 0 until sArr.length()) {
                    val so = sArr.getJSONObject(j)
                    val trace = mutableListOf<TracePoint>()
                    val tArr = so.optJSONArray("trace") ?: JSONArray()
                    for (k in 0 until tArr.length()) {
                        val to = tArr.getJSONObject(k)
                        trace.add(
                            TracePoint(
                                x = to.optDouble("x", 500.0).toFloat(),
                                y = to.optDouble("y", 560.0).toFloat(),
                                timestampMs = to.optLong("t", 0L),
                                rollDeg = to.optDouble("r", 0.0).toFloat()
                            )
                        )
                    }
                    shots.add(
                        ShotRecord(
                            id = so.optString("id"),
                            score = so.optInt("score", 0),
                            impactX = so.optDouble("impactX", 500.0).toFloat(),
                            impactY = so.optDouble("impactY", 560.0).toFloat(),
                            stabilityPercent = so.optInt("stabilityPercent", 0),
                            triggerJerkWorld = so.optDouble("triggerJerkWorld", 0.0).toFloat(),
                            triggerJerkCm = so.optDouble("triggerJerkCm", 0.0).toFloat(),
                            cantAtShotDeg = so.optDouble("cantAtShotDeg", 0.0).toFloat(),
                            feedback = so.optString("feedback"),
                            trace = trace,
                            fireTimestampMs = so.optLong("fireTimestampMs", 0L)
                        )
                    )
                }
                list.add(
                    DryFireSession(
                        id = o.optString("id"),
                        soldierName = o.optString("soldierName"),
                        weapon = runCatching { ScattWeapon.valueOf(o.optString("weapon")) }.getOrDefault(ScattWeapon.AK_STV),
                        distance = runCatching { SimDistance.valueOf(o.optString("distance")) }.getOrDefault(SimDistance.M50),
                        plannedShots = o.optInt("plannedShots", 3),
                        shots = shots,
                        totalScore = o.optInt("totalScore", 0),
                        maxScore = o.optInt("maxScore", 30),
                        avgStabilityPercent = o.optInt("avgStabilityPercent", 0),
                        gradeLabel = o.optString("gradeLabel", "ĐẠT"),
                        timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis())
                    )
                )
            }
            list.sortedByDescending { it.timestampMillis }
        } catch (_: Exception) {
            createSeedSessions()
        }
    }

    fun saveSessions(context: Context, sessions: List<DryFireSession>) {
        val arr = JSONArray()
        sessions.forEach { ses ->
            arr.put(JSONObject().apply {
                put("id", ses.id)
                put("soldierName", ses.soldierName)
                put("weapon", ses.weapon.name)
                put("distance", ses.distance.name)
                put("plannedShots", ses.plannedShots)
                put("totalScore", ses.totalScore)
                put("maxScore", ses.maxScore)
                put("avgStabilityPercent", ses.avgStabilityPercent)
                put("gradeLabel", ses.gradeLabel)
                put("timestampMillis", ses.timestampMillis)
                put("shots", JSONArray().apply {
                    ses.shots.forEach { sh ->
                        put(JSONObject().apply {
                            put("id", sh.id)
                            put("score", sh.score)
                            put("impactX", sh.impactX.toDouble())
                            put("impactY", sh.impactY.toDouble())
                            put("stabilityPercent", sh.stabilityPercent)
                            put("triggerJerkWorld", sh.triggerJerkWorld.toDouble())
                            put("triggerJerkCm", sh.triggerJerkCm.toDouble())
                            put("cantAtShotDeg", sh.cantAtShotDeg.toDouble())
                            put("feedback", sh.feedback)
                            put("fireTimestampMs", sh.fireTimestampMs)
                            put("trace", JSONArray().apply {
                                sh.trace.forEach { tp ->
                                    put(JSONObject().apply {
                                        put("x", tp.x.toDouble())
                                        put("y", tp.y.toDouble())
                                        put("t", tp.timestampMs)
                                        put("r", tp.rollDeg.toDouble())
                                    })
                                }
                            })
                        })
                    }
                })
            })
        }
        context.filesDir.resolve(FILE_NAME).writeText(arr.toString(2), Charsets.UTF_8)
    }

    private fun createSeedSessions(): List<DryFireSession> {
        val now = System.currentTimeMillis()
        val day = 86_400_000L

        fun buildTrace(baseT: Long, amp: Float, jerkDx: Float, jerkDy: Float, roll: Float): List<TracePoint> {
            val pts = mutableListOf<TracePoint>()
            for (ms in -3000..300 step 40) {
                val t = ms / 1000f
                val swayX = sin(t * 2.5f) * amp + cos(t * 1.3f) * (amp * 0.4f)
                val swayY = cos(t * 2.1f) * amp
                val jerkFactor = if (ms >= -160) ((ms + 160) / 460f).coerceIn(0f, 1f) else 0f
                pts.add(
                    TracePoint(
                        x = ShotAnalyzer.BULLSEYE_X + swayX + jerkDx * jerkFactor,
                        y = ShotAnalyzer.BULLSEYE_Y + swayY + jerkDy * jerkFactor,
                        timestampMs = baseT + ms,
                        rollDeg = roll
                    )
                )
            }
            return pts
        }

        // Buổi 1: Mới tập — tay còn rung + giật cò thấp trái
        val t1 = now - 5 * day
        val s1Shots = listOf(
            ShotAnalyzer.analyzeShot(buildTrace(t1, 72f, -55f, 65f, -2.6f), t1, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t1 + 6000, 65f, -45f, 55f, -1.8f), t1 + 6000, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t1 + 12000, 60f, -40f, 45f, -2.2f), t1 + 12000, ScattWeapon.AK_STV)
        )

        // Buổi 2: Tiến bộ khá — giữ súng tốt hơn, hết nghiêng
        val t2 = now - 2 * day
        val s2Shots = listOf(
            ShotAnalyzer.analyzeShot(buildTrace(t2, 34f, -18f, 20f, 0.9f), t2, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t2 + 6000, 28f, -12f, 15f, 0.5f), t2 + 6000, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t2 + 12000, 30f, -10f, 12f, -0.7f), t2 + 12000, ScattWeapon.AK_STV)
        )

        // Buổi 3: Thành thạo — ổn định > 90%
        val t3 = now - 1 * day
        val s3Shots = listOf(
            ShotAnalyzer.analyzeShot(buildTrace(t3, 14f, -4f, 5f, 0.4f), t3, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t3 + 6000, 12f, 3f, 4f, -0.3f), t3 + 6000, ScattWeapon.AK_STV),
            ShotAnalyzer.analyzeShot(buildTrace(t3 + 12000, 11f, -2f, 3f, 0.2f), t3 + 12000, ScattWeapon.AK_STV)
        )

        fun toSession(id: String, name: String, shots: List<ShotRecord>, ts: Long): DryFireSession {
            val tot = shots.sumOf { it.score }
            val max = shots.size * 10
            val avgStab = shots.map { it.stabilityPercent }.average().toInt()
            return DryFireSession(
                id = id,
                soldierName = name,
                weapon = ScattWeapon.AK_STV,
                distance = SimDistance.M50,
                plannedShots = shots.size,
                shots = shots,
                totalScore = tot,
                maxScore = max,
                avgStabilityPercent = avgStab,
                gradeLabel = ShotAnalyzer.evaluateGrade(tot, max, avgStab),
                timestampMillis = ts
            )
        }

        return listOf(
            toSession("df_3", "Binh nhất Nguyễn Văn An", s3Shots, t3),
            toSession("df_2", "Binh nhất Nguyễn Văn An", s2Shots, t2),
            toSession("df_1", "Binh nhất Nguyễn Văn An", s1Shots, t1)
        )
    }
}
