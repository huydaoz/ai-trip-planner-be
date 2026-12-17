/**
 * AI Trip Planner - Admin Dashboard
 * Uses SoftUI Dashboard design system
 */

import { Api } from '../api.js';
import { Router } from '../router.js';
import { Theme } from '../theme.js';
import { Motion } from '../motion.js';
import { Components } from '../components.js';

let currentAdmin = null;
let stats = {};
let users = [];
let places = [];
let trips = [];
let currentUserPage = 0;
const USER_PAGE_SIZE = 10;
let currentPlacePage = 0;
const PLACE_PAGE_SIZE = 10;
let currentTripPage = 0;
const TRIP_PAGE_SIZE = 10;

// ---- Admin Route Guard ----
export async function adminGuard() {
  const auth = Api.getAuthState();
  if (!auth || auth.user?.role !== 'ADMIN') {
    Router.navigate('/');
    return false;
  }
  currentAdmin = auth.user;
  return true;
}

// ---- Main Render ----
export async function render(container) {
  const allowed = await adminGuard();
  if (!allowed) return;

  container.innerHTML = renderAdminShell();
  attachAdminListeners(container);
  await loadDashboardData();

  if (Motion) Motion.mountCards(container);
}

function renderAdminShell() {
  return `
    <div class="admin-shell fx-page-in">
      ${renderAdminSidebar()}
      <main class="admin-main">
        ${renderAdminHeader()}
        <div class="admin-content" id="admin-content">
          ${renderDashboardView()}
        </div>
      </main>
    </div>
  `;
}

function renderAdminSidebar() {
  const navItems = [
    { id: 'dashboard', icon: 'layout-dashboard', label: 'Tổng quan', badge: null },
    { id: 'users', icon: 'users', label: 'Người dùng', badge: null },
    { id: 'places', icon: 'map-pin', label: 'Địa điểm', badge: null },
    { id: 'trips', icon: 'map', label: 'Hành trình', badge: null },
    { id: 'settings', icon: 'settings', label: 'Cài đặt', badge: null },
    { id: 'logs', icon: 'file-text', label: ' Nhật ký', badge: null },
  ];

  return `
    <aside class="admin-sidebar" id="admin-sidebar">
      <div class="sidebar-header">
        <div class="sidebar-brand">
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 2L2 7l10 5 10-5-10-5z"/><path d="M2 17l10 5 10-5"/>
            <path d="M2 12l10 5 10-5"/>
          </svg>
          <span>Admin</span>
        </div>
        <button class="sidebar-toggle" id="sidebar-toggle" aria-label="Thu gọn menu">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M15 18l-6-6 6-6"/>
          </svg>
        </button>
      </div>
      <nav class="sidebar-nav" role="navigation" aria-label="Admin menu">
        <ul class="nav-list">
          ${navItems.map(item => `
            <li class="nav-item">
              <button class="nav-link ${item.id === 'dashboard' ? 'active' : ''}" data-admin-page="${item.id}" type="button">
                <svg class="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  ${getNavIcon(item.icon)}
                </svg>
                <span class="nav-label">${item.label}</span>
                ${item.badge ? `<span class="nav-badge">${item.badge}</span>` : ''}
              </button>
            </li>
          `).join('')}
        </ul>
      </nav>
      <div class="sidebar-footer">
        <div class="admin-user">
          <div class="avatar avatar-sm" style="background: var(--accent-light); color: var(--accent);">
            ${currentAdmin?.displayName?.charAt(0).toUpperCase() || 'A'}
          </div>
          <div class="admin-user-info">
            <span class="admin-user-name">${escapeHtml(currentAdmin?.displayName || 'Admin')}</span>
            <span class="admin-user-role">Quản trị viên</span>
          </div>
        </div>
      </div>
    </aside>
  `;
}

function getNavIcon(name) {
  const icons = {
    'layout-dashboard': '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/>',
    'users': '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
    'map-pin': '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
    'map': '<polygon points="3 6 9 3 15 6 21 3 21 18 15 21 9 18 3 21 3 6"/><path d="M9 3v18"/><path d="M15 3v18"/>',
    'settings': '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 21.41a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/>',
    'file-text': '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/>',
  };
  return icons[name] || icons['layout-dashboard'];
}

