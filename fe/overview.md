# BÁO CÁO TỔNG QUAN HỆ THỐNG GIÁM SÁT CAMERA VMS PRO

Tài liệu này mô tả tổng thể kiến trúc, mô hình dữ liệu, công nghệ, các giao thức kết nối, chi tiết nguồn cấp dữ liệu cho từng nghiệp vụ hiển thị trên giao diện, và các yêu cầu bổ sung đối với dịch vụ backend (Backend Services) khi chuyển đổi ứng dụng sang nền tảng ReactJS.

---

## 1. TỔNG QUAN CÔNG NGHỆ SỬ DỤNG (TECH STACK)

Dự án là một ứng dụng Single Page Application (SPA) hiện đại với các công nghệ cốt lõi:
- **Core Framework**: **ReactJS 19** kết hợp với **Vite 8** làm công cụ đóng gói (Build Tool). Sự kết hợp này mang lại khả năng tối ưu hóa mã nguồn cực kỳ tốt, hỗ trợ Hot Module Replacement (HMR) tức thì trong quá trình phát triển và biên dịch bản thương mại siêu tốc (~192ms).
- **Styling**: **Vanilla CSS** thuần sử dụng hệ thống biến số CSS (CSS Variables) tập trung tại `:root`. Thiết kế sử dụng chủ đề tối (Dark Theme) công nghiệp cao cấp, bổ sung các lớp hiệu ứng kính mờ (Backdrop Blur Glassmorphic) cho Modal và ngăn kéo chỉ số.
- **Hiệu ứng đồ họa (Animations)**:
  - `@keyframes scan`: Mô phỏng tia quét hồng ngoại chuyển động liên tục trên camera hoạt động bình thường.
  - `@keyframes blink`: Nhấp nháy đèn LED đỏ biểu thị trạng thái ghi hình (Recording) thời gian thực.
  - `@keyframes spin`: Hiệu ứng xoay tròn biểu tượng tải (Loading/Refresh) khi đang kết nối lại.
- **Font & Icons**: Tích hợp font chữ **Inter** (Google Fonts) tối ưu cho việc hiển thị số liệu kỹ thuật và bộ biểu tượng chuyên nghiệp **Tabler Icons** thông qua Webfont CDN.

---

## 2. KIẾN TRÚC MÔ HÌNH & LUỒNG GIAO TIẾP DỮ LIỆU

Ứng dụng ReactJS được thiết kế theo mô hình **Component-Driven Architecture (Kiến trúc hướng thành phần)** kết hợp quản lý trạng thái tập trung (Centralized State):

```mermaid
graph TD
    App[App.jsx - Quản lý State chính & Bộ mô phỏng timer] --> Topbar[Topbar.jsx]
    App --> Sidebar[Sidebar.jsx]
    App --> Toolbar[Toolbar.jsx]
    App --> VideoGrid[VideoGrid.jsx]
    App --> DetailDrawer[DetailDrawer.jsx]
    App --> AddModal[AddModal.jsx]
    App --> ApiPanel[ApiPanel.jsx]
    App --> AlertsModal[AlertsModal.jsx]
    
    subgraph Dữ liệu giả lập
        Mock[mockData.js - Cấu trúc cameras, logs, style mapping]
    end
    Mock --> App
```

### Luồng Dữ Liệu (Data Flow):
- **Trạng thái chính (Global State)** nằm toàn bộ tại `App.jsx`, bao gồm danh sách camera (`cameras`), danh sách logs (`logs`), chỉ số lưới hiển thị (`gridSize`), từ khóa tìm kiếm (`searchQuery`), và trạng thái đóng/mở của các Modal.
- Dữ liệu được đẩy xuống các Component con dưới dạng **Props**. Các Component con phản hồi lại các tương tác của người dùng bằng cách kích hoạt các hàm gọi ngược (**Callbacks**) được truyền từ `App.jsx` để cập nhật lại State chính (ví dụ: thay đổi FPS, lưu camera mới, kích hoạt kết nối lại).

---

## 3. MÔ HÌNH DỮ LIỆU (DATA MODEL / SCHEMAS)

