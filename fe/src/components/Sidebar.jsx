import React from 'react';
import { statusColors } from '../data/mockData';

export default function Sidebar({
  cameras,
  selectedCamIndex,
  onSelectCamera,
  activeTab,
  setActiveTab,
  warningsCount
}) {
  return (
    <div className="sidebar">
      <div className="sidebar-section">Điều hướng</div>

      <div
        className={`nav-item ${activeTab === 'live' ? 'active' : ''}`}
        onClick={() => setActiveTab('live')}
      >
        <i className="ti ti-layout-grid" aria-hidden="true"></i>
        Giám sát trực tiếp
      </div>

      <div
        className={`nav-item ${activeTab === 'manage' ? 'active' : ''}`}
        onClick={() => setActiveTab('manage')}
      >
        <i className="ti ti-database" aria-hidden="true"></i>
        Quản lý camera
        <span className="nav-badge" style={{ background: 'var(--color-background-info)', color: 'var(--color-text-info)' }}>{cameras.length}</span>
      </div>

      <div
        className={`nav-item ${activeTab === 'warnings' ? 'active' : ''}`}
        onClick={() => setActiveTab('warnings')}
      >
        <i className="ti ti-bell-ringing" aria-hidden="true"></i>
        Cảnh báo
        {warningsCount > 0 && (
          <span className="nav-badge" style={{ background: 'var(--color-background-danger)', color: 'var(--color-text-danger)' }}>
            {warningsCount}
          </span>
        )}
      </div>

      <div className="sidebar-section" style={{ marginTop: '16px' }}>
        Camera ({cameras.length})
      </div>

      <div className="cam-list">
        {cameras.map((c, i) => {
          const isSelected = selectedCamIndex === i;
          return (
            <div
              key={c.id}
              className={`cam-entry ${isSelected ? 'active' : ''}`}
              onClick={() => onSelectCamera(i)}
            >
              <span className={`cam-dot ${statusColors[c.status] || 'dot-off'}`}></span>
              <span className="cam-name">{c.name}</span>
              <span className="cam-fps">
                {c.status === 'ok' || c.status === 'warn' ? `${c.fps}fps` : '—'}
              </span>
            </div>
          );
        })}
      </div>

      <div className="sidebar-footer" />
    </div>
  );
}