function renderAdminHeader() {
  return `
    <header class="admin-header">
      <div class="header-left">
        <h1 class="header-title" id="admin-page-title">Tổng quan</h1>
        <span class="header-subtitle" id="admin-page-subtitle">Thống kê hệ thống & hoạt động gần đây</span>
      </div>
      <div class="header-right">
        <button class="icon-btn" data-action="toggle-theme" aria-label="Chuyển giao diện">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" data-theme-icon>
            <circle cx="12" cy="12" r="5"/>
            <path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/>
          </svg>
        </button>
        <div class="header-user">
          <span class="header-user-name">${escapeHtml(currentAdmin?.displayName || 'Admin')}</span>
          <div class="avatar avatar-sm" style="background: var(--accent-light); color: var(--accent);">
            ${currentAdmin?.displayName?.charAt(0).toUpperCase() || 'A'}
          </div>
        </div>
      </div>
    </header>
  `;
}

function renderDashboardView() {
  return `
    <div class="admin-view" data-view="dashboard">
      <div class="stats-grid" id="admin-stats">
        <article class="stat-card fx-card-in">
          <span class="stat-label">Tổng người dùng</span>
          <div class="stat-value" id="stat-users">—</div>
          <span class="stat-sub" id="stat-users-trend">Đang tải...</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Hành trình đã tạo</span>
          <div class="stat-value accent" id="stat-trips">—</div>
          <span class="stat-sub" id="stat-trips-trend">Đang tải...</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Địa điểm trong kho</span>
          <div class="stat-value success" id="stat-places">—</div>
          <span class="stat-sub" id="stat-places-trend">Đang tải...</span>
        </article>
        <article class="stat-card fx-card-in">
          <span class="stat-label">Lượt gọi API (24h)</span>
          <div class="stat-value warning" id="stat-api">—</div>
          <span class="stat-sub">Theo dõi hiệu năng</span>
        </article>
      </div>

      <div class="admin-grid">
        <section class="card chart-card">
          <div class="card-header">
            <h2>Người dùng mới (7 ngày)</h2>
            <span class="badge badge-primary">Chart.js</span>
          </div>
          <div class="card-body">
            <canvas id="chart-users" height="200"></canvas>
          </div>
        </section>
        <section class="card chart-card">
          <div class="card-header">
            <h2>Hành trình theo trạng thái</h2>
            <span class="badge badge-primary">Chart.js</span>
          </div>
          <div class="card-body">
            <canvas id="chart-trips" height="200"></canvas>
          </div>
        </section>
      </div>

      <div class="admin-grid">
        <section class="card activity-card">
          <div class="card-header">
            <h2>Hoạt động gần đây</h2>
          </div>
          <div class="card-body">
            <div class="activity-feed" id="admin-activity">
              <div class="activity-item">
                <div class="activity-icon" style="background: var(--accent-light); color: var(--accent);">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                </div>
                <div class="activity-content">
                  <h4>Hệ thống khởi động</h4>
                  <p class="muted">Server started successfully</p>
                </div>
                <time class="activity-time">Vừa xong</time>
              </div>
            </div>
          </div>
        </section>
        <section class="card quick-stats-card">
          <div class="card-header"><h2>Thao tác nhanh</h2></div>
          <div class="card-body">
            <div class="quick-actions-grid">
              <button class="quick-action-card" data-action="goto-users">
                <div class="quick-action-icon" style="background: var(--accent-light); color: var(--accent);">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                </div>
                <h3>Quản lý người dùng</h3>
                <p>Xem, khóa, phân quyền</p>
              </button>
              <button class="quick-action-card" data-action="goto-places">
                <div class="quick-action-icon" style="background: var(--success-bg); color: var(--success-ink);">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/></svg>
                </div>
                <h3>Quản lý địa điểm</h3>
                <p>Duyệt, chỉnh sửa, xóa</p>
              </button>
              <button class="quick-action-card" data-action="goto-trips">
                <div class="quick-action-icon" style="background: var(--warning-bg); color: var(--warning-ink);">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/></svg>
                </div>
                <h3>Quản lý hành trình</h3>
                <p>Xem tất cả, thống kê</p>
              </button>
              <button class="quick-action-card" data-action="goto-settings">
                <div class="quick-action-icon" style="background: var(--info-bg); color: var(--info-ink);">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/></svg>
                </div>
                <h3>Cài đặt hệ thống</h3>
                <p>Gemini, CORS, Rate limit</p>
              </button>
            </div>
          </div>
        </section>
      </div>
    </div>
  `;
}

