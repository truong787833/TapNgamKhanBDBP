package vn.bdbp.scatt

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import vn.bdbp.scatt.model.ScattWeapon
import vn.bdbp.scatt.model.SimDistance
import vn.bdbp.scatt.model.TriggerMode
import vn.bdbp.scatt.ui.canvas.Bia4ScattCanvas
import vn.bdbp.scatt.ui.canvas.CantSpiritLevel
import vn.bdbp.scatt.ui.canvas.StabilityProgressChart
import vn.bdbp.scatt.ui.canvas.VibrationWaveform
import vn.bdbp.scatt.ui.components.OtaDialog
import vn.bdbp.scatt.ui.components.SoldierNameDialog
import vn.bdbp.scatt.ui.theme.AimBgDark
import vn.bdbp.scatt.ui.theme.AlertRed
import vn.bdbp.scatt.ui.theme.CardBorderDark
import vn.bdbp.scatt.ui.theme.CardDark
import vn.bdbp.scatt.ui.theme.MilitaryGreenDark
import vn.bdbp.scatt.ui.theme.MilitaryGreenLight
import vn.bdbp.scatt.ui.theme.ScattTheme
import vn.bdbp.scatt.ui.theme.StarYellow
import vn.bdbp.scatt.ui.theme.TraceBlueGreen
import vn.bdbp.scatt.viewmodel.DryFireViewModel
import vn.bdbp.scatt.viewmodel.ScattUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val vm: DryFireViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            ScattTheme {
                ScattApp(vm)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            vm.fireManualShot()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScattApp(vm: DryFireViewModel) {
    val uiState by vm.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNameDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Manage SensorManager lifecycle cleanly
    DisposableEffect(lifecycleOwner, selectedTab) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && selectedTab == 0) {
                vm.startSensorsIfActive()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                vm.stopSensors()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (selectedTab == 0) vm.startSensorsIfActive() else vm.stopSensors()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.stopSensors()
        }
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearBanner()
    }

    Scaffold(
        containerColor = AimBgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MilitaryGreenDark,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.bdbp_logo),
                            contentDescription = "Logo BĐBP",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.dp, StarYellow, CircleShape)
                        )
                        Column {
                            Text(
                                text = "TRỢ LÝ NGẮM KHAN - BĐBP",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.soldierName} • ${uiState.weapon.label}",
                                fontSize = 11.sp,
                                color = StarYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { vm.toggleSound() }) {
                        Icon(
                            if (uiState.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Âm thanh",
                            tint = if (uiState.soundEnabled) StarYellow else Color.White.copy(alpha = 0.6f)
                        )
                    }
                    IconButton(onClick = { showNameDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Tên chiến sĩ")
                    }
                    IconButton(onClick = { vm.setOtaDialogVisible(true) }) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = "Cập nhật")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CardDark) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.GpsFixed, contentDescription = null) },
                    label = { Text("Tập ngắm trực tiếp") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Lịch sử & Tiến bộ") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AimBgDark)
        ) {
            if (selectedTab == 0) {
                LiveAimingScreen(uiState = uiState, vm = vm)
            } else {
                HistoryProgressScreen(
                    uiState = uiState,
                    vm = vm,
                    onReviewShot = { shot ->
                        vm.openShotReviewFromHistory(shot)
                        selectedTab = 0
                    }
                )
            }
        }
    }

    if (showNameDialog) {
        SoldierNameDialog(
            currentName = uiState.soldierName,
            onSave = {
                vm.setSoldierName(it)
                showNameDialog = false
            },
            onDismiss = { showNameDialog = false }
        )
    }

    if (uiState.showOtaDialog) {
        OtaDialog(
            otaState = uiState.otaCheckState,
            otaUrlText = uiState.otaUrlText,
            onOtaUrlChange = { vm.updateOtaUrl(it) },
            onCheckNow = { vm.checkOtaUpdate() },
            onDownloadAndInstall = { apkUrl -> vm.downloadAndInstallOta(apkUrl) },
            onInstallReadyApk = { path -> vm.installReadyOtaApk(path) },
            onDismiss = { vm.setOtaDialogVisible(false) }
        )
    }
}

