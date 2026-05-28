import React, { useState, useEffect, useCallback } from 'react';
import { pillClass, pillLabel } from '../data/mockData';

/**
 * Hook lấy URL WebRTC từ Assign Service.
 * Gọi GET /play/{cameraCode} → nhận { url } → dùng làm src cho iframe.
 */
function useStreamUrl(cameraCode, isActive) {
  const [streamUrl, setStreamUrl] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (!cameraCode || !isActive) {
      setStreamUrl(null);
      return;
    }

    let cancelled = false;
    setLoading(true);
    setError(null);

    fetch(`/play/${cameraCode}`)
      .then(res => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then(data => {
        if (!cancelled) {
          setStreamUrl(data.url || null);
          setLoading(false);
        }
      })
      .catch(err => {
        if (!cancelled) {
          console.error(`Failed to get stream URL for ${cameraCode}:`, err);
          setError(err.message);
          setLoading(false);
        }
      });

    return () => { cancelled = true; };
  }, [cameraCode, isActive]);

  return { streamUrl, loading, error };
}

/**
 * Component hiển thị 1 ô camera trong lưới.
 * Tự động gọi /play/{id} khi camera online để lấy URL SFU node.
 */
function CameraCell({ camera, globalIndex, isSelected, onSelectCamera, onReconnectCamera }) {
  const isErr = camera.status === 'err';
  const isWarn = camera.status === 'warn';
  const isRecording = camera.status === 'ok' && globalIndex % 3 === 0;
  const isOnline = !isErr && camera.status !== 'off';

  const { streamUrl, loading } = useStreamUrl(camera.id, isOnline);

  function statusIcon(s) {
    if (s === 'ok') return <i className="ti ti-circle-check" style={{ fontSize: '10px' }} aria-hidden="true"></i>;
    if (s === 'warn') return <i className="ti ti-alert-triangle" style={{ fontSize: '10px' }} aria-hidden="true"></i>;
    if (s === 'err') return <i className="ti ti-wifi-off" style={{ fontSize: '10px' }} aria-hidden="true"></i>;
    return null;
  }

  return (
    <div 
      key={camera.id}
      id={`cell-${globalIndex}`}
      className={`cell ${isErr ? 'error' : ''} ${isSelected ? 'selected' : ''}`}
      onClick={() => onSelectCamera(globalIndex)}
    >
      <div className="cell-bg"></div>
      {isOnline && streamUrl && (
        <iframe
          src={streamUrl}
          className="cell-video-iframe"
          allow="autoplay; encrypted-media"
          title={`Stream ${camera.id}`}
        />
      )}
      {isOnline && loading && (
        <div className="cell-loading">
          <i className="ti ti-loader spinning" style={{ fontSize: '24px' }} aria-hidden="true"></i>
        </div>
      )}
      {isOnline && <div className="cell-scan"></div>}
      <div className="cell-noise"></div>
      
      {isRecording && <div className="cell-rec"></div>}
      
      <div className="cell-overlay">
        <div className="cell-header">
          <span className="cell-id">{camera.id}</span>
          <span className={`cell-status-pill ${pillClass[camera.status] || 'pill-off'}`}>
            {statusIcon(camera.status)}
            {pillLabel[camera.status]}
          </span>
          <button
            className="cell-reconnect-btn"
            title="Kết nối lại"
            onClick={(e) => { e.stopPropagation(); onReconnectCamera(camera.id); }}
          >
            <i className="ti ti-refresh" style={{ fontSize: '10px' }} aria-hidden="true"></i>
          </button>
        </div>
        
        <div className="cell-footer">
          <span className="cell-name">{camera.name}</span>
          <div className="cell-meta">
            {!isErr && <span className="cell-fps">{camera.fps} fps</span>}
            {!isErr && (
              <span className={`cell-lat ${isWarn ? 'lat-warn' : 'lat-ok'}`}>
                {camera.lat}ms
              </span>
            )}
          </div>
        </div>
      </div>
      
      {isErr && (
        <div className="cell-error-overlay">
          <i className="ti ti-wifi-off" aria-hidden="true"></i>
          <span>Mất kết nối</span>
          <div className="cell-reconnect">
            <i className="ti ti-refresh spinning" style={{ fontSize: '11px' }} aria-hidden="true"></i>
            Đang thử lại... ({camera.recon})
          </div>
        </div>
      )}
    </div>
  );
}

export default function VideoGrid({
  cameras,
  gridSize,
  selectedCamIndex,
  onSelectCamera,
  startIndex = 0,
  onReconnectCamera
}) {
  const displayCount = gridSize * gridSize;
  const visibleCameras = cameras.slice(startIndex, startIndex + displayCount);

  return (
    <div className={`video-grid grid-${gridSize}x${gridSize}`}>
      {visibleCameras.map((c, i) => {
        const globalIndex = startIndex + i;
        const isSelected = selectedCamIndex === globalIndex;

        return (
          <CameraCell
            key={c.id}
            camera={c}
            globalIndex={globalIndex}
            isSelected={isSelected}
            onSelectCamera={onSelectCamera}
            onReconnectCamera={onReconnectCamera}
          />
        );
      })}
    </div>
  );
}