// Placeholder views for other pages
function renderUsersView() {
  return `
    <div class="admin-view" data-view="users">
      <div class="view-header">
        <h1>Quản lý người dùng</h1>
        <div class="view-actions">
          <input type="search" class="search-input" id="user-search" placeholder="Tìm kiếm email, tên..." style="max-width: 300px;">
          <select class="form-control" id="user-role-filter" style="max-width: 180px;">
            <option value="">Tất cả vai trò</option>
            <option value="ADMIN">Admin</option>
            <option value="USER">User</option>
          </select>
        </div>
      </div>
      <div class="card table-card">
        <div class="table-container">
          <table class="table" id="users-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Avatar</th>
                <th>Tên / Email</th>
                <th>Vai trò</th>
                <th>Trạng thái</th>
                <th>Ngày tạo</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody id="users-tbody">
              <tr><td colspan="7" class="text-center"><span class="spinner"></span> Đang tải...</td></tr>
            </tbody>
          </table>
        </div>
        <div class="table-pagination">
          <button class="btn btn-outline btn-sm" id="users-prev" disabled>Trước</button>
          <span class="pagination-info" id="users-page-info">Trang 1 / 1</span>
          <button class="btn btn-outline btn-sm" id="users-next" disabled>Sau</button>
        </div>
      </div>
    </div>
  `;
}

function renderPlacesView() {
  return `
    <div class="admin-view" data-view="places">
      <div class="view-header">
        <h1>Quản lý địa điểm</h1>
        <div class="view-actions">
          <input type="search" class="search-input" id="place-search" placeholder="Tìm kiếm tên, địa chỉ..." style="max-width: 300px;">
          <select class="form-control" id="place-category-filter" style="max-width: 180px;">
            <option value="">Tất cả danh mục</option>
            <option value="LANDMARK">Điểm nổi tiếng</option>
            <option value="FOOD">Quán ăn</option>
            <option value="CAFE">Cà phê</option>
            <option value="ENTERTAINMENT">Giải trí</option>
          </select>
          <select class="form-control" id="place-type-filter" style="max-width: 160px;">
            <option value="">Tất cả loại</option>
            <option value="system">Hệ thống</option>
            <option value="custom">Tùy chỉnh</option>
          </select>
        </div>
      </div>
      <div class="card table-card">
        <div class="table-container">
          <table class="table" id="places-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Tên</th>
                <th>Danh mục</th>
                <th>Loại</th>
                <th>Địa chỉ</th>
                <th>Người tạo</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody id="places-tbody">
              <tr><td colspan="8" class="text-center"><span class="spinner"></span> Đang tải...</td></tr>
            </tbody>
          </table>
        </div>
        <div class="table-pagination">
          <button class="btn btn-outline btn-sm" id="places-prev" disabled>Trước</button>
          <span class="pagination-info" id="places-page-info">Trang 1 / 1</span>
          <button class="btn btn-outline btn-sm" id="places-next" disabled>Sau</button>
        </div>
      </div>
    </div>
  `;
}

