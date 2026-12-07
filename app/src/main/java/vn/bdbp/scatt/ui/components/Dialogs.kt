package vn.bdbp.scatt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.bdbp.scatt.data.AppConfig
import vn.bdbp.scatt.model.OtaCheckState
import vn.bdbp.scatt.ui.theme.ObsidianPalette

@Composable
fun SoldierNameDialog(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianPalette.BgSurface1,
        shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
        title = {
            Text(
                "Tên chiến sĩ tập ngắm",
                fontWeight = FontWeight.Bold,
                color = ObsidianPalette.TextPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Cấp bậc & Họ tên") },
                singleLine = true,
                shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ObsidianPalette.AccentPrimary,
                    unfocusedBorderColor = ObsidianPalette.BorderSubtle,
                    focusedContainerColor = ObsidianPalette.BgSurface2,
                    unfocusedContainerColor = ObsidianPalette.BgSurface2
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianPalette.AccentPrimary,
                    contentColor = ObsidianPalette.BgCanvas
                )
            ) { Text("Lưu", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = ObsidianPalette.TextSecondary)
            }
        }
    )
}

@Composable
fun OtaDialog(
    otaState: OtaCheckState,
    otaUrlText: String,
    onOtaUrlChange: (String) -> Unit,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: (String) -> Unit,
    onInstallReadyApk: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (otaState !is OtaCheckState.Downloading) onDismiss() },
        containerColor = ObsidianPalette.BgSurface1,
        shape = RoundedCornerShape(ObsidianPalette.RadiusCard),
        title = {
            Text(
                "Cập nhật ứng dụng (OTA)",
                fontWeight = FontWeight.Bold,
                color = ObsidianPalette.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ObsidianPalette.BgSurface2,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Phiên bản hiện tại: v${AppConfig.VERSION_NAME} (Build ${AppConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = ObsidianPalette.TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = otaUrlText,
                    onValueChange = onOtaUrlChange,
                    label = { Text("URL version.json") },
                    singleLine = true,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ObsidianPalette.AccentPrimary,
                        unfocusedBorderColor = ObsidianPalette.BorderSubtle,
                        focusedContainerColor = ObsidianPalette.BgSurface2,
                        unfocusedContainerColor = ObsidianPalette.BgSurface2
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                when (otaState) {
                    is OtaCheckState.Idle -> Text(
                        "Bấm Kiểm tra ngay để tìm bản mới.",
                        color = ObsidianPalette.TextSecondary
                    )
                    is OtaCheckState.Checking -> {
                        Text("Đang kiểm tra...", color = ObsidianPalette.TextSecondary)
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = ObsidianPalette.AccentPrimary,
                            trackColor = ObsidianPalette.BgSurface2
                        )
                    }
                    is OtaCheckState.UpToDate -> Text(
                        "Bạn đang ở phiên bản mới nhất (v${otaState.currentVersion}).",
                        color = ObsidianPalette.AccentPrimary
                    )
                    is OtaCheckState.UpdateAvailable -> {
                        Text(
                            "Có bản mới: v${otaState.release.version}",
                            fontWeight = FontWeight.Bold,
                            color = ObsidianPalette.AccentPrimary
                        )
                        if (otaState.release.releaseNotes.isNotBlank()) {
                            Text(
                                otaState.release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianPalette.TextSecondary
                            )
                        }
                    }
                    is OtaCheckState.Downloading -> {
                        Text(
                            "Đang tải: ${otaState.progressPercent}%",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = ObsidianPalette.AccentGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { otaState.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = ObsidianPalette.AccentPrimary,
                            trackColor = ObsidianPalette.BgSurface2
                        )
                    }
                    is OtaCheckState.ReadyToInstall -> Text(
                        "Đã tải xong. Bấm Cài đặt ngay.",
                        color = ObsidianPalette.AccentPrimary
                    )
                    is OtaCheckState.Error -> Text(
                        "Lỗi: ${otaState.message}",
                        color = ObsidianPalette.DangerRed
                    )
                }
            }
        },
        confirmButton = {
            when (otaState) {
                is OtaCheckState.UpdateAvailable -> Button(
                    onClick = { onDownloadAndInstall(otaState.release.apkUrl) },
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl)
                ) { Text("Tải & Cài đặt", fontWeight = FontWeight.Bold) }
                is OtaCheckState.ReadyToInstall -> Button(
                    onClick = { onInstallReadyApk(otaState.apkPath) },
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl)
                ) { Text("Cài đặt ngay", fontWeight = FontWeight.Bold) }
                is OtaCheckState.Checking, is OtaCheckState.Downloading -> {}
                else -> Button(
                    onClick = onCheckNow,
                    shape = RoundedCornerShape(ObsidianPalette.RadiusControl)
                ) { Text("Kiểm tra ngay", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            if (otaState !is OtaCheckState.Downloading) TextButton(onClick = onDismiss) {
                Text("Đóng", color = ObsidianPalette.TextSecondary)
            }
        }
    )
}
