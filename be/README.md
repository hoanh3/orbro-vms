# VMS PRO Backend — Hệ thống Giám sát Video & Quản lý Camera

Backend của **VMS PRO (Video Monitoring System Pro)** là dịch vụ trung tâm chịu trách nhiệm quản lý cấu hình camera IP, điều khiển luồng RTSP thông qua FFmpeg và MediaMTX, giám sát sức khỏe camera thời gian thực, thu thập tài nguyên hệ thống, và truyền phát sự kiện/cảnh báo tức thì tới người dùng thông qua Apache Kafka và WebSockets.

---

## 1. Tính Năng Cốt Lõi (Core Features)

*   **Quản lý Camera (CRUD):** Thêm, sửa, xóa (soft delete qua cờ `isActive`) cấu hình camera IP. Tự động sinh mã ID camera dạng `CAM-01`, `CAM-02` an toàn đa luồng.
*   **Điều khiển Tiến trình Luồng (Stream Lifecycle Management):** Khởi chạy, tắt, khởi động lại và giám sát các tiến trình FFmpeg chạy ngầm để đẩy luồng từ camera IP đến Gateway MediaMTX.
*   **Giám sát Trạng thái Luồng (Stream Monitor):** Lập lịch kiểm tra tính sống sót (liveness) của tiến trình FFmpeg mỗi 10 giây. Tự động kết nối lại với thuật toán Exponential Backoff (tối đa 5 lần).
*   **Lập lịch kết nối lại camera ngoại tuyến (Offline Reconnection):** Tự động quét và kích hoạt kết nối lại cho các camera đang ở trạng thái `OFF` theo chu kỳ cấu hình trước.
*   **Thu thập Chỉ số Phần cứng (Hardware Metrics):** Sử dụng thư viện OSHI để theo dõi mức sử dụng CPU, RAM, và ước tính tải lượng GPU của máy chủ, đẩy dữ liệu qua WebSocket mỗi 4 giây.
*   **Hệ thống Cảnh báo (Warning/Alert System):** Tự động phát hiện lỗi luồng, trễ cao, sinh cảnh báo và hỗ trợ cơ chế xác nhận cảnh báo (acknowledgment), xóa mềm cảnh báo.
*   **Phát sự kiện thời gian thực (Real-time Event Streaming):** Đẩy mọi sự kiện thay đổi trạng thái camera hoặc cảnh báo lên Apache Kafka (topics: `camera-events`, `camera-alerts`). Tiêu thụ (consume) và phát trực tiếp tới trình duyệt của client qua WebSocket (`/ws/monitoring`).
*   **Điều phối SFU (SFU Node Assignment):** Lọc và điều phối ngẫu nhiên nút máy chủ WebRTC (SFU Node) cho client khi yêu cầu phát trực tiếp WebRTC qua `/play/{cameraCode}`.

---

## 2. Công Nghệ Sử Dụng (Tech Stack)

| Thành phần | Công nghệ / Thư viện sử dụng | Chi tiết |
| :--- | :--- | :--- |
| **Ngôn ngữ** | Java 17 | Nền tảng thực thi chính |
| **Framework** | Spring Boot 3.3.6 | Khung phát triển backend chính |
| **Quản lý build** | Maven | Quản lý phụ thuộc và đóng gói |
| **Cơ sở dữ liệu** | MariaDB | Lưu trữ cấu hình camera, nhật ký và cảnh báo |
| **ORM / JPA** | Spring Data JPA (Hibernate) | Giao tiếp DB, cơ chế `ddl-auto: none` |
| **Bộ nhớ đệm (Cache)** | Caffeine Cache | Quản lý bộ nhớ đệm hiệu năng cao (khi cấu hình bật) |
| **Hàng đợi thông điệp**| Spring Kafka | Đẩy và nhận sự kiện qua Kafka Topics |
| **Thời gian thực** | Spring WebSocket | Giao tiếp hai chiều với client tại `/ws/monitoring` |
| **Giám sát hệ thống** | OSHI 6.6.5 & Micrometer | Đo lường hiệu năng phần cứng CPU, Memory, Actuator |
| **Tiện ích code** | Lombok | Giảm thiểu boilerplate code (`@Getter`, `@Setter`, `@Builder`,...) |

---

## 3. Cấu Trúc Thư Mục Project (Project Structure)

```text
be/src/main/java/com/orbro/vms/
├── VmsApplication.java                     # File chạy chính (@SpringBootApplication, @EnableCaching, @EnableScheduling)
├── entity/                                 # Lớp ánh xạ Cơ sở dữ liệu (Camera, CameraLog, Warning)
├── dto/                                    # Lớp truyền tải dữ liệu giữa các tầng (Request/Response DTOs)
├── constants/                              # Các enum định nghĩa trạng thái, độ phân giải, loại cảnh báo
├── repository/                             # Tầng giao tiếp CSDL JPA (CameraRepository, WarningRepository, v.v.)
├── service/                                # Lớp giao diện nghiệp vụ (Interfaces)
│   └── impl/                               # Lớp triển khai nghiệp vụ chi tiết (CameraServiceImpl, StreamServiceImpl, v.v.)
├── controller/                             # Tầng định nghĩa REST APIs (/api/cameras, /api/warnings, /play/{code})
├── scheduler/                              # Lập lịch chạy ngầm (StreamMonitorScheduler, OfflineCameraReconnectScheduler, v.v.)
├── config/                                 # Cấu hình Spring (Cors, WebSocket, Kafka, Cache, v.v.)
├── kafka/                                  # Consumer nhận thông điệp từ Kafka và đẩy qua WebSocket
└── websocket/                              # Quản lý phiên kết nối WebSocket và phát tin (Broadcasting)
```