function renderTripsView() {
  return `
    <div class="admin-view" data-view="trips">
      <div class="view-header">
        <h1>Quản lý hành trình</h1>
        <div class="view-actions">
          <input type="search" class="search-input" id="trip-search" placeholder="Tìm kiếm tên, origin..." style="max-width: 300px;">
          <select class="form-control" id="trip-status-filter" style="max-width: 180px;">
            <option value="">Tất cả trạng thái</option>
            <option value="DRAFT">Bản nháp</option>
            <option value="OPTIMIZED">Đã tối ưu</option>
            <option value="FINALIZED">Đã chốt</option>
          </select>
        </div>
      </div>
      <div class="card table-card">
        <div class="table-container">
          <table class="table" id="trips-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Tên</th>
                <th>Người dùng</th>
                <th>Trạng thái</th>
                <th>Điểm xuất phát</th>
                <th>Ngày bắt đầu</th>
                <th>Tổng thời gian</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody id="trips-tbody">
              <tr><td colspan="8" class="text-center"><span class="spinner"></span> Đang tải...</td></tr>
            </tbody>
          </table>
        </div>
        <div class="table-pagination">
          <button class="btn btn-outline btn-sm" id="trips-prev" disabled>Trước</button>
          <span class="pagination-info" id="trips-page-info">Trang 1 / 1</span>
          <button class="btn btn-outline btn-sm" id="trips-next" disabled>Sau</button>
        </div>
      </div>
    </div>
  `;
}

function renderSettingsView() {
  return `
    <div class="admin-view" data-view="settings">
      <div class="view-header"><h1>Cài đặt hệ thống</h1></div>

      <section class="card settings-section">
        <h2>Gemini AI</h2>
        <div class="form-grid">
          <div class="form-field">
            <label>API Key</label>
            <input type="password" class="form-control" id="gemini-api-key" placeholder="Nhập API Key">
          </div>
          <div class="form-field">
            <label>Model</label>
            <select class="form-control" id="gemini-model">
              <option value="gemini-2.5-flash">Gemini 2.5 Flash</option>
              <option value="gemini-2.5-pro">Gemini 2.5 Pro</option>
              <option value="gemini-1.5-flash">Gemini 1.5 Flash</option>
              <option value="gemini-1.5-pro">Gemini 1.5 Pro</option>
            </select>
          </div>
          <div class="form-field">
            <label>Base URL</label>
            <input type="url" class="form-control" id="gemini-base-url" value="https://generativelanguage.googleapis.com/v1beta">
          </div>
        </div>
        <button class="btn btn-primary" id="save-gemini">Lưu cấu hình Gemini</button>
      </section>

      <section class="card settings-section">
        <h2>CORS & Security</h2>
        <div class="form-grid">
          <div class="form-field">
            <label>Allowed Origins (comma separated)</label>
            <input type="text" class="form-control" id="cors-origins" placeholder="https://example.com,https://app.example.com">
          </div>
          <div class="form-field">
            <label>Access Token TTL</label>
            <input type="text" class="form-control" id="access-ttl" value="PT15M" placeholder="ISO 8601 duration">
          </div>
          <div class="form-field">
            <label>Refresh Token TTL</label>
            <input type="text" class="form-control" id="refresh-ttl" value="P7D" placeholder="ISO 8601 duration">
          </div>
        </div>
        <button class="btn btn-primary" id="save-security">Lưu bảo mật</button>
      </section>

      <section class="card settings-section">
        <h2>Rate Limiting</h2>
        <div class="form-grid">
          <div class="form-field">
            <label>Requests per minute (auth)</label>
            <input type="number" class="form-control" id="rate-auth" value="60" min="10">
          </div>
          <div class="form-field">
            <label>Requests per minute (public)</label>
            <input type="number" class="form-control" id="rate-public" value="30" min="10">
          </div>
        </div>
        <button class="btn btn-primary" id="save-rate">Lưu rate limit</button>
      </section>
    </div>
  `;
}

function renderLogsView() {
  return `
    <div class="admin-view" data-view="logs">
      <div class="view-header">
        <h1>Nhật ký hệ thống</h1>
        <div class="view-actions">
          <select class="form-control" id="log-level-filter" style="max-width: 160px;">
            <option value="">Tất cả mức độ</option>
            <option value="ERROR">Error</option>
            <option value="WARN">Warning</option>
            <option value="INFO">Info</option>
            <option value="DEBUG">Debug</option>
          </select>
          <button class="btn btn-outline" id="refresh-logs">Làm mới</button>
        </div>
      </div>
      <div class="card table-card">
        <div class="table-container">
          <table class="table" id="logs-table">
            <thead>
              <tr>
                <th>Thời gian</th>
                <th>Mức độ</th>
                <th>Logger</th>
                <th>Thông điệp</th>
                <th>Metadata</th>
              </tr>
            </thead>
            <tbody id="logs-tbody">
              <tr><td colspan="5" class="text-center"><span class="spinner"></span> Đang tải...</td></tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `;
}

// ---- Data Loading ----
async function loadDashboardData() {
  try {
    // Load stats from various endpoints
    const [userCount, tripCount, placeCount] = await Promise.all([
      fetchUserCount(),
      fetchTripCount(),
      fetchPlaceCount()
    ]);

    stats = { userCount, tripCount, placeCount };
    updateStatsUI();
    renderCharts();
    loadRecentActivity();
  } catch (error) {
    console.error('Load dashboard error:', error);
  }
}

async function fetchUserCount() {
  try {
    // This would need a backend endpoint; for now mock
    return 1234;
  } catch { return 0; }
}

async function fetchTripCount() {
  try {
    return 567;
  } catch { return 0; }
}

async function fetchPlaceCount() {
  try {
    return 89;
  } catch { return 0; }
}

function updateStatsUI() {
  const els = {
    users: document.getElementById('stat-users'),
    usersTrend: document.getElementById('stat-users-trend'),
    trips: document.getElementById('stat-trips'),
    tripsTrend: document.getElementById('stat-trips-trend'),
    places: document.getElementById('stat-places'),
    placesTrend: document.getElementById('stat-places-trend'),
  };
  if (els.users) els.users.textContent = formatNumber(stats.userCount);
  if (els.trips) els.trips.textContent = formatNumber(stats.tripCount);
  if (els.places) els.places.textContent = formatNumber(stats.placeCount);
}

function formatNumber(n) {
  return new Intl.NumberFormat('vi-VN').format(n || 0);
}

function renderCharts() {
  // Chart.js integration placeholder
  const usersCtx = document.getElementById('chart-users');
  const tripsCtx = document.getElementById('chart-trips');

  if (usersCtx && typeof Chart !== 'undefined') {
    new Chart(usersCtx, {
      type: 'line',
      data: {
        labels: ['T2','T3','T4','T5','T6','T7','CN'],
        datasets: [{
          label: 'User mới',
          data: [12, 19, 15, 25, 22, 30, 18],
          borderColor: 'var(--accent)',
          backgroundColor: 'var(--accent-light)',
          tension: 0.4,
          fill: true
        }]
      },
      options: getChartOptions()
    });
  }

  if (tripsCtx && typeof Chart !== 'undefined') {
    new Chart(tripsCtx, {
      type: 'doughnut',
      data: {
        labels: ['Bản nháp', 'Đã tối ưu', 'Đã chốt'],
        datasets: [{
          data: [45, 30, 25],
          backgroundColor: ['var(--info-ink)', 'var(--accent)', 'var(--success-ink)'],
          borderWidth: 0
        }]
      },
      options: { ...getChartOptions(), maintainAspectRatio: false }
    });
  }
}

function getChartOptions() {
  return {
    responsive: true,
    maintainAspectRatio: false,
    plugins: { legend: { display: false } },
    scales: {
      x: { grid: { display: false }, ticks: { color: 'var(--ink-muted)' } },
      y: { grid: { color: 'var(--surface-hover)' }, ticks: { color: 'var(--ink-muted)' } }
    }
  };
}

function loadRecentActivity() {
  // Placeholder
  const container = document.getElementById('admin-activity');
  if (container) {
    container.innerHTML = `
      <div class="activity-item">
        <div class="activity-icon" style="background: var(--accent-light); color: var(--accent);">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
        </div>
        <div class="activity-content">
          <h4>Hệ thống sẵn sàng</h4>
          <p class="muted">Admin dashboard loaded</p>
        </div>
        <time class="activity-time">Vừa xong</time>
      </div>
    `;
  }
}

