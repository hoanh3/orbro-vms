import React, { useState } from 'react';

export default function AddModal({ isOpen, onClose, onSave }) {
  const [name, setName] = useState('');
  const [url, setUrl] = useState('');
  const [resolution, setResolution] = useState('1920x1080');
  const [fps, setFps] = useState('25');
  const [location, setLocation] = useState('');

  if (!isOpen) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    const newCamera = {
      name: name.trim() || 'Camera mới',
      url: url.trim(),
      res: resolution,
      fps: parseInt(fps),
      loc: location.trim() || 'Chưa xác định',
    };

    onSave(newCamera);
    
    // Reset form
    setName('');
    setUrl('');
    setResolution('1920x1080');
    setFps('25');
    setLocation('');
  };

  return (
    <div className="modal-wrap">
      <div className="modal">
        <div className="modal-title">Đăng ký camera RTSP</div>
        <form onSubmit={handleSubmit}>
          <div className="form-row">
            <label className="form-label">Tên camera</label>
            <input 
              type="text"
              className="form-input" 
              placeholder="VD: Camera cổng chính" 
              value={name}
              onChange={(e) => setName(e.target.value)}
              required
            />
          </div>
          
          <div className="form-row">
            <label className="form-label">RTSP URL</label>
            <input 
              type="text"
              className="form-input" 
              placeholder="rtsp://192.168.1.x:554/stream" 
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              required
            />
          </div>
          
          <div className="form-row-2">
            <div>
              <label className="form-label">Độ phân giải</label>
              <select 
                className="form-input"
                value={resolution}
                onChange={(e) => setResolution(e.target.value)}
              >
                <option>1920x1080</option>
                <option>1280x720</option>
                <option>640x480</option>
              </select>
            </div>
            <div>
              <label className="form-label">FPS</label>
              <select 
                className="form-input"
                value={fps}
                onChange={(e) => setFps(e.target.value)}
              >
                <option>25</option>
                <option>15</option>
                <option>30</option>
                <option>10</option>
              </select>
            </div>
          </div>
          
          <div className="form-row">
            <label className="form-label">Vị trí / Mô tả</label>
            <input 
              type="text"
              className="form-input" 
              placeholder="VD: Tầng 1 - Hành lang A"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
            />
          </div>
          
          <div className="modal-actions">
            <button type="button" className="btn-cancel" onClick={onClose}>
              Hủy
            </button>
            <button type="submit" className="btn-save">
              Đăng ký
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