---

## 4. Quy Trình Trạng Thái Camera (Camera State Machine)

Hệ thống quản lý trạng thái camera nghiêm ngặt theo luồng sau:
*   **`OFF` (Tắt):** Trạng thái ban đầu hoặc bị tắt thủ công. Sẽ không được tự động khởi động lại bởi `StreamMonitorScheduler`, chỉ được kích hoạt lại bởi `OfflineCameraReconnectScheduler` hoặc qua API thủ công.
*   **`WARN` (Cảnh báo):** Trạng thái khi camera đang kết nối lại (số lần thử `recon` từ 1 đến 5). FFmpeg đang cố gắng khởi động lại luồng.
*   **`OK` (Hoạt động tốt):** Kết nối thành công, tiến trình FFmpeg chạy tốt (`recon` reset về 0, cập nhật thời gian khởi chạy `startedAt`).
*   **`ERR` (Lỗi mất kết nối):** Xảy ra khi số lần tự động kết nối lại liên tục vượt quá 5 lần (`recon > 5`). Lúc này backend dừng tiến trình FFmpeg và chờ người dùng kích hoạt kết nối lại thủ công qua API.

---

## 5. Hướng Dẫn Cấu Hình & Chạy Dự Án (How to Run)

### 5.1. Yêu cầu hệ thống (Prerequisites)
*   **Java Development Kit (JDK) 17**
*   **Maven 3.x**
*   **MariaDB Server** (Cài đặt và tạo Database `vms_pro`)
*   **Apache Kafka** (Đang chạy nội bộ hoặc máy chủ cloud)
*   **MediaMTX** (Hoặc RTSP Gateway tương thích chạy ở port `8554`)
*   **FFmpeg** (Đã được cấu hình trong biến môi trường PATH hệ thống)

### 5.2. Khởi tạo Cơ sở Dữ liệu
Sử dụng file script SQL có sẵn trong thư mục `be/init.sql` để thiết lập cấu trúc bảng và nạp dữ liệu mẫu:
```bash
# Đăng nhập vào MariaDB CLI và import file
mysql -u root -p vms_pro < init.sql
```

### 5.3. Cấu hình Môi trường
Tệp `src/main/resources/application.yml` chỉ định nghĩa port chạy backend là `8080`.
Bạn cần cấu hình thông tin chi tiết kết nối MariaDB, Kafka, và Gateway trong các file cấu hình môi trường tương ứng:
*   **`application-dev.yml`** (Cho môi trường phát triển cục bộ)
*   **`application-prod.yml`** (Cho môi trường triển khai thực tế)

Ví dụ mẫu cấu hình:
```yaml
spring:
  datasource:
    url: jdbc:mariadb://localhost:3306/vms_pro?useUnicode=true&characterEncoding=utf8mb4
    username: root
    password: <YOUR_PASSWORD>
    driver-class-name: org.mariadb.jdbc.Driver
  jpa:
    hibernate:
      ddl-auto: none # SCHEMA được quản lý qua init.sql
  kafka:
    bootstrap-servers: localhost:9092

vms:
  stream:
    gateway-url: rtsp://localhost:8554/
    ffmpeg-path: ffmpeg
  sfu:
    nodes:
      - http://localhost:8889
```

### 5.4. Lệnh Chạy và Đóng gói (Commands)

Di chuyển vào thư mục `be`:
```bash
cd be
```

*   **Chạy dự án ở chế độ phát triển (Development Profile):**
    ```bash
    mvn spring-boot:run -Dspring-boot.run.profiles=dev
    ```
    *(Ở chế độ `dev`, tất cả camera không ở trạng thái `OFF` sẽ tự động kích hoạt FFmpeg và kết nối lại mỗi 1 phút).*

*   **Chạy dự án ở chế độ vận hành (Production Profile):**
    ```bash
    mvn clean package -DskipTests
    java -jar target/vms-1.0.0-SNAPSHOT.jar --spring.profiles.active=prod
    ```
    *(Ở chế độ `prod`, chu kỳ quét kết nối lại camera được thiết lập là 5 phút và log được ghi ra file).*

*   **Chạy kiểm thử (Unit Tests):**
    ```bash
    mvn test
    ```

---

## 6. Danh Sách REST APIs Chính

| Phương thức | Endpoint | Mô tả |
| :--- | :--- | :--- |
| **GET** | `/api/cameras` | Lấy danh sách toàn bộ camera đang hoạt động (`isActive = true`) |
| **POST**| `/api/cameras` | Đăng ký một camera mới vào hệ thống |
| **PUT** | `/api/cameras/{id}` | Cập nhật cấu hình camera |
| **DELETE**| `/api/cameras/{id}` | Xóa mềm camera khỏi hệ thống (thiết lập `isActive = false`) |
| **POST**| `/api/cameras/reconnect/all` | Kích hoạt kết nối lại khẩn cấp tất cả các camera lỗi |
| **POST**| `/api/cameras/reconnect/{id}` | Kích hoạt kết nối lại thủ công cho một camera |
| **GET** | `/play/{cameraCode}` | Trả về thông tin chỉ định node SFU WebRTC để phát luồng trực tiếp |
| **GET** | `/api/warnings` | Lấy danh sách cảnh báo chưa được xử lý |
| **PUT** | `/api/warnings/{id}/acknowledge` | Xác nhận đã xử lý cảnh báo |
| **DELETE**| `/api/warnings/{id}`| Xóa mềm cảnh báo khỏi danh sách hiển thị |
