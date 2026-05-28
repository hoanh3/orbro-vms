import React from 'react';

export default function Toolbar({
  gridSize,
  setGridSize,
  showingCount,
  totalCount,
  searchQuery,
  setSearchQuery,
  onReconnectAll,
  onPrevPage,
  onNextPage,
  currentPage,
  totalPages
}) {
  return (
    <div className="toolbar">
      <span className="toolbar-label">Layout:</span>
      <div className="grid-btns">
        <button 
          className={`grid-btn ${gridSize === 2 ? 'active' : ''}`} 
          onClick={() => setGridSize(2)}
        >
          2×2
        </button>
        <button 
          className={`grid-btn ${gridSize === 3 ? 'active' : ''}`} 
          onClick={() => setGridSize(3)}
        >
          3×3
        </button>
        <button 
          className={`grid-btn ${gridSize === 4 ? 'active' : ''}`} 
          onClick={() => setGridSize(4)}
        >
          4×4
        </button>
      </div>
      <div className="tbar-sep"></div>
      
      <span className="toolbar-label">Kênh:</span>
      <span style={{ fontSize: '12px', fontWeight: '500' }}>
        {showingCount}/{totalCount}
      </span>

      {totalPages > 1 && (
        <>
          <button
            className="tbar-btn"
            onClick={onPrevPage}
            disabled={currentPage <= 1}
            title="Trang trước"
          >
            <i className="ti ti-chevron-left" style={{ fontSize: '12px' }} aria-hidden="true"></i>
          </button>
          <span style={{ fontSize: '11px', fontWeight: '500', padding: '0 4px' }}>
            {currentPage}/{totalPages}
          </span>
          <button
            className="tbar-btn"
            onClick={onNextPage}
            disabled={currentPage >= totalPages}
            title="Trang sau"
          >
            <i className="ti ti-chevron-right" style={{ fontSize: '12px' }} aria-hidden="true"></i>
          </button>
        </>
      )}
      
      <div className="tbar-spacer"></div>
      
      {/* Search Input Bar */}
      <div className="tbar-search-wrap">
        <div className="tbar-search">
          <i className="ti ti-search" style={{ fontSize: '13px' }} aria-hidden="true"></i>
          <input 
            type="text" 
            placeholder="Tìm camera..." 
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>
      
      <div className="tbar-sep"></div>
      
      <button className="tbar-btn" onClick={onReconnectAll}>
        <i className="ti ti-refresh" style={{ fontSize: '13px' }} aria-hidden="true"></i>
        Kết nối lại tất cả
      </button>
    </div>
  );
}
