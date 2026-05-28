import React, { useState, useMemo } from 'react';

const severityLabels = { low: 'Thấp', medium: 'Trung bình', high: 'Cao', critical: 'Nguy hiểm' };
const severityClasses = { low: 'pill-low', medium: 'pill-medium', high: 'pill-high', critical: 'pill-critical' };
const warningTypeLabels = {
  stream_died: 'Luồng stream chết',
  high_latency: 'Độ trễ cao',
  connection_lost: 'Mất kết nối',
  reconnect_failed: 'Kết nối lại thất bại',
  ffmpeg_error: 'Lỗi FFmpeg',
  rtsp_timeout: 'RTSP timeout',
  system_overload: 'Hệ thống quá tải',
};

const severityColors = {
  low: '#8b949e',
  medium: '#fac775',
  high: '#f09595',
  critical: '#e24b4a',
};

function formatTime(dateStr) {
  if (!dateStr) return '—';
  const d = new Date(dateStr);
  const now = new Date();
  const diff = Math.floor((now - d) / 1000);
  if (diff < 60) return `${diff}s trước`;
  if (diff < 3600) return `${Math.floor(diff / 60)}p trước`;
  if (diff < 86400) return `${Math.floor(diff / 3600)}h trước`;
  return d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: '2-digit' });
}

