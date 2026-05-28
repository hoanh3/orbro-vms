export const initialCameras = [
  { id: 'CAM-01', name: 'Cổng chính', status: 'ok', fps: 25, lat: 38, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 1 - Sảnh vào' },
  { id: 'CAM-02', name: 'Bãi đỗ xe', status: 'ok', fps: 15, lat: 55, recon: 1, uptime: '4h 12m', res: '1280×720', loc: 'Ngoài trời - B1' },
  { id: 'CAM-03', name: 'Kho A', status: 'err', fps: 0, lat: 0, recon: 4, uptime: '0m 38s', res: '1920×1080', loc: 'Tầng B1 - Kho' },
  { id: 'CAM-04', name: 'Hành lang', status: 'ok', fps: 25, lat: 42, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 2 - Hành lang' },
  { id: 'CAM-05', name: 'Thang máy', status: 'warn', fps: 12, lat: 120, recon: 2, uptime: '2h 05m', res: '1280×720', loc: 'Tầng 1–5' },
  { id: 'CAM-06', name: 'Phòng họp', status: 'ok', fps: 25, lat: 35, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 3 - Room 301' },
  { id: 'CAM-07', name: 'Cổng sau', status: 'ok', fps: 15, lat: 48, recon: 0, uptime: '3h 44m', res: '1280×720', loc: 'Ngoài trời - Cổng sau' },
  { id: 'CAM-08', name: 'Server room', status: 'ok', fps: 25, lat: 29, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 4 - Phòng IT' },
  { id: 'CAM-09', name: 'Lối thoát', status: 'ok', fps: 15, lat: 52, recon: 0, uptime: '4h 12m', res: '1280×720', loc: 'Tầng 1 - Lối thoát hiểm' },
  { id: 'CAM-10', name: 'Sân thượng', status: 'err', fps: 0, lat: 0, recon: 7, uptime: '0m 12s', res: '1920×1080', loc: 'Tầng 6 - Sân thượng' },
  { id: 'CAM-11', name: 'Nhà ăn', status: 'ok', fps: 25, lat: 41, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 2 - Nhà ăn' },
  { id: 'CAM-12', name: 'Phòng bảo vệ', status: 'ok', fps: 25, lat: 33, recon: 0, uptime: '4h 12m', res: '1920×1080', loc: 'Tầng 1 - Phòng bảo vệ' },
];

export const initialLogs = {
  'CAM-03': ['13:42 — Mất kết nối', '13:43 — Thử kết nối lại lần 4', '13:44 — Đang thử lại...'],
  'CAM-05': ['12:10 — FPS giảm còn 12', '12:15 — Độ trễ tăng cao', '13:01 — Kết nối lại lần 2'],
  'CAM-10': ['13:55 — Mất kết nối', '13:55 — Thử kết nối lại...', '13:56 — Lần 7 thất bại'],
};

export const statusColors = {
  ok: 'dot-ok',
  warn: 'dot-warn',
  err: 'dot-err',
  off: 'dot-off',
};

export const pillClass = {
  ok: 'pill-ok',
  warn: 'pill-warn',
  err: 'pill-err',
  off: 'pill-off',
};

export const pillLabel = {
  ok: 'Kết nối',
  warn: 'Độ trễ cao',
  err: 'Mất kết nối',
  off: 'Tắt',
};
