-- =============================================================================
-- VMS PRO - DATABASE INITIALIZATION SCRIPT (MARIADB)
-- =============================================================================

-- Tạo cơ sở dữ liệu nếu chưa tồn tại
CREATE DATABASE IF NOT EXISTS vms_pro CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE vms_pro;

-- Hủy bảng cũ nếu cần thiết lập lại từ đầu
DROP TABLE IF EXISTS outbox_events;
DROP TABLE IF EXISTS camera_logs;
DROP TABLE IF EXISTS cameras;
DROP TABLE IF EXISTS warnings;

-- =============================================================================
-- 1. BẢNG CAMERAS (Lưu trữ cấu hình camera và trạng thái stream)
-- =============================================================================
CREATE TABLE cameras (
    id INT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    code VARCHAR(50) NOT NULL UNIQUE COMMENT 'Mã camera business key (ví dụ: CAM-01)',
    name VARCHAR(100) NOT NULL COMMENT 'Tên hiển thị của camera',
    status VARCHAR(20) NOT NULL DEFAULT 'OFF' COMMENT 'Trạng thái stream: OK, WARN, ERR, OFF',
    fps INT NOT NULL DEFAULT 15 COMMENT 'Tốc độ khung hình (1-30)',
    lat INT NOT NULL DEFAULT 0 COMMENT 'Độ trễ tín hiệu hiện tại (ms)',
    recon INT NOT NULL DEFAULT 0 COMMENT 'Số lần tự động kết nối lại khi lỗi',
    started_at TIMESTAMP NULL COMMENT 'Thời điểm luồng stream bắt đầu chạy tốt',
    resolution VARCHAR(20) NOT NULL DEFAULT 'RES_1080P' COMMENT 'Độ phân giải: RES_1080P, RES_720P, RES_480P',
    location VARCHAR(150) COMMENT 'Vị trí lắp đặt vật lý',
    rtsp_url VARCHAR(255) NOT NULL COMMENT 'Đường dẫn luồng RTSP nguồn',
    is_active TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'Đánh dấu camera hoạt động (1) hoặc xóa mềm (0)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 'Ngày tạo',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Ngày cập nhật cuối'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Bảng quản lý danh sách camera';

-- =============================================================================
-- 2. BẢNG CAMERA_LOGS (Lưu trữ lịch sử sự cố và nhật ký vận hành)
-- =============================================================================
CREATE TABLE camera_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    camera_id VARCHAR(50) NOT NULL COMMENT 'Mã code camera liên kết',
    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 'Thời điểm ghi nhận sự kiện',
    message VARCHAR(255) NOT NULL COMMENT 'Nội dung thông điệp sự kiện',
    INDEX idx_camera_logs_camera_id (camera_id),
    INDEX idx_camera_logs_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Bảng nhật ký sự cố và vận hành camera';

-- Thêm ràng buộc khóa ngoại mềm từ logs đến cameras qua trường code để toàn vẹn dữ liệu
ALTER TABLE camera_logs
ADD CONSTRAINT fk_camera_logs_camera_code
FOREIGN KEY (camera_id) REFERENCES cameras(code) ON DELETE CASCADE;

-- =============================================================================
-- 3. BẢNG WARNINGS (Lưu trữ cảnh báo về sự cố camera và hệ thống)
-- =============================================================================
CREATE TABLE warnings (
    id INT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    camera_id VARCHAR(50) COMMENT 'Mã camera liên quan (null nếu là cảnh báo hệ thống)',
    warning_type VARCHAR(30) NOT NULL COMMENT 'Loại cảnh báo: stream_died, high_latency, connection_lost, reconnect_failed, ffmpeg_error, rtsp_timeout, system_overload',
    severity VARCHAR(20) NOT NULL DEFAULT 'medium' COMMENT 'Mức độ nghiêm trọng: low, medium, high, critical',
    message VARCHAR(500) NOT NULL COMMENT 'Nội dung cảnh báo',
    is_acknowledged TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Đã được xác nhận/xử lý chưa (1=đã, 0=chưa)',
    is_active TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'Đánh dấu cảnh báo đang hoạt động (1) hoặc xóa mềm (0)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 'Ngày tạo',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Ngày cập nhật cuối',
    INDEX idx_warnings_camera_id (camera_id),
    INDEX idx_warnings_acknowledged (is_acknowledged),
    INDEX idx_warnings_severity (severity),
    INDEX idx_warnings_ack_active (is_acknowledged, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Bảng cảnh báo sự cố camera và hệ thống';

-- =============================================================================
-- 3a. PERFORMANCE INDEXES (thêm vào bảng cameras cho queries tần suất cao)
-- =============================================================================
-- Chạy trên DB đang có dữ liệu — MariaDB hỗ trợ ADD INDEX non-blocking với InnoDB
ALTER TABLE cameras ADD INDEX idx_cameras_status_active (status, is_active);
ALTER TABLE cameras ADD INDEX idx_cameras_active (is_active);

-- Thêm columns cho offline reconnect backoff (chạy trên DB đang có dữ liệu)
ALTER TABLE cameras
    ADD COLUMN offline_reconnect_attempts INT DEFAULT 0 AFTER recon,
    ADD COLUMN last_offline_reconnect TIMESTAMP NULL AFTER offline_reconnect_attempts;

-- =============================================================================
-- 3b. BẢNG OUTBOX EVENTS (Transactional outbox pattern cho Kafka reliability)
-- =============================================================================
CREATE TABLE outbox_events (
    id INT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    topic VARCHAR(100) NOT NULL COMMENT 'Kafka topic',
    camera_id VARCHAR(50) COMMENT 'Camera code (partition key)',
    payload TEXT COMMENT 'CameraEventDTO serialized as JSON',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING | SENT | FAILED',
    retry_count INT NOT NULL DEFAULT 0 COMMENT 'Số lần retry gửi Kafka',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT 'Ngày tạo',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Ngày cập nhật cuối',
    INDEX idx_outbox_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Transactional outbox cho Kafka event publishing';

-- =============================================================================
-- 4. DỮ LIỆU KHỞI TẠO MẪU (Default Mock Data)
-- =============================================================================
INSERT INTO cameras (code, name, status, fps, lat, recon, started_at, resolution, location, rtsp_url, is_active) VALUES
('CAM-01', 'Camera Cổng Chính', 'OK', 30, 15, 0, CURRENT_TIMESTAMP, 'RES_1080P', 'Tầng 1 - Cổng chính ra vào', 'rtsp://localhost:8554/cam01', 1),
('CAM-02', 'Camera Hành Lang A', 'OK', 24, 22, 0, CURRENT_TIMESTAMP, 'RES_720P', 'Tầng 2 - Lối đi khu văn phòng', 'rtsp://localhost:8554/cam02', 1),
('CAM-03', 'Camera Xưởng Sản Xuất', 'WARN', 15, 85, 3, CURRENT_TIMESTAMP, 'RES_1080P', 'Tầng 1 - Khu máy CNC', 'rtsp://localhost:8554/cam03', 1),
('CAM-04', 'Camera Kho Vật Tư', 'ERR', 0, 0, 5, NULL, 'RES_480P', 'Nhà kho số 2 - Cửa nhập hàng', 'rtsp://localhost:8554/cam04', 1);

-- Nhật ký ban đầu cho các camera mẫu
INSERT INTO camera_logs (camera_id, timestamp, message) VALUES
('CAM-01', DATE_SUB(NOW(), INTERVAL 1 HOUR), 'Camera đã được đăng ký vào hệ thống'),
('CAM-01', DATE_SUB(NOW(), INTERVAL 50 MINUTE), 'Bắt đầu thiết lập kết nối RTSP...'),
('CAM-01', DATE_SUB(NOW(), INTERVAL 45 MINUTE), 'Kết nối thành công'),

('CAM-02', DATE_SUB(NOW(), INTERVAL 1 HOUR), 'Camera đã được đăng ký vào hệ thống'),
('CAM-02', DATE_SUB(NOW(), INTERVAL 55 MINUTE), 'Bắt đầu thiết lập kết nối RTSP...'),
('CAM-02', DATE_SUB(NOW(), INTERVAL 50 MINUTE), 'Kết nối thành công'),

('CAM-03', DATE_SUB(NOW(), INTERVAL 1 HOUR), 'Camera đã được đăng ký vào hệ thống'),
('CAM-03', DATE_SUB(NOW(), INTERVAL 40 MINUTE), 'Mất kết nối — Không nhận được frame'),
('CAM-03', DATE_SUB(NOW(), INTERVAL 39 MINUTE), 'Thử kết nối lại tự động — Lần 1'),
('CAM-03', DATE_SUB(NOW(), INTERVAL 38 MINUTE), 'Thử kết nối lại tự động — Lần 2'),
('CAM-03', DATE_SUB(NOW(), INTERVAL 37 MINUTE), 'Thử kết nối lại tự động — Lần 3'),
('CAM-03', DATE_SUB(NOW(), INTERVAL 36 MINUTE), 'Kết nối được thiết lập lại (Độ trễ cao)'),

('CAM-04', DATE_SUB(NOW(), INTERVAL 1 HOUR), 'Camera đã được đăng ký vào hệ thống'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 30 MINUTE), 'Mất kết nối — Không nhận được frame'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 29 MINUTE), 'Thử kết nối lại tự động — Lần 1'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 28 MINUTE), 'Thử kết nối lại tự động — Lần 2'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 27 MINUTE), 'Thử kết nối lại tự động — Lần 3'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 26 MINUTE), 'Thử kết nối lại tự động — Lần 4'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 25 MINUTE), 'Thử kết nối lại tự động — Lần 5'),
('CAM-04', DATE_SUB(NOW(), INTERVAL 24 MINUTE), 'Kết nối thất bại liên tiếp. Chuyển sang trạng thái sự cố.');

-- Dữ liệu khởi tạo mẫu cho bảng warnings
INSERT INTO warnings (camera_id, warning_type, severity, message, is_acknowledged, is_active) VALUES
('CAM-03', 'HIGH_LATENCY', 'MEDIUM', 'Độ trễ tín hiệu vượt ngưỡng 80ms (hiện tại: 85ms)', 1, 1),
('CAM-04', 'STREAM_DIED', 'CRITICAL', 'Luồng stream ngừng hoạt động sau 5 lần thử kết nối lại', 0, 1),
('CAM-04', 'CONNECTION_LOST', 'HIGH', 'Mất kết nối RTSP — Không nhận được frame từ nguồn', 0, 1),
('CAM-04', 'RECONNECT_FAILED', 'CRITICAL', 'Kết nối lại thất bại liên tiếp 5 lần', 0, 1);
