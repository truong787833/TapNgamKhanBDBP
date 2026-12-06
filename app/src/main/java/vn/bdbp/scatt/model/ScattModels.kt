package vn.bdbp.scatt.model

enum class SimDistance(val label: String, val halfSpanDeg: Float) {
    M25("25m", 2.2f),
    M50("50m", 1.35f),
    M100("100m", 0.75f)
}

enum class TriggerMode(val label: String) {
    AUTO_VIBRATION("Tự động (Rung cò)"),
    VOLUME_KEY("Phím Âm lượng"),
    COUNTDOWN_5S("Đếm ngược 5s"),
    COUNTDOWN_8S("Đếm ngược 8s")
}

enum class ScattWeapon(val label: String) {
    AK_STV("AK-47 / STV-215"),
    K54("Súng ngắn K54")
}

data class TracePoint(
    val x: Float,
    val y: Float,
    val timestampMs: Long,
    val rollDeg: Float
)

data class ShotRecord(
    val id: String,
    val score: Int,
    val impactX: Float,
    val impactY: Float,
    val stabilityPercent: Int,
    val triggerJerkWorld: Float,
    val triggerJerkCm: Float,
    val cantAtShotDeg: Float,
    val feedback: String,
    val trace: List<TracePoint>,
    val fireTimestampMs: Long
)

data class DryFireSession(
    val id: String,
    val soldierName: String,
    val weapon: ScattWeapon,
    val distance: SimDistance,
    val plannedShots: Int,
    val shots: List<ShotRecord>,
    val totalScore: Int,
    val maxScore: Int,
    val avgStabilityPercent: Int,
    val gradeLabel: String,
    val timestampMillis: Long
)

data class OtaReleaseInfo(
    val version: String,
    val buildNumber: Int,
    val apkUrl: String,
    val releaseNotes: String
)

sealed class OtaCheckState {
    data object Idle : OtaCheckState()
    data object Checking : OtaCheckState()
    data class UpToDate(val currentVersion: String) : OtaCheckState()
    data class UpdateAvailable(val release: OtaReleaseInfo) : OtaCheckState()
    data class Downloading(val progressPercent: Int) : OtaCheckState()
    data class ReadyToInstall(val apkPath: String) : OtaCheckState()
    data class Error(val message: String) : OtaCheckState()
}
