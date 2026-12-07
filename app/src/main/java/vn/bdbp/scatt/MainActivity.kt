package vn.bdbp.scatt

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import vn.bdbp.scatt.ui.theme.ObsidianPalette
import vn.bdbp.scatt.ui.theme.ScattTheme
import vn.bdbp.scatt.ui.theme.StaggeredEntrance
import vn.bdbp.scatt.ui.theme.TraceBlueGreen
import vn.bdbp.scatt.ui.theme.TraceYellow
import vn.bdbp.scatt.ui.theme.tactileClickable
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianPalette.BgCanvas)
    ) {
        // Ambient Radial Glow ở góc trên màn hình tạo chiều sâu Obsidian Emerald Glass
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ObsidianPalette.AccentGlow, Color.Transparent),
                        center = Offset(180f, 80f),
                        radius = 750f
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Header kính mờ tối đồng bộ nền
            ObsidianTopHeader(
                soldierName = uiState.soldierName,
                weaponLabel = uiState.weapon.label,
                soundEnabled = uiState.soundEnabled,
                onToggleSound = { vm.toggleSound() },
                onEditName = { showNameDialog = true },
                onOpenOta = { vm.setOtaDialogVisible(true) }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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

                // Snackbar phía trên thanh điều hướng
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
                )
            }

            // Vùng đáy tách biệt hoàn toàn khỏi vùng cuộn để không bao giờ bị lọt chữ phía sau/dưới
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianPalette.BgCanvas)
            ) {
                HorizontalDivider(thickness = 1.dp, color = ObsidianPalette.BorderSubtle)
                FloatingGlassNavbar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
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
private fun ObsidianTopHeader(
    soldierName: String,
    weaponLabel: String,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onEditName: () -> Unit,
    onOpenOta: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianPalette.BgGlass)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.bdbp_logo),
                contentDescription = "Logo BĐBP",
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, ObsidianPalette.AccentGold, CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TRỢ LÝ NGẮM KHAN - BĐBP",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = ObsidianPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$soldierName • $weaponLabel",
                    fontSize = 11.sp,
                    color = ObsidianPalette.AccentGold,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleSound, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = "Âm thanh",
                    tint = if (soundEnabled) ObsidianPalette.AccentPrimary else ObsidianPalette.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onEditName, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Tên chiến sĩ",
                    tint = ObsidianPalette.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onOpenOta, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = "Cập nhật",
                    tint = ObsidianPalette.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = ObsidianPalette.BorderSubtle)
    }
}

