# VMS PRO Frontend — Giao diện Giám sát Video & Quản lý Camera Công nghiệp

Frontend của **VMS PRO (Video Monitoring System Pro)** là một ứng dụng Single Page Application (SPA) hiện đại, được tối ưu hiệu năng cực cao để hiển thị lưới camera giám sát thời gian thực, bảng trạng thái vận hành, biểu đồ tài nguyên phần cứng máy chủ, nhật ký sự cố, và các tác vụ cấu hình luồng camera.

Giao diện được thiết kế theo phong cách tối công nghiệp cao cấp (Dark Industrial Theme) kết hợp hiệu ứng kính mờ (Glassmorphism) cùng các hiệu ứng vi chuyển động sống động.

---

## 1. Công Nghệ Sử Dụng (Tech Stack)

*   **Core Framework:** **ReactJS 19** – Tận dụng các tính năng mới nhất để tối ưu render danh sách lớn và quản lý trạng thái hiệu quả.
*   **Build Tool:** **Vite 8** – Đảm bảo thời gian khởi động môi trường phát triển (HMR) tức thì và tốc độ đóng gói tối ưu.
*   **Styling (CSS):** **Vanilla CSS** thuần chất lượng cao. Không sử dụng Tailwind hay thư viện CSS UI ngoài nhằm duy trì quyền kiểm soát giao diện tuyệt đối. Hệ thống màu sắc, khoảng cách, và hiệu ứng được quản lý tập trung qua CSS Variables tại `:root`.
*   **Bộ Biểu Tượng & Phông Chữ:** 
    *   Phông chữ **Inter** (Google Fonts) tối ưu hiển thị các con số kỹ thuật sắc nét.
    *   Thư viện **Tabler Icons** thông qua Webfont CDN cung cấp bộ icon hiện đại.
*   **Hiệu ứng đồ họa (Animations):**
    *   `@keyframes scan`: Giả lập tia quét hồng ngoại chuyển động liên tục trên camera.
    *   `@keyframes blink`: Nháy đèn LED đỏ biểu thị trạng thái ghi hình (Recording) thời gian thực.
    *   `@keyframes spin`: Hiệu ứng xoay tròn biểu tượng tải (Loading/Refresh) khi đang kết nối lại.

---

## 2. Kiến Trúc Thành Phần & Quản Lý State (Architecture)

Ứng dụng được xây dựng theo kiến trúc hướng thành phần (Component-Driven Architecture) với luồng dữ liệu một chiều bền vững. Toàn bộ Global State chính nằm tập trung tại `App.jsx` và truyền xuống các component con qua **Props**:

```text
App.jsx (Quản lý trạng thái chính: cameras, logs, gridSize, searchQuery, openModals...)
├── Topbar.jsx         # Hiển thị số liệu trực tuyến, thanh tài nguyên hệ thống (CPU, RAM, GPU) và nút khẩn cấp
├── Sidebar.jsx        # Thanh bên điều hướng danh sách camera, chỉ số FPS tĩnh và bộ lọc nhanh theo trạng thái
├── Toolbar.jsx        # Các công cụ lọc tìm kiếm, thay đổi kích thước lưới (2x2, 3x3, 4x4) và nút khôi phục hệ thống
├── VideoGrid.jsx      # Lưới camera trực quan, hiển thị hiệu ứng ghi hình, tia quét hồng ngoại và cảnh báo trễ
├── DetailDrawer.jsx   # Bảng thông số chi tiết của camera được chọn (điều chỉnh FPS, đồ thị Uptime, xem Logs riêng)
├── AddModal.jsx       # Biểu mẫu đăng ký thêm camera mới vào hệ thống
├── AlertsModal.jsx    # Hộp thoại danh sách cảnh báo sự cố khẩn cấp
└── ApiPanel.jsx       # Bảng đặc tả tài liệu tích hợp API dành cho lập trình viên phát triển
```

---

## 3. Các Nghiệp Vụ & Xử Lý Giao Diện Chính