@Composable
private fun LiveAimingScreen(
    uiState: ScattUiState,
    vm: DryFireViewModel
) {
    var showWeaponMenu by remember { mutableStateOf(false) }
    var showDistMenu by remember { mutableStateOf(false) }
    var showTriggerMenu by remember { mutableStateOf(false) }
    var showShotsMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!uiState.hasSensor) {
            Surface(
                color = AlertRed.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AlertRed, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "Thiết bị này không có cảm biến Gyroscope/Rotation Vector — bạn vẫn có thể xem lại vệt ngắm mẫu trong Tab Lịch sử.",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Compact Setup Row (4 pills)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.weight(1.1f)) {
                DarkSetupPill("Súng", uiState.weapon.label) { showWeaponMenu = true }
                DropdownMenu(expanded = showWeaponMenu, onDismissRequest = { showWeaponMenu = false }) {
                    ScattWeapon.entries.forEach { w ->
                        DropdownMenuItem(
                            text = { Text(w.label) },
                            onClick = { showWeaponMenu = false; vm.setWeapon(w) }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(0.75f)) {
                DarkSetupPill("Cự ly", uiState.distance.label) { showDistMenu = true }
                DropdownMenu(expanded = showDistMenu, onDismissRequest = { showDistMenu = false }) {
                    SimDistance.entries.forEach { d ->
                        DropdownMenuItem(
                            text = { Text(d.label) },
                            onClick = { showDistMenu = false; vm.setDistance(d) }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1.25f)) {
                DarkSetupPill("Bắt cò", uiState.triggerMode.label) { showTriggerMenu = true }
                DropdownMenu(expanded = showTriggerMenu, onDismissRequest = { showTriggerMenu = false }) {
                    TriggerMode.entries.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m.label) },
                            onClick = { showTriggerMenu = false; vm.setTriggerMode(m) }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(0.65f)) {
                DarkSetupPill("Loạt", "${uiState.plannedShots}v") { showShotsMenu = true }
                DropdownMenu(expanded = showShotsMenu, onDismissRequest = { showShotsMenu = false }) {
                    listOf(3, 5).forEach { c ->
                        DropdownMenuItem(
                            text = { Text("$c viên") },
                            onClick = { showShotsMenu = false; vm.setPlannedShots(c) }
                        )
                    }
                }
            }
        }

        // SPIRIT LEVEL (Cant Indicator)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (uiState.isCantWarning) AlertRed.copy(alpha = 0.18f) else CardDark
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (uiState.isCantWarning) AlertRed else CardBorderDark,
                    RoundedCornerShape(12.dp)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sideText = when {
                        abs(uiState.currentRollDeg) <= 2.0f -> "Mặt súng cân bằng"
                        uiState.currentRollDeg > 2.0f -> "CẢNH BÁO: NGHIÊNG PHẢI > 2°"
                        else -> "CẢNH BÁO: NGHIÊNG TRÁI > 2°"
                    }
                    Text(
                        text = sideText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isCantWarning) Color(0xFFFF8A80) else TraceBlueGreen
                    )
                    Text(
                        text = "${"%+.1f".format(uiState.currentRollDeg)}°",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (uiState.isCantWarning) Color(0xFFFF8A80) else StarYellow
                    )
                }
                CantSpiritLevel(rollDeg = uiState.currentRollDeg, isWarning = uiState.isCantWarning)
            }
        }

        // BIA 4 VIRTUAL CANVAS WITH 3-COLOR SCATT TRACE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, CardBorderDark, RoundedCornerShape(14.dp))
        ) {
            Bia4ScattCanvas(
                currentX = uiState.currentX,
                currentY = uiState.currentY,
                liveTrace = uiState.liveTrace,
                frozenShot = uiState.lastShot,
                isReplaying = uiState.isReplaying,
                replayProgress = uiState.replayProgress
            )

            // Series & Stability overlay badges
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = "Loạt: ${uiState.currentSeriesShots.size}/${uiState.plannedShots} • Ổn định: ${uiState.stabilityPercent}%",
                    color = if (uiState.stabilityPercent >= 85) TraceBlueGreen else StarYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Trace color legend
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
            ) {
                Text(
                    text = "● Xanh: Ngắm (-3s)   ● Vàng: 0.5s cuối   ● Đỏ: Bóp cò",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            if (uiState.zeroCountdownSec > 0 || uiState.autoCountdownSec > 0) {
                val cd = if (uiState.zeroCountdownSec > 0) "Lấy tâm sau ${uiState.zeroCountdownSec}s" else "Tự chốt phát sau ${uiState.autoCountdownSec}s"
                Surface(
                    color = StarYellow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = cd,
                        color = MilitaryGreenDark,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // ACTION CONTROLS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { vm.calibrateZero() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Lấy tâm", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Surface(
                color = if (uiState.delayedZeroEnabled) MilitaryGreenLight else CardDark,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(44.dp)
                    .border(1.dp, CardBorderDark, RoundedCornerShape(12.dp))
                    .clickable { vm.toggleDelayedZero() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = StarYellow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Trễ 3s", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            if (!uiState.isFrozenPostShot) {
                Button(
                    onClick = { vm.fireManualShot() },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f).height(44.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("BÓP CÒ", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            } else {
                Button(
                    onClick = { vm.nextShot() },
                    colors = ButtonDefaults.buttonColors(containerColor = MilitaryGreenLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f).height(44.dp)
                ) {
                    Text("Phát tiếp theo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // AUTO TRIGGER SENSITIVITY SLIDER & WAVEFORM
        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CardBorderDark, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Đồ thị rung tay súng (Gia tốc kế)", fontSize = 11.sp, color = Color(0xFFC2D1C4), fontWeight = FontWeight.SemiBold)
                    Text("Ổn định: ${uiState.stabilityPercent}%", fontSize = 11.sp, color = TraceBlueGreen, fontWeight = FontWeight.Bold)
                }
                VibrationWaveform(samples = uiState.waveformHistory)

                if (uiState.triggerMode == TriggerMode.AUTO_VIBRATION) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Nhạy bắt cò:", fontSize = 11.sp, color = StarYellow)
                        Slider(
                            value = uiState.triggerSensitivity,
                            onValueChange = { vm.setTriggerSensitivity(it) },
                            colors = SliderDefaults.colors(thumbColor = StarYellow, activeTrackColor = StarYellow),
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(uiState.triggerSensitivity * 100).toInt()}%", fontSize = 11.sp, color = Color.White)
                    }
                }
            }
        }

        // POST-SHOT ANALYSIS CARD
        uiState.lastShot?.let { shot ->
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StarYellow.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PHÂN TÍCH PHÁT BẮN", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = StarYellow)
                        OutlinedButton(
                            onClick = { vm.startReplaySlowMo(shot) },
                            enabled = !uiState.isReplaying,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (uiState.isReplaying) "Đang phát..." else "Phát lại 0.25x", fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiDarkBox("ĐIỂM MÔ PHỎNG", "${shot.score}/10", TraceBlueGreen, Modifier.weight(1f))
                        KpiDarkBox(
                            "ỔN ĐỊNH TRƯỚC NỔ",
                            "${shot.stabilityPercent}%",
                            if (shot.stabilityPercent >= 85) TraceBlueGreen else StarYellow,
                            Modifier.weight(1f)
                        )
                        KpiDarkBox(
                            "GIẬT CÒ 0.2s",
                            "${"%.1f".format(shot.triggerJerkCm)} cm",
                            if (shot.triggerJerkWorld >= 28f) Color(0xFFFF8A80) else TraceBlueGreen,
                            Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Nghiêng mặt súng lúc nổ: ${"%+.1f".format(shot.cantAtShotDeg)}°",
                        fontSize = 12.sp,
                        color = if (abs(shot.cantAtShotDeg) > 2f) Color(0xFFFF8A80) else Color(0xFFC2D1C4),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = shot.feedback,
                        fontSize = 12.5.sp,
                        color = Color.White,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryProgressScreen(
    uiState: ScattUiState,
    vm: DryFireViewModel,
    onReviewShot: (vn.bdbp.scatt.model.ShotRecord) -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderDark, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "BIỂU ĐỒ TIẾN BỘ ĐỘ ỔN ĐỊNH TAY SÚNG",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = StarYellow
                    )
                    Text(
                        text = "Đường chuẩn: 85% ổn định trở lên (${uiState.sessions.size} buổi tập)",
                        fontSize = 11.sp,
                        color = Color(0xFFC2D1C4)
                    )
                    StabilityProgressChart(sessionsNewestFirst = uiState.sessions)
                }
            }
        }

        items(uiState.sessions, key = { it.id }) { ses ->
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderDark, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ses.soldierName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                            Text(
                                "${ses.weapon.label} • ${ses.distance.label} • ${ses.totalScore}/${ses.maxScore}đ (${ses.gradeLabel}) • Ổn định TB ${ses.avgStabilityPercent}%",
                                fontSize = 11.5.sp,
                                color = if (ses.avgStabilityPercent >= 85) TraceBlueGreen else StarYellow
                            )
                            Text(sdf.format(Date(ses.timestampMillis)), fontSize = 10.sp, color = Color.Gray)
                        }
                        IconButton(onClick = { vm.deleteSession(ses.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = Color(0xFFFF8A80))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ses.shots.forEachIndexed { idx, sh ->
                            Surface(
                                color = Color(0xFF203025),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .border(1.dp, CardBorderDark, RoundedCornerShape(8.dp))
                                    .clickable { onReviewShot(sh) }
                            ) {
                                Text(
                                    text = "V${idx + 1}: ${sh.score}đ (${sh.stabilityPercent}%)",
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DarkSetupPill(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Surface(
        color = CardDark,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorderDark, RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 9.sp, color = StarYellow, fontWeight = FontWeight.Bold)
                Text(
                    text = value,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun KpiDarkBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xFF0F1712), RoundedCornerShape(10.dp))
            .border(1.dp, CardBorderDark, RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 9.sp, color = Color(0xFFC2D1C4), fontWeight = FontWeight.Bold, maxLines = 1)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
    }
}