// ---- Navigation ----
function attachAdminListeners(container) {
  // Sidebar navigation
  container.querySelectorAll('[data-admin-page]').forEach(btn => {
    btn.addEventListener('click', () => switchAdminView(btn.dataset.adminPage));
  });

  // Sidebar toggle
  container.querySelector('#sidebar-toggle')?.addEventListener('click', () => {
    container.querySelector('.admin-sidebar')?.classList.toggle('collapsed');
  });

  // Quick action cards
  container.querySelectorAll('[data-action^="goto-"]').forEach(btn => {
    btn.addEventListener('click', () => switchAdminView(btn.dataset.action.replace('goto-', '')));
  });

  // Theme toggle
  container.querySelector('[data-action="toggle-theme"]')?.addEventListener('click', () => {
    Theme.toggleTheme();
  });
}

let currentView = 'dashboard';

function switchAdminView(view) {
  currentView = view;
  const content = document.getElementById('admin-content');
  if (!content) return;

  // Update nav active state
  document.querySelectorAll('[data-admin-page]').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.adminPage === view);
  });

  // Update header
  const titles = {
    dashboard: { title: 'Tổng quan', subtitle: 'Thống kê hệ thống & hoạt động gần đây' },
    users: { title: 'Quản lý người dùng', subtitle: 'Xem, tìm kiếm, khóa, phân quyền người dùng' },
    places: { title: 'Quản lý địa điểm', subtitle: 'Duyệt, chỉnh sửa, xóa địa điểm hệ thống & tùy chỉnh' },
    trips: { title: 'Quản lý hành trình', subtitle: 'Xem tất cả hành trình, lọc theo trạng thái' },
    settings: { title: 'Cài đặt hệ thống', subtitle: 'Gemini AI, CORS, Rate limiting, bảo mật' },
    logs: { title: 'Nhật ký hệ thống', subtitle: 'Theo dõi lỗi, cảnh báo, hoạt động hệ thống' },
  };
  const t = titles[view] || titles.dashboard;
  document.getElementById('admin-page-title').textContent = t.title;
  document.getElementById('admin-page-subtitle').textContent = t.subtitle;

  // Render view
  const views = {
    dashboard: renderDashboardView,
    users: renderUsersView,
    places: renderPlacesView,
    trips: renderTripsView,
    settings: renderSettingsView,
    logs: renderLogsView,
  };
  content.innerHTML = (views[view] || views.dashboard)();

  // Re-attach listeners for dynamic content
  attachDynamicListeners(view);

  // Load data for view
  if (view !== 'dashboard') loadViewData(view);
}

function attachDynamicListeners(view) {
  // Pagination buttons
  document.getElementById(`${view}-prev`)?.addEventListener('click', () => changePage(view, -1));
  document.getElementById(`${view}-next`)?.addEventListener('click', () => changePage(view, 1));

  // Search/filter
  document.getElementById(`${view}-search`)?.addEventListener('input', debounce(() => loadViewData(view, 0), 300));
  document.getElementById(`${view}-role-filter`)?.addEventListener('change', () => loadViewData(view, 0));
  document.getElementById(`${view}-category-filter`)?.addEventListener('change', () => loadViewData(view, 0));
  document.getElementById(`${view}-type-filter`)?.addEventListener('change', () => loadViewData(view, 0));
  document.getElementById(`${view}-status-filter`)?.addEventListener('change', () => loadViewData(view, 0));

  // Refresh logs
  document.getElementById('refresh-logs')?.addEventListener('click', () => loadViewData('logs'));
}

function loadViewData(view, page = 0) {
  // Placeholder - would call backend APIs
  console.log(`Load ${view} page ${page}`);
  // Update pagination UI
  const info = document.getElementById(`${view}-page-info`);
  if (info) info.textContent = `Trang ${page + 1} / 1`;
}

function changePage(view, delta) {
  // Placeholder
}

function debounce(fn, ms) {
  let timeout;
  return (...args) => {
    clearTimeout(timeout);
    timeout = setTimeout(() => fn(...args), ms);
  };
}

// ---- Helpers ----
function escapeHtml(str) {
  return String(str ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));
}