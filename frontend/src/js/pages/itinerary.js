/**
 * AI Trip Planner - Itinerary Page
 * Timeline, route map, stats, AI suggestions, share and finalize
 */

let trip = null;
let estimate = null;
let suggestions = [];
let tripId = null;
let sharedMode = false;

export async function render(container, params = {}) {
    tripId = params.params?.id || params.id || Api.getCurrentTripId();
    if (!tripId) {
      container.innerHTML = renderEmptyState();
      return;
    }

    try {
      [trip, estimate] = await Promise.all([
        Api.getTrip(tripId),
        Api.getItinerary(tripId)
      ]);
      suggestions = await Api.listSuggestions(tripId).catch(() => []);
      Api.saveTripId(tripId);

      container.innerHTML = renderPage();
      attachListeners(container);
      renderMap();

      if (window.Motion) window.Motion.mountCards(container);
    } catch (error) {
      console.error('Itinerary render error:', error);
      container.innerHTML = `<div class="empty-state"><h2>Không thể tải lịch trình</h2><p>${escapeHtml(error.message)}</p><a href="/bucket" data-link class="btn btn-primary mt-4">Quay lại giỏ hành trình</a></div>`;
    }
  }

  function renderPage() {
    const stops = estimate?.stops || [];
    const finalized = trip?.status === 'FINALIZED' || sharedMode;
    const pending = suggestions.filter(s => s.status === 'PENDING');

    return `
      <div class="page-itinerary fx-page-in">
        ${renderHeader(finalized)}
        ${renderWarnings()}
        ${renderStats()}
        <div class="itinerary-layout">
          <section class="card timeline-panel">
            <div class="section-header">
              <div><h2 class="section-title">Lịch trình theo khung giờ</h2><p class="muted">${stops.length} điểm dừng · ${formatMinutes(estimate?.totalEstimatedMinutes)}</p></div>
              ${finalized ? '' : `<button class="btn btn-outline btn-sm" data-action="optimize-trip">✦ Tối ưu bằng AI</button>`}
            </div>
            ${stops.length ? `<div class="timeline">${stops.map((stop, i) => renderStop(stop, i, stops.length, finalized)).join('')}</div>` : `<div class="empty-state"><h3>Chưa có điểm dừng</h3><p>Thêm địa điểm vào giỏ rồi tính lại hành trình</p><a href="/bucket" data-link class="btn btn-primary mt-3">Mở giỏ hành trình</a></div>`}
          </section>
          <section class="card map-panel">
            <div class="section-header"><div><h2 class="section-title">Bản đồ cung đường</h2><p class="muted">${stops.length ? `Xuất phát: ${escapeHtml(trip.originName)}` : 'Chưa có điểm dừng'}</p></div></div>
            <div id="route-map" class="route-map"><div class="map-placeholder"><span class="spinner"></span><p>Đang tải Google Maps...</p></div></div>
            <div class="map-caption"><span>Google Maps</span><span>${stops.length} điểm đến</span></div>
          </section>
        </div>
        <div class="itinerary-lower">
          ${!finalized ? renderSuggestions(pending) : ''}
          <section class="card tips-card"><p class="eyebrow">ĐI CHƠI THẬT THẢNH THƠI</p><h2>Một vài điều nên nhớ</h2><ul><li>Kiểm tra lại giờ mở cửa và tình hình hoạt động trong ngày trước khi đi.</li><li>Chừa thời gian nghỉ giữa các điểm; đừng cố nhồi quá nhiều lịch.</li><li>Đi xe máy/ô tô nên kiểm tra chỗ gửi xe gần điểm đến.</li><li>Chuẩn bị nước, áo chống nắng và phương án trong nhà nếu thời tiết đổi.</li></ul></section>
        </div>
      </div>
    `;
  }

  function renderHeader(finalized) {
    const statusLabels = { DRAFT: 'Bản nháp', OPTIMIZED: 'Đã tối ưu', FINALIZED: 'Đã chốt' };
    return `
      <div class="itinerary-top page-header">
        <div class="page-header-content">
          <p class="eyebrow">HÀNH TRÌNH CỦA BẠN · ${formatDate(trip?.startDatetime)}</p>
          <h1 class="page-header-title">${escapeHtml(trip?.name || 'Một ngày thật vui')}</h1>
          <p class="page-header-subtitle">${escapeHtml(trip?.originName || 'Điểm xuất phát')} → ${estimate?.stops?.length || 0} điểm đến · ${getTransportLabel(trip?.transportMode)} <span class="badge badge-${trip?.status === 'FINALIZED' ? 'success' : 'primary'}">${statusLabels[trip?.status] || 'Bản nháp'}</span></p>
        </div>
        <div class="page-header-actions">
          <button class="btn btn-outline btn-sm" data-action="print-itinerary">⎙ In / PDF</button>
          ${finalized ? `<button class="btn btn-primary btn-sm" data-action="share-trip">Chia sẻ</button>` : `<button class="btn btn-primary btn-sm" data-action="finalize-trip" ${estimate?.stops?.length ? '' : 'disabled'}>Chốt kế hoạch</button>`}
        </div>
      </div>
    `;
  }

  function renderWarnings() {
    const warnings = [];
    if (estimate?.overTime) warnings.push(`Lịch trình vượt quỹ thời gian ${formatMinutes(estimate.overTimeMinutes)}.`);
    (estimate?.openingHoursConflicts || []).forEach(w => warnings.push(w));
    if (!warnings.length) return '';
    return `<div class="warning-banner"><span class="warning-icon">⚠</span><div><strong>Cần lưu ý trước khi khởi hành</strong><p>${warnings.map(escapeHtml).join(' ')}</p></div></div>`;
  }

  function renderStats() {
    return `
      <div class="stats-grid">
        <article class="stat-card"><span class="stat-label">Khoảng cách ước tính</span><strong class="stat-value">${((estimate?.totalDistanceMeters || 0) / 1000).toFixed(1)} km</strong><span class="stat-sub">Không tính chặng quay về</span></article>
        <article class="stat-card"><span class="stat-label">Tổng thời gian dự kiến</span><strong class="stat-value accent">${formatMinutes(estimate?.totalEstimatedMinutes)}</strong><span class="stat-sub">Di chuyển + chờ + ghé thăm</span></article>
        <article class="stat-card"><span class="stat-label">Quỹ thời gian</span><strong class="stat-value">${formatMinutes(estimate?.budgetMinutes)}</strong><span class="stat-sub">${estimate?.overTime ? `Vượt ${formatMinutes(estimate.overTimeMinutes)}` : 'Đang trong giới hạn'}</span></article>
        <article class="stat-card"><span class="stat-label">Số điểm dừng</span><strong class="stat-value">${estimate?.stops?.length || 0}</strong><span class="stat-sub">${estimate?.openingHoursConflicts?.length ? `${estimate.openingHoursConflicts.length} điểm cần kiểm tra giờ` : 'Lịch trình đã được tính lại'}</span></article>
      </div>
    `;
  }

  function renderStop(stop, index, count, finalized) {
    const conflict = stop.openingHoursConflict ? '<span class="badge badge-warning">Kiểm tra giờ mở cửa</span>' : '';
    return `
      <article class="timeline-stop" data-stop-id="${stop.id}">
        <div class="timeline-marker">${index + 1}</div>
        <div class="timeline-content">
          <div class="timeline-time">${formatTime(stop.plannedStartAt)} – ${formatTime(stop.plannedEndAt)} ${conflict}</div>
          <div class="timeline-name-row"><h3 class="timeline-name">${escapeHtml(stop.placeName)}</h3>${stop.mustVisit ? '<span class="badge badge-primary">★ Must-visit</span>' : ''}</div>
          <p class="timeline-address">${escapeHtml(stop.address || getCategoryLabel(stop.category))} · ${formatMinutes(stop.travelDurationMinutes)} di chuyển${stop.waitingMinutes ? ` · chờ ${formatMinutes(stop.waitingMinutes)}` : ''}</p>
          <div class="timeline-controls">
            ${finalized ? `<span class="duration-control">Thời lượng ghé <strong>${formatMinutes(stop.visitDurationMinutes)}</strong></span>` : `<label class="duration-control">Thời gian ghé <input type="number" min="1" max="1440" value="${stop.visitDurationMinutes}" data-action="edit-duration" data-stop-id="${stop.id}"> phút</label><span class="order-controls"><button type="button" data-action="move-stop" data-stop-id="${stop.id}" data-direction="-1" aria-label="Di chuyển lên" ${index === 0 ? 'disabled' : ''}>↑</button><button type="button" data-action="move-stop" data-stop-id="${stop.id}" data-direction="1" aria-label="Di chuyển xuống" ${index === count - 1 ? 'disabled' : ''}>↓</button></span>`}
          </div>
        </div>
      </article>
      ${index < count - 1 ? `<div class="leg-summary">↓ ${formatMinutes(estimate.stops[index + 1]?.travelDurationMinutes || 0)} di chuyển đến điểm tiếp theo</div>` : ''}
    `;
  }

  function renderSuggestions(pending) {
    return `
      <section class="card suggestions-panel">
        <div class="section-header"><div><p class="eyebrow">GỢI Ý CÓ KIỂM CHỨNG</p><h2 class="section-title">Điểm cần thêm hay bớt?</h2><p class="muted">AI chỉ dùng địa điểm có thật trong kho và không đề xuất bỏ điểm Must-visit.</p></div><button class="btn btn-outline btn-sm" data-action="generate-suggestions" ${!estimate?.stops?.length ? 'disabled' : ''}>✦ Tạo gợi ý</button></div>
        <div class="suggestion-list">${pending.length ? pending.map(renderSuggestion).join('') : '<div class="suggestion-empty">Chưa có gợi ý đang chờ. Yêu cầu AI tìm điểm gần cung đường hoặc bỏ điểm không ưu tiên.</div>'}</div>
      </section>
    `;
  }

  function renderSuggestion(s) {
    const isAdd = s.suggestionType === 'ADD_STOP';
    const title = isAdd ? s.suggestedPlaceName : s.targetStopName;
    return `
      <article class="suggestion-card">
        <span class="badge badge-${isAdd ? 'success' : 'warning'}">${isAdd ? '＋ THÊM ĐIỂM' : '− BỎ ĐIỂM'}</span>
        <h3>${isAdd ? `Gợi ý ghé ${escapeHtml(title || 'một địa điểm')}` : `Cân nhắc bỏ ${escapeHtml(title || 'điểm dừng')}`}</h3>
        <p>${escapeHtml(s.reason)}</p>
        <div class="suggestion-actions"><button class="btn btn-primary btn-sm" data-action="decide-suggestion" data-decision="ACCEPT" data-suggestion-id="${s.id}">${isAdd ? 'Thêm vào lịch trình' : 'Chấp nhận bỏ'}</button><button class="btn btn-outline btn-sm" data-action="decide-suggestion" data-decision="REJECT" data-suggestion-id="${s.id}">Bỏ qua</button></div>
      </article>
    `;
  }

  async function renderMap() {
    const host = document.getElementById('route-map');
    if (!host) return;

    const apiKey = import.meta.env?.VITE_GOOGLE_MAPS_API_KEY || '';
    if (!apiKey) {
      host.innerHTML = '<div class="map-placeholder"><p>Chưa cấu hình Google Maps API Key.</p><small>Thêm VITE_GOOGLE_MAPS_API_KEY vào frontend/.env</small></div>';
      return;
    }

    try {
      await Maps.loadGoogleMaps(apiKey);
      host.innerHTML = '';
      const origin = { lat: Number(trip.originLatitude), lng: Number(trip.originLongitude) };
      const map = Maps.initMap(host, { center: origin, zoom: 13, mapId: import.meta.env?.VITE_GOOGLE_MAP_ID });
      const stops = (estimate.stops || []).map(s => ({
        lat: Number(s.latitude),
        lng: Number(s.longitude),
        name: s.placeName,
        category: s.category,
        address: s.address,
        visitDurationMinutes: s.visitDurationMinutes
      }));
      Maps.addMarkers(stops, origin);
      Maps.drawRoute([origin, ...stops.map(s => ({ lat: s.lat, lng: s.lng }))], { animate: true });
    } catch (error) {
      console.error('Google Maps error:', error);
      host.innerHTML = `<div class="map-placeholder"><p>Không thể tải Google Maps</p><small>${escapeHtml(error.message)}</small></div>`;
    }
  }

  function attachListeners(container) {
    container.querySelector('[data-action="optimize-trip"]')?.addEventListener('click', optimizeTrip);
    container.querySelector('[data-action="generate-suggestions"]')?.addEventListener('click', generateSuggestions);
    container.querySelector('[data-action="finalize-trip"]')?.addEventListener('click', finalizeTrip);
    container.querySelector('[data-action="share-trip"]')?.addEventListener('click', shareTrip);
    container.querySelector('[data-action="print-itinerary"]')?.addEventListener('click', () => window.print());

    container.querySelectorAll('[data-action="move-stop"]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const stops = [...(estimate.stops || [])];
        const i = stops.findIndex(s => s.id === btn.dataset.stopId);
        const next = i + Number(btn.dataset.direction);
        if (i >= 0 && next >= 0 && next < stops.length) {
          [stops[i], stops[next]] = [stops[next], stops[i]];
          await saveStopEdits(stops);
        }
      });
    });

    container.querySelectorAll('[data-action="edit-duration"]').forEach(input => {
      input.addEventListener('change', async () => {
        const stops = estimate.stops.map(s => ({ ...s, visitDurationMinutes: s.id === input.dataset.stopId ? Number(input.value) : s.visitDurationMinutes }));
        if (stops.some(s => !Number.isInteger(s.visitDurationMinutes) || s.visitDurationMinutes <= 0)) {
          Components.Toast.error('Thời lượng ghé phải là số phút lớn hơn 0');
          return;
        }
        await saveStopEdits(stops);
      });
    });

    container.querySelectorAll('[data-action="decide-suggestion"]').forEach(btn => {
      btn.addEventListener('click', async () => decideSuggestion(btn.dataset.suggestionId, btn.dataset.decision));
    });
  }

  async function saveStopEdits(stops) {
    try {
      estimate = await Api.updateTripStops(tripId, stops.map(s => ({ stopId: s.id, visitDurationMinutes: s.visitDurationMinutes })));
      trip = await Api.getTrip(tripId);
      suggestions = await Api.listSuggestions(tripId).catch(() => []);
      const container = document.getElementById('page-container');
      await render(container, { id: tripId });
      Components.Toast.success('Đã cập nhật thứ tự và tính lại lịch trình');
    } catch (error) { Components.Toast.error(error.message); }
  }

  async function optimizeTrip() {
    try {
      const btn = document.querySelector('[data-action="optimize-trip"]');
      Components.setButtonLoading(btn, true);
      estimate = await Api.optimizeTrip(tripId);
      trip = await Api.getTrip(tripId);
      const container = document.getElementById('page-container');
      await render(container, { id: tripId });
      Components.Toast.success('AI đã tối ưu thứ tự và backend đã tính lại lịch trình');
    } catch (error) { Components.Toast.error(error.message); }
  }

  async function generateSuggestions() {
    try {
      const btn = document.querySelector('[data-action="generate-suggestions"]');
      Components.setButtonLoading(btn, true);
      await Api.generateSuggestions(tripId);
      suggestions = await Api.listSuggestions(tripId);
      const container = document.getElementById('page-container');
      await render(container, { id: tripId });
      Components.Toast.success('Đã tạo gợi ý từ AI');
    } catch (error) { Components.Toast.error(error.message); }
  }

  async function decideSuggestion(suggestionId, decision) {
    try {
      const response = await Api.decideSuggestion(tripId, suggestionId, decision);
      if (response.estimate) estimate = response.estimate;
      trip = await Api.getTrip(tripId);
      suggestions = await Api.listSuggestions(tripId);
      const container = document.getElementById('page-container');
      await render(container, { id: tripId });
      Components.Toast.success(decision === 'ACCEPT' ? 'Đã áp dụng gợi ý và tính lại hành trình' : 'Đã từ chối gợi ý');
    } catch (error) { Components.Toast.error(error.message); }
  }

  async function finalizeTrip() {
    const warning = estimate?.overTime || estimate?.openingHoursConflicts?.length;
    const message = warning ? 'Lịch trình đang có cảnh báo. Bạn xác nhận vẫn muốn chốt và khóa kế hoạch?' : 'Sau khi chốt, bạn sẽ không thể sửa hành trình. Tiếp tục?';
    if (!await Components.Dialog.confirm(message, 'Chốt kế hoạch')) return;
    try {
      trip = await Api.finalizeTrip(tripId);
      estimate = await Api.getItinerary(tripId);
      const container = document.getElementById('page-container');
      await render(container, { id: tripId });
      Components.Toast.success('Kế hoạch đã chốt. Bạn có thể in hoặc chia sẻ.');
    } catch (error) { Components.Toast.error(error.message); }
  }

  async function shareTrip() {
    try {
      const response = await Api.shareTrip(tripId);
      const url = new URL(window.location.href);
      url.search = new URLSearchParams({ share: response.shareToken }).toString();
      const content = `<p>Chia sẻ liên kết lịch trình của bạn:</p><input class="form-control" id="share-url" value="${escapeHtml(url.toString())}" readonly><p class="muted" style="margin-top:var(--space-2)">Bất kỳ ai có liên kết đều có thể xem lịch trình.</p>`;
      const dialog = Components.Dialog.create({ title: 'Chia sẻ hành trình', content, confirmText: 'Sao chép liên kết', showCancel: true });
      dialog.open().then(async result => {
        if (result) {
          try { await navigator.clipboard.writeText(url.toString()); Components.Toast.success('Đã sao chép liên kết'); }
          catch { document.getElementById('share-url')?.select(); }
        }
      });
    } catch (error) { Components.Toast.error(error.message); }
  }

  function renderEmptyState() {
    return `<div class="empty-state"><h1>Hành trình của bạn đang chờ được xếp lịch</h1><p>Chọn địa điểm, nhập điểm xuất phát và quỹ thời gian trước nhé.</p><a href="/bucket" class="btn btn-primary mt-4" data-link>Mở giỏ & thiết lập chuyến đi</a></div>`;
  }

  function getTransportLabel(mode) { return { MOTORBIKE: 'Xe máy', CAR: 'Ô tô / Taxi', WALK_TAXI: 'Đi bộ / Taxi' }[mode] || 'Phương tiện'; }
  function getCategoryLabel(cat) { return { LANDMARK: 'Điểm nổi tiếng', FOOD: 'Quán ăn', CAFE: 'Cà phê', ENTERTAINMENT: 'Giải trí' }[cat] || 'Địa điểm'; }
  function formatMinutes(v) { if (!v) return '0 phút'; const n = Number(v); if (n < 60) return `${n} phút`; const h = Math.floor(n / 60), m = n % 60; return m ? `${h}h ${m}p` : `${h} giờ`; }
  function formatTime(v) { return v ? new Intl.DateTimeFormat('vi-VN', { hour: '2-digit', minute: '2-digit' }).format(new Date(v)) : '--:--'; }
  function formatDate(v) { return v ? new Intl.DateTimeFormat('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' }).format(new Date(v)) : 'Chưa đặt ngày'; }
  function escapeHtml(s) { return String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }