import React from 'react';

export default function AlertsModal({ isOpen, onClose, alertCameras, onReconnectCamera }) {
  if (!isOpen) return null;

  return (
    <div className="modal-wrap" onClick={onClose}>
      <div className="modal" style={{ width: '400px' }} onClick={(e) => e.stopPropagation()}>
        <div className="modal-title" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--color-text-danger)' }}>
            <i className="ti ti-alert-triangle" aria-hidden="true"></i>
            Danh sách sự cố camera
          </span>
          <span className="drawer-close" onClick={onClose} style={{ padding: '2px 6px' }}>
            <i className="ti ti-x" style={{ fontSize: '15px' }} aria-hidden="true"></i>
          </span>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginBottom: '16px' }}>
          {alertCameras.length === 0 ? (
            <div style={{ padding: '20px 0', textAlign: 'center', color: 'var(--color-text-secondary)' }}>
              <i className="ti ti-circle-check" style={{ fontSize: '24px', color: '#5DCAA5', marginBottom: '8px', display: 'block' }}></i>
              Không có sự cố nào được ghi nhận.
            </div>
          ) : (
            alertCameras.map((cam) => (
              <div 
                key={cam.id} 
                className="api-item" 
                style={{ borderLeft: '3px solid var(--color-text-danger)', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}
              >
                <div>
                  <div style={{ fontWeight: '600', color: '#fff', fontSize: '12px' }}>
                    {cam.id} — {cam.name}
                  </div>
                  <div style={{ fontSize: '11px', color: 'var(--color-text-secondary)', marginTop: '2px' }}>
                    Mất kết nối ({cam.recon} lần thử lại)
                  </div>
                  <div style={{ fontSize: '10px', color: 'var(--color-text-tertiary)' }}>
                    Khu vực: {cam.loc}
                  </div>
                </div>
                <button 
                  className="tbar-btn" 
                  style={{ padding: '4px 8px', fontSize: '11px', borderColor: 'var(--color-text-danger)', color: 'var(--color-text-danger)' }}
                  onClick={() => onReconnectCamera(cam.id)}
                >
                  <i className="ti ti-refresh spinning" style={{ fontSize: '10px' }} aria-hidden="true"></i> Thử lại
                </button>
              </div>
            ))
          )}
        </div>

        <div className="modal-actions">
          <button className="btn-cancel" onClick={onClose}>Đóng</button>
        </div>
      </div>
    </div>
  );
}
