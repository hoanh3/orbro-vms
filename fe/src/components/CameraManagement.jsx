import React, { useState, useMemo } from 'react';

const statusLabels = { ok: 'Hoạt động', warn: 'Cảnh báo', err: 'Lỗi', off: 'Tắt' };
const statusClasses = { ok: 'pill-ok', warn: 'pill-warn', err: 'pill-err', off: 'pill-off' };

const emptyForm = {
  name: '',
  rtspUrl: '',
  resolution: '1920x1080',
  fps: 25,
  location: '',
};

export default function CameraManagement({ cameras, onAddCamera, onUpdateCamera, onDeleteCamera }) {
  const [search, setSearch] = useState('');
  const [sortField, setSortField] = useState('name');
  const [sortDir, setSortDir] = useState('asc');

  // Modal state
  const [modalMode, setModalMode] = useState(null); // 'add' | 'edit' | null
  const [editingCamera, setEditingCamera] = useState(null);
  const [form, setForm] = useState({ ...emptyForm });

  // Delete confirmation
  const [deleteTarget, setDeleteTarget] = useState(null);

  // Filtered & sorted cameras
  const filtered = useMemo(() => {
    const q = search.toLowerCase().trim();
    let list = cameras;
    if (q) {
      list = cameras.filter(c =>
        c.name?.toLowerCase().includes(q) ||
        c.id?.toLowerCase().includes(q) ||
        c.loc?.toLowerCase().includes(q) ||
        c.rtspUrl?.toLowerCase().includes(q)
      );
    }
    return [...list].sort((a, b) => {
      const av = (a[sortField] || '').toString().toLowerCase();
      const bv = (b[sortField] || '').toString().toLowerCase();
      if (av < bv) return sortDir === 'asc' ? -1 : 1;
      if (av > bv) return sortDir === 'asc' ? 1 : -1;
      return 0;
    });
  }, [cameras, search, sortField, sortDir]);

  const handleSort = (field) => {
    if (sortField === field) {
      setSortDir(d => d === 'asc' ? 'desc' : 'asc');
    } else {
      setSortField(field);
      setSortDir('asc');
    }
  };

  const sortIcon = (field) => {
    if (sortField !== field) return <i className="ti ti-arrows-sort" style={{ fontSize: 12, opacity: 0.3 }} />;
    return sortDir === 'asc'
      ? <i className="ti ti-sort-ascending" style={{ fontSize: 12 }} />
      : <i className="ti ti-sort-descending" style={{ fontSize: 12 }} />;
  };

  // Open add modal
  const openAdd = () => {
    setForm({ ...emptyForm });
    setEditingCamera(null);
    setModalMode('add');
  };

  // Open edit modal
  const openEdit = (cam) => {
    setForm({
      name: cam.name || '',
      rtspUrl: cam.rtspUrl || '',
      resolution: cam.res || '1920x1080',
      fps: cam.fps || 25,
      location: cam.loc || '',
    });
    setEditingCamera(cam);
    setModalMode('edit');
  };

  const closeModal = () => {
    setModalMode(null);
    setEditingCamera(null);
    setForm({ ...emptyForm });
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    if (modalMode === 'add') {
      onAddCamera({
        name: form.name.trim() || 'Camera mới',
        rtspUrl: form.rtspUrl.trim(),
        res: form.resolution,
        fps: parseInt(form.fps),
        loc: form.location.trim() || 'Chưa xác định',
      });
    } else if (modalMode === 'edit' && editingCamera) {
      onUpdateCamera(editingCamera.id, {
        name: form.name.trim(),
        rtspUrl: form.rtspUrl.trim(),
        res: form.resolution,
        fps: parseInt(form.fps),
        loc: form.location.trim(),
      });
    }
    closeModal();
  };

  const confirmDelete = () => {
    if (deleteTarget) {
      onDeleteCamera(deleteTarget.id);
      setDeleteTarget(null);
    }
  };

  return (
    <div className="cam-mgmt">
      {/* Header */}
      <div className="cam-mgmt-header">
        <div className="cam-mgmt-title-group">
          <h2 className="cam-mgmt-title">
            <i className="ti ti-video" aria-hidden="true" />
            Quản lý camera
          </h2>
          <span className="cam-mgmt-count">{cameras.length} camera</span>
        </div>
        <div className="cam-mgmt-actions">
          <div className="cam-mgmt-search">
            <i className="ti ti-search" aria-hidden="true" />
            <input
              type="text"
              placeholder="Tìm kiếm camera..."
              value={search}
              onChange={e => setSearch(e.target.value)}
              id="camera-search-input"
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
          <button className="cam-mgmt-add-btn" onClick={openAdd} id="add-camera-btn">
            <i className="ti ti-plus" aria-hidden="true" />
            Thêm camera
          </button>
        </div>
      </div>

      {/* Table */}
      <div className="cam-mgmt-table-wrap">
        <table className="cam-mgmt-table" id="camera-table">
          <thead>
            <tr>
              <th className="th-sortable" onClick={() => handleSort('name')}>
                Tên camera {sortIcon('name')}
              </th>
              <th className="th-sortable" onClick={() => handleSort('rtspUrl')}>
                RTSP Stream {sortIcon('rtspUrl')}
              </th>
              <th className="th-sortable" onClick={() => handleSort('loc')}>
                Vị trí {sortIcon('loc')}
              </th>
              <th className="th-sortable" onClick={() => handleSort('res')}>
                Phân giải {sortIcon('res')}
              </th>
              <th className="th-sortable" onClick={() => handleSort('fps')}>
                FPS {sortIcon('fps')}
              </th>
              <th className="th-sortable" onClick={() => handleSort('status')}>
                Trạng thái {sortIcon('status')}
              </th>
              <th>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan="7" className="cam-mgmt-empty">
                  <i className="ti ti-camera-off" />
                  <span>{search ? 'Không tìm thấy camera phù hợp' : 'Chưa có camera nào'}</span>
                </td>
              </tr>
            ) : (
              filtered.map((cam) => (
                <tr key={cam.id} className="cam-mgmt-row">
                  <td>
                    <div className="cam-mgmt-name-cell">
                      <span className={`cam-dot-sm ${cam.status === 'ok' ? 'dot-ok' : cam.status === 'warn' ? 'dot-warn' : cam.status === 'err' ? 'dot-err' : 'dot-off'}`} />
                      <div>
                        <div className="cam-mgmt-name">{cam.name}</div>
                        <div className="cam-mgmt-id">{cam.id}</div>
                      </div>
                    </div>
                  </td>
                  <td>
                    <span className="cam-mgmt-url">{cam.rtspUrl || '—'}</span>
                  </td>
                  <td>
                    <span className="cam-mgmt-location">
                      <i className="ti ti-map-pin" style={{ fontSize: 12 }} />
                      {cam.loc || cam.location || '—'}
                    </span>
                  </td>
                  <td>
                    <span className="cam-mgmt-res">{cam.res || cam.resolution || '—'}</span>
                  </td>
                  <td>
                    <span className="cam-mgmt-fps-val">{cam.fps || '—'} fps</span>
                  </td>
                  <td>
                    <span className={`cam-mgmt-status ${statusClasses[cam.status] || 'pill-off'}`}>
                      {statusLabels[cam.status] || 'Không rõ'}
                    </span>
                  </td>
                  <td>
                    <div className="cam-mgmt-actions-cell">
                      <button
                        className="cam-mgmt-action-btn cam-mgmt-edit-btn"
                        title="Chỉnh sửa"
                        onClick={() => openEdit(cam)}
                        id={`edit-camera-${cam.id}`}
                      >
                        <i className="ti ti-pencil" />
                      </button>
                      <button
                        className="cam-mgmt-action-btn cam-mgmt-delete-btn"
                        title="Xóa"
                        onClick={() => setDeleteTarget(cam)}
                        id={`delete-camera-${cam.id}`}
                      >
                        <i className="ti ti-trash" />
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Results summary */}
      <div className="cam-mgmt-footer">
        <span className="cam-mgmt-results">
          {search
            ? `Hiển thị ${filtered.length} / ${cameras.length} camera`
            : `Tổng cộng ${cameras.length} camera`}
        </span>
      </div>

      {/* Add/Edit Modal */}
      {modalMode && (
        <div className="modal-wrap" onClick={(e) => e.target === e.currentTarget && closeModal()}>
          <div className="modal" style={{ width: 420 }}>
            <div className="modal-title">
              {modalMode === 'add' ? (
                <><i className="ti ti-plus" style={{ color: 'var(--color-text-info)' }} /> Thêm camera mới</>
              ) : (
                <><i className="ti ti-pencil" style={{ color: 'var(--color-text-warning)' }} /> Chỉnh sửa camera</>
              )}
            </div>
            <form onSubmit={handleSubmit}>
              <div className="form-row">
                <label className="form-label">Tên camera *</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="VD: Camera cổng chính"
                  value={form.name}
                  onChange={e => setForm(f => ({ ...f, name: e.target.value }))}
                  required
                  id="form-camera-name"
                />
              </div>

              <div className="form-row">
                <label className="form-label">RTSP URL *</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="rtsp://192.168.1.x:554/stream"
                  value={form.rtspUrl}
                  onChange={e => setForm(f => ({ ...f, rtspUrl: e.target.value }))}
                  required
                  id="form-camera-url"
                />
              </div>

              <div className="form-row-2">
                <div>
                  <label className="form-label">Độ phân giải</label>
                  <select
                    className="form-input"
                    value={form.resolution}
                    onChange={e => setForm(f => ({ ...f, resolution: e.target.value }))}
                    id="form-camera-resolution"
                  >
                    <option>1920x1080</option>
                    <option>1280x720</option>
                    <option>640x480</option>
                    <option>3840x2160</option>
                  </select>
                </div>
                <div>
                  <label className="form-label">FPS</label>
                  <select
                    className="form-input"
                    value={form.fps}
                    onChange={e => setForm(f => ({ ...f, fps: e.target.value }))}
                    id="form-camera-fps"
                  >
                    <option value="10">10</option>
                    <option value="15">15</option>
                    <option value="25">25</option>
                    <option value="30">30</option>
                    <option value="60">60</option>
                  </select>
                </div>
              </div>

              <div className="form-row">
                <label className="form-label">Vị trí / Mô tả</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="VD: Tầng 1 - Hành lang A"
                  value={form.location}
                  onChange={e => setForm(f => ({ ...f, location: e.target.value }))}
                  id="form-camera-location"
                />
              </div>

              <div className="modal-actions">
                <button type="button" className="btn-cancel" onClick={closeModal}>
                  Hủy
                </button>
                <button type="submit" className="btn-save" id="form-camera-submit">
                  {modalMode === 'add' ? 'Thêm camera' : 'Cập nhật'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Delete Confirmation */}
      {deleteTarget && (
        <div className="modal-wrap" onClick={(e) => e.target === e.currentTarget && setDeleteTarget(null)}>
          <div className="modal cam-mgmt-delete-modal">
            <div className="cam-mgmt-delete-icon">
              <i className="ti ti-alert-triangle" />
            </div>
            <div className="cam-mgmt-delete-title">Xác nhận xóa camera</div>
            <div className="cam-mgmt-delete-desc">
              Bạn có chắc chắn muốn xóa camera <strong>{deleteTarget.name}</strong>?
              <br />Hành động này không thể hoàn tác.
            </div>
            <div className="modal-actions" style={{ justifyContent: 'center' }}>
              <button className="btn-cancel" onClick={() => setDeleteTarget(null)}>
                Hủy bỏ
              </button>
              <button className="btn-delete-confirm" onClick={confirmDelete} id="confirm-delete-btn">
                <i className="ti ti-trash" />
                Xóa camera
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
