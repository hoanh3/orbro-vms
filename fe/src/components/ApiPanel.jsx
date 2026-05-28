import React from 'react';

export default function ApiPanel({ isOpen, onClose }) {
  if (!isOpen) return null;

  const endpoints = [
    { method: 'GET', path: '/api/cameras', desc: 'Lấy danh sách cấu hình và trạng thái của tất cả camera.' },
    { method: 'POST', path: '/api/cameras', desc: 'Đăng ký camera mới vào hệ thống quản lý.' },
    { method: 'GET', path: '/api/cameras/{id}', desc: 'Xem chi tiết cấu hình và chỉ số cụ thể của camera theo ID.' },
    { method: 'PUT', path: '/api/cameras/{id}', desc: 'Cập nhật tham số cấu hình (tên, độ phân giải, FPS) của camera.' },
    { method: 'DELETE', path: '/api/cameras/{id}', desc: 'Gỡ bỏ camera khỏi hệ thống điều khiển.' },
    { method: 'GET', path: '/api/cameras/{id}/status', desc: 'Kiểm tra trạng thái stream kết nối thời gian thực.' }
  ];

  return (
    <div className="modal-wrap" onClick={onClose}>
      <div className="modal" style={{ width: '450px' }} onClick={(e) => e.stopPropagation()}>
        <div className="modal-title" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span>API Quản lý Camera RTSP</span>
          <span className="drawer-close" onClick={onClose} style={{ padding: '2px 6px' }}>
            <i className="ti ti-x" style={{ fontSize: '15px' }} aria-hidden="true"></i>
          </span>
        </div>
        
        <div className="api-list" style={{ maxHeight: '350px', overflowY: 'auto', paddingRight: '4px' }}>
          {endpoints.map((ep, index) => {
            const methodClass = `method-${ep.method.toLowerCase()}`;
            return (
              <div className="api-item" key={index}>
                <div className="api-endpoint">
                  <span className={methodClass}>{ep.method}</span>
                  <span style={{ color: 'var(--color-text-primary)' }}>{ep.path}</span>
                </div>
                <div className="api-desc">{ep.desc}</div>
              </div>
            );
          })}
        </div>
        
        <div className="modal-actions" style={{ marginTop: '16px' }}>
          <button className="btn-cancel" onClick={onClose}>Đóng</button>
        </div>
      </div>
    </div>
  );
}