*   **Lưới Video Động (Dynamic Grid):** Hỗ trợ chuyển đổi nhanh cấu hình lưới hiển thị: **2x2** (hiển thị tối đa 4 camera), **3x3** (tối đa 9 camera), và **4x4** (tối đa 16 camera). Tự động đóng chi tiết Drawer khi thay đổi lưới để tránh xung đột dữ liệu.
*   **Bộ Lọc và Tìm Kiếm (Search & Filter):** Cho phép người dùng tìm kiếm trực tiếp theo **Tên camera**, **Định danh ID**, hoặc **Vị trí vật lý**. Đồng bộ kết quả tìm kiếm thời gian thực trên cả lưới VideoGrid và Sidebar.
*   **Cảnh báo Trễ Mạng (Latency Color Code):** Tự động chuyển chỉ số trễ tín hiệu sang màu vàng nếu độ trễ vượt ngưỡng an toàn (`lat > 80ms`) để cảnh báo tắc nghẽn mạng cục bộ.
*   **Bảng Điều Khiển Chi Tiết (Detail Drawer):** 
    *   **FPS Range Slider:** Thanh kéo điều chỉnh khung hình từ 1-30 FPS. Khi nhấn "Áp dụng ngay", giá trị sẽ lập tức đồng bộ lên toàn hệ thống.
    *   **Uptime Visual Bar:** Hiển thị trực quan tỉ lệ hoạt động tốt: Trạng thái `ok` (Xanh lá - 95%), `warn` (Vàng - 60%), và `err` (Đỏ - 8%).
    *   **Log Viewer:** Xem lịch sử vận hành riêng biệt của camera được chọn.
*   **Hệ Thống Phục Hồi Khẩn Cấp (Emergency Recovery):** Nút khôi phục hệ thống tại Toolbar sẽ kích hoạt hàm `handleReconnectAll`. Hệ thống giả lập trễ kết nối mạng 1.5 giây (hiển thị hiệu ứng xoay loading), sau đó chuyển toàn bộ camera lỗi về trạng thái hoạt động bình thường `ok` và ghi nhận lịch sử vào log.

---

## 4. Hướng Dẫn Cài Đặt & Chạy Dự Án (How to Run)

### 4.1. Yêu cầu hệ thống (Prerequisites)
*   Đã cài đặt **Node.js** phiên bản LTS mới nhất (Khuyến nghị bản 18 hoặc 20 trở lên)
*   Trình quản lý gói **npm** hoặc **yarn**

### 4.2. Cài đặt Phụ thuộc (Dependencies)
Di chuyển vào thư mục `fe` và cài đặt các thư viện cần thiết:
```bash
cd fe
npm install
```

### 4.3. Lệnh Phát Triển & Đóng Gói (Commands)

*   **Khởi chạy máy chủ phát triển cục bộ (Local Dev Server):**
    ```bash
    npm run dev
    ```
    Máy chủ phát triển sẽ khởi chạy tại cổng mặc định: `http://localhost:5173/` (Hỗ trợ thay đổi mã nguồn và cập nhật giao diện tức thì - Hot Module Replacement).

*   **Biên dịch bản thương mại (Production Build):**
    ```bash
    npm run build
    ```
    Mã nguồn sẽ được tối ưu hóa, nén gọn và xuất ra thư mục `fe/dist`.

*   **Xem trước bản biên dịch cục bộ (Preview Production Build):**
    ```bash
    npm run preview
    ```
    Khởi chạy một web server cục bộ chạy trực tiếp thư mục `fe/dist` để kiểm tra độ chính xác và hiệu năng trước khi deploy thực tế.

*   **Kiểm tra lỗi cú pháp và định dạng mã nguồn (Linter):**
    ```bash
    npm run lint
    ```

---

## 5. Hướng Dẫn Tích Hợp Hệ Thống Thực Tế (Backend Integration Guide)

Để chuyển đổi dự án từ mock dữ liệu sang kết nối thời gian thực với backend, nhà phát triển cần thực hiện các bước sau:

1.  **Cấu hình Streaming Gateway:**
    *   Cài đặt một Streaming Gateway như FFmpeg + MediaMTX hoặc go2rtc để chuyển đổi luồng RTSP của Camera IP thành luồng **WebRTC** (tối ưu trễ < 500ms) hoặc **HTTP-FLV / WebSocket-Stream**.
    *   Thay thế thẻ ảnh giả lập trong `VideoGrid.jsx` bằng một Player thích hợp (như WebRTC Player hoặc `flv.js` player).
2.  **Kết nối REST APIs:**
    *   Thay thế các hàm cập nhật local state tại `App.jsx` bằng các cuộc gọi `fetch()` hoặc `axios` đến các đầu API tương ứng ở Backend:
        *   `GET /api/cameras` (Lấy danh sách camera)
        *   `POST /api/cameras` (Thêm camera)
        *   `PUT /api/cameras/{id}` (Cập nhật cấu hình/FPS)
        *   `DELETE /api/cameras/{id}` (Xóa mềm camera)
3.  **Tích hợp WebSocket thời gian thực:**
    *   Thiết lập kết nối WebSocket tới endpoint backend `/ws/monitoring` khi ứng dụng khởi chạy.
    *   Lắng nghe gói tin loại `"metrics"` để cập nhật trực tiếp chỉ số phần cứng (CPU, Memory, GPU) của server lên Topbar.
    *   Lắng nghe gói tin loại `"camera-event"` để cập nhật trạng thái camera ngay lập tức trên giao diện khi camera mất tín hiệu vật lý hoặc tự động kết nối thành công.
