package vn.bdbp.scatt.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.bdbp.scatt.data.AppConfig
import vn.bdbp.scatt.data.DryFireRepository
import vn.bdbp.scatt.logic.ShotAnalyzer
import vn.bdbp.scatt.model.DryFireSession
import vn.bdbp.scatt.model.OtaCheckState
import vn.bdbp.scatt.model.ScattWeapon
import vn.bdbp.scatt.model.ShotRecord
import vn.bdbp.scatt.model.SimDistance
import vn.bdbp.scatt.model.TracePoint
import vn.bdbp.scatt.model.TriggerMode
import vn.bdbp.scatt.ota.OtaUpdater
import vn.bdbp.scatt.sensor.AimSample
import vn.bdbp.scatt.sensor.AimSensorEngine
import java.io.File
import kotlin.math.abs

data class ScattUiState(
    val soldierName: String = "Binh nhất Nguyễn Văn An",
    val weapon: ScattWeapon = ScattWeapon.AK_STV,
    val distance: SimDistance = SimDistance.M50,
    val triggerMode: TriggerMode = TriggerMode.AUTO_VIBRATION,
    val triggerSensitivity: Float = 0.55f,
    val plannedShots: Int = 3,
    val soundEnabled: Boolean = true,
    val delayedZeroEnabled: Boolean = false,
    val zeroCountdownSec: Int = 0,
    val autoCountdownSec: Int = 0,
    val hasSensor: Boolean = true,
    val isAimingActive: Boolean = false,
    val isFrozenPostShot: Boolean = false,
    val currentX: Float = ShotAnalyzer.BULLSEYE_X,
    val currentY: Float = ShotAnalyzer.BULLSEYE_Y,
    val currentRollDeg: Float = 0f,
    val isCantWarning: Boolean = false,
    val stabilityPercent: Int = 100,
    val liveTrace: List<TracePoint> = emptyList(),
    val waveformHistory: List<Float> = List(40) { 0f },
    val lastShot: ShotRecord? = null,
    val currentSeriesShots: List<ShotRecord> = emptyList(),
    val sessions: List<DryFireSession> = emptyList(),
    val isReplaying: Boolean = false,
    val replayProgress: Float = 1f,
    val reviewingShot: ShotRecord? = null,
    val showOtaDialog: Boolean = false,
    val otaUrlText: String = AppConfig.DEFAULT_OTA_VERSION_URL,
    val otaCheckState: OtaCheckState = OtaCheckState.Idle,
    val bannerMessage: String? = null
)

class DryFireViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ScattUiState())
    val uiState: StateFlow<ScattUiState> = _uiState.asStateFlow()

    private val traceBuffer = ArrayDeque<TracePoint>(180)
    private val waveBuffer = ArrayDeque<Float>(45)
    private var pendingFireJob: Job? = null
    private var zeroDelayJob: Job? = null
    private var autoCountdownJob: Job? = null
    private var replayJob: Job? = null

    private var lastCantBeepMs = 0L
    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    } catch (_: Exception) {
        null
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val sensorEngine = AimSensorEngine(
        context = application,
        onSample = { sample -> handleSensorSample(sample) },
        onTriggerImpulse = { fireMs -> triggerShotAt(fireMs) }
    )

    init {
        OtaUpdater.cleanupOldOtaFiles(application)
        val sessions = DryFireRepository.loadSessions(application)
        _uiState.update {
            it.copy(
                hasSensor = sensorEngine.hasGyroFusion,
                sessions = sessions,
                otaUrlText = DryFireRepository.getOtaUrl(application)
            )
        }
    }

    fun startSensorsIfActive() {
        sensorEngine.autoTriggerEnabled = _uiState.value.triggerMode == TriggerMode.AUTO_VIBRATION
        sensorEngine.triggerSensitivity = _uiState.value.triggerSensitivity
        sensorEngine.start()
        _uiState.update { it.copy(isAimingActive = true) }
        restartAutoCountdownIfNeeded()
    }

    fun stopSensors() {
        sensorEngine.stop()
        autoCountdownJob?.cancel()
        _uiState.update { it.copy(isAimingActive = false) }
    }

    private fun handleSensorSample(sample: AimSample) {
        val state = _uiState.value
        if (state.isFrozenPostShot || state.isReplaying) return

        val halfSpan = state.distance.halfSpanDeg
        val scale = 420f / halfSpan
        val x = (ShotAnalyzer.BULLSEYE_X + sample.yawDeg * scale).coerceIn(30f, AppConfig.CANVAS_SIZE - 30f)
        val y = (ShotAnalyzer.BULLSEYE_Y + sample.pitchDeg * scale).coerceIn(30f, AppConfig.CANVAS_SIZE - 30f)

        val pt = TracePoint(x = x, y = y, timestampMs = sample.timestampMs, rollDeg = sample.rollDeg)
        traceBuffer.addLast(pt)
        val cutoff = sample.timestampMs - 3400L
        while (traceBuffer.isNotEmpty() && traceBuffer.first().timestampMs < cutoff) {
            traceBuffer.removeFirst()
        }

        waveBuffer.addLast(sample.vibrationMag.coerceIn(0f, 10f))
        if (waveBuffer.size > 40) waveBuffer.removeFirst()

        val recent2s = traceBuffer.filter { it.timestampMs >= sample.timestampMs - 2000L }
        val stability = ShotAnalyzer.computeStabilityPercent(recent2s)
        val cantWarn = abs(sample.rollDeg) > 2.0f

        if (cantWarn && (sample.timestampMs - lastCantBeepMs) > 1200L) {
            lastCantBeepMs = sample.timestampMs
            vibrateShort(35L)
            if (state.soundEnabled) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
            }
        }

        _uiState.update {
            it.copy(
                currentX = x,
                currentY = y,
                currentRollDeg = sample.rollDeg,
                isCantWarning = cantWarn,
                stabilityPercent = stability,
                liveTrace = traceBuffer.toList(),
                waveformHistory = waveBuffer.toList()
            )
        }
    }

    fun calibrateZero() {
        zeroDelayJob?.cancel()
        if (_uiState.value.delayedZeroEnabled) {
            zeroDelayJob = viewModelScope.launch {
                for (sec in 3 downTo 1) {
                    _uiState.update { it.copy(zeroCountdownSec = sec) }
                    if (_uiState.value.soundEnabled) {
                        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
                    }
                    delay(1000L)
                }
                _uiState.update { it.copy(zeroCountdownSec = 0) }
                performZeroCalibration()
            }
        } else {
            performZeroCalibration()
        }
    }

    private fun performZeroCalibration() {
        traceBuffer.clear()
        sensorEngine.calibrateZero()
        _uiState.update {
            it.copy(
                isFrozenPostShot = false,
                isReplaying = false,
                lastShot = null,
                liveTrace = emptyList(),
                currentX = ShotAnalyzer.BULLSEYE_X,
                currentY = ShotAnalyzer.BULLSEYE_Y,
                bannerMessage = "Đã lấy tâm ngắm (0°, 0°)."
            )
        }
        restartAutoCountdownIfNeeded()
    }

    fun fireManualShot() {
        if (_uiState.value.isFrozenPostShot || pendingFireJob?.isActive == true) return
        triggerShotAt(System.currentTimeMillis())
    }

    private fun triggerShotAt(fireMs: Long) {
        if (_uiState.value.isFrozenPostShot || pendingFireJob?.isActive == true) return
        autoCountdownJob?.cancel()

        if (_uiState.value.soundEnabled) {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 120)
        }
        vibrateShort(60L)

        pendingFireJob = viewModelScope.launch {
            // Chờ thêm 280ms để ghi nhận trọn vẹn đoạn vệt Đỏ (0.0s -> +0.28s) sau khi bóp cò
            delay(280L)
            val snapshotTrace = traceBuffer.filter { it.timestampMs in (fireMs - 3000L)..(fireMs + 300L) }
            val state = _uiState.value
            val shot = ShotAnalyzer.analyzeShot(snapshotTrace, fireMs, state.weapon)
            val updatedSeries = state.currentSeriesShots + shot

            var savedSessions = state.sessions
            var finishBanner: String? = null
            val seriesDone = updatedSeries.size >= state.plannedShots

            if (seriesDone) {
                val total = updatedSeries.sumOf { it.score }
                val max = state.plannedShots * 10
                val avgStab = updatedSeries.map { it.stabilityPercent }.average().toInt()
                val grade = ShotAnalyzer.evaluateGrade(total, max, avgStab)
                val newSession = DryFireSession(
                    id = "df_${System.currentTimeMillis()}",
                    soldierName = state.soldierName.trim().ifBlank { "Chiến sĩ BĐBP" },
                    weapon = state.weapon,
                    distance = state.distance,
                    plannedShots = state.plannedShots,
                    shots = updatedSeries,
                    totalScore = total,
                    maxScore = max,
                    avgStabilityPercent = avgStab,
                    gradeLabel = grade,
                    timestampMillis = System.currentTimeMillis()
                )
                savedSessions = listOf(newSession) + state.sessions
                DryFireRepository.saveSessions(getApplication(), savedSessions)
                finishBanner = "Hoàn thành loạt ${state.plannedShots} viên: $total/$max điểm ($grade)"
            }

            _uiState.update {
                it.copy(
                    isFrozenPostShot = true,
                    lastShot = shot,
                    currentSeriesShots = updatedSeries,
                    sessions = savedSessions,
                    autoCountdownSec = 0,
                    bannerMessage = finishBanner
                )
            }
        }
    }

    fun nextShot() {
        replayJob?.cancel()
        val state = _uiState.value
        val resetSeries = if (state.currentSeriesShots.size >= state.plannedShots) emptyList() else state.currentSeriesShots
        traceBuffer.clear()
        sensorEngine.calibrateZero()
        _uiState.update {
            it.copy(
                isFrozenPostShot = false,
                isReplaying = false,
                replayProgress = 1f,
                lastShot = null,
                liveTrace = emptyList(),
                currentSeriesShots = resetSeries
            )
        }
        restartAutoCountdownIfNeeded()
    }

    fun startReplaySlowMo(shot: ShotRecord? = _uiState.value.lastShot) {
        if (shot == null || shot.trace.isEmpty()) return
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            _uiState.update { it.copy(isReplaying = true, replayProgress = 0f, reviewingShot = shot) }
            // Phát lại 3.3s ở tốc độ 0.25x (hoặc ~4.5 giây dễ quan sát)
            val steps = 90
            for (i in 1..steps) {
                _uiState.update { it.copy(replayProgress = i / steps.toFloat()) }
                delay(50L)
            }
            _uiState.update { it.copy(isReplaying = false, replayProgress = 1f) }
        }
    }

    private fun restartAutoCountdownIfNeeded() {
        autoCountdownJob?.cancel()
        val mode = _uiState.value.triggerMode
        val secTotal = when (mode) {
            TriggerMode.COUNTDOWN_5S -> 5
            TriggerMode.COUNTDOWN_8S -> 8
            else -> {
                _uiState.update { it.copy(autoCountdownSec = 0) }
                return
            }
        }
        autoCountdownJob = viewModelScope.launch {
            for (s in secTotal downTo 1) {
                if (_uiState.value.isFrozenPostShot) return@launch
                _uiState.update { it.copy(autoCountdownSec = s) }
                delay(1000L)
            }
            _uiState.update { it.copy(autoCountdownSec = 0) }
            if (!_uiState.value.isFrozenPostShot && _uiState.value.isAimingActive) {
                triggerShotAt(System.currentTimeMillis())
            }
        }
    }

    fun setSoldierName(name: String) {
        _uiState.update { it.copy(soldierName = name) }
    }

    fun setWeapon(w: ScattWeapon) {
        _uiState.update { it.copy(weapon = w) }
    }

    fun setDistance(d: SimDistance) {
        _uiState.update { it.copy(distance = d) }
    }

    fun setTriggerMode(m: TriggerMode) {
        sensorEngine.autoTriggerEnabled = m == TriggerMode.AUTO_VIBRATION
        _uiState.update { it.copy(triggerMode = m) }
        restartAutoCountdownIfNeeded()
    }

    fun setTriggerSensitivity(value: Float) {
        val v = value.coerceIn(0f, 1f)
        sensorEngine.triggerSensitivity = v
        _uiState.update { it.copy(triggerSensitivity = v) }
    }

    fun setPlannedShots(count: Int) {
        _uiState.update { it.copy(plannedShots = count, currentSeriesShots = emptyList()) }
    }

    fun toggleSound() {
        _uiState.update { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun toggleDelayedZero() {
        _uiState.update { it.copy(delayedZeroEnabled = !it.delayedZeroEnabled) }
    }

    fun openShotReviewFromHistory(shot: ShotRecord) {
        _uiState.update {
            it.copy(
                isFrozenPostShot = true,
                lastShot = shot,
                reviewingShot = shot
            )
        }
    }

    fun deleteSession(sessionId: String) {
        _uiState.update { state ->
            val updated = state.sessions.filterNot { it.id == sessionId }
            DryFireRepository.saveSessions(getApplication(), updated)
            state.copy(sessions = updated, bannerMessage = "Đã xóa buổi tập khỏi lịch sử.")
        }
    }

    private fun vibrateShort(ms: Long) {
        try {
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    fun setOtaDialogVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showOtaDialog = visible,
                otaCheckState = if (visible) OtaCheckState.Idle else it.otaCheckState
            )
        }
    }

    fun updateOtaUrl(url: String) {
        DryFireRepository.saveOtaUrl(getApplication(), url)
        _uiState.update { it.copy(otaUrlText = url) }
    }

    fun checkOtaUpdate() {
        val url = _uiState.value.otaUrlText.trim()
        _uiState.update { it.copy(otaCheckState = OtaCheckState.Checking) }
        viewModelScope.launch {
            OtaUpdater.checkForUpdate(url).onSuccess { rel ->
                _uiState.update {
                    it.copy(
                        otaCheckState = if (rel == null) {
                            OtaCheckState.UpToDate(AppConfig.VERSION_NAME)
                        } else {
                            OtaCheckState.UpdateAvailable(rel)
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(otaCheckState = OtaCheckState.Error(err.message ?: "Lỗi kiểm tra OTA")) }
            }
        }
    }

    fun downloadAndInstallOta(apkUrl: String) {
        val ctx = getApplication<Application>()
        _uiState.update { it.copy(otaCheckState = OtaCheckState.Downloading(0)) }
        viewModelScope.launch {
            OtaUpdater.downloadApk(ctx, apkUrl) { pct ->
                _uiState.update { it.copy(otaCheckState = OtaCheckState.Downloading(pct)) }
            }.onSuccess { file ->
                _uiState.update { it.copy(otaCheckState = OtaCheckState.ReadyToInstall(file.absolutePath)) }
                installReadyOtaApk(file.absolutePath)
            }.onFailure { err ->
                _uiState.update { it.copy(otaCheckState = OtaCheckState.Error(err.message ?: "Lỗi tải OTA")) }
            }
        }
    }

    fun installReadyOtaApk(apkPath: String) {
        val ctx = getApplication<Application>()
        if (!OtaUpdater.canRequestPackageInstalls(ctx)) {
            showBanner("Vui lòng bật quyền cài đặt từ nguồn này để cập nhật.")
            OtaUpdater.openInstallPermissionSettings(ctx)
            return
        }
        OtaUpdater.installApk(ctx, File(apkPath))
    }

    fun showBanner(msg: String) {
        _uiState.update { it.copy(bannerMessage = msg) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        sensorEngine.stop()
        toneGenerator?.release()
        toneGenerator = null
    }
}
