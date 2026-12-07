# PROJECT_MEMORY.md — Tập Ngắm Khan & Đo Độ Ổn Định Tay Súng (SCATT - BĐBP)

## 1. Mục tiêu dự án
Ứng dụng Android **Tập Ngắm Khan & SCATT - BĐBP** (`vn.bdbp.scatt`), hoạt động 100% ngoại tuyến bằng **Kotlin + Jetpack Compose + Gyroscope / Rotation Vector + Audio Trigger**, mô phỏng hệ thống huấn luyện bắn súng điện tử SCATT phục vụ chiến sĩ Bộ đội Biên phòng.

## 2. Kiến trúc & Tính năng cốt lõi
- **SDK:** `minSdk = 26`, `targetSdk = 34`, `compileSdk = 34`.
- **Cảm biến & Chuẩn tâm (`AimSensorEngine.kt`):**
  - Sử dụng `TYPE_GAME_ROTATION_VECTOR` (không nhiễu từ trường sắt thép nòng súng) kết hợp `TYPE_GRAVITY` / `TYPE_ACCELEROMETER` để đo độ lệch góc ngắm `(dx, dy)` và góc nghiêng mặt súng `rollDeg` thời gian thực.
  - Bấm **Bắt đầu / Lấy tâm (0,0)** để chuẩn hóa tư thế hiện tại làm tâm bia.
- **Vẽ vệt ngắm 3 màu chuẩn SCATT (`ScattRenderer.kt`):**
  - **Xanh lá:** quá trình lấy đường ngắm (`t_fire - 3s` đến `t_fire - 0.5s`).
  - **Vàng:** `0,5 giây` cuối trước khi bóp cò (`t_fire - 0.5s` đến `t_fire`).
  - **Đỏ:** khoảnh khắc kim hỏa đập *"tách"* và giữ ngắm sau nổ (`t_fire` đến `t_fire + 0.25s`).
  - Hỗ trợ 3 cách chốt phát: bấm nút **BÓP CÒ** (hoặc phím âm lượng), **tự động bắt tiếng kim hỏa "tách"** qua micro, hoặc **hẹn giờ 5 giây**.
- **Thước thủy điện tử:** Cảnh báo đỏ nhấp nháy ngay lập tức nếu súng nghiêng quá `±2.0°`.
- **Phân tích & Chẩn đoán giật cò (`ScattAnalyzer.kt`):** Phát hiện hướng ngoặt của vệt đỏ, tính độ ổn định 0.5s cuối (`%`), điểm chốt, lưu lịch sử & biểu đồ tiến bộ cho từng chiến sĩ.
- **Cập nhật OTA GitHub:** `https://raw.githubusercontent.com/truong787833/TapNgamKhanBDBP/main/version.json`.

## 3. Nhật ký & Trạng thái
- **2026-12-06:** Khởi tạo và hoàn thiện 100% dự án độc lập `TapNgamKhanBDBP` v1.0.0 (`BUILD SUCCESSFUL`, kiểm thử trực quan trên máy ảo Android `HocLieuSo_Test`, phát hành GitHub Release `v1.0.0`).
- **2026-12-06 (v1.0.1 - Build 2):** Sửa `AimSensorEngine.kt` dùng phép chiếu Vector 3D chuẩn (`right0/up0/forward0`) thay cho `getAngleChange` để loại bỏ Gimbal Lock giúp tâm ngắm luôn quay về `(0,0)` chuẩn xác; điều chỉnh lại `SimDistance` (`25m=±4°`, `50m=±2.5°`, `100m=±1.5°`) và tăng độ nhạy bắt xung rung cò (`0.8..4.0 m/s²`).
- **2026-12-07 (v1.0.2 - Build 3):** Nâng cấp toàn bộ giao diện & chuyển động theo bộ quy chuẩn **Obsidian Emerald Glass** (`Theme.kt`, `Motion.kt`, `Dialogs.kt`, `ScattCanvas.kt`, `MainActivity.kt`):
  - Tích hợp font `Be Vietnam Pro` nội bộ (`assets/fonts/*.ttf`, 100% offline), `tabular-nums` cho mọi bộ đếm/góc độ/điểm số.
  - Bảng màu Obsidian Emerald Glass (`#070B09`, `#0F1613`, `#16201B`, `#10B981`, `#D4AF37`), quầng sáng Ambient Radial Glow, viền bắt sáng 1px, bo góc đồng tâm (`20dp / 14dp / 999dp`), lưới 8pt.
  - Thanh điều hướng kính mờ nổi (`FloatingGlassNavbar`) có Sliding Active Indicator mượt mà, hiệu ứng chạm lún `tactileClickable` + Haptics, `StaggeredEntrance`. Giữ nguyên 100% logic cảm biến, phân tích, OTA và tên hàm sự kiện.
- **2026-12-07 (v1.0.3 - Build 4):** Sửa lỗi chồng lấn thanh điều hướng đáy (`MainActivity.kt`): chuyển `FloatingGlassNavbar` vào vùng đáy riêng bên dưới `Box(weight(1f))` với nền `BgCanvas` + `BgSurface1` đặc, loại bỏ hoàn toàn hiện tượng chữ/thanh trượt lọt phía sau hoặc bên dưới khi cuộn.
