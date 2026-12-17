/**
 * AI Trip Planner - Places Page
 * Searchable catalog with filters, place cards, detail dialog
 */

let places = [];
let currentCategory = '';
let currentQuery = '';
let currentPage = 0;
const PAGE_SIZE = 20;
let isLoading = false;
let hasMore = true;

const CATEGORIES = [
    { value: '', label: 'Tất cả', icon: '' },
    { value: 'LANDMARK', label: 'Điểm nổi tiếng', icon: '🏛️' },
    { value: 'FOOD', label: 'Quán ăn', icon: '🍜' },
    { value: 'CAFE', label: 'Cà phê', icon: '☕' },
    { value: 'ENTERTAINMENT', label: 'Giải trí', icon: '🎡' }
  ];

  async function render(container) {
    container.innerHTML = `
      <div class="page-places fx-page-in">
        ${renderHeader()}
        ${renderToolbar()}
        <div class="places-results" id="places-results">
          <div class="places-count muted" id="places-count">Đang tải...</div>
          <div class="place-grid" id="place-grid"></div>
          <div class="load-more-container" id="load-more-container" style="display:none;">
            <button class="btn btn-outline" id="load-more-btn">Tải thêm</button>
          </div>
        </div>
      </div>
    `;

    attachListeners(container);
    await loadPlaces();
  }

  function renderHeader() {
    return `
      <div class="page-header">
        <div class="page-header-content">
          <p class="eyebrow">CHỌN NƠI BẠN MUỐN ĐẾN</p>
          <h1 class="page-header-title">Kho địa điểm tại Hà Nội</h1>
          <p class="page-header-subtitle">Tìm kiếm và thêm điểm hẹn vào giỏ hành trình của bạn</p>
        </div>
        <div class="page-header-actions">
          <button class="btn btn-outline" data-action="add-custom-place">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
            Thêm địa điểm mới
          </button>
        </div>
      </div>
    `;
  }

  function renderToolbar() {
    return `
      <div class="catalog-toolbar">
        <div class="search-wrapper">
          <svg class="search-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/></svg>
          <input type="text" class="search-input" id="places-search" placeholder="Tìm địa điểm: phở, cà phê, Văn Miếu..." value="${escapeHtml(currentQuery)}">
        </div>
        <div class="category-chips" id="category-chips">
          ${CATEGORIES.map(cat => `
            <button class="category-chip ${currentCategory === cat.value ? 'active' : ''}" data-category="${escapeHtml(cat.value)}" type="button">
              ${cat.icon ? `<span class="chip-icon">${cat.icon}</span>` : ''}
              ${escapeHtml(cat.label)}
            </button>
          `).join('')}
        </div>
      </div>
    `;
  }

  async function loadPlaces(append = false) {
    if (isLoading) return;
    isLoading = true;

    const grid = document.getElementById('place-grid');
    const countEl = document.getElementById('places-count');
    const loadMoreContainer = document.getElementById('load-more-container');
    const loadMoreBtn = document.getElementById('load-more-btn');

    if (!append) {
      grid.innerHTML = '<div class="skeleton-card"><div class="skeleton skeleton-avatar"></div><div class="skeleton skeleton-text" style="width: 80%"></div><div class="skeleton skeleton-text" style="width: 60%"></div></div>'.repeat(6);
      currentPage = 0;
      places = [];
    }

    try {
      const params = { page: currentPage, size: PAGE_SIZE, city: 'Hanoi' };
      if (currentCategory) params.category = currentCategory;
      if (currentQuery.trim()) params.q = currentQuery.trim();

      const response = await Api.searchPlaces(params);
      const newPlaces = response?.content || [];
      hasMore = newPlaces.length === PAGE_SIZE && !response.last;

      if (!append) places = [];
      places.push(...newPlaces);

      renderPlacesGrid(grid, places);
      countEl.textContent = `${places.length} địa điểm${response.totalElements ? ` (tổng ${response.totalElements})` : ''}`;
      loadMoreContainer.style.display = hasMore ? 'block' : 'none';
      loadMoreBtn.disabled = false;
    } catch (error) {
      console.error('Load places error:', error);
      if (!append) {
        grid.innerHTML = `
          <div class="empty-state">
            <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><circle cx="12" cy="12" r="10"/><path d="M12 8v4M12 16h.01"/></svg>
            <h3 class="empty-state-title">Không thể tải địa điểm</h3>
            <p class="empty-state-text">${error.message}</p>
            <button class="btn btn-primary mt-4" onclick="window.location.reload()">Thử lại</button>
          </div>
        `;
      }
    } finally {
      isLoading = false;
    }
  }

  function renderPlacesGrid(grid, placesToRender) {
    if (!placesToRender.length) {
      grid.innerHTML = `
        <div class="empty-state" style="grid-column: 1/-1;">
          <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/></svg>
          <h3 class="empty-state-title">Không tìm thấy địa điểm</h3>
          <p class="empty-state-text">Thử thay đổi từ khóa hoặc bộ lọc</p>
        </div>
      `;
      return;
    }

    grid.innerHTML = placesToRender.map(place => renderPlaceCard(place)).join('');

    // Animate new cards
    if (window.Motion) {
      window.Motion.staggerIn(grid.querySelectorAll('.place-card'), 0, 30);
    }
  }

  function renderPlaceCard(place) {
    const address = [place.district, place.city].filter(Boolean).join(', ') || place.address || 'Hà Nội';
    const price = place.estimatedPrice ? formatMoney(place.estimatedPrice) : 'Chưa cập nhật';
    const categoryLabel = getCategoryLabel(place.category);
    const categoryIcon = getCategoryIcon(place.category);

    return `
      <article class="place-card" data-place-id="${place.id}">
        <div class="place-art" style="background: var(--${place.category.toLowerCase()}-light, var(--accent-light));">
          <span class="place-emoji" aria-hidden="true">${categoryIcon}</span>
        </div>
        <div class="place-card-content">
          <div class="place-card-top">
            <span class="category-label">${escapeHtml(categoryLabel)}</span>
            <span class="place-duration">${formatMinutes(place.averageVisitMinutes)}</span>
          </div>
          <h3 class="place-name">${escapeHtml(place.name)}</h3>
          <p class="place-address">${escapeHtml(address)}</p>
          <div class="place-meta">
            <span>◷ ${formatMinutes(place.averageVisitMinutes)}</span>
            <strong>${escapeHtml(price)}</strong>
          </div>
          <div class="place-card-actions">
            <button class="btn btn-outline btn-sm" data-action="quick-must" data-place-id="${place.id}">☆ Must-visit</button>
            <button class="btn btn-primary btn-sm" data-action="quick-add" data-place-id="${place.id}">＋ Thêm</button>
          </div>
        </div>
      </article>
    `;
  }

  function attachListeners(container) {
    // Search input
    const searchInput = container.querySelector('#places-search');
    let searchTimeout;
    searchInput?.addEventListener('input', (e) => {
      clearTimeout(searchTimeout);
      currentQuery = e.target.value;
      searchTimeout = setTimeout(() => {
        currentPage = 0;
        loadPlaces();
      }, 300);
    });

    // Category chips
    container.querySelectorAll('.category-chip').forEach(chip => {
      chip.addEventListener('click', () => {
        currentCategory = chip.dataset.category || '';
        container.querySelectorAll('.category-chip').forEach(c => c.classList.toggle('active', c.dataset.category === currentCategory));
        currentPage = 0;
        loadPlaces();
      });
    });

    // Load more
    container.querySelector('#load-more-btn')?.addEventListener('click', () => {
      currentPage++;
      loadPlaces(true);
    });

    // Quick add/must
    container.querySelectorAll('[data-action="quick-add"]').forEach(btn => {
      btn.addEventListener('click', async (e) => {
        e.stopPropagation();
        const placeId = btn.dataset.placeId;
        await addToBucket(placeId, false);
        Components.Toast.success('Đã thêm vào giỏ hành trình');
      });
    });

    container.querySelectorAll('[data-action="quick-must"]').forEach(btn => {
      btn.addEventListener('click', async (e) => {
        e.stopPropagation();
        const placeId = btn.dataset.placeId;
        await addToBucket(placeId, true);
        Components.Toast.success('Đã thêm và đánh dấu Must-visit');
      });
    });

    // Place card click -> detail dialog
    container.querySelectorAll('.place-card').forEach(card => {
      card.addEventListener('click', (e) => {
        if (e.target.closest('button')) return;
        const placeId = card.dataset.placeId;
        const place = places.find(p => p.id === placeId);
        if (place) showPlaceDetail(place);
      });
    });

    // Add custom place
    container.querySelector('[data-action="add-custom-place"]')?.addEventListener('click', () => {
      showCustomPlaceDialog();
    });
  }

  async function addToBucket(placeId, mustVisit) {
    try {
      await Api.addToBucket({ placeId, mustVisit, note: null });
    } catch (error) {
      Components.Toast.error(error.message);
      throw error;
    }
  }

  function showPlaceDetail(place) {
    const openTime = place.openTime ? place.openTime.slice(0, 5) : null;
    const closeTime = place.closeTime ? place.closeTime.slice(0, 5) : null;
    const hours = openTime && closeTime ? `${openTime} – ${closeTime}` : 'Chưa xác minh';

    const content = `
      <div class="detail-dialog">
        <div class="detail-header">
          <div class="detail-art" style="background: var(--${place.category.toLowerCase()}-light, var(--accent-light));">
            ${getCategoryIcon(place.category)}
          </div>
          <div class="detail-info">
            <span class="category-label">${escapeHtml(getCategoryLabel(place.category))}</span>
            <h2>${escapeHtml(place.name)}</h2>
            <p class="muted">${escapeHtml(place.address || 'Địa chỉ chưa cập nhật')}${place.district ? ` · ${escapeHtml(place.district)}` : ''}, ${escapeHtml(place.city || 'Hà Nội')}</p>
          </div>
        </div>
        <p class="muted" style="margin-top: var(--space-4);">${escapeHtml(place.description || 'Một điểm hẹn thú vị để thêm vào hành trình khám phá Hà Nội.')}</p>
        <div class="detail-facts">
          <div class="detail-fact"><strong>◷ ${formatMinutes(place.averageVisitMinutes)}</strong><span>Thời lượng trung bình</span></div>
          <div class="detail-fact"><strong>${escapeHtml(hours)}</strong><span>Giờ mở cửa</span></div>
          <div class="detail-fact"><strong>${escapeHtml(formatMoney(place.estimatedPrice))}</strong><span>Chi phí dự kiến / người</span></div>
        </div>
        <p class="muted" style="margin-top: var(--space-4);">Tọa độ: ${place.latitude}, ${place.longitude}</p>
        <div class="dialog-footer" style="margin-top: var(--space-6); border-top: 1px solid var(--surface-hover); padding-top: var(--space-4);">
          <button class="btn btn-outline" data-action="detail-must" data-place-id="${place.id}">★ Must-visit</button>
          <button class="btn btn-primary" data-action="detail-add" data-place-id="${place.id}">Thêm vào giỏ hành trình</button>
        </div>
      </div>
    `;

    const dialog = Components.Dialog.create({
      title: place.name,
      content,
      size: 'default',
      onConfirm: () => {},
      showCancel: false
    });
    dialog.open();

    // Attach dialog button listeners
    dialog.element.querySelector('[data-action="detail-add"]')?.addEventListener('click', async () => {
      await addToBucket(place.id, false);
      Components.Toast.success('Đã thêm vào giỏ hành trình');
      dialog.close(true);
    });

    dialog.element.querySelector('[data-action="detail-must"]')?.addEventListener('click', async () => {
      await addToBucket(place.id, true);
      Components.Toast.success('Đã thêm và đánh dấu Must-visit');
      dialog.close(true);
    });
  }

  function showCustomPlaceDialog() {
    if (!Api.isAuthenticated()) {
      Components.Dialog.alert('Bạn cần đăng nhập để thêm địa điểm tùy chỉnh. Địa điểm do người dùng ghim cần được gắn với tài khoản để bạn quản lý sau này.', 'Đăng nhập để thêm địa điểm');
      return;
    }

    const content = `
      <form id="custom-place-form" class="dialog-form">
        <div class="form-grid">
          <div class="form-field">
            <label for="custom-name">Tên địa điểm</label>
            <input type="text" id="custom-name" name="name" maxlength="200" placeholder="Ví dụ: Cà phê Giảng" required>
          </div>
          <div class="form-field">
            <label for="custom-category">Phân loại</label>
            <select id="custom-category" name="category" required>
              ${CATEGORIES.filter(c => c.value).map(c => `<option value="${c.value}">${c.icon} ${c.label}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="form-field">
          <label for="custom-address">Địa chỉ chi tiết</label>
          <input type="text" id="custom-address" name="address" maxlength="500" placeholder="Số, đường, phường..." required>
        </div>
        <div class="form-grid">
          <div class="form-field">
            <label for="custom-city">Thành phố</label>
            <input type="text" id="custom-city" name="city" maxlength="120" value="Hanoi" required>
          </div>
          <div class="form-field">
            <label for="custom-district">Quận / huyện</label>
            <input type="text" id="custom-district" name="district" maxlength="120" placeholder="Hoàn Kiếm, Ba Đình...">
          </div>
        </div>
        <div class="form-grid">
          <div class="form-field">
            <label for="custom-latitude">Vĩ độ (Latitude)</label>
            <input type="number" id="custom-latitude" name="latitude" step="0.000001" min="-90" max="90" placeholder="21.0285" required>
          </div>
          <div class="form-field">
            <label for="custom-longitude">Kinh độ (Longitude)</label>
            <input type="number" id="custom-longitude" name="longitude" step="0.000001" min="-180" max="180" placeholder="105.8542" required>
          </div>
        </div>
        <div class="form-field">
          <label>Chọn tọa độ trên bản đồ</label>
          <div id="custom-location-map" class="custom-map" style="height: 200px; border-radius: var(--radius-md); overflow: hidden;">
            <div class="map-placeholder">Đang tải bản đồ...</div>
          </div>
          <p class="form-note">Nhấn vào bản đồ để ghim tọa độ. Bạn cũng có thể nhập trực tiếp ở ô phía trên.</p>
        </div>
        <div class="form-grid">
          <div class="form-field">
            <label for="custom-duration">Thời lượng TB (phút)</label>
            <input type="number" id="custom-duration" name="averageVisitMinutes" min="1" max="1440" value="60" required>
          </div>
          <div class="form-field">
            <label for="custom-price">Chi phí TB / người (VNĐ)</label>
            <input type="number" id="custom-price" name="estimatedPrice" min="0" step="1000" placeholder="50000">
          </div>
        </div>
        <div class="form-grid">
          <div class="form-field">
            <label for="custom-open">Giờ mở cửa</label>
            <input type="time" id="custom-open" name="openTime">
          </div>
          <div class="form-field">
            <label for="custom-close">Giờ đóng cửa</label>
            <input type="time" id="custom-close" name="closeTime">
          </div>
        </div>
        <div class="form-field">
          <label for="custom-description">Mô tả (không bắt buộc)</label>
          <textarea id="custom-description" name="description" maxlength="4000" rows="3" placeholder="Điều gì khiến nơi này đáng ghé?"></textarea>
        </div>
        <label class="check-row"><input name="addToBucket" type="checkbox" checked> Thêm ngay vào giỏ hành trình & đánh dấu Must-visit</label>
        <div class="dialog-footer">
          <button type="button" class="btn btn-outline" data-action="cancel">Hủy</button>
          <button type="submit" class="btn btn-primary">Lưu địa điểm</button>
        </div>
      </form>
    `;

    const dialog = Components.Dialog.create({
      title: 'Ghim một nơi mới',
      content,
      size: 'wide',
      onConfirm: () => {},
      showCancel: false
    });
    dialog.open();

    // Initialize map after dialog opens
    setTimeout(() => initCustomPlaceMap(dialog), 100);

    // Form submit
    dialog.element.querySelector('#custom-place-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const form = e.target;
      const formData = new FormData(form);

      const openTime = formData.get('openTime');
      const closeTime = formData.get('closeTime');
      if ((openTime && !closeTime) || (!openTime && closeTime)) {
        Components.Toast.error('Hãy nhập cả giờ mở cửa và giờ đóng cửa');
        return;
      }

      const payload = {
        name: formData.get('name').trim(),
        category: formData.get('category'),
        description: formData.get('description').trim() || null,
        address: formData.get('address').trim(),
        city: formData.get('city').trim() || 'Hanoi',
        district: formData.get('district').trim() || null,
        timezoneId: 'Asia/Ho_Chi_Minh',
        latitude: Number(formData.get('latitude')),
        longitude: Number(formData.get('longitude')),
        averageVisitMinutes: Number(formData.get('averageVisitMinutes')),
        openTime: openTime ? `${openTime}:00` : null,
        closeTime: closeTime ? `${closeTime}:00` : null,
        estimatedPrice: formData.get('estimatedPrice') ? Number(formData.get('estimatedPrice')) : null
      };

      dialog.setLoading(true);
      try {
        const place = await Api.createPlace(payload);
        if (formData.get('addToBucket')) {
          await Api.addToBucket({ placeId: place.id, mustVisit: true, note: null });
        }
        Components.Toast.success('Đã lưu địa điểm mới');
        dialog.close(true);
        loadPlaces(); // Refresh list
      } catch (error) {
        Components.Toast.error(error.message);
      } finally {
        dialog.setLoading(false);
      }
    });
  }

  function initCustomPlaceMap(dialog) {
    const mapContainer = dialog.element.querySelector('#custom-location-map');
    if (!mapContainer || !window.Maps?.isLoaded()) {
      mapContainer.innerHTML = '<div class="map-placeholder" style="display:flex;align-items:center;justify-content:center;height:100%;color:var(--ink-subtle)">Google Maps chưa sẵn sàng. Hãy nhập tọa độ thủ công.</div>';
      return;
    }

    mapContainer.innerHTML = '';
    const map = window.Maps.initMap(mapContainer, {
      center: { lat: 21.0285, lng: 105.8542 },
      zoom: 13,
      scrollwheel: false
    });

    let marker = new google.maps.marker.AdvancedMarkerElement({
      map,
      position: { lat: 21.0285, lng: 105.8542 }
    });

    map.addListener('click', (e) => {
      const lat = e.latLng.lat();
      const lng = e.latLng.lng();
      marker.position = { lat, lng };
      dialog.element.querySelector('#custom-latitude').value = lat.toFixed(6);
      dialog.element.querySelector('#custom-longitude').value = lng.toFixed(6);
    });
  }

  // Helpers
  function getCategoryLabel(category) {
    const labels = { LANDMARK: 'Điểm nổi tiếng', FOOD: 'Quán ăn', CAFE: 'Cà phê', ENTERTAINMENT: 'Giải trí' };
    return labels[category] || 'Địa điểm';
  }

  function getCategoryIcon(category) {
    const icons = { LANDMARK: '🏛️', FOOD: '🍜', CAFE: '☕', ENTERTAINMENT: '🎡' };
    return icons[category] || '📍';
  }

  function formatMinutes(minutes) {
    if (!minutes) return '--';
    const m = Number(minutes);
    if (m < 60) return `${m} phút`;
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}p` : `${h} giờ`;
  }

  function formatMoney(value) {
    if (!value) return 'Chưa cập nhật';
    return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(Number(value));
  }

  function escapeHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  }

export { render };