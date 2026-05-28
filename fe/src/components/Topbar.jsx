import React, { useState, useEffect } from 'react';

export default function Topbar({ onlineCount, totalCount, onNavigateToWarnings, totalAlerts, cpu = 43, mem = 61, gpu = 28 }) {


  return (
    <div className="topbar">
      <div className="topbar-logo">
        <i className="ti ti-camera-bolt" aria-hidden="true"></i>
        VMS Pro
      </div>
      <div className="tbar-sep"></div>
      
      {/* Online Stats */}
      <div className="topbar-stat">
        <span className="cam-dot dot-ok" style={{ display: 'inline-block', marginRight: '3px' }}></span>
        <span className="stat-val">{onlineCount}</span>
        <span>/{totalCount} online</span>
      </div>

      {/* CPU Usage */}
      <div className="topbar-stat">
        CPU <span className="stat-val">{cpu}%</span>
        <div className="stat-bar" style={{ marginLeft: '5px' }}>
          <div className="stat-fill" style={{ width: `${cpu}%`, background: '#378ADD' }}></div>
        </div>
      </div>

      {/* Memory Usage */}
      <div className="topbar-stat">
        MEM <span className="stat-val">{mem}%</span>
        <div className="stat-bar" style={{ marginLeft: '5px' }}>
          <div className="stat-fill" style={{ width: `${mem}%`, background: '#1D9E75' }}></div>
        </div>
      </div>

      {/* GPU Usage */}
      <div className="topbar-stat">
        GPU <span className="stat-val">{gpu}%</span>
        <div className="stat-bar" style={{ marginLeft: '5px' }}>
          <div className="stat-fill" style={{ width: `${gpu}%`, background: '#8B7FDD' }}></div>
        </div>
      </div>

      <div className="topbar-spacer"></div>

      {/* Dynamic Alerts Pill */}
      {totalAlerts > 0 && (
        <div className="topbar-alert" onClick={onNavigateToWarnings}>
          <i className="ti ti-alert-triangle" style={{ fontSize: '12px' }} aria-hidden="true"></i>
          {totalAlerts} sự cố
        </div>
      )}
    </div>
  );
}