export default function WarningsPage({ warnings, onAcknowledge, onAcknowledgeAll, onDelete, onReconnectCamera, onRefresh }) {
  const [search, setSearch] = useState('');
  const [ackFilter, setAckFilter] = useState('all'); // 'all' | 'unacknowledged' | 'acknowledged'
  const [sevFilter, setSevFilter] = useState('all'); // 'all' | severity values
  const [sortField, setSortField] = useState('createdAt');
  const [sortDir, setSortDir] = useState('desc');
  const [deleteTarget, setDeleteTarget] = useState(null);

  const filtered = useMemo(() => {
    let list = warnings || [];
    const q = search.toLowerCase().trim();
    if (q) {
      list = list.filter(w =>
        (w.cameraId || '').toLowerCase().includes(q) ||
        (w.message || '').toLowerCase().includes(q) ||
        (w.warningType || '').toLowerCase().includes(q)
      );
    }
    if (ackFilter === 'unacknowledged') list = list.filter(w => !w.acknowledged);
    else if (ackFilter === 'acknowledged') list = list.filter(w => w.acknowledged);
    if (sevFilter !== 'all') list = list.filter(w => w.severity === sevFilter);

    return [...list].sort((a, b) => {
      let av, bv;
      if (sortField === 'createdAt') {
        av = new Date(a.createdAt || 0).getTime();
        bv = new Date(b.createdAt || 0).getTime();
        if (av < bv) return sortDir === 'asc' ? -1 : 1;
        if (av > bv) return sortDir === 'asc' ? 1 : -1;
        return 0;
      }
      av = (a[sortField] || '').toString().toLowerCase();
      bv = (b[sortField] || '').toString().toLowerCase();
      if (av < bv) return sortDir === 'asc' ? -1 : 1;
      if (av > bv) return sortDir === 'asc' ? 1 : -1;
      return 0;
    });
  }, [warnings, search, ackFilter, sevFilter, sortField, sortDir]);

  const handleSort = (field) => {
    if (sortField === field) setSortDir(d => d === 'asc' ? 'desc' : 'asc');
    else { setSortField(field); setSortDir('asc'); }
  };

  const sortIcon = (field) => {
    if (sortField !== field) return <i className="ti ti-arrows-sort" style={{ fontSize: 12, opacity: 0.3 }} />;
    return sortDir === 'asc'
      ? <i className="ti ti-sort-ascending" style={{ fontSize: 12 }} />
      : <i className="ti ti-sort-descending" style={{ fontSize: 12 }} />;
  };

  const unacknowledgedCount = (warnings || []).filter(w => !w.acknowledged).length;
  const canAckAll = unacknowledgedCount > 0;

  const confirmDelete = () => {
    if (deleteTarget) {
      onDelete(deleteTarget.id);
      setDeleteTarget(null);
    }
  };

  return (
    <div className="cam-mgmt">
      {/* Header */}
      <div className="cam-mgmt-header">
        <div className="cam-mgmt-title-group">
          <h2 className="cam-mgmt-title">
            <i className="ti ti-bell-ringing" aria-hidden="true" style={{ color: 'var(--color-text-danger)' }} />
            Quản lý cảnh báo
          </h2>
          <span className="cam-mgmt-count">{warnings ? warnings.length : 0} cảnh báo</span>
          {unacknowledgedCount > 0 && (
            <span className="warn-badge-unack">{unacknowledgedCount} chưa xử lý</span>
          )}
        </div>

        <div className="cam-mgmt-actions">
          {/* Search */}
          <div className="cam-mgmt-search">
            <i className="ti ti-search" aria-hidden="true" />
            <input
              type="text"
              placeholder="Tìm kiếm cảnh báo..."
              value={search}
              onChange={e => setSearch(e.target.value)}
            />
            {search && (
              <i
                className="ti ti-x cam-mgmt-search-clear"
                onClick={() => setSearch('')}
                role="button"
                aria-label="Xóa tìm kiếm"
              />
            )}
          </div>

          {/* Acknowledge all */}
          <button
            className="warn-ack-all-btn"
            onClick={onAcknowledgeAll}
            disabled={!canAckAll}
            title="Xác nhận tất cả cảnh báo"
          >
            <i className="ti ti-check" aria-hidden="true" />
            Xác nhận tất cả
          </button>

          {/* Refresh */}
          <button
            className="tbar-btn"
            onClick={onRefresh}
            title="Làm mới danh sách"
          >
            <i className="ti ti-refresh" aria-hidden="true" />
          </button>
        </div>

        {/* Filter row */}
        <div className="warn-filter-row">
          {/* Ack status filter tabs */}
          <div className="warn-ack-tabs">
            <button
              className={`warn-ack-tab ${ackFilter === 'all' ? 'active' : ''}`}
              onClick={() => setAckFilter('all')}
            >
              Tất cả
            </button>
            <button
              className={`warn-ack-tab ${ackFilter === 'unacknowledged' ? 'active' : ''}`}
              onClick={() => setAckFilter('unacknowledged')}
            >
              Chưa xác nhận
              {unacknowledgedCount > 0 && (
                <span className="warn-tab-count">{unacknowledgedCount}</span>
              )}
            </button>
            <button
              className={`warn-ack-tab ${ackFilter === 'acknowledged' ? 'active' : ''}`}
              onClick={() => setAckFilter('acknowledged')}
            >
              Đã xác nhận
            </button>
          </div>

          {/* Severity filter chips */}
          <div className="warn-sev-chips">
            {['all', 'low', 'medium', 'high', 'critical'].map(sev => (
              <button
                key={sev}
                className={`warn-sev-chip ${sevFilter === sev ? 'active' : ''}`}
                onClick={() => setSevFilter(sev)}
                style={sev !== 'all' && sevFilter === sev ? {
                  background: `${severityColors[sev]}22`,
                  borderColor: severityColors[sev],
                  color: severityColors[sev],
                } : {}}
              >
                {sev === 'all' ? 'Tất cả mức' : severityLabels[sev]}
              </button>
            ))}
          </div>
        </div>
      </div>

      {/* Table */}
      <div className="cam-mgmt-table-wrap">
        <table className="cam-mgmt-table">
          <thead>
            <tr>
              <th style={{ width: 100 }}>Mức độ</th>
              <th style={{ width: 120 }}>Camera</th>
              <th style={{ width: 160 }}>Loại cảnh báo</th>
              <th>Nội dung</th>
              <th
                className="th-sortable"
                onClick={() => handleSort('createdAt')}
                style={{ width: 120 }}
              >
                Thời gian {sortIcon('createdAt')}
              </th>
              <th style={{ width: 150 }}>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan="6" className="cam-mgmt-empty">
                  <i className="ti ti-bell-off" />
                  <span>{search || ackFilter !== 'all' || sevFilter !== 'all' ? 'Không tìm thấy cảnh báo phù hợp' : 'Không có cảnh báo nào'}</span>
                </td>
              </tr>
            ) : (
              filtered.map((w) => (
                <tr key={w.id} className={`cam-mgmt-row ${w.acknowledged ? 'warn-row-acked' : ''}`}>
                  <td>
                    <span
                      className={`warn-sev-badge ${severityClasses[w.severity] || 'pill-medium'}`}
                      style={w.severity !== 'all' ? {
                        borderColor: `${severityColors[w.severity]}44`,
                        color: severityColors[w.severity],
                        background: `${severityColors[w.severity]}18`,
                      } : {}}
                    >
                      <span
                        className="warn-sev-dot"
                        style={{ background: severityColors[w.severity] || '#8b949e' }}
                      />
                      {severityLabels[w.severity] || '—'}
                    </span>
                  </td>
                  <td>
                    <span className="warn-camera-id">{w.cameraId || <em style={{ color: 'var(--color-text-tertiary)', fontStyle: 'normal' }}>Hệ thống</em>}</span>
                  </td>
                  <td>
                    <span className="warn-type-label">{warningTypeLabels[w.warningType] || w.warningType || '—'}</span>
                  </td>
                  <td>
                    <span className="warn-message" title={w.message}>{w.message || '—'}</span>
                  </td>
                  <td>
                    <span className="warn-time">{formatTime(w.createdAt)}</span>
                  </td>
                  <td>
                    <div className="cam-mgmt-actions-cell">
                      {w.cameraId && !w.acknowledged && (
                        <button
                          className="cam-mgmt-action-btn warn-reconnect-btn"
                          title="Kết nối lại camera"
                          onClick={() => onReconnectCamera(w.cameraId)}
                        >
                          <i className="ti ti-refresh" style={{ fontSize: 13 }} />
                        </button>
                      )}
                      {!w.acknowledged && (
                        <button
                          className="cam-mgmt-action-btn warn-ack-btn"
                          title="Xác nhận đã xử lý"
                          onClick={() => onAcknowledge(w.id)}
                        >
                          <i className="ti ti-check" style={{ fontSize: 13 }} />
                        </button>
                      )}
                      <button
                        className="cam-mgmt-action-btn cam-mgmt-delete-btn"
                        title="Xóa cảnh báo"
                        onClick={() => setDeleteTarget(w)}
                      >
                        <i className="ti ti-trash" style={{ fontSize: 13 }} />
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Footer */}
      <div className="cam-mgmt-footer">
        <span className="cam-mgmt-results">
          {search || ackFilter !== 'all' || sevFilter !== 'all'
            ? `Hiển thị ${filtered.length} / ${warnings ? warnings.length : 0} cảnh báo`
            : `Tổng cộng ${warnings ? warnings.length : 0} cảnh báo`}
        </span>
      </div>

      {/* Delete Confirmation */}
      {deleteTarget && (
        <div className="modal-wrap" onClick={(e) => e.target === e.currentTarget && setDeleteTarget(null)}>
          <div className="modal cam-mgmt-delete-modal">
            <div className="cam-mgmt-delete-icon">
              <i className="ti ti-alert-triangle" />
            </div>
            <div className="cam-mgmt-delete-title">Xóa cảnh báo</div>
            <div className="cam-mgmt-delete-desc">
              Bạn có chắc chắn muốn xóa cảnh báo này?
              <br />
              <strong style={{ color: severityColors[deleteTarget.severity] || 'inherit' }}>
                [{severityLabels[deleteTarget.severity]}] {deleteTarget.message}
              </strong>
            </div>
            <div className="modal-actions" style={{ justifyContent: 'center' }}>
              <button className="btn-cancel" onClick={() => setDeleteTarget(null)}>
                Hủy bỏ
              </button>
              <button className="btn-delete-confirm" onClick={confirmDelete}>
                <i className="ti ti-trash" />
                Xóa cảnh báo
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}