package vn.bdbp.scatt.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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

@Composable
fun SoldierNameDialog(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tên chiến sĩ tập ngắm", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Cấp bậc & Họ tên") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name) },
                enabled = name.isNotBlank()
            ) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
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
        title = { Text("Cập nhật ứng dụng (OTA)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Phiên bản hiện tại: v${AppConfig.VERSION_NAME} (Build ${AppConfig.VERSION_CODE})")
                OutlinedTextField(
                    value = otaUrlText,
                    onValueChange = onOtaUrlChange,
                    label = { Text("URL version.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when (otaState) {
                    is OtaCheckState.Idle -> Text("Bấm Kiểm tra ngay để tìm bản mới.")
                    is OtaCheckState.Checking -> {
                        Text("Đang kiểm tra...")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is OtaCheckState.UpToDate -> Text(
                        "Bạn đang ở phiên bản mới nhất (v${otaState.currentVersion}).",
                        color = MaterialTheme.colorScheme.primary
                    )
                    is OtaCheckState.UpdateAvailable -> {
                        Text("Có bản mới: v${otaState.release.version}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (otaState.release.releaseNotes.isNotBlank()) {
                            Text(otaState.release.releaseNotes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is OtaCheckState.Downloading -> {
                        Text("Đang tải: ${otaState.progressPercent}%")
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { otaState.progressPercent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    is OtaCheckState.ReadyToInstall -> Text("Đã tải xong. Bấm Cài đặt ngay.")
                    is OtaCheckState.Error -> Text("Lỗi: ${otaState.message}", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            when (otaState) {
                is OtaCheckState.UpdateAvailable -> Button(onClick = { onDownloadAndInstall(otaState.release.apkUrl) }) { Text("Tải & Cài đặt") }
                is OtaCheckState.ReadyToInstall -> Button(onClick = { onInstallReadyApk(otaState.apkPath) }) { Text("Cài đặt ngay") }
                is OtaCheckState.Checking, is OtaCheckState.Downloading -> {}
                else -> Button(onClick = onCheckNow) { Text("Kiểm tra ngay") }
            }
        },
        dismissButton = {
            if (otaState !is OtaCheckState.Downloading) TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}
