import React, { useState, useEffect } from 'react';
import { pillLabel } from '../data/mockData';

const RESOLUTION_OPTIONS = ['640x480', '1280x720', '1920x1080', '3840x2160'];

export default function DetailDrawer({
  camera,
  onClose,
  onUpdateFps,
  onUpdateResolution,
  cameraLogs
}) {
  // Local state to keep track of the displayed camera data during close transitions
  const [activeCam, setActiveCam] = useState(null);
  // Local state for the FPS slider
  const [sliderFps, setSliderFps] = useState(25);
  // Local state for resolution selector
  const [sliderRes, setSliderRes] = useState('1920x1080');

  useEffect(() => {
    if (camera) {
      setActiveCam(camera);
      setSliderFps(camera.fps || 25);
      setSliderRes(camera.res || '1920x1080');
    }
  }, [camera]);

  if (!activeCam) return <div className="detail-drawer"></div>;

  const isOpen = !!camera;
  const statusColor = activeCam.status === 'ok' ? '#5DCAA5' : activeCam.status === 'warn' ? '#FAC775' : '#F09595';
  const uptimeWidth = activeCam.status === 'ok' ? '95%' : activeCam.status === 'warn' ? '60%' : '8%';

  // Fallback logs
  const logsToRender = cameraLogs && cameraLogs.length > 0 
    ? cameraLogs 
    : ['14:12 — Kết nối thành công', '10:00 — Khởi động stream'];

  const handleApplyFps = () => {
    onUpdateFps(activeCam.id, sliderFps);
  };

  const handleApplyRes = () => {
    onUpdateResolution(activeCam.id, sliderRes);
  };

  return (
    <div className={`detail-drawer ${isOpen ? 'open' : ''}`}>
      <div className="drawer-head">
        <span className="drawer-head-title">
          {activeCam.id} — {activeCam.name}
        </span>
        <span className="drawer-close" onClick={onClose}>
          <i className="ti ti-x" style={{ fontSize: '15px' }} aria-hidden="true"></i>
        </span>
      </div>

      {/* Live Feed Preview */}
      <div className="drawer-preview">
        {activeCam.status !== 'err' ? (
          activeCam.streamUrl ? (
            <iframe
              src={activeCam.streamUrl}
              className="drawer-preview-iframe"
              allow="autoplay; encrypted-media"
              title={`Preview ${activeCam.id}`}
            />
          ) : (
            <div className="drawer-preview-error" style={{ opacity: 0.6 }}>
              <i className="ti ti-video" aria-hidden="true"></i>
              <span>Chưa có stream</span>
            </div>
          )
        ) : (
          <div className="drawer-preview-error">
            <i className="ti ti-wifi-off" aria-hidden="true"></i>
            <span>Mất kết nối camera</span>
          </div>
        )}
      </div>

      <div className="drawer-section">
        <div className="drawer-row">
          <span className="drawer-key">Trạng thái</span>
          <span className="drawer-val" style={{ color: statusColor }}>
            {pillLabel[activeCam.status]}
          </span>
        </div>
        <div className="drawer-row">
          <span className="drawer-key">FPS</span>
          <span className="drawer-val">{activeCam.fps ? `${activeCam.fps} fps` : '—'}</span>
        </div>
        <div className="drawer-row">
          <span className="drawer-key">Độ trễ</span>
          <span className="drawer-val">{activeCam.lat ? `${activeCam.lat}ms` : '—'}</span>
        </div>
        <div className="drawer-row">
          <span className="drawer-key">Độ phân giải</span>
          <span className="drawer-val">{activeCam.res}</span>
        </div>
        <div className="drawer-row">
          <span className="drawer-key">Kết nối lại</span>
          <span className="drawer-val">{activeCam.recon} lần</span>
        </div>
      </div>

      <div className="drawer-section">
        <div className="uptime-bar-wrap">
          <div className="drawer-row">
            <span className="drawer-key">Uptime</span>
            <span className="drawer-val">{activeCam.uptime}</span>
          </div>
          <div className="uptime-bar">
            <div className="uptime-fill" style={{ width: uptimeWidth }}></div>
          </div>
        </div>
      </div>

      {activeCam.status !== 'err' && (
        <div className="drawer-section">
          <div className="drawer-key" style={{ marginBottom: '4px' }}>
            Điều chỉnh FPS
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <input 
              type="range" 
              className="fps-slider" 
              min="1" 
              max="30" 
              value={sliderFps} 
              onChange={(e) => setSliderFps(parseInt(e.target.value))}
              style={{ flex: 1 }}
            />
            <span style={{ fontSize: '12px', fontWeight: '600', minWidth: '32px', textAlign: 'right' }}>
              {sliderFps}
            </span>
          </div>
          <button className="apply-btn" onClick={handleApplyFps} style={{ width: '100%' }}>
            Áp dụng ngay
          </button>
        </div>
      )}

      {activeCam.status !== 'err' && (
        <div className="drawer-section">
          <div className="drawer-key" style={{ marginBottom: '4px' }}>
            Điều chỉnh độ phân giải
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <select
              className="res-select"
              value={sliderRes}
              onChange={(e) => setSliderRes(e.target.value)}
              style={{ flex: 1 }}
            >
              {RESOLUTION_OPTIONS.map(opt => (
                <option key={opt} value={opt}>{opt}</option>
              ))}
            </select>
          </div>
          <button className="apply-btn" onClick={handleApplyRes} style={{ width: '100%', marginTop: '8px' }}>
            Áp dụng ngay
          </button>
        </div>
      )}

      <div className="drawer-section" style={{ borderBottom: 'none', paddingBottom: '4px' }}>
        <div className="drawer-key" style={{ marginBottom: '6px' }}>
          Log gần nhất
        </div>
      </div>

      <div className="log-list">
        {logsToRender.map((log, index) => {
          let time = '';
          let content = '';
          if (typeof log === 'string') {
            const parts = log.split(' — ');
            time = parts[0];
            content = parts.slice(1).join(' — ');
          } else if (log && typeof log === 'object') {
            time = log.formattedTime || '';
            content = log.message || '';
          }
          return (
            <div className="log-item" key={index}>
              <span className="log-time">{time}</span>
              <span>{content}</span>
            </div>
          );
        })}
      </div>
    </div>
  );
}
