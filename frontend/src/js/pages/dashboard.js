/**
 * AI Trip Planner - Dashboard Page
 * Overview with stats, upcoming trips, quick actions, recent activity
 */

let currentUser = null;
let trips = [];
let stats = {};

export async function render(container) {
    try {
      // Load data in parallel
      const [user, tripsData] = await Promise.all([
        Api.getCurrentUser().catch(() => null),
        Api.listTrips().catch(() => [])
      ]);

      currentUser = user;
      trips = tripsData || [];
      computeStats();

      container.innerHTML = `
        <div class="page-dashboard fx-page-in">
          ${renderHeader()}
          ${renderStatsGrid()}
          <div class="dashboard-grid">
            <section class="card dashboard-section">${renderUpcomingTrips()}</section>
            <section class="card dashboard-section">${renderQuickActions()}</section>
          </div>
          <section class="card dashboard-section full-width">${renderRecentActivity()}</section>
        </div>
      `;

      // Animate cards
      if (window.Motion) {
        window.Motion.mountCards(container);
      }

      // Attach event listeners
      attachListeners(container);
    } catch (error) {
      console.error('Dashboard render error:', error);
      container.innerHTML = renderErrorState();
    }
  }

  function computeStats() {
    const now = new Date();
    stats = {
      totalTrips: trips.length,
      upcomingTrips: trips.filter(t => new Date(t.startDatetime) > now && t.status !== 'FINALIZED').length,
      completedTrips: trips.filter(t => t.status === 'FINALIZED').length,
      totalPlaces: trips.reduce((sum, t) => sum + (t.totalEstimatedMinutes > 0 ? 1 : 0), 0) // placeholder
    };
  }

  function renderHeader() {
    const name = currentUser?.displayName || 'Bạn';
    const hour = new Date().getHours();
    const greeting = hour < 12 ? 'Chào buổi sáng' : hour < 18 ? 'Chào buổi chiều' : 'Chào buổi tối';

    return `
      <div class="page-header">
        <div class="page-header-content">
          <p class="eyebrow">${greeting}, ${escapeHtml(name)}</p>
          <h1 class="page-header-title">Bảng điều khiển</h1>
          <p class="page-header-subtitle">Tổng quan các hành trình và kế hoạch của bạn</p>
        </div>
        <div class="page-header-actions">
          <a href="/places" class="btn btn-primary" data-link>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/><circle cx="11" cy="11" r="7"/></svg>
            Khám phá địa điểm
          </a>
        </div>
      </div>
    `;
  }

  function renderStatsGrid() {
    return `
      <div class="stats-grid">
        <article class="stat-card fx-card-in">
          <span class="stat-label">Tổng kế hoạch</span>
          <div class="stat-value">${stats.totalTrips}</div>
          <span class="stat-sub">${stats.upcomingTrips} sắp tới · ${stats.completedTrips} đã hoàn thành</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Điểm đã khám phá</span>
          <div class="stat-value accent">${stats.totalPlaces || '—'}</div>
          <span class="stat-sub">Từ các chuyến đi đã hoàn thành</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Thời gian du lịch</span>
          <div class="stat-value success">${calculateTotalTravelTime()}</div>
          <span class="stat-sub">Tổng cộng các hành trình</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Quãng đường</span>
          <div class="stat-value warning">${calculateTotalDistance()} km</div>
          <span class="stat-sub">Ước tính từ lịch trình</span>
        </article>
      </div>
    `;
  }

  function calculateTotalTravelTime() {
    const totalMinutes = trips.reduce((sum, t) => sum + (t.totalEstimatedMinutes || 0), 0);
    if (totalMinutes === 0) return '—';
    const hours = Math.floor(totalMinutes / 60);
    const mins = totalMinutes % 60;
    return mins ? `${hours}h ${mins}p` : `${hours} giờ`;
  }

  function calculateTotalDistance() {
    const totalKm = trips.reduce((sum, t) => sum + (t.totalDistanceMeters || 0), 0) / 1000;
    return totalKm === 0 ? '—' : totalKm.toFixed(1);
  }

  function renderUpcomingTrips() {
    const upcoming = trips
      .filter(t => new Date(t.startDatetime) > new Date() && t.status !== 'FINALIZED')
      .sort((a, b) => new Date(a.startDatetime) - new Date(b.startDatetime))
      .slice(0, 4);

    return `
      <div class="section-header">
        <div>
          <h2 class="section-title">Hành trình sắp tới</h2>
          <p class="muted">${upcoming.length} kế hoạch đang chờ khởi hành</p>
        </div>
        <a href="/trips" class="text-button" data-link>Xem tất cả ↗</a>
      </div>
      ${upcoming.length ? `
        <div class="trip-list">
          ${upcoming.map(trip => renderTripCard(trip)).join('')}
        </div>
      ` : `
        <div class="empty-state">
          <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/>
            <path d="M12 8v4M12 16h.01"/>
          </svg>
          <h3 class="empty-state-title">Chưa có hành trình nào</h3>
          <p class="empty-state-text">Hãy tạo kế hoạch đầu tiên để bắt đầu khám phá</p>
          <a href="/bucket" class="btn btn-primary mt-3" data-link>Tạo hành trình mới</a>
        </div>
      `}
    `;
  }

  function renderTripCard(trip) {
    const date = formatDate(trip.startDatetime);
    const statusClass = `status-${trip.status.toLowerCase()}`;
    const statusLabel = {
      DRAFT: 'Bản nháp',
      OPTIMIZED: 'Đã tối ưu',
      FINALIZED: 'Đã chốt'
    }[trip.status] || trip.status;

    return `
      <article class="trip-card" data-trip-id="${trip.id}">
        <div class="trip-card-visual" style="background: linear-gradient(135deg, var(--accent-light) 0%, var(--surface) 100%);">
          <span class="trip-status-badge ${statusClass}">${statusLabel}</span>
        </div>
        <div class="trip-card-content">
          <h3 class="trip-card-title">${escapeHtml(trip.name || 'Kế hoạch không tên')}</h3>
          <div class="trip-card-meta">
            <span><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></svg> ${date}</span>
            <span><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0118 0z"/><circle cx="12" cy="10" r="3"/></svg> ${escapeHtml(trip.originName)}</span>
            <span><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg> ${formatMinutes(trip.totalEstimatedMinutes)}</span>
          </div>
        </div>
        <div class="trip-card-actions">
          <button class="btn btn-ghost btn-sm" data-action="view-trip" data-trip-id="${trip.id}">Mở</button>
        </div>
      </article>
    `;
  }

  function renderQuickActions() {
    return `
      <div class="section-header">
        <div>
          <h2 class="section-title">Thao tác nhanh</h2>
          <p class="muted">Các công cụ thường dùng</p>
        </div>
      </div>
      <div class="quick-actions-grid">
        <a href="/bucket" class="quick-action-card" data-link>
          <div class="quick-action-icon" style="background: var(--accent-light); color: var(--accent);">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 2L3 6v14a2 2 0 002 2h14a2 2 0 002-2V6l-3-4z"/><path d="M3 6h18"/><path d="M16 10a4 4 0 01-8 0"/></svg>
          </div>
          <h3>Tạo hành trình mới</h3>
          <p>Chọn địa điểm, đặt ràng buộc, để AI xếp lịch</p>
        </a>
        <a href="/places" class="quick-action-card" data-link>
          <div class="quick-action-icon" style="background: var(--success-bg); color: var(--success-ink);">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/></svg>
          </div>
          <h3>Khám phá địa điểm</h3>
          <p>Tìm quán ăn, cà phê, điểm check-in tại Hà Nội</p>
        </a>
        <button class="quick-action-card" data-action="import-trip">
          <div class="quick-action-icon" style="background: var(--warning-bg); color: var(--warning-ink);">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 01-2 2H5a2 2 0 01-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
          </div>
          <h3>Nhập từ file</h3>
          <p>Import kế hoạch từ CSV/JSON (sắp có)</p>
        </button>
        <button class="quick-action-card" data-action="share-all">
          <div class="quick-action-icon" style="background: var(--info-bg); color: var(--info-ink);">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.59 13.51l1.42 1.42M15.41 10.49l1.42-1.42"/></svg>
          </div>
          <h3>Chia sẻ hồ sơ</h3>
          <p>Gửi liên kết các chuyến đi đã chốt cho bạn bè</p>
        </button>
      </div>
    `;
  }

  function renderRecentActivity() {
    // Mock recent activity - in real app this would come from API
    const activities = [
      { type: 'trip_created', title: 'Tạo hành trình mới', desc: 'Cuối tuần thong thả tại Hà Nội', time: '2 giờ trước', icon: 'plus', color: 'accent' },
      { type: 'trip_optimized', title: 'AI tối ưu lịch trình', desc: 'Hành trình "Sáng thăm văn hóa"', time: '1 ngày trước', icon: 'sparkles', color: 'success' },
      { type: 'place_added', title: 'Thêm địa điểm mới', desc: 'Ghim "Cà phê Giảng" vào kho', time: '3 ngày trước', icon: 'map-pin', color: 'warning' },
      { type: 'trip_finalized', title: 'Chốt kế hoạch', desc: 'Hành trình "Khám phá phố cổ"', time: '1 tuần trước', icon: 'check-circle', color: 'success' }
    ];

    return `
      <div class="section-header">
        <div>
          <h2 class="section-title">Hoạt động gần đây</h2>
          <p class="muted">Nhật ký các thao tác của bạn</p>
        </div>
      </div>
      <div class="activity-feed">
        ${activities.map(act => `
          <article class="activity-item">
            <div class="activity-icon" style="background: var(--${act.color}-light); color: var(--${act.color});">
              ${getActivityIcon(act.icon)}
            </div>
            <div class="activity-content">
              <h4>${act.title}</h4>
              <p class="muted">${act.desc}</p>
            </div>
            <time class="activity-time">${act.time}</time>
          </article>
        `).join('')}
      </div>
    `;
  }

  function getActivityIcon(name) {
    const icons = {
      plus: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>',
      sparkles: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l1.5 4.5 4.5.5L14 10l1.5 4.5L12 14.5l-1.5 4.5L8 10l4.5-.5z"/></svg>',
      'map-pin': '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0118 0z"/><circle cx="12" cy="10" r="3"/></svg>',
      'check-circle': '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 11-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>'
    };
    return icons[name] || icons.plus;
  }

  function attachListeners(container) {
    // Trip card clicks
    container.querySelectorAll('[data-action="view-trip"]').forEach(btn => {
      btn.addEventListener('click', (e) => {
        e.stopPropagation();
        const tripId = btn.dataset.tripId;
        Router.navigate(`/trips/${tripId}`);
      });
    });

    container.querySelectorAll('.trip-card').forEach(card => {
      card.addEventListener('click', () => {
        const tripId = card.dataset.tripId;
        Router.navigate(`/trips/${tripId}`);
      });
    });
  }

  function formatDate(isoString) {
    if (!isoString) return 'Chưa đặt ngày';
    const date = new Date(isoString);
    return date.toLocaleDateString('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  function formatMinutes(minutes) {
    if (!minutes) return '--';
    const m = Number(minutes);
    if (m < 60) return `${m} phút`;
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}p` : `${h} giờ`;
  }

  function escapeHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  }

  function renderErrorState() {
    return `
      <div class="empty-state" style="padding: var(--space-12);">
        <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
          <circle cx="12" cy="12" r="10"/>
          <path d="M12 8v4M12 16h.01"/>
        </svg>
        <h3 class="empty-state-title">Không thể tải bảng điều khiển</h3>
        <p class="empty-state-text">Vui lòng thử tải lại trang</p>
        <button class="btn btn-primary mt-4" onclick="window.location.reload()">Tải lại</button>
      </div>
    `;
  }