Hệ thống quản lý dữ liệu camera và nhật ký vận hành bằng 2 cấu trúc chính:

### 3.1. Đối tượng Camera (Camera Object Schema)
```typescript
interface Camera {
  id: string;        // Định danh duy nhất (Ví dụ: "CAM-01")
  name: string;      // Tên hiển thị (Ví dụ: "Cổng chính")
  status: string;    // Trạng thái stream: 'ok' (Kết nối tốt) | 'warn' (Trễ cao) | 'err' (Mất kết nối) | 'off' (Tắt)
  fps: number;       // Số khung hình trên giây (Khả dụng: 1 - 30 fps)
  lat: number;       // Độ trễ tín hiệu (đơn vị: ms)
  recon: number;     // Số lần tự động thử kết nối lại khi lỗi
  uptime: string;    // Thời gian hoạt động liên tục (Ví dụ: "4h 12m")
  res: string;       // Độ phân giải hiển thị (Ví dụ: "1920×1080", "1280×720")
  loc: string;       // Vị trí vật lý / Mô tả địa hình (Ví dụ: "Tầng 1 - Sảnh vào")
}
```

### 3.2. Bản ghi Nhật ký (Logs Mapping Schema)
Dữ liệu nhật ký được cấu trúc dưới dạng một Dictionary key-value, trong đó `key` là `id` của camera và `value` là mảng các chuỗi hành động kèm mốc thời gian:
```typescript
interface CameraLogs {
  [cameraId: string]: string[]; // Ví dụ: "CAM-03": ["13:42 — Mất kết nối", "13:43 — Thử kết nối lại lần 4"]
}
```

---

## 4. CÁC GIAO THỨC & CÔNG NGHỆ KẾT NỐI (PROTOCALS & STREAMING)

Trong một hệ thống giám sát camera công nghiệp thực tế:
- **Giao thức nguồn (Source Protocol)**: Sử dụng chủ yếu là **RTSP (Real-Time Streaming Protocol)** chạy trên nền giao thức truyền vận TCP/UDP ở cổng mặc định `554`. RTSP chịu trách nhiệm thiết lập và điều khiển luồng dữ liệu media (hình ảnh/âm thanh) từ camera IP về đầu ghi (NVR) hoặc máy chủ stream.
- **Bộ mã hóa (Codecs)**: Định dạng nén video tiêu chuẩn là **H.264 (AVC)** hoặc **H.265 (HEVC)**.
- **Giao thức hiển thị trên Trình duyệt (Browser Streaming)**: 
  Vì trình duyệt web không hỗ trợ giải mã trực tiếp giao thức RTSP do hạn chế bảo mật và giao thức mạng, hệ thống thực tế cần một **Streaming Gateway** ở Backend để chuyển đổi (transcode/re-mux) luồng RTSP thành các định dạng web hỗ trợ:
  1. **WebRTC**: Cho độ trễ cực thấp (< 500ms), tối ưu nhất cho giám sát trực tiếp.
  2. **MSE (Media Source Extensions) / HLS (HTTP Live Streaming)**: Độ trễ khoảng 2-5s, dễ triển khai quy mô lớn.
  3. **WebSocket-Stream (WSP) hoặc HTTP-FLV**: Đóng gói luồng video raw qua kết nối WebSocket bền vững và giải mã trực tiếp bằng phần mềm (như `flv.js` hoặc WASM player) trên giao diện.

---

## 5. CHI TIẾT NGHIỆP VỤ VÀ NGUỒN CẤP SỐ LIỆU TRÊN UI

Dưới đây là bảng phân tích chi tiết nguồn cấp dữ liệu cho từng thành phần giao diện hiển thị:

| Nghiệp vụ / Số liệu hiển thị | Vị trí trên UI | Nguồn lấy dữ liệu (State / API giả lập) | Cơ chế cập nhật và xử lý |
| :--- | :--- | :--- | :--- |
| **Tổng số camera online** | Topbar (Stat 1) | Tính toán từ mảng `cameras`: `cameras.filter(c => c.status !== 'err').length` | Tự động tính toán lại mỗi khi danh sách camera có sự thay đổi về trạng thái. |
| **Tải lượng tài nguyên hệ thống (CPU, MEM, GPU)** | Topbar (Stat 2,3,4) | Quản lý bởi local state (`cpu`, `mem`, `gpu`) trong component `Topbar.jsx` | Sử dụng bộ phát số ngẫu nhiên dao động quanh giá trị cơ bản (+/- 3%) mỗi 4 giây để tạo cảm giác hệ thống đang phân tích trực tiếp. |
| **Hộp số lượng sự cố tích hợp** | Topbar (Góc phải) | Lọc từ `cameras`: `cameras.filter(c => c.status === 'err')` | Nút đỏ chỉ hiển thị khi số sự cố > 0. Nhấp chuột sẽ mở `AlertsModal`. |
| **Danh sách điều hướng & Badge đếm** | Sidebar | Đọc số lượng phần tử `cameras.length` cho badge "Quản lý camera" và số sự cố cho badge "Cảnh báo" | Cập nhật real-time. Nhấp vào "Cảnh báo" mở Modal khôi phục, nhấp "Quản lý camera" mở tài liệu API. |
| **Danh sách camera & Chỉ số FPS** | Sidebar | Duyệt qua mảng dữ liệu `cameras` để lấy `status`, `name`, và `fps` | Chỉ số FPS hiển thị dạng số tĩnh (tabular-nums) kế bên tên camera, tự động chuyển thành nét gạch ngang "—" nếu trạng thái camera là ngoại tuyến (`err`/`off`). |
| **Chọn hiển thị lưới Layout** | Toolbar | Trạng thái `gridSize` (`2` cho 2x2, `3` cho 3x3, `4` cho 4x4) | Thay đổi số lượng camera hiển thị trên lưới tương ứng là 4, 9, hoặc 16 ô. Đồng thời đóng chi tiết drawer hiện tại để tránh nhầm lẫn thông số. |
| **Tìm lọc camera (Search)** | Toolbar | Giá trị ô input ánh xạ trực tiếp vào `searchQuery` | Lọc tức thì (Real-time Filter) các camera khớp với từ khóa tìm kiếm dựa theo: **Tên camera**, **Định danh ID**, hoặc **Vị trí địa lý** trên cả lưới video và danh sách Sidebar. |
| **Khôi phục khẩn cấp toàn bộ hệ thống** | Toolbar | Hàm `handleReconnectAll` trong `App.jsx` | Thiết lập tất cả camera bị lỗi (`err`) sang trạng thái thử lại, kích hoạt xoay vòng tải. Sau 1.5 giây trễ (giả lập kết nối mạng), chuyển trạng thái toàn bộ sang `'ok'` và sinh ngẫu nhiên số FPS/Latency cơ bản, đồng thời ghi nhận vào log camera. |
| **Chỉ số ô camera (Grid Cell Detail)** | Video Grid | Thuộc tính của từng phần tử trong danh sách camera: `id`, `name`, `fps`, `lat`, `status` | - **Latency Color**: Tự động chuyển màu chữ sang Vàng nếu `lat > 80ms` (cảnh báo nghẽn mạng).<br>- **Blinking Indicator**: Rút từ điều kiện camera đang hoạt động tốt (`ok`) và có chỉ số index chia hết cho 3 để tạo chu kỳ nháy đỏ giả lập ghi hình.<br>- **Lưới hồng ngoại & Nhiễu hạt**: Hiệu ứng giả lập tĩnh chạy đè lên ảnh nền gradient tối màu. |
| **Ngăn kéo thông số chi tiết (Drawer)** | Detail Drawer | Nhận thông số từ `cameras[selectedCamIndex]` | - **FPS range slider**: Giá trị thay đổi trong tầm 1-30. Nhấn "Áp dụng ngay" sẽ thực thi ghi đè giá trị FPS của camera đó vào State tổng của ứng dụng React (`App.jsx`), kích hoạt re-render đồng bộ trên lưới video và danh sách Sidebar.<br>- **Uptime Bar Color & Width**: Trạng thái `'ok'` rộng 95% màu xanh, `'warn'` rộng 60% màu vàng, `'err'` rộng 8% màu đỏ.<br>- **Log Viewer**: Đọc từ bản đồ `logs` ứng với ID camera được chọn. |
| **Đăng ký camera mới** | AddModal | Thu thập thông tin từ Form nhập liệu của người dùng | Đẩy camera mới vào cuối danh sách với trạng thái ban đầu là `'warn'` (màu vàng - để hiển thị độ trễ cao tăng tính sống động), sinh mã định danh tự động (`CAM-13`, `CAM-14`,...) và nạp log khởi chạy mặc định. |

