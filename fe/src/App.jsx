import React, { useState, useEffect, useRef } from 'react';
import Topbar from './components/Topbar';
import Sidebar from './components/Sidebar';
import Toolbar from './components/Toolbar';
import VideoGrid from './components/VideoGrid';
import DetailDrawer from './components/DetailDrawer';
import AddModal from './components/AddModal';
import ApiPanel from './components/ApiPanel';
import CameraManagement from './components/CameraManagement';
import WarningsPage from './components/WarningsPage';

export default function App() {
  const [cameras, setCameras] = useState([]);
  const [logs, setLogs] = useState({});
  const [metrics, setMetrics] = useState({ cpu: 0, mem: 0, gpu: 0 });
  
  const [selectedCamIndex, setSelectedCamIndex] = useState(null);
  const [gridSize, setGridSize] = useState(2); // Default 2x2
  const [gridPage, setGridPage] = useState(1);
  const [searchQuery, setSearchQuery] = useState('');
  const [activeTab, setActiveTab] = useState('live');
  
  // Modals Visibility
  const [isAddModalOpen, setIsAddModalOpen] = useState(false);
  const [isApiPanelOpen, setIsApiPanelOpen] = useState(false);

  // Warnings state
  const [warnings, setWarnings] = useState([]);
  const warningsRefreshRef = useRef(null); // shared by WS handler and polling

  const selectedCam = selectedCamIndex !== null ? cameras[selectedCamIndex] : null;
  const selectedCamLogs = selectedCam ? (logs[selectedCam.id] || []) : [];

  // Fetch initial camera list and setup WebSocket connection
  useEffect(() => {
    // 1. Fetch danh sách camera ban đầu
    const fetchCameras = () => {
      fetch('/api/cameras')
        .then(res => res.json())
        .then(data => {
          if (Array.isArray(data)) {
            setCameras(data);
          }
        })
        .catch(err => console.error("Error fetching cameras:", err));
    };

    fetchCameras();

    // 2. Thiết lập kết nối WebSocket
    // Kết nối trực tiếp đến backend (tránh lỗi proxy qua Vite dev server)
    const WS_BASE = import.meta.env.DEV ? 'ws://localhost:8080' : `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}`;
    const wsUrl = `${WS_BASE}/ws/monitoring`;
    
    let ws;
    let reconnectTimeout;

    const connectWebSocket = () => {
      console.log('Connecting to WebSocket:', wsUrl);
      ws = new WebSocket(wsUrl);

      ws.onopen = () => {
        console.log('WebSocket connected successfully');
      };

      ws.onmessage = (event) => {
        try {
          const message = JSON.parse(event.data);
          
          if (message.type === 'metrics') {
            // Nhận tài nguyên hệ thống
            setMetrics({
              cpu: message.data.cpu,
              mem: message.data.mem,
              gpu: message.data.gpu
            });
          } else if (message.type === 'ping') {
            // Respond to backend ping for keepalive heartbeat
            if (ws.readyState === WebSocket.OPEN) {
              ws.send(JSON.stringify({ type: 'pong' }));
            }
          } else if (message.type === 'camera-event') {
            // Nhận sự kiện thay đổi trạng thái camera
            const eventData = message.data;
            
            if (eventData.type === 'STATUS_CHANGE') {
              setCameras(prevCams =>
                prevCams.map(cam => {
                  if (cam.id === eventData.cameraId) {
                    return { 
                      ...cam, 
                      status: eventData.newStatus
                    };
                  }
                  return cam;
                })
              );
            } else if (eventData.type === 'CAMERA_ADDED') {
              setCameras(prevCams => {
                if (prevCams.some(c => c.id === eventData.cameraId)) return prevCams;
                return [...prevCams, eventData.camera];
              });
            } else if (eventData.type === 'CAMERA_REMOVED') {
              setCameras(prevCams => prevCams.filter(c => c.id !== eventData.cameraId));
            } else if (eventData.type === 'CONFIG_UPDATE') {
              setCameras(prevCams =>
                prevCams.map(cam => cam.id === eventData.cameraId ? eventData.camera : cam)
              );
            } else if (eventData.type === 'RECONNECT_FAILED') {
              // Kích hoạt refresh warnings ngay lập tức để cảnh báo mới xuất hiện không cần chờ polling
              warningsRefreshRef.current?.();
            }
          } else if (message.type === 'camera-latency') {
            // Nhận cập nhật latency từ StreamMonitorScheduler (bypass Kafka)
            const latencyData = message.data;
            setCameras(prevCams =>
              prevCams.map(cam => {
                if (cam.id === latencyData.cameraId) {
                  return { ...cam, lat: latencyData.lat };
                }
                return cam;
              })
            );
          }
        } catch (err) {
          console.error('Error handling WebSocket message:', err);
        }
      };

      ws.onerror = (err) => {
        console.error('WebSocket connection error:', err);
      };

      ws.onclose = () => {
        console.log('WebSocket closed. Attempting reconnect in 4 seconds...');
        reconnectTimeout = setTimeout(connectWebSocket, 4000);
      };
    };

    connectWebSocket();

    return () => {
      if (ws) ws.close();
      if (reconnectTimeout) clearTimeout(reconnectTimeout);
    };
  }, []);

  // Fetch logs on demand when a camera is selected or updated
  useEffect(() => {
    if (selectedCam) {
      fetch(`/api/cameras/${selectedCam.id}/logs`)
        .then(res => res.json())
        .then(data => {
          setLogs(prev => ({
            ...prev,
            [selectedCam.id]: data
          }));
        })
        .catch(err => console.error("Error fetching logs:", err));
    }
  }, [selectedCamIndex, selectedCam?.id, selectedCam?.status, selectedCam?.fps]);

  // Fetch warnings on mount and every 30s
  useEffect(() => {
    const fetchWarnings = () => {
      fetch('/api/warnings')
        .then(res => res.json())
        .then(data => {
          if (Array.isArray(data)) setWarnings(data);
        })
        .catch(err => console.error("Error fetching warnings:", err));
    };

    warningsRefreshRef.current = fetchWarnings;
    fetchWarnings();
    const interval = setInterval(fetchWarnings, 30000);
    return () => clearInterval(interval);
  }, []);

  // Handlers for warnings
  const handleAcknowledgeWarning = (id) => {
    fetch(`/api/warnings/${id}/acknowledge`, { method: 'PUT' })
      .then(res => res.json())
      .then(updated => {
        setWarnings(prev => prev.map(w => w.id === id ? updated : w));
      })
      .catch(err => console.error("Error acknowledging warning:", err));
  };

  const handleAcknowledgeAllWarnings = () => {
    fetch('/api/warnings/acknowledge-all', { method: 'PUT' })
      .then(() => {
        setWarnings(prev => prev.map(w => ({ ...w, acknowledged: true })));
      })
      .catch(err => console.error("Error acknowledging all warnings:", err));
  };

  const handleDeleteWarning = (id) => {
    fetch(`/api/warnings/${id}`, { method: 'DELETE' })
      .then(res => {
        if (res.ok) setWarnings(prev => prev.filter(w => w.id !== id));
      })
      .catch(err => console.error("Error deleting warning:", err));
  };

  const handleRefreshWarnings = () => {
    fetch('/api/warnings')
      .then(res => res.json())
      .then(data => { if (Array.isArray(data)) setWarnings(data); })
      .catch(err => console.error("Error refreshing warnings:", err));
  };

  // Filter cameras based on search query
  const filteredCameras = cameras.filter(cam => {
    const query = searchQuery.toLowerCase().trim();
    if (!query) return true;
    return (
      cam.name.toLowerCase().includes(query) ||
      cam.id.toLowerCase().includes(query) ||
      (cam.loc && cam.loc.toLowerCase().includes(query))
    );
  });

  // Reset grid page when filtered results change
  useEffect(() => {
    setGridPage(1);
  }, [searchQuery, cameras.length]);

  const visibleStart = (gridPage - 1) * gridSize * gridSize;
  const visibleEnd = gridPage * gridSize * gridSize - 1;

  // Deselect if selected camera is out of visible range
  useEffect(() => {
    if (selectedCamIndex !== null && (selectedCamIndex < visibleStart || selectedCamIndex > visibleEnd)) {
      setSelectedCamIndex(null);
    }
  }, [visibleStart, visibleEnd, selectedCamIndex]);

  const onlineCount = cameras.filter(cam => cam.status === 'ok').length;
  const warningsCount = warnings.filter(w => !w.acknowledged).length;

  // Select camera index
  const handleSelectCamera = (index) => {
    if (selectedCamIndex === index) {
      setSelectedCamIndex(null); // Toggle close
    } else {
      setSelectedCamIndex(index);
    }
  };

  // Reconnect a single camera via API
  const handleReconnectCamera = (camId) => {
    fetch(`/api/cameras/${camId}/reconnect`, { method: 'POST' })
      .then(res => res.json())
      .then(updatedCam => {
        setCameras(prev => prev.map(c => c.id === camId ? updatedCam : c));
      })
      .catch(err => console.error("Error reconnecting camera:", err));
  };

  // Reconnect all cameras via API
  const handleReconnectAll = () => {
    fetch('/api/cameras/reconnect-all', { method: 'POST' })
      .then(res => res.json())
      .then(updatedCams => {
        if (Array.isArray(updatedCams)) {
          setCameras(updatedCams);
        }
      })
      .catch(err => console.error("Error reconnecting all cameras:", err));
  };

  // Apply FPS slider update via API
  const handleUpdateFps = (camId, newFps) => {
    fetch(`/api/cameras/${camId}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ fps: newFps })
    })
      .then(res => res.json())
      .then(updatedCam => {
        setCameras(prev => prev.map(c => c.id === camId ? updatedCam : c));
      })
      .catch(err => console.error("Error updating FPS:", err));
  };

  // Apply resolution selector via API
  const handleUpdateResolution = (camId, newRes) => {
    fetch(`/api/cameras/${camId}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ resolution: newRes })
    })
      .then(res => res.json())
      .then(updatedCam => {
        setCameras(prev => prev.map(c => c.id === camId ? updatedCam : c));
      })
      .catch(err => console.error("Error updating resolution:", err));
  };

  // Save new camera via API
  const handleSaveCamera = (newCamData) => {
    fetch('/api/cameras', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name: newCamData.name,
        rtspUrl: newCamData.rtspUrl || newCamData.url || 'rtsp://localhost:8554/' + newCamData.name.toLowerCase().replace(/ /g, ''),
        fps: newCamData.fps,
        resolution: newCamData.resolution || newCamData.res,
        location: newCamData.location || newCamData.loc
      })
    })
      .then(res => res.json())
      .then(newCam => {
        setCameras(prev => [...prev, newCam]);
        setIsAddModalOpen(false);
      })
      .catch(err => console.error("Error saving new camera:", err));
  };

  // Update camera via API (full update from management page)
  const handleUpdateCamera = (camId, updateData) => {
    fetch(`/api/cameras/${camId}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name: updateData.name,
        rtspUrl: updateData.rtspUrl,
        resolution: updateData.res,
        fps: updateData.fps,
        location: updateData.loc,
      })
    })
      .then(res => res.json())
      .then(updatedCam => {
        setCameras(prev => prev.map(c => c.id === camId ? updatedCam : c));
      })
      .catch(err => console.error("Error updating camera:", err));
  };

  // Delete camera via API
  const handleDeleteCamera = (camId) => {
    fetch(`/api/cameras/${camId}`, { method: 'DELETE' })
      .then(res => {
        if (res.ok) {
          setCameras(prev => prev.filter(c => c.id !== camId));
          if (selectedCam && selectedCam.id === camId) {
            setSelectedCamIndex(null);
          }
        }
      })
      .catch(err => console.error("Error deleting camera:", err));
  };

  return (
    <div className="layout" id="app">
      <h2 className="sr-only">Hệ thống giám sát camera — bảng điều khiển chính</h2>

      {/* Top Header */}
      <Topbar
        onlineCount={onlineCount}
        totalCount={cameras.length}
        totalAlerts={warningsCount}
        onNavigateToWarnings={() => setActiveTab('warnings')}
        cpu={metrics.cpu}
        mem={metrics.mem}
        gpu={metrics.gpu}
      />

      {/* Sidebar Panel */}
      <Sidebar
        cameras={cameras}
        selectedCamIndex={selectedCamIndex}
        onSelectCamera={handleSelectCamera}
        activeTab={activeTab}
        setActiveTab={setActiveTab}
        warningsCount={warningsCount}
      />

      {/* Main View Area */}
      <div className="main">
        {activeTab === 'live' ? (
          <>
            {/* Toolbar */}
            <Toolbar
              gridSize={gridSize}
              setGridSize={(size) => {
                setGridSize(size);
                setGridPage(1);
                setSelectedCamIndex(null);
              }}
              showingCount={`${(gridPage - 1) * gridSize * gridSize + 1}-${Math.min(gridPage * gridSize * gridSize, filteredCameras.length)}`}
              totalCount={String(filteredCameras.length)}
              searchQuery={searchQuery}
              setSearchQuery={(q) => { setSearchQuery(q); setGridPage(1); }}
              onReconnectAll={handleReconnectAll}
              currentPage={gridPage}
              totalPages={Math.ceil(filteredCameras.length / (gridSize * gridSize))}
              onPrevPage={() => setGridPage(p => Math.max(1, p - 1))}
              onNextPage={() => setGridPage(p => Math.min(Math.ceil(filteredCameras.length / (gridSize * gridSize)), p + 1))}
            />

            {/* Dynamic Video Grid */}
            <VideoGrid
              cameras={filteredCameras}
              gridSize={gridSize}
              selectedCamIndex={selectedCamIndex}
              onSelectCamera={handleSelectCamera}
              startIndex={(gridPage - 1) * gridSize * gridSize}
              onReconnectCamera={handleReconnectCamera}
            />

            {/* Sliding Detail Drawer */}
            <DetailDrawer
              camera={selectedCam}
              onClose={() => setSelectedCamIndex(null)}
              onUpdateFps={handleUpdateFps}
              onUpdateResolution={handleUpdateResolution}
              cameraLogs={selectedCamLogs}
            />
          </>
        ) : activeTab === 'manage' ? (
          <CameraManagement
            cameras={cameras}
            onAddCamera={handleSaveCamera}
            onUpdateCamera={handleUpdateCamera}
            onDeleteCamera={handleDeleteCamera}
          />
        ) : activeTab === 'warnings' ? (
          <WarningsPage
            warnings={warnings}
            onAcknowledge={handleAcknowledgeWarning}
            onAcknowledgeAll={handleAcknowledgeAllWarnings}
            onDelete={handleDeleteWarning}
            onReconnectCamera={handleReconnectCamera}
            onRefresh={handleRefreshWarnings}
          />
        ) : null}
      </div>

      {/* Add Camera Form Modal */}
      <AddModal
        isOpen={isAddModalOpen}
        onClose={() => setIsAddModalOpen(false)}
        onSave={handleSaveCamera}
      />

      {/* REST API Endpoints Modal */}
      <ApiPanel
        isOpen={isApiPanelOpen}
        onClose={() => setIsApiPanelOpen(false)}
      />
    </div>
  );
}