@Composable
private fun FloatingGlassNavbar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        "Tập ngắm" to Icons.Default.GpsFixed,
        "Lịch sử & Tiến bộ" to Icons.Default.History
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
        color = ObsidianPalette.BgSurface1,
        border = BorderStroke(1.dp, ObsidianPalette.BorderHighlight),
        shadowElevation = 0.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedTab,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioLowBouncy
                ),
                label = "navSlide"
            )

            // Sliding Active Indicator
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(ObsidianPalette.RadiusPill))
                    .background(ObsidianPalette.AccentGlow)
                    .border(1.dp, ObsidianPalette.BorderActive, RoundedCornerShape(ObsidianPalette.RadiusPill))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    NavPillItem(
                        label = label,
                        icon = icon,
                        selected = selectedTab == idx,
                        onClick = { onSelectTab(idx) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun NavPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) ObsidianPalette.AccentPrimary else ObsidianPalette.TextSecondary,
        label = "navColor"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(ObsidianPalette.RadiusPill))
            .tactileClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!uiState.hasSensor) {
            Surface(
                color = ObsidianPalette.DangerRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                border = BorderStroke(1.dp, ObsidianPalette.DangerRed.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Thiết bị này không có cảm biến Gyroscope/Rotation Vector — bạn vẫn có thể xem lại vệt ngắm mẫu trong Tab Lịch sử.",
                    color = ObsidianPalette.TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Compact Setup Row (4 obsidian pills)
        StaggeredEntrance(index = 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1.1f)) {
                    DarkSetupPill("Súng", uiState.weapon.label, isActive = showWeaponMenu) {
                        showWeaponMenu = true
                    }
                    DropdownMenu(
                        expanded = showWeaponMenu,
                        onDismissRequest = { showWeaponMenu = false },
                        containerColor = ObsidianPalette.BgSurface2
                    ) {
                        ScattWeapon.entries.forEach { w ->
                            DropdownMenuItem(
                                text = { Text(w.label, color = ObsidianPalette.TextPrimary) },
                                onClick = { showWeaponMenu = false; vm.setWeapon(w) }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(0.75f)) {
                    DarkSetupPill("Cự ly", uiState.distance.label, isActive = showDistMenu) {
                        showDistMenu = true
                    }
                    DropdownMenu(
                        expanded = showDistMenu,
                        onDismissRequest = { showDistMenu = false },
                        containerColor = ObsidianPalette.BgSurface2
                    ) {
                        SimDistance.entries.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d.label, color = ObsidianPalette.TextPrimary) },
                                onClick = { showDistMenu = false; vm.setDistance(d) }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1.25f)) {
                    DarkSetupPill("Bắt cò", uiState.triggerMode.label, isActive = showTriggerMenu) {
                        showTriggerMenu = true
                    }
                    DropdownMenu(
                        expanded = showTriggerMenu,
                        onDismissRequest = { showTriggerMenu = false },
                        containerColor = ObsidianPalette.BgSurface2
                    ) {
                        TriggerMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.label, color = ObsidianPalette.TextPrimary) },
                                onClick = { showTriggerMenu = false; vm.setTriggerMode(m) }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(0.65f)) {
                    DarkSetupPill("Loạt", "${uiState.plannedShots}v", isActive = showShotsMenu) {
                        showShotsMenu = true
                    }
                    DropdownMenu(
                        expanded = showShotsMenu,
                        onDismissRequest = { showShotsMenu = false },
                        containerColor = ObsidianPalette.BgSurface2
                    ) {
                        listOf(3, 5).forEach { c ->
                            DropdownMenuItem(
                                text = { Text("$c viên", color = ObsidianPalette.TextPrimary) },
                                onClick = { showShotsMenu = false; vm.setPlannedShots(c) }
                            )
                        }
                    }
                }
            }
        }

        // SPIRIT LEVEL (Cant Indicator)
        StaggeredEntrance(index = 1) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uiState.isCantWarning) {
                        ObsidianPalette.DangerRed.copy(alpha = 0.14f)
                    } else {
                        ObsidianPalette.BgSurface1
                    }
                ),
                shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                border = BorderStroke(
                    1.dp,
                    if (uiState.isCantWarning) ObsidianPalette.DangerRed.copy(alpha = 0.6f) else ObsidianPalette.BorderSubtle
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.isCantWarning) Color(0xFFFF8A80) else ObsidianPalette.AccentPrimary
                        )
                        Surface(
                            color = ObsidianPalette.BgSurface2,
                            shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                            border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle)
                        ) {
                            Text(
                                text = "${"%+.1f".format(uiState.currentRollDeg)}°",
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (uiState.isCantWarning) Color(0xFFFF8A80) else ObsidianPalette.AccentGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                    CantSpiritLevel(rollDeg = uiState.currentRollDeg, isWarning = uiState.isCantWarning)
                }
            }
        }

        // BIA 4 VIRTUAL CANVAS WITH 3-COLOR SCATT TRACE
        StaggeredEntrance(index = 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ObsidianPalette.RadiusCard))
                    .border(1.dp, ObsidianPalette.BorderHighlight, RoundedCornerShape(ObsidianPalette.RadiusCard))
            ) {
                Bia4ScattCanvas(
                    currentX = uiState.currentX,
                    currentY = uiState.currentY,
                    liveTrace = uiState.liveTrace,
                    frozenShot = uiState.lastShot,
                    isReplaying = uiState.isReplaying,
                    replayProgress = uiState.replayProgress
                )

                // Series & Stability overlay pill
                Surface(
                    color = ObsidianPalette.BgGlass,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderHighlight),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Loạt: ${uiState.currentSeriesShots.size}/${uiState.plannedShots} • Ổn định: ${uiState.stabilityPercent}%",
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = if (uiState.stabilityPercent >= 85) TraceBlueGreen else TraceYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Trace color legend pill
                Surface(
                    color = ObsidianPalette.BgGlass,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "● Xanh: Ngắm (-3s)   ● Vàng: 0.5s cuối   ● Đỏ: Bóp cò",
                        color = ObsidianPalette.TextPrimary,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                if (uiState.zeroCountdownSec > 0 || uiState.autoCountdownSec > 0) {
                    val cd = if (uiState.zeroCountdownSec > 0) {
                        "Lấy tâm sau ${uiState.zeroCountdownSec}s"
                    } else {
                        "Tự chốt phát sau ${uiState.autoCountdownSec}s"
                    }
                    Surface(
                        color = ObsidianPalette.AccentGold,
                        shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                        border = BorderStroke(1.dp, ObsidianPalette.BorderHighlight),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = cd,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = ObsidianPalette.BgCanvas,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // ACTION CONTROLS
        StaggeredEntrance(index = 3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianPalette.BgSurface2,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderHighlight),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .tactileClickable { vm.calibrateZero() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            tint = ObsidianPalette.AccentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Lấy tâm",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianPalette.TextPrimary
                        )
                    }
                }

                Surface(
                    color = if (uiState.delayedZeroEnabled) ObsidianPalette.AccentGlow else ObsidianPalette.BgSurface2,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.delayedZeroEnabled) ObsidianPalette.BorderActive else ObsidianPalette.BorderSubtle
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .tactileClickable { vm.toggleDelayedZero() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = null,
                            tint = if (uiState.delayedZeroEnabled) ObsidianPalette.AccentPrimary else ObsidianPalette.AccentGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Trễ 3s",
                            fontSize = 11.5.sp,
                            color = ObsidianPalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!uiState.isFrozenPostShot) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(ObsidianPalette.RadiusControl))
                            .background(ObsidianPalette.DangerGradient)
                            .border(1.dp, ObsidianPalette.BorderHighlight, RoundedCornerShape(ObsidianPalette.RadiusControl))
                            .tactileClickable { vm.fireManualShot() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "BÓP CÒ",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(ObsidianPalette.RadiusControl))
                            .background(ObsidianPalette.AccentGradient)
                            .border(1.dp, ObsidianPalette.BorderHighlight, RoundedCornerShape(ObsidianPalette.RadiusControl))
                            .tactileClickable { vm.nextShot() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Phát tiếp theo",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianPalette.BgCanvas
                        )
                    }
                }
            }
        }

        // AUTO TRIGGER SENSITIVITY SLIDER & WAVEFORM
        StaggeredEntrance(index = 4) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianPalette.BgSurface1),
                shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Đồ thị rung tay súng (Gia tốc kế)",
                            fontSize = 11.5.sp,
                            color = ObsidianPalette.TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Ổn định: ${uiState.stabilityPercent}%",
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 12.sp,
                            color = ObsidianPalette.AccentPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VibrationWaveform(samples = uiState.waveformHistory)

                    if (uiState.triggerMode == TriggerMode.AUTO_VIBRATION) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Nhạy bắt cò:", fontSize = 11.5.sp, color = ObsidianPalette.AccentGold)
                            Slider(
                                value = uiState.triggerSensitivity,
                                onValueChange = { vm.setTriggerSensitivity(it) },
                                colors = SliderDefaults.colors(
                                    thumbColor = ObsidianPalette.AccentGold,
                                    activeTrackColor = ObsidianPalette.AccentPrimary,
                                    inactiveTrackColor = ObsidianPalette.BgSurface2
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${(uiState.triggerSensitivity * 100).toInt()}%",
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianPalette.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // POST-SHOT ANALYSIS CARD
        uiState.lastShot?.let { shot ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianPalette.BgSurface1),
                shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                border = BorderStroke(1.dp, ObsidianPalette.BorderActive),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PHÂN TÍCH PHÁT BẮN",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianPalette.AccentGold
                        )
                        Surface(
                            color = ObsidianPalette.BgSurface2,
                            shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                            border = BorderStroke(1.dp, ObsidianPalette.BorderHighlight),
                            modifier = Modifier.tactileClickable(enabled = !uiState.isReplaying) {
                                vm.startReplaySlowMo(shot)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Replay,
                                    contentDescription = null,
                                    tint = ObsidianPalette.AccentPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (uiState.isReplaying) "Đang phát..." else "Phát lại 0.25x",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianPalette.TextPrimary
                                )
                            }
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
                            if (shot.stabilityPercent >= 85) TraceBlueGreen else TraceYellow,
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
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontSize = 12.sp,
                        color = if (abs(shot.cantAtShotDeg) > 2f) Color(0xFFFF8A80) else ObsidianPalette.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = shot.feedback,
                        fontSize = 13.sp,
                        color = ObsidianPalette.TextPrimary,
                        lineHeight = 19.sp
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
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StaggeredEntrance(index = 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianPalette.BgSurface1),
                    shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "BIỂU ĐỒ TIẾN BỘ ĐỘ ỔN ĐỊNH TAY SÚNG",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = ObsidianPalette.AccentGold
                        )
                        Text(
                            text = "Đường chuẩn: 85% ổn định trở lên (${uiState.sessions.size} buổi tập)",
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 11.5.sp,
                            color = ObsidianPalette.TextSecondary
                        )
                        StabilityProgressChart(sessionsNewestFirst = uiState.sessions)
                    }
                }
            }
        }

        itemsIndexed(uiState.sessions, key = { _, it -> it.id }) { index, ses ->
            StaggeredEntrance(index = index + 1) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianPalette.BgSurface1),
                    shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ses.soldierName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = ObsidianPalette.TextPrimary
                                )
                                Text(
                                    "${ses.weapon.label} • ${ses.distance.label} • ${ses.totalScore}/${ses.maxScore}đ (${ses.gradeLabel}) • Ổn định TB ${ses.avgStabilityPercent}%",
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 11.5.sp,
                                    color = if (ses.avgStabilityPercent >= 85) TraceBlueGreen else TraceYellow
                                )
                                Text(
                                    sdf.format(Date(ses.timestampMillis)),
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 10.5.sp,
                                    color = ObsidianPalette.TextMuted
                                )
                            }
                            IconButton(onClick = { vm.deleteSession(ses.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = Color(0xFFFF8A80))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ses.shots.forEachIndexed { idx, sh ->
                                Surface(
                                    color = ObsidianPalette.BgSurface2,
                                    shape = RoundedCornerShape(ObsidianPalette.RadiusPill),
                                    border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                                    modifier = Modifier.tactileClickable { onReviewShot(sh) }
                                ) {
                                    Text(
                                        text = "V${idx + 1}: ${sh.score}đ (${sh.stabilityPercent}%)",
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        fontSize = 11.sp,
                                        color = ObsidianPalette.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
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
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianPalette.BgSurface2,
        shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
        border = BorderStroke(
            1.dp,
            if (isActive) ObsidianPalette.BorderActive else ObsidianPalette.BorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .tactileClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 9.sp, color = ObsidianPalette.AccentGold, fontWeight = FontWeight.Bold)
                Text(
                    text = value,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = ObsidianPalette.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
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
            .background(ObsidianPalette.BgSurface2, RoundedCornerShape(ObsidianPalette.RadiusControl))
            .border(1.dp, ObsidianPalette.BorderSubtle, RoundedCornerShape(ObsidianPalette.RadiusControl))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            fontSize = 9.sp,
            color = ObsidianPalette.TextSecondary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            value,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
    }
}