---

## 6. PHÁT SINH YÊU CẦU BỔ SUNG ĐỐI VỚI HỆ THỐNG BACKEND SERVICES

Để đưa giao diện dashboard này vào vận hành thực tế tại nhà máy hoặc các trung tâm giám sát, Backend Service cần bổ sung các API và thành phần kiến trúc dịch vụ sau:

### 6.1. Dịch vụ chuyển đổi luồng (Streaming Gateway / Transcoder)
- **Yêu cầu**: Cài đặt một gateway chuyên dụng (ví dụ sử dụng **FFmpeg**, **Mediamtx**, **Live555** hoặc **go2rtc**) để nhận đầu vào là các URL stream RTSP (`rtsp://username:password@ip:port/h264`) từ camera, giải mã và đóng gói lại thành luồng **WebRTC** hoặc **HTTP-FLV / WebSocket** truyền trực tiếp đến giao diện người dùng.

### 6.2. Hệ thống API RESTful hoàn chỉnh
Mô phỏng như bảng thiết kế trong hệ thống, Backend thực tế bắt buộc phải có các Endpoint điều khiển:
- **`GET /api/cameras`**: Trả về danh sách cấu hình camera lưu trong cơ sở dữ liệu (PostgreSQL/MySQL) cùng trạng thái trực tuyến.
- **`POST /api/cameras`**: Tiếp nhận và lưu cấu hình camera mới, kiểm thử ping thử xem URL RTSP có kết nối được không trước khi chấp thuận lưu trữ.
- **`PUT /api/cameras/{id}`**: Cập nhật tham số camera (đặc biệt là FPS, độ phân giải). Backend sẽ gửi tín hiệu cấu hình xuống camera vật lý thông qua giao thức quản lý như **ONVIF**.
- **`DELETE /api/cameras/{id}`**: Gỡ bỏ camera và giải phóng luồng giải mã stream tương ứng trên máy chủ.
- **`GET /api/cameras/{id}/status`**: Đọc trạng thái luồng trực tiếp (băng thông tiêu thụ, tỷ lệ rụng khung hình - frame drop).

### 6.3. Kênh dữ liệu thời gian thực (WebSockets / SSE)
- **Yêu cầu**: Thay vì giao diện Frontend phải chạy timer tự động tăng số lần thử lại (`recon`) hoặc tự sinh ngẫu nhiên số FPS/Độ trễ, Backend cần mở một kênh **WebSocket** hoặc **Server-Sent Events (SSE)**.
- **Chức năng**:
  - Đẩy trực tiếp các chỉ số phần cứng (CPU, Memory, GPU) của máy chủ xử lý camera lên giao diện.
  - Thông báo ngay lập tức nếu camera mất tín hiệu vật lý để frontend hiển thị màn hình báo lỗi và còi cảnh báo.
  - Gửi các bản tin Logs/Events thời gian thực khi phát hiện chuyển động (Motion Detection) hoặc camera khôi phục kết nối.

### 6.4. Agent Giám sát hạ tầng (Hardware Metrics Collector)
- **Yêu cầu**: Cài đặt một dịch vụ giám sát tài nguyên (ví dụ dùng **Prometheus Node Exporter** hoặc viết một script Node.js/Python nhỏ) để thu thập mức tiêu hao năng lượng thực tế của chip đồ họa (GPU - chuyên giải mã hình ảnh) và vi xử lý (CPU) của máy chủ camera, từ đó cấp dữ liệu chính xác cho 3 thanh Stat biểu đồ trên Topbar.
