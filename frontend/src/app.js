const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || "").replace(/\/+$/, "");
const API_ROOT = `${API_BASE_URL}/api/v1`;
const SESSION_KEY_STORAGE = "aitripplanner.sessionKey";
const AUTH_STORAGE = "aitripplanner.auth";
const TRIP_STORAGE = "aitripplanner.currentTripId";
const HANOI_ORIGIN = { name: "Hồ Hoàn Kiếm, Hà Nội", latitude: 21.0285, longitude: 105.8542 };

const CATEGORY_LABELS = {
  LANDMARK: "Điểm nổi tiếng",
  FOOD: "Quán ăn",
  CAFE: "Cà phê",
  ENTERTAINMENT: "Giải trí"
};
const CATEGORY_ICONS = { LANDMARK: "🏛️", FOOD: "🍜", CAFE: "☕", ENTERTAINMENT: "🎡" };
const TRANSPORT_LABELS = { MOTORBIKE: "Xe máy", CAR: "Ô tô / Taxi", WALK_TAXI: "Đi bộ / Taxi" };
const STATUS_LABELS = { DRAFT: "Bản nháp", OPTIMIZED: "Đã tối ưu", FINALIZED: "Đã chốt" };

const state = {
  page: "home",
  query: "",
  category: "",
  places: [],
  placesRequestId: 0,
  draftBudgetMinutes: null,
  draftTransportMode: null,
  bucket: null,
  sessionKey: localStorage.getItem(SESSION_KEY_STORAGE),
  auth: readStoredAuth(),
  trip: null,
  tripId: localStorage.getItem(TRIP_STORAGE),
  estimate: null,
  suggestions: [],
  sharedMode: false,
  sharedError: null,
  map: null,
  customMap: null,
  accountMode: "login",
  toastTimer: null
};

const app = document.getElementById("app");

function readStoredAuth() {
  try {
    const stored = JSON.parse(localStorage.getItem(AUTH_STORAGE) || "null");
    return stored && stored.tokens && stored.tokens.accessToken ? stored : null;
  } catch {
    return null;
  }
}

function storeAuth(auth) {
  state.auth = auth;
  if (auth) {
    localStorage.setItem(AUTH_STORAGE, JSON.stringify(auth));
  } else {
    localStorage.removeItem(AUTH_STORAGE);
  }
  updateHeader();
}

function updateHeader() {
  const count = document.getElementById("bucket-count");
  if (count) count.textContent = String(state.bucket?.items?.length || 0);
  const label = document.getElementById("account-label");
  if (label) {
    label.textContent = state.auth?.user?.displayName || (state.auth ? "Tài khoản" : "Đăng nhập");
  }
  document.querySelectorAll(".nav-link").forEach((link) => {
    link.classList.toggle("active", link.dataset.page === state.page);
  });
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;"
  })[character]);
}

function money(value) {
  if (value === null || value === undefined || value === "") return "Chưa cập nhật";
  return new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0
  }).format(Number(value));
}

function minutesLabel(value) {
  const minutes = Number(value || 0);
  if (minutes < 60) return `${minutes} phút`;
  const hours = Math.floor(minutes / 60);
  const remainder = minutes % 60;
  return remainder ? `${hours}h ${remainder}p` : `${hours} giờ`;
}

function timeLabel(value) {
  if (!value) return "--:--";
  return new Intl.DateTimeFormat("vi-VN", { hour: "2-digit", minute: "2-digit" })
    .format(new Date(value));
}

function dateLabel(value) {
  if (!value) return "Chưa đặt ngày";
  return new Intl.DateTimeFormat("vi-VN", {
    weekday: "short",
    day: "2-digit",
    month: "2-digit"
  }).format(new Date(value));
}

function localDateTimeValue(date) {
  const offsetMs = date.getTimezoneOffset() * 60000;
  return new Date(date.getTime() - offsetMs).toISOString().slice(0, 16);
}

function categoryText(category) {
  return CATEGORY_LABELS[category] || "Địa điểm";
}

function categoryClass(category) {
  return `art-${String(category || "").toLowerCase()}`;
}

async function request(path, options = {}, canRefresh = true, includeCredentials = true) {
  const headers = new Headers(options.headers || {});
  if (options.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
  if (includeCredentials && state.auth?.tokens?.accessToken) {
    headers.set("Authorization", `Bearer ${state.auth.tokens.accessToken}`);
  }
  if (includeCredentials && state.sessionKey) headers.set("X-Session-Key", state.sessionKey);

  let response = await fetch(`${API_ROOT}${path}`, { ...options, headers });
  if (response.status === 401 && includeCredentials && canRefresh && state.auth?.tokens?.refreshToken) {
    const refresh = await fetch(`${API_ROOT}/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: state.auth.tokens.refreshToken })
    });
    const refreshEnvelope = await refresh.json().catch(() => null);
    if (refresh.ok && refreshEnvelope?.success && refreshEnvelope.data) {
      storeAuth(refreshEnvelope.data);
      return request(path, options, false, includeCredentials);
    }
    storeAuth(null);
  }

  const envelope = await response.json().catch(() => null);
  if (!response.ok || envelope?.success === false) {
    const error = new Error(envelope?.message || `Yêu cầu thất bại (${response.status})`);
    error.status = response.status;
    throw error;
  }
  if (!envelope || !Object.prototype.hasOwnProperty.call(envelope, "data")) {
    throw new Error("Máy chủ trả về dữ liệu không đúng định dạng.");
  }
  return envelope?.data;
}

async function loadSharedTrip(token) {
  const shared = await request(
    `/shared-trips/${encodeURIComponent(token)}`,
    {},
    false,
    false
  );
  state.sharedMode = true;
  state.tripId = "shared";
  state.trip = shared.trip;
  state.estimate = shared.itinerary;
  state.suggestions = [];
  state.page = "itinerary";
  document.body.classList.add("shared-view");
}

function notify(message, type = "success") {
  const toast = document.getElementById("toast");
  if (!toast) return;
  toast.textContent = message;
  toast.classList.toggle("error", type === "error");
  toast.classList.add("visible");
  clearTimeout(state.toastTimer);
  state.toastTimer = setTimeout(() => toast.classList.remove("visible"), 3200);
}

function reportError(error) {
  notify(error?.message || "Đã có lỗi xảy ra. Vui lòng thử lại.", "error");
}

function render() {
  if (state.page === "home") app.innerHTML = renderHome();
  else if (state.page === "places") app.innerHTML = renderPlaces();
  else if (state.page === "bucket") app.innerHTML = renderBucket();
  else if (state.page === "itinerary") app.innerHTML = renderItinerary();
  else if (state.page === "account") app.innerHTML = renderAccountPage();
  updateHeader();
  if (state.page === "itinerary" && state.estimate) {
    window.setTimeout(renderRouteMap, 0);
  }
}

function renderHome() {
  const featured = state.places.slice(0, 4);
  return `
    <section class="hero">
      <div class="hero-content">
        <p class="eyebrow">MỘT HÀ NỘI THẬT GẦN, MỘT HÀNH TRÌNH THẬT RIÊNG</p>
        <h1 class="display-title">Ngày nghỉ của bạn, kể theo cách của bạn.</h1>
        <p class="hero-description">Chọn vài nơi bạn yêu thích. Để AI giúp xếp một lịch trình vừa vặn, thong thả và đúng gu.</p>
        <div class="hero-actions">
          <button class="button button-primary" type="button" data-page="places">Khám phá địa điểm <span aria-hidden="true">↗</span></button>
          <button class="button button-outline" type="button" data-page="bucket">Bắt đầu lên lịch</button>
        </div>
        <div class="hero-note"><span aria-hidden="true">✦</span> Đi vài tiếng cuối tuần hay du lịch ngắn ngày đều được</div>
      </div>
      <div class="hero-visual" aria-hidden="true">
        <div class="hero-sun"></div>
        <div class="hero-route-card">
          <div class="route-card-heading"><span>MỘT NGÀY Ở HÀ NỘI</span><span class="route-card-count">03 điểm</span></div>
          <div class="route-map-art">
            <svg viewBox="0 0 360 180" role="presentation"><path class="route-street" d="M-12 42 C54 54 68 13 126 36 S204 88 250 62 325 40 376 70M-18 126 C42 101 68 146 123 119S205 74 245 110 317 146 378 115M70 -10 C85 35 62 67 92 100S121 142 110 190M271 -10 C246 31 277 68 251 91S233 140 271 190"/><path class="route-line" d="M90 128 C112 104 135 104 157 83 S202 59 226 70 245 92 267 44"/></svg>
            <span class="route-pin route-pin-one">01</span><span class="route-pin route-pin-two">02</span><span class="route-pin route-pin-three">03</span>
            <span class="route-lake"></span><span class="route-map-caption">HỒ HOÀN KIẾM</span>
          </div>
          <div class="route-card-footer"><div><strong>08:30 — 15:00</strong><span>Một lịch trình vừa vặn</span></div><span class="route-weather">☀ <b>26°</b></span></div>
        </div>
        <div class="hero-sticker"><span>✦</span><div><strong>Đi theo nhịp riêng</strong><small>AI gợi ý · bạn quyết định</small></div></div>
      </div>
    </section>
    <form class="home-search" id="home-search-form">
      <div class="field"><label for="home-query">Bạn muốn khám phá gì?</label><input id="home-query" name="query" placeholder="Phở, cà phê, điểm check-in..." value="${escapeHtml(state.query)}"></div>
      <div class="field"><label for="home-category">Danh mục</label><select id="home-category" name="category"><option value="">Tất cả địa điểm</option>${categoryOptions(state.category)}</select></div>
      <div class="field"><label for="home-budget">Quỹ thời gian</label><select id="home-budget" name="budget"><option value="180">Vài tiếng (3 giờ)</option><option value="360">Buổi sáng (6 giờ)</option><option value="600">Cả ngày (10 giờ)</option><option value="2880">Cuối tuần (2 ngày)</option></select></div>
      <div class="field"><label for="home-transport">Phương tiện</label><select id="home-transport" name="transport"><option value="MOTORBIKE">Xe máy</option><option value="CAR">Ô tô / Taxi</option><option value="WALK_TAXI">Đi bộ / Taxi</option></select></div>
      <button class="button button-primary" type="submit">Tìm cảm hứng <span aria-hidden="true">⌕</span></button>
    </form>
    <div class="category-strip">${categoryChips()}</div>
    <section>
      <div class="section-heading">
        <div><p class="eyebrow">GỢI Ý ĐỂ BẮT ĐẦU</p><h2 class="section-title">Những điểm hẹn được yêu thích</h2><p>Từ một tô phở nóng đến góc cà phê quen — chọn điều khiến bạn vui.</p></div>
        <button class="text-button" type="button" data-page="places">Xem toàn bộ địa điểm ↗</button>
      </div>
      ${featured.length ? `<div class="place-grid">${featured.map(placeCard).join("")}</div>` : `<div class="empty-state">Chưa tải được địa điểm. Hãy thử làm mới trang.</div>`}
    </section>
    <div class="featured-band">
      <article class="feature-card"><span class="feature-icon">⌖</span><h3>Địa điểm có thật</h3><p>AI chỉ gợi ý những nơi đã có trong kho, không tự bịa vị trí.</p></article>
      <article class="feature-card"><span class="feature-icon">◷</span><h3>Lịch trình vừa sức</h3><p>Tính cả thời gian di chuyển, ghé thăm và giờ mở cửa.</p></article>
      <article class="feature-card"><span class="feature-icon">♡</span><h3>Đi theo nhịp riêng</h3><p>Đánh dấu nơi must-visit rồi tinh chỉnh theo ý bạn.</p></article>
    </div>`;
}

function categoryOptions(selected = "") {
  return Object.entries(CATEGORY_LABELS).map(([key, label]) =>
    `<option value="${key}" ${selected === key ? "selected" : ""}>${escapeHtml(label)}</option>`
  ).join("");
}

function categoryChips(selected = state.category) {
  const items = [["", "Tất cả"], ...Object.entries(CATEGORY_LABELS)];
  return items.map(([value, label]) => `
    <button class="category-chip ${selected === value ? "selected" : ""}" type="button" data-action="filter-category" data-category="${escapeHtml(value)}">
      ${value ? `<span class="category-emoji">${CATEGORY_ICONS[value]}</span>` : ""}${escapeHtml(label)}
    </button>`).join("");
}

function placeCard(place) {
  const address = [place.district, place.city].filter(Boolean).join(", ") || place.address || "Hà Nội";
  return `
    <article class="place-card">
      <div class="place-art ${categoryClass(place.category)}" data-action="open-place" data-place-id="${escapeHtml(place.id)}" role="button" tabindex="0" aria-label="Xem ${escapeHtml(place.name)}">
        <span class="place-emoji" aria-hidden="true">${CATEGORY_ICONS[place.category] || "📍"}</span>
      </div>
      <div class="place-card-content">
        <div class="place-card-top"><span class="category-label">${escapeHtml(categoryText(place.category))}</span><span class="place-duration">${minutesLabel(place.averageVisitMinutes)}</span></div>
        <h3 class="place-name" data-action="open-place" data-place-id="${escapeHtml(place.id)}">${escapeHtml(place.name)}</h3>
        <p class="place-address">${escapeHtml(address)}</p>
        <div class="place-meta"><span>◷ ${minutesLabel(place.averageVisitMinutes)}</span><strong>${escapeHtml(money(place.estimatedPrice))}</strong></div>
        <div class="place-card-actions">
          <button class="button button-outline button-small" type="button" data-action="quick-must" data-place-id="${escapeHtml(place.id)}">☆ Must-visit</button>
          <button class="button button-primary button-small" type="button" data-action="quick-add" data-place-id="${escapeHtml(place.id)}">＋ Thêm</button>
        </div>
      </div>
    </article>`;
}

function renderPlaces() {
  return `
    <div class="page-header">
      <div><p class="eyebrow">CHỌN NƠI BẠN MUỐN ĐẾN</p><h1>Kho địa điểm tại Hà Nội</h1><p>Tìm kiếm và thêm điểm hẹn vào giỏ hành trình của bạn.</p></div>
      <button class="button button-outline" type="button" data-action="open-custom-place">＋ Thêm địa điểm mới</button>
    </div>
    <div class="catalog-toolbar">
      <label class="sr-only" for="catalog-query">Tìm địa điểm</label>
      <input class="search-input" id="catalog-query" placeholder="Hoàng Thành, phở, cà phê..." value="${escapeHtml(state.query)}">
      <div class="category-strip">${categoryChips()}</div>
    </div>
    <p class="muted" id="catalog-count">${state.places.length} địa điểm phù hợp</p>
    ${state.places.length ? `<div class="place-grid">${state.places.map(placeCard).join("")}</div>` : `<div class="empty-state">Không tìm thấy địa điểm phù hợp. Hãy thử một từ khóa khác.</div>`}`;
}

function renderBucket() {
  const items = state.bucket?.items || [];
  const totalVisitMinutes = items.reduce((total, item) => total + Number(item.averageVisitMinutes || 0), 0);
  const budgetMinutes = state.draftBudgetMinutes || 360;
  const budgetUnit = budgetMinutes >= 1440 && budgetMinutes % 1440 === 0 ? "days" : "hours";
  const budgetValue = budgetUnit === "days" ? budgetMinutes / 1440 : budgetMinutes / 60;
  return `
    <div class="page-header">
      <div><p class="eyebrow">BƯỚC 1 · CHỌN ĐIỂM ĐẾN</p><h1>Giỏ hành trình của bạn</h1><p>Đặt ràng buộc vừa đủ — phần còn lại, cùng AI xếp thành một ngày thật đẹp.</p></div>
      <button class="button button-outline" type="button" data-page="places">＋ Thêm địa điểm</button>
    </div>
    <div class="bucket-layout">
      <section class="card bucket-panel">
        <div class="panel-heading"><div><h2>Những nơi muốn ghé</h2><p>${items.length} điểm đã chọn · có thể đổi Must-visit bất cứ lúc nào</p></div><span class="trip-status">${items.length} ĐIỂM</span></div>
        ${items.length ? `<div class="bucket-items">${items.map(bucketItem).join("")}</div>` : `<div class="empty-state">Giỏ đang trống. Hãy chọn một vài nơi bạn muốn khám phá.</div>`}
        <div class="bucket-total"><span>Tổng thời lượng ghé thăm (chưa gồm di chuyển)</span><strong>${minutesLabel(totalVisitMinutes)}</strong></div>
      </section>
      <form class="card constraints-panel" id="constraints-form">
        <div class="panel-heading"><div><p class="eyebrow">BƯỚC 2 · THIẾT LẬP</p><h2>Ràng buộc chuyến đi</h2><p>Thời gian linh hoạt từ vài tiếng đến vài ngày.</p></div></div>
        <div class="field"><label for="trip-name">Tên kế hoạch</label><input id="trip-name" name="name" maxlength="200" placeholder="Ví dụ: Cuối tuần thong thả"></div>
        <div class="field"><label for="origin-name">Điểm xuất phát</label><input id="origin-name" name="originName" required value="${escapeHtml(HANOI_ORIGIN.name)}"></div>
        <div class="field-grid">
          <div class="field"><label for="origin-latitude">Vĩ độ</label><input id="origin-latitude" name="originLatitude" type="number" step="0.000001" min="-90" max="90" value="${HANOI_ORIGIN.latitude}" required></div>
          <div class="field"><label for="origin-longitude">Kinh độ</label><input id="origin-longitude" name="originLongitude" type="number" step="0.000001" min="-180" max="180" value="${HANOI_ORIGIN.longitude}" required></div>
        </div>
        <div class="field"><label for="start-datetime">Ngày giờ khởi hành</label><input id="start-datetime" name="startDatetime" type="datetime-local" value="${localDateTimeValue(new Date(Date.now() + 86400000))}" required></div>
        <div class="field"><label for="budget-value">Quỹ thời gian</label><div class="budget-row"><input id="budget-value" name="budget" type="number" min="1" max="72" value="${budgetValue}" required><select id="budget-unit" name="budgetUnit" aria-label="Đơn vị thời gian"><option value="hours" ${budgetUnit === "hours" ? "selected" : ""}>Giờ</option><option value="days" ${budgetUnit === "days" ? "selected" : ""}>Ngày</option></select></div></div>
        <div class="field"><label for="transport-mode">Phương tiện</label><select id="transport-mode" name="transportMode"><option value="MOTORBIKE" ${!state.draftTransportMode || state.draftTransportMode === "MOTORBIKE" ? "selected" : ""}>Xe máy</option><option value="CAR" ${state.draftTransportMode === "CAR" ? "selected" : ""}>Ô tô / Taxi</option><option value="WALK_TAXI" ${state.draftTransportMode === "WALK_TAXI" ? "selected" : ""}>Đi bộ / Taxi</option></select></div>
        <div class="field"><span class="field-label">Nhịp độ</span><div class="pace-options"><button class="pace-option" type="button" data-action="select-pace" data-pace="RELAXED">Thư thả</button><button class="pace-option selected" type="button" data-action="select-pace" data-pace="BALANCED">Cân bằng</button><button class="pace-option" type="button" data-action="select-pace" data-pace="INTENSIVE">Năng động</button></div><input type="hidden" name="pace" value="BALANCED"></div>
        <p class="form-note">Điểm xuất phát mặc định là Hồ Hoàn Kiếm. Hãy chỉnh tọa độ nếu bạn khởi hành ở nơi khác.</p>
        <div class="form-actions"><button class="button button-primary" type="submit" ${items.length ? "" : "disabled"}>Tạo hành trình & tính lịch <span aria-hidden="true">↗</span></button><button class="button button-outline" type="button" data-action="open-assistant">Hỏi trợ lý AI</button></div>
      </form>
    </div>`;
}

function bucketItem(item) {
  return `
    <article class="bucket-item">
      <div class="bucket-item-icon" aria-hidden="true">${CATEGORY_ICONS[item.category] || "📍"}</div>
      <div><h3>${escapeHtml(item.name)}</h3><p>${escapeHtml(categoryText(item.category))} · ${minutesLabel(item.averageVisitMinutes)}${item.address ? ` · ${escapeHtml(item.address)}` : ""}</p></div>
      <button class="remove-item" type="button" data-action="remove-bucket-item" data-place-id="${escapeHtml(item.placeId)}" aria-label="Xóa ${escapeHtml(item.name)} khỏi giỏ">×</button>
      <div class="bucket-item-controls">
        <input type="text" maxlength="1000" data-action="update-note" data-place-id="${escapeHtml(item.placeId)}" placeholder="Ghi chú riêng cho điểm này..." value="${escapeHtml(item.note || "")}" aria-label="Ghi chú cho ${escapeHtml(item.name)}">
        <label class="must-toggle"><input type="checkbox" data-action="toggle-must-visit" data-place-id="${escapeHtml(item.placeId)}" ${item.mustVisit ? "checked" : ""}> ★ Must-visit</label>
      </div>
    </article>`;
}

function renderItinerary() {
  if (state.sharedMode && state.sharedError) {
    return `<div class="empty-state"><div><p class="eyebrow">LIÊN KẾT CHIA SẺ</p><h1 class="section-title">Không mở được lịch trình này.</h1><p class="muted">${escapeHtml(state.sharedError)}</p></div></div>`;
  }
  if (!state.tripId || !state.estimate) {
    return `
      <div class="empty-state"><div><p class="eyebrow">SẴN SÀNG LÊN ĐƯỜNG?</p><h1 class="section-title">Hành trình của bạn đang chờ được xếp lịch.</h1><p class="muted">Chọn địa điểm, nhập điểm xuất phát và quỹ thời gian trước nhé.</p><button class="button button-primary" type="button" data-page="bucket">Mở giỏ & thiết lập chuyến đi</button></div></div>`;
  }

  const estimate = state.estimate;
  const stops = estimate.stops || [];
  const finalized = state.sharedMode || state.trip?.status === "FINALIZED";
  const pending = state.sharedMode
    ? []
    : state.suggestions.filter((suggestion) => suggestion.status === "PENDING");
  const travelMode = TRANSPORT_LABELS[state.trip?.transportMode] || "Phương tiện";
  return `
    <div class="itinerary-top">
      <div><p class="eyebrow">HÀNH TRÌNH CỦA BẠN · ${escapeHtml(dateLabel(state.trip?.startDatetime))}</p><h1>${escapeHtml(state.trip?.name || "Một ngày thật vui")}</h1><p>${escapeHtml(state.trip?.originName || "Điểm xuất phát")} <span aria-hidden="true">→</span> ${stops.length} điểm đến · ${escapeHtml(travelMode)} <span class="trip-status status-${String(state.trip?.status || "DRAFT").toLowerCase()}">${escapeHtml(STATUS_LABELS[state.trip?.status] || "Bản nháp")}</span></p></div>
      <div class="itinerary-actions">
        ${state.sharedMode ? "" : `<button class="button button-outline button-small" type="button" data-action="open-assistant">✦ Trợ lý AI</button>`}
        <button class="button button-outline button-small" type="button" data-action="print-itinerary">⎙ In / PDF</button>
        ${state.sharedMode ? "" : finalized
          ? `<button class="button button-primary button-small" type="button" data-action="share-trip">Chia sẻ</button>`
          : `<button class="button button-primary button-small" type="button" data-action="finalize-trip" ${stops.length ? "" : "disabled"}>Chốt kế hoạch</button>`}
      </div>
    </div>
    ${warningMarkup(estimate)}
    <div class="stats-grid">
      <div class="stat-card"><span>Khoảng cách ước tính</span><strong>${(estimate.totalDistanceMeters / 1000).toFixed(1)} km</strong><small>Không tính chặng quay về</small></div>
      <div class="stat-card"><span>Tổng thời gian dự kiến</span><strong>${minutesLabel(estimate.totalEstimatedMinutes)}</strong><small>Di chuyển + chờ + ghé thăm</small></div>
      <div class="stat-card"><span>Quỹ thời gian</span><strong>${minutesLabel(estimate.budgetMinutes)}</strong><small>${estimate.overTime ? `Vượt ${minutesLabel(estimate.overTimeMinutes)}` : "Đang trong giới hạn"}</small></div>
      <div class="stat-card"><span>Số điểm dừng</span><strong>${stops.length}</strong><small>${estimate.openingHoursConflicts?.length ? `${estimate.openingHoursConflicts.length} điểm cần kiểm tra giờ` : "Lịch trình đã được tính lại"}</small></div>
    </div>
    <div class="itinerary-layout">
      <section class="card timeline-panel">
        <h2>Lịch trình theo khung giờ</h2>
        ${stops.length ? `<div class="timeline">${stops.map((stop, index) => timelineStop(stop, index, stops.length, finalized)).join("")}</div>` : `<div class="empty-state">Giỏ chưa có điểm dừng. Thêm địa điểm rồi tính lại hành trình.</div>`}
      </section>
      <section class="card map-panel">
        <h2>Bản đồ cung đường</h2>
        <div id="route-map"><div class="map-fallback">Đang tải bản đồ...</div></div>
        <div class="map-caption"><span>${stops.length ? `Xuất phát: ${escapeHtml(state.trip?.originName || "Hà Nội")}` : "Chưa có điểm dừng"}</span><span>© OpenStreetMap</span></div>
      </section>
    </div>
    <div class="itinerary-lower">
      ${state.sharedMode ? "" : `<section class="card suggestions-panel">
        <div class="panel-heading"><div><p class="eyebrow">GỢI Ý CÓ KIỂM CHỨNG</p><h2>Điểm cần thêm hay bớt?</h2><p>AI chỉ dùng địa điểm có thật trong kho và không đề xuất bỏ điểm Must-visit.</p></div><button class="button button-outline button-small no-print" type="button" data-action="generate-suggestions" ${finalized || !stops.length ? "disabled" : ""}>✦ Tạo gợi ý</button></div>
        <div class="suggestion-list">${pending.length ? pending.map(suggestionCard).join("") : `<div class="suggestion-empty">Chưa có gợi ý đang chờ. Hãy yêu cầu AI tìm điểm gần cung đường hoặc bỏ điểm không ưu tiên.</div>`}</div>
      </section>`}
      <section class="card tips-card"><p class="eyebrow">ĐI CHƠI THẬT THẢNH THƠI</p><h2>Một vài điều nên nhớ</h2><ul><li>Kiểm tra lại giờ mở cửa và tình hình hoạt động trong ngày trước khi đi.</li><li>Chừa thời gian nghỉ giữa các điểm; đừng cố nhồi quá nhiều lịch.</li><li>Đi xe máy/ô tô nên kiểm tra chỗ gửi xe gần điểm đến.</li><li>Chuẩn bị nước, áo chống nắng và một phương án trong nhà nếu thời tiết đổi.</li></ul></section>
    </div>
    ${finalized ? "" : `<button class="assistant-fab" type="button" data-action="open-assistant" aria-label="Mở trợ lý AI">✦</button>`}`;
}

function warningMarkup(estimate) {
  const warnings = [];
  if (estimate.overTime) warnings.push(`Lịch trình vượt quỹ thời gian ${minutesLabel(estimate.overTimeMinutes)}.`);
  (estimate.openingHoursConflicts || []).forEach((conflict) => warnings.push(conflict));
  if (!warnings.length) return "";
  return `<div class="warning-banner"><span aria-hidden="true">⚠</span><div><strong>Cần lưu ý trước khi khởi hành</strong><p>${warnings.map(escapeHtml).join(" ")}</p></div></div>`;
}

function timelineStop(stop, index, count, finalized) {
  const conflict = stop.openingHoursConflict
    ? `<span class="category-label" style="background:var(--amber-soft);color:var(--amber)">Kiểm tra giờ mở cửa</span>`
    : "";
  return `
    <article class="timeline-stop">
      <div class="timeline-marker">${index + 1}</div>
      <div class="timeline-content">
        <div class="timeline-time">${timeLabel(stop.plannedStartAt)} – ${timeLabel(stop.plannedEndAt)} ${conflict}</div>
        <div class="timeline-name-row"><h3 class="timeline-name">${escapeHtml(stop.placeName)}</h3>${stop.mustVisit ? `<span class="category-label">★ Must-visit</span>` : ""}</div>
        <p class="timeline-address">${escapeHtml(stop.address || categoryText(stop.category))} · ${minutesLabel(stop.travelDurationMinutes)} di chuyển${stop.waitingMinutes ? ` · chờ ${minutesLabel(stop.waitingMinutes)}` : ""}</p>
        <div class="timeline-controls">
          ${finalized
            ? `<span class="duration-control">Thời lượng ghé <strong>${minutesLabel(stop.visitDurationMinutes)}</strong></span>`
            : `<label class="duration-control">Thời gian ghé <input type="number" min="1" max="1440" value="${escapeHtml(stop.visitDurationMinutes)}" data-action="edit-duration" data-stop-id="${escapeHtml(stop.id)}" aria-label="Thời lượng ghé ${escapeHtml(stop.placeName)}"> phút</label>
              <span class="order-controls"><button type="button" data-action="move-stop" data-stop-id="${escapeHtml(stop.id)}" data-direction="-1" aria-label="Di chuyển lên" ${index === 0 ? "disabled" : ""}>↑</button><button type="button" data-action="move-stop" data-stop-id="${escapeHtml(stop.id)}" data-direction="1" aria-label="Di chuyển xuống" ${index === count - 1 ? "disabled" : ""}>↓</button></span>`}
        </div>
      </div>
    </article>
    ${index < count - 1 ? `<div class="leg-summary">↓ ${minutesLabel(state.estimate.stops[index + 1]?.travelDurationMinutes || 0)} di chuyển đến điểm tiếp theo</div>` : ""}`;
}

function suggestionCard(suggestion) {
  const isAdd = suggestion.suggestionType === "ADD_STOP";
  const title = isAdd ? suggestion.suggestedPlaceName : suggestion.targetStopName;
  return `
    <article class="suggestion-card">
      <span class="suggestion-type">${isAdd ? "＋ ADD_STOP" : "− REMOVE_STOP"}</span>
      <h3>${escapeHtml(isAdd ? `Gợi ý ghé ${title || "một địa điểm"}` : `Cân nhắc bỏ ${title || "điểm dừng"}`)}</h3>
      <p>${escapeHtml(suggestion.reason)}</p>
      <div class="suggestion-actions"><button class="button button-primary button-small" type="button" data-action="decide-suggestion" data-decision="ACCEPT" data-suggestion-id="${escapeHtml(suggestion.id)}">${isAdd ? "Thêm vào lịch trình" : "Chấp nhận bỏ"}</button><button class="button button-outline button-small" type="button" data-action="decide-suggestion" data-decision="REJECT" data-suggestion-id="${escapeHtml(suggestion.id)}">Bỏ qua</button></div>
    </article>`;
}

function renderAccountPage() {
  return `<div class="page-header"><div><p class="eyebrow">CÁ NHÂN HÓA HÀNH TRÌNH</p><h1>Tài khoản & lịch sử</h1><p>Đăng nhập để đồng bộ giỏ và xem lại các kế hoạch đã lưu.</p></div></div>
    <section class="card bucket-panel"><div class="panel-heading"><div><h2>${state.auth ? `Xin chào, ${escapeHtml(state.auth.user?.displayName || "bạn")}` : "Lưu lại những chuyến đi của bạn"}</h2><p>${state.auth ? escapeHtml(state.auth.user?.email || "") : "Bạn có thể lên lịch ở chế độ khách hoặc đăng nhập để đồng bộ."}</p></div><button class="button button-outline button-small" type="button" data-action="${state.auth ? "logout" : "open-account"}">${state.auth ? "Đăng xuất" : "Đăng nhập / Đăng ký"}</button></div>
    <div id="history-list" class="history-list"><div class="empty-state"><span class="spinner"></span> Đang tải kế hoạch...</div></div></section>`;
}

function openDialog(id) {
  const dialog = document.getElementById(id);
  if (dialog && !dialog.open) dialog.showModal();
}

function closeDialog(dialog) {
  if (dialog?.open) dialog.close();
}

async function loadBucket() {
  state.bucket = await request("/trip-bucket");
  if (state.bucket?.sessionKey) {
    state.sessionKey = state.bucket.sessionKey;
    localStorage.setItem(SESSION_KEY_STORAGE, state.sessionKey);
  }
  updateHeader();
}

async function loadPlaces() {
  const requestId = ++state.placesRequestId;
  const searchInput = document.activeElement?.id === "catalog-query"
    ? document.activeElement
    : null;
  const cursorStart = searchInput?.selectionStart;
  const cursorEnd = searchInput?.selectionEnd;
  const params = new URLSearchParams({ page: "0", size: "100" });
  params.set("city", "Hanoi");
  if (state.category) params.set("category", state.category);
  if (state.query.trim()) params.set("q", state.query.trim());
  const page = await request(`/places?${params.toString()}`);
  if (requestId !== state.placesRequestId) return;
  state.places = page?.content || [];
  render();
  if (searchInput) {
    const replacement = document.getElementById("catalog-query");
    replacement?.focus({ preventScroll: true });
    if (replacement && cursorStart !== null && cursorEnd !== null) {
      replacement.setSelectionRange(cursorStart, cursorEnd);
    }
  }
}

async function loadCurrentTrip(id = state.tripId) {
  if (!id) {
    state.trip = null;
    state.estimate = null;
    state.suggestions = [];
    return;
  }
  state.tripId = id;
  localStorage.setItem(TRIP_STORAGE, id);
  const [trip, estimate] = await Promise.all([
    request(`/trips/${encodeURIComponent(id)}`),
    request(`/trips/${encodeURIComponent(id)}/itinerary`)
  ]);
  state.trip = trip;
  state.estimate = estimate;
  state.suggestions = [];
  try {
    state.suggestions = await request(`/trips/${encodeURIComponent(id)}/suggestions`);
  } catch (error) {
    reportError(error);
  }
  render();
}

async function ensureBucket() {
  if (!state.bucket) await loadBucket();
  return state.bucket;
}

async function addToBucket(placeId, mustVisit = false) {
  const bucket = await ensureBucket();
  const existing = bucket.items?.find((item) => item.placeId === placeId);
  const body = {
    placeId,
    mustVisit: Boolean(mustVisit || existing?.mustVisit),
    note: existing?.note || null
  };
  state.bucket = await request("/trip-bucket/items", { method: "POST", body: JSON.stringify(body) });
  updateHeader();
  notify(existing ? "Đã cập nhật điểm trong giỏ." : "Đã thêm vào giỏ hành trình.");
  if (state.page === "bucket") render();
}

async function updateBucketItem(placeId, changes) {
  const existing = state.bucket?.items?.find((item) => item.placeId === placeId);
  if (!existing) return;
  state.bucket = await request(`/trip-bucket/items/${encodeURIComponent(placeId)}`, {
    method: "PUT",
    body: JSON.stringify({
      mustVisit: changes.mustVisit ?? existing.mustVisit,
      note: changes.note ?? existing.note
    })
  });
  updateHeader();
  if (state.page === "bucket") render();
}

async function removeBucketItem(placeId) {
  state.bucket = await request(`/trip-bucket/items/${encodeURIComponent(placeId)}`, { method: "DELETE" });
  updateHeader();
  render();
  notify("Đã xóa địa điểm khỏi giỏ.");
}

function formConstraints(form) {
  const data = new FormData(form);
  const value = Number(data.get("budget"));
  const unit = data.get("budgetUnit");
  const budgetMinutes = value * (unit === "days" ? 1440 : 60);
  return {
    name: String(data.get("name") || "").trim() || null,
    originName: String(data.get("originName")).trim(),
    originLatitude: Number(data.get("originLatitude")),
    originLongitude: Number(data.get("originLongitude")),
    startDatetime: new Date(String(data.get("startDatetime"))).toISOString(),
    budgetMinutes,
    transportMode: String(data.get("transportMode")),
    pace: String(data.get("pace"))
  };
}

async function createTrip(form) {
  const bucket = await ensureBucket();
  if (!bucket.items?.length) throw new Error("Hãy thêm ít nhất một địa điểm vào giỏ trước.");
  const trip = await request("/trips", {
    method: "POST",
    body: JSON.stringify(formConstraints(form))
  });
  state.tripId = trip.id;
  localStorage.setItem(TRIP_STORAGE, trip.id);
  state.trip = trip;
  state.estimate = await request(`/trips/${encodeURIComponent(trip.id)}/calculate`, { method: "POST" });
  state.suggestions = [];
  state.page = "itinerary";
  render();
  notify("Đã tạo kế hoạch và tính lịch trình.");
}

async function optimizeTrip() {
  if (!state.tripId) throw new Error("Hãy tạo hành trình trước khi yêu cầu AI tối ưu.");
  state.estimate = await request(`/trips/${encodeURIComponent(state.tripId)}/optimize`, { method: "POST" });
  state.trip = await request(`/trips/${encodeURIComponent(state.tripId)}`);
  render();
  addAssistantMessage("assistant", "Mình đã đề xuất thứ tự mới từ các địa điểm bạn chọn và tính lại quãng đường, giờ ghé, thời gian chờ cùng cảnh báo. Bạn có thể tiếp tục đổi thứ tự hoặc thời lượng.");
  notify("AI đã tối ưu thứ tự và backend tính lại lịch trình.");
}

async function generateSuggestions() {
  if (!state.tripId) throw new Error("Hãy tạo hành trình trước khi yêu cầu gợi ý.");
  await request(`/trips/${encodeURIComponent(state.tripId)}/suggestions`, { method: "POST" });
  state.suggestions = await request(`/trips/${encodeURIComponent(state.tripId)}/suggestions`);
  render();
  const pendingCount = state.suggestions.filter((item) => item.status === "PENDING").length;
  addAssistantMessage("assistant", pendingCount
    ? `Mình tìm được ${pendingCount} gợi ý đang chờ bạn quyết định. Các địa điểm thêm đều được chọn từ kho thật và nằm gần cung đường.`
    : "Lần này chưa có điểm thêm/bớt nào phù hợp với quỹ thời gian và cung đường.");
  notify(pendingCount ? `Đã có ${pendingCount} gợi ý mới.` : "Chưa tìm thấy gợi ý phù hợp.");
}

async function saveStopEdits(stops) {
  if (!state.tripId) throw new Error("Không tìm thấy hành trình hiện tại.");
  const response = await request(`/trips/${encodeURIComponent(state.tripId)}/stops`, {
    method: "PUT",
    body: JSON.stringify({
      stops: stops.map((stop) => ({
        stopId: stop.id,
        visitDurationMinutes: Number(stop.visitDurationMinutes)
      }))
    })
  });
  state.estimate = response;
  state.trip = await request(`/trips/${encodeURIComponent(state.tripId)}`);
  try {
    state.suggestions = await request(`/trips/${encodeURIComponent(state.tripId)}/suggestions`);
  } catch (error) {
    reportError(error);
  }
  render();
  notify("Đã cập nhật thứ tự và tính lại giờ các điểm phía sau.");
}

async function decideSuggestion(suggestionId, decision) {
  const response = await request(
    `/trips/${encodeURIComponent(state.tripId)}/suggestions/${encodeURIComponent(suggestionId)}/decision`,
    { method: "POST", body: JSON.stringify({ decision }) }
  );
  if (response.estimate) state.estimate = response.estimate;
  state.trip = await request(`/trips/${encodeURIComponent(state.tripId)}`);
  state.suggestions = await request(`/trips/${encodeURIComponent(state.tripId)}/suggestions`);
  render();
  notify(decision === "ACCEPT" ? "Đã áp dụng gợi ý và tính lại hành trình." : "Đã từ chối gợi ý.");
}

async function finalizeTrip() {
  if (!state.tripId) return;
  const warningExists = state.estimate?.overTime || state.estimate?.openingHoursConflicts?.length;
  const warningText = warningExists
    ? "\n\nLịch trình đang có cảnh báo. Bạn xác nhận vẫn muốn chốt và khóa kế hoạch?"
    : "\n\nSau khi chốt, bạn sẽ không thể sửa hành trình.";
  if (!window.confirm(`Chốt kế hoạch này?${warningText}`)) return;
  state.trip = await request(`/trips/${encodeURIComponent(state.tripId)}/finalize`, { method: "POST" });
  state.estimate = await request(`/trips/${encodeURIComponent(state.tripId)}/itinerary`);
  render();
  notify("Kế hoạch đã chốt. Bạn có thể in hoặc lưu thành PDF.");
}

async function shareTrip() {
  if (!state.tripId) throw new Error("Không tìm thấy hành trình hiện tại.");
  const response = await request(`/trips/${encodeURIComponent(state.tripId)}/share`, {
    method: "POST"
  });
  const shareUrl = new URL(window.location.href);
  shareUrl.search = new URLSearchParams({ share: response.shareToken }).toString();
  shareUrl.hash = "";
  const input = document.getElementById("share-url");
  input.value = shareUrl.toString();
  openDialog("share-dialog");
  input.focus();
  input.select();
}

async function copyShareUrl() {
  const input = document.getElementById("share-url");
  if (!input?.value) throw new Error("Chưa có liên kết để sao chép.");
  if (!navigator.clipboard?.writeText) {
    input.focus();
    input.select();
    notify("Liên kết đã được chọn. Nhấn Ctrl+C để sao chép.");
    return;
  }
  await navigator.clipboard.writeText(input.value);
  notify("Đã sao chép liên kết chia sẻ.");
}

async function revokeShareLink() {
  if (!state.tripId) throw new Error("Không tìm thấy hành trình hiện tại.");
  await request(`/trips/${encodeURIComponent(state.tripId)}/share`, { method: "DELETE" });
  closeDialog(document.getElementById("share-dialog"));
  notify("Liên kết chia sẻ đã bị thu hồi.");
}

async function loadHistory() {
  const host = document.getElementById("history-list");
  if (!host) return;
  if (!state.auth) {
    host.innerHTML = `<div class="empty-state">Đăng nhập để đồng bộ và xem lịch sử kế hoạch. <button class="button button-primary button-small" type="button" data-action="open-account">Đăng nhập / Đăng ký</button></div>`;
    return;
  }
  try {
    const trips = await request("/trips");
    host.innerHTML = trips.length ? trips.map((trip) => `
      <article class="history-item">
        <div><h3>${escapeHtml(trip.name || "Kế hoạch đi chơi")}</h3><p>${escapeHtml(dateLabel(trip.startDatetime))} · ${escapeHtml(trip.originName)} · ${minutesLabel(trip.totalEstimatedMinutes)} · ${escapeHtml(TRANSPORT_LABELS[trip.transportMode] || "")}</p></div>
        <div><span class="trip-status status-${String(trip.status).toLowerCase()}">${escapeHtml(STATUS_LABELS[trip.status] || trip.status)}</span><button class="text-button" type="button" data-action="open-trip" data-trip-id="${escapeHtml(trip.id)}">Mở lịch trình →</button></div>
      </article>`).join("") : `<div class="empty-state">Chưa có kế hoạch nào. Tạo một chuyến đi đầu tiên nhé.</div>`;
  } catch (error) {
    host.innerHTML = `<div class="error-state">${escapeHtml(error.message)}</div>`;
  }
}

function renderAccountDialog() {
  const host = document.getElementById("account-content");
  if (state.auth) {
    host.innerHTML = `
      <div class="dialog-inner">
        <div class="panel-heading"><div><p class="eyebrow">TÀI KHOẢN CỦA BẠN</p><h2 id="account-title">${escapeHtml(state.auth.user?.displayName || "Xin chào")}</h2><p>${escapeHtml(state.auth.user?.email || "")}</p></div><button class="dialog-close" type="button" data-action="close-dialog" aria-label="Đóng">×</button></div>
        <div id="dialog-history-list" class="history-list"><div class="empty-state"><span class="spinner"></span> Đang tải kế hoạch...</div></div>
        <div class="dialog-actions"><button class="button button-outline" type="button" data-action="logout">Đăng xuất</button><button class="button button-primary" type="button" data-action="close-dialog">Xong</button></div>
      </div>`;
    loadHistoryInto("dialog-history-list");
    return;
  }

  host.innerHTML = `
    <div class="dialog-inner">
      <div class="panel-heading"><div><p class="eyebrow">ĐỒNG HÀNH CÙNG MỌI CHUYẾN ĐI</p><h2 id="account-title">${state.accountMode === "login" ? "Chào mừng bạn trở lại" : "Tạo tài khoản mới"}</h2><p>Đăng nhập để đồng bộ giỏ hành trình và lưu kế hoạch.</p></div><button class="dialog-close" type="button" data-action="close-dialog" aria-label="Đóng">×</button></div>
      <div class="auth-tabs"><button type="button" class="auth-tab ${state.accountMode === "login" ? "selected" : ""}" data-action="account-mode" data-mode="login">Đăng nhập</button><button type="button" class="auth-tab ${state.accountMode === "register" ? "selected" : ""}" data-action="account-mode" data-mode="register">Đăng ký mới</button></div>
      <form class="auth-form" id="auth-form">
        ${state.accountMode === "register" ? `<div class="field"><label for="auth-name">Họ tên</label><input id="auth-name" name="displayName" maxlength="120" required></div>` : ""}
        <div class="field"><label for="auth-email">Email</label><input id="auth-email" name="email" type="email" maxlength="320" autocomplete="email" required></div>
        <div class="field"><label for="auth-password">Mật khẩu</label><input id="auth-password" name="password" type="password" minlength="8" maxlength="72" autocomplete="${state.accountMode === "login" ? "current-password" : "new-password"}" required></div>
        ${state.accountMode === "register" ? `<div class="field"><label for="auth-confirm">Nhập lại mật khẩu</label><input id="auth-confirm" name="confirmPassword" type="password" minlength="8" maxlength="72" required></div>` : ""}
        <button class="button button-primary" type="submit">${state.accountMode === "login" ? "Đăng nhập & đồng bộ giỏ" : "Tạo tài khoản"}</button>
      </form>
      <p class="form-note">Bạn vẫn có thể tiếp tục ở chế độ khách; giỏ sẽ được lưu trên thiết bị này.</p>
    </div>`;
}

async function loadHistoryInto(elementId) {
  const host = document.getElementById(elementId);
  if (!host) return;
  try {
    const trips = await request("/trips");
    host.innerHTML = trips.length ? trips.map((trip) => `
      <article class="history-item">
        <div><h3>${escapeHtml(trip.name || "Kế hoạch đi chơi")}</h3><p>${escapeHtml(dateLabel(trip.startDatetime))} · ${minutesLabel(trip.totalEstimatedMinutes)}</p></div>
        <button class="text-button" type="button" data-action="open-trip" data-trip-id="${escapeHtml(trip.id)}">Mở →</button>
      </article>`).join("") : `<div class="empty-state">Chưa có kế hoạch đã lưu.</div>`;
  } catch (error) {
    host.innerHTML = `<div class="error-state">${escapeHtml(error.message)}</div>`;
  }
}

async function submitAuth(form) {
  const data = new FormData(form);
  const mode = state.accountMode;
  if (mode === "register" && data.get("password") !== data.get("confirmPassword")) {
    throw new Error("Mật khẩu nhập lại chưa khớp.");
  }
  const endpoint = mode === "login" ? "/auth/login" : "/auth/register";
  const payload = {
    email: String(data.get("email")).trim(),
    password: String(data.get("password"))
  };
  if (mode === "register") payload.displayName = String(data.get("displayName")).trim();
  const auth = await request(endpoint, { method: "POST", body: JSON.stringify(payload) });
  storeAuth(auth);
  if (state.sessionKey) {
    await request("/trip-bucket/sync", { method: "POST" });
  }
  await loadBucket();
  closeDialog(document.getElementById("account-dialog"));
  notify(mode === "login" ? "Đăng nhập thành công, giỏ đã được đồng bộ." : "Tài khoản đã được tạo.");
  if (state.page === "account") {
    render();
    loadHistory();
  }
}

async function logout() {
  const refreshToken = state.auth?.tokens?.refreshToken;
  let logoutError = null;
  try {
    if (refreshToken) await request("/auth/logout", { method: "POST", body: JSON.stringify({ refreshToken }) }, false);
  } catch (error) {
    logoutError = error;
  }
  storeAuth(null);
  state.bucket = null;
  state.sessionKey = null;
  localStorage.removeItem(SESSION_KEY_STORAGE);
  try {
    await loadBucket();
  } catch (error) {
    reportError(error);
  }
  closeDialog(document.getElementById("account-dialog"));
  render();
  if (logoutError) throw logoutError;
  notify("Bạn đã đăng xuất.");
}

function renderPlaceDialog(place) {
  const host = document.getElementById("detail-content");
  const open = place.openTime && place.closeTime
    ? `${escapeHtml(place.openTime.slice(0, 5))} – ${escapeHtml(place.closeTime.slice(0, 5))}`
    : "Chưa xác minh";
  host.innerHTML = `
    <div class="detail-art ${categoryClass(place.category)}">${CATEGORY_ICONS[place.category] || "📍"}</div>
    <div class="dialog-inner">
      <div class="detail-header"><div><span class="category-label">${escapeHtml(categoryText(place.category))}</span><h2 class="detail-title" id="detail-title">${escapeHtml(place.name)}</h2><p class="muted">${escapeHtml(place.address || "Địa chỉ chưa cập nhật")}${place.district ? ` · ${escapeHtml(place.district)}` : ""}, ${escapeHtml(place.city || "Hà Nội")}</p></div><button class="dialog-close" type="button" data-action="close-dialog" aria-label="Đóng">×</button></div>
      <p class="muted">${escapeHtml(place.description || "Một điểm hẹn thú vị để thêm vào hành trình khám phá Hà Nội.")}</p>
      <div class="detail-facts"><div class="detail-fact"><strong>◷ ${minutesLabel(place.averageVisitMinutes)}</strong><span>Thời lượng trung bình</span></div><div class="detail-fact"><strong>${open}</strong><span>Giờ mở cửa</span></div><div class="detail-fact"><strong>${escapeHtml(money(place.estimatedPrice))}</strong><span>Chi phí dự kiến / người</span></div></div>
      <p class="muted">Tọa độ: ${escapeHtml(place.latitude)}, ${escapeHtml(place.longitude)}</p>
      <div class="dialog-actions"><button class="button button-outline" type="button" data-action="detail-add" data-place-id="${escapeHtml(place.id)}" data-must="true">★ Must-visit</button><button class="button button-primary" type="button" data-action="detail-add" data-place-id="${escapeHtml(place.id)}" data-must="false">Thêm vào giỏ hành trình</button></div>
    </div>`;
}

function openCustomPlaceDialog() {
  const host = document.getElementById("custom-place-content");
  if (!state.auth) {
    host.innerHTML = `<div class="dialog-inner"><div class="panel-heading"><div><p class="eyebrow">GHIM ĐỊA ĐIỂM MỚI</p><h2 id="custom-place-title">Đăng nhập để thêm địa điểm</h2><p>Địa điểm do người dùng ghim cần được gắn với tài khoản để bạn quản lý sau này.</p></div><button class="dialog-close" type="button" data-action="close-dialog" aria-label="Đóng">×</button></div><div class="dialog-actions"><button class="button button-primary" type="button" data-action="open-account">Đăng nhập / Đăng ký</button></div></div>`;
    openDialog("custom-place-dialog");
    return;
  }
  host.innerHTML = `
    <form class="dialog-form" id="custom-place-form">
      <div class="panel-heading"><div><p class="eyebrow">THÊM VÀO KHO ĐỊA ĐIỂM</p><h2 id="custom-place-title">Ghim một nơi mới</h2><p>AI chỉ đưa vào lộ trình những địa điểm đã được lưu.</p></div><button class="dialog-close" type="button" data-action="close-dialog" aria-label="Đóng">×</button></div>
      <div class="field-grid">
        <div class="field"><label for="custom-name">Tên địa điểm</label><input id="custom-name" name="name" maxlength="200" placeholder="Ví dụ: Cà phê Giảng" required></div>
        <div class="field"><label for="custom-category">Phân loại</label><select id="custom-category" name="category">${categoryOptions("CAFE")}</select></div>
      </div>
      <div class="field"><label for="custom-address">Địa chỉ chi tiết</label><input id="custom-address" name="address" maxlength="500" required></div>
      <div class="field-grid">
        <div class="field"><label for="custom-city">Thành phố</label><input id="custom-city" name="city" maxlength="120" value="Hanoi"></div>
        <div class="field"><label for="custom-district">Quận / huyện</label><input id="custom-district" name="district" maxlength="120"></div>
      </div>
      <div class="field-grid">
        <div class="field"><label for="custom-latitude">Vĩ độ (Latitude)</label><input id="custom-latitude" name="latitude" type="number" step="0.000001" min="-90" max="90" required></div>
        <div class="field"><label for="custom-longitude">Kinh độ (Longitude)</label><input id="custom-longitude" name="longitude" type="number" step="0.000001" min="-180" max="180" required></div>
      </div>
      <div class="field"><span class="field-label">Chọn tọa độ trên bản đồ</span><div id="custom-location-map" class="custom-map"><div class="map-fallback">Đang tải bản đồ...</div></div><p class="form-note">Nhấn vào bản đồ để ghim tọa độ. Bạn cũng có thể nhập trực tiếp ở ô phía trên.</p></div>
      <div class="field-grid">
        <div class="field"><label for="custom-duration">Thời lượng TB (phút)</label><input id="custom-duration" name="averageVisitMinutes" type="number" min="1" value="60" required></div>
        <div class="field"><label for="custom-price">Chi phí TB / người (VNĐ)</label><input id="custom-price" name="estimatedPrice" type="number" min="0" step="1000"></div>
      </div>
      <div class="field-grid">
        <div class="field"><label for="custom-open">Giờ mở cửa (nếu biết)</label><input id="custom-open" name="openTime" type="time"></div>
        <div class="field"><label for="custom-close">Giờ đóng cửa (nếu biết)</label><input id="custom-close" name="closeTime" type="time"></div>
      </div>
      <div class="field"><label for="custom-description">Mô tả (không bắt buộc)</label><textarea id="custom-description" name="description" maxlength="4000" placeholder="Điều gì khiến nơi này đáng ghé?"></textarea></div>
      <label class="check-row"><input name="addToBucket" type="checkbox" checked> Thêm ngay vào giỏ hành trình & đánh dấu Must-visit</label>
      <button class="button button-primary" type="submit">Lưu địa điểm</button>
    </form>`;
  openDialog("custom-place-dialog");
  window.setTimeout(renderCustomPlaceMap, 80);
}

async function submitCustomPlace(form) {
  const data = new FormData(form);
  const openTime = data.get("openTime") || null;
  const closeTime = data.get("closeTime") || null;
  if (Boolean(openTime) !== Boolean(closeTime)) throw new Error("Hãy nhập cả giờ mở cửa và giờ đóng cửa.");
  const payload = {
    name: String(data.get("name")).trim(),
    category: String(data.get("category")),
    description: String(data.get("description") || "").trim() || null,
    address: String(data.get("address")).trim(),
    city: String(data.get("city") || "").trim() || "Hanoi",
    district: String(data.get("district") || "").trim() || null,
    timezoneId: "Asia/Ho_Chi_Minh",
    latitude: Number(data.get("latitude")),
    longitude: Number(data.get("longitude")),
    averageVisitMinutes: Number(data.get("averageVisitMinutes")),
    openTime: openTime ? `${openTime}:00` : null,
    closeTime: closeTime ? `${closeTime}:00` : null,
    estimatedPrice: data.get("estimatedPrice") ? Number(data.get("estimatedPrice")) : null
  };
  const place = await request("/places", { method: "POST", body: JSON.stringify(payload) });
  if (data.get("addToBucket")) await addToBucket(place.id, true);
  closeDialog(document.getElementById("custom-place-dialog"));
  await loadPlaces();
  notify("Đã lưu địa điểm mới.");
}

function addAssistantMessage(role, text) {
  const messages = document.getElementById("assistant-messages");
  if (!messages) return;
  const bubble = document.createElement("div");
  bubble.className = `chat-bubble ${role === "user" ? "user-bubble" : "assistant-bubble"}`;
  bubble.textContent = text;
  messages.appendChild(bubble);
  messages.scrollTop = messages.scrollHeight;
}

async function handleAssistantPrompt(kind, text = "") {
  if (text) addAssistantMessage("user", text);
  if (kind === "optimize") {
    if (state.trip?.status === "FINALIZED") throw new Error("Kế hoạch đã chốt và được khóa.");
    await optimizeTrip();
    return;
  }
  if (kind === "suggest") {
    if (state.trip?.status === "FINALIZED") throw new Error("Kế hoạch đã chốt và được khóa.");
    await generateSuggestions();
    return;
  }
  addAssistantMessage("assistant", "Mẹo nhỏ: kiểm tra giờ mở cửa trước khi khởi hành, dành khoảng nghỉ giữa các chặng và chuẩn bị phương án trong nhà nếu thời tiết thay đổi. Đây là lời khuyên chung, không phải dự báo thời tiết theo thời gian thực.");
}

function renderRouteMap() {
  const host = document.getElementById("route-map");
  if (!host) return;
  if (state.map) {
    state.map.remove();
    state.map = null;
  }
  if (!window.L) {
    host.innerHTML = `<div class="map-fallback">Bản đồ chưa tải được. Bạn vẫn có thể xem lịch trình và tọa độ từng điểm bên dưới.</div>`;
    return;
  }
  const stops = state.estimate?.stops || [];
  const origin = [Number(state.trip?.originLatitude), Number(state.trip?.originLongitude)];
  const points = [origin, ...stops.map((stop) => [Number(stop.latitude), Number(stop.longitude)])]
    .filter((point) => point.every(Number.isFinite));
  if (!points.length) {
    host.innerHTML = `<div class="map-fallback">Chưa có điểm để hiển thị trên bản đồ.</div>`;
    return;
  }
  host.innerHTML = "";
  state.map = window.L.map(host, { scrollWheelZoom: false }).setView(points[0], stops.length ? 13 : 12);
  window.L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: "&copy; OpenStreetMap contributors"
  }).addTo(state.map);
  const markers = [];
  points.forEach((point, index) => {
    const label = index === 0 ? "Xuất phát" : `${index}. ${stops[index - 1]?.placeName || "Điểm dừng"}`;
    const marker = window.L.marker(point, {
      icon: window.L.divIcon({
        className: index === 0 ? "route-marker route-marker-origin" : "route-marker",
        html: `<span>${index === 0 ? "⌖" : index}</span>`,
        iconSize: [30, 30],
        iconAnchor: [15, 15]
      })
    }).bindPopup(escapeHtml(label));
    marker.addTo(state.map);
    markers.push(marker);
  });
  if (points.length > 1) {
    window.L.polyline(points, { color: "#b94f32", weight: 4, opacity: .8, dashArray: "7 7" }).addTo(state.map);
    state.map.fitBounds(window.L.latLngBounds(points).pad(.18));
  }
  window.setTimeout(() => state.map?.invalidateSize(), 100);
}

function renderCustomPlaceMap() {
  const host = document.getElementById("custom-location-map");
  if (!host) return;
  if (state.customMap) {
    state.customMap.remove();
    state.customMap = null;
  }
  if (!window.L) {
    host.innerHTML = `<div class="map-fallback">Bản đồ chưa tải được. Hãy nhập vĩ độ và kinh độ thủ công.</div>`;
    return;
  }
  host.innerHTML = "";
  state.customMap = window.L.map(host, { scrollWheelZoom: false })
    .setView([HANOI_ORIGIN.latitude, HANOI_ORIGIN.longitude], 13);
  window.L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: "&copy; OpenStreetMap contributors"
  }).addTo(state.customMap);
  let marker = window.L.marker([HANOI_ORIGIN.latitude, HANOI_ORIGIN.longitude]).addTo(state.customMap);
  state.customMap.on("click", (event) => {
    const latitude = event.latlng.lat;
    const longitude = event.latlng.lng;
    marker.setLatLng(event.latlng);
    const form = document.getElementById("custom-place-form");
    if (form) {
      form.elements.latitude.value = latitude.toFixed(6);
      form.elements.longitude.value = longitude.toFixed(6);
    }
  });
  window.setTimeout(() => state.customMap?.invalidateSize(), 100);
}

function goToPage(page) {
  if (!["home", "places", "bucket", "itinerary", "account"].includes(page)) return;
  state.page = page;
  document.querySelector(".site-header")?.classList.remove("menu-open");
  document.querySelector(".mobile-menu-button")?.setAttribute("aria-expanded", "false");
  render();
  if (page === "places") loadPlaces().catch(reportError);
  if (page === "account") loadHistory();
  if (page === "itinerary" && state.tripId && !state.estimate) {
    loadCurrentTrip().catch((error) => {
      state.trip = null;
      state.estimate = null;
      reportError(error);
      render();
    });
  }
  app.focus({ preventScroll: true });
  window.scrollTo({ top: 0, behavior: "smooth" });
}

async function init() {
  const shareToken = new URLSearchParams(window.location.search).get("share");
  if (shareToken) {
    try {
      await loadSharedTrip(shareToken);
    } catch (error) {
      state.sharedMode = true;
      state.sharedError = error.message;
      state.page = "itinerary";
      document.body.classList.add("shared-view");
    }
    render();
    return;
  }
  if (state.auth) {
    try {
      const user = await request("/auth/me");
      state.auth = { ...state.auth, user };
      localStorage.setItem(AUTH_STORAGE, JSON.stringify(state.auth));
    } catch (error) {
      if (error.status === 401) storeAuth(null);
      else reportError(error);
    }
  }
  try {
    await loadBucket();
  } catch (error) {
    notify(`Chưa kết nối được API: ${error.message}`, "error");
  }
  await loadPlaces().catch((error) => {
    reportError(error);
    render();
  });
  if (state.tripId) {
    await loadCurrentTrip().catch((error) => {
      state.trip = null;
      state.estimate = null;
      reportError(error);
    });
  }
  render();
}

document.addEventListener("click", async (event) => {
  const target = event.target.closest("[data-page], [data-action]");
  if (!target) return;
  if (target.dataset.page) {
    event.preventDefault();
    goToPage(target.dataset.page);
    return;
  }

  const action = target.dataset.action;
  try {
    if (action === "open-account") {
      renderAccountDialog();
      openDialog("account-dialog");
    } else if (action === "close-dialog") {
      closeDialog(target.closest("dialog"));
    } else if (action === "open-assistant") {
      openDialog("assistant-dialog");
      document.getElementById("assistant-input")?.focus();
    } else if (action === "open-custom-place") {
      openCustomPlaceDialog();
    } else if (action === "filter-category") {
      state.category = target.dataset.category || "";
      state.page = "places";
      await loadPlaces();
    } else if (action === "quick-add" || action === "quick-must" || action === "detail-add") {
      await addToBucket(target.dataset.placeId, action === "quick-must" || target.dataset.must === "true");
      if (action === "detail-add") closeDialog(document.getElementById("detail-dialog"));
    } else if (action === "open-place") {
      const place = state.places.find((item) => item.id === target.dataset.placeId);
      if (place) {
        renderPlaceDialog(place);
        openDialog("detail-dialog");
      }
    } else if (action === "remove-bucket-item") {
      await removeBucketItem(target.dataset.placeId);
    } else if (action === "select-pace") {
      const form = document.getElementById("constraints-form");
      if (!form) return;
      form.elements.pace.value = target.dataset.pace;
      form.querySelectorAll(".pace-option").forEach((option) => option.classList.toggle("selected", option === target));
    } else if (action === "assistant-optimize") {
      await handleAssistantPrompt("optimize", "Tối ưu lịch trình");
    } else if (action === "assistant-suggest") {
      await handleAssistantPrompt("suggest", "Gợi ý thêm hoặc bớt điểm");
    } else if (action === "assistant-tips") {
      await handleAssistantPrompt("tips", "Mẹo đi chơi cuối tuần");
    } else if (action === "generate-suggestions") {
      await generateSuggestions();
    } else if (action === "decide-suggestion") {
      await decideSuggestion(target.dataset.suggestionId, target.dataset.decision);
    } else if (action === "move-stop") {
      const stops = [...(state.estimate?.stops || [])];
      const index = stops.findIndex((stop) => stop.id === target.dataset.stopId);
      const next = index + Number(target.dataset.direction);
      if (index >= 0 && next >= 0 && next < stops.length) {
        [stops[index], stops[next]] = [stops[next], stops[index]];
        await saveStopEdits(stops);
      }
    } else if (action === "finalize-trip") {
      await finalizeTrip();
    } else if (action === "share-trip") {
      await shareTrip();
    } else if (action === "copy-share-url") {
      await copyShareUrl();
    } else if (action === "revoke-share-link") {
      if (window.confirm("Thu hồi liên kết này? Người đang có link sẽ không thể mở lịch trình nữa.")) {
        await revokeShareLink();
      }
    } else if (action === "print-itinerary") {
      window.print();
    } else if (action === "account-mode") {
      state.accountMode = target.dataset.mode;
      renderAccountDialog();
    } else if (action === "logout") {
      await logout();
    } else if (action === "open-trip") {
      await loadCurrentTrip(target.dataset.tripId);
      state.page = "itinerary";
      closeDialog(document.getElementById("account-dialog"));
      render();
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  } catch (error) {
    reportError(error);
  }
});

document.addEventListener("submit", async (event) => {
  const form = event.target;
  event.preventDefault();
  try {
    if (form.id === "home-search-form") {
      const data = new FormData(form);
      state.query = String(data.get("query") || "");
      state.category = String(data.get("category") || "");
      state.draftBudgetMinutes = Number(data.get("budget"));
      state.draftTransportMode = String(data.get("transport") || "MOTORBIKE");
      state.page = "places";
      await loadPlaces();
    } else if (form.id === "constraints-form") {
      if (!form.reportValidity()) return;
      await createTrip(form);
    } else if (form.id === "auth-form") {
      if (!form.reportValidity()) return;
      await submitAuth(form);
    } else if (form.id === "custom-place-form") {
      if (!form.reportValidity()) return;
      await submitCustomPlace(form);
    } else if (form.id === "assistant-form") {
      const input = form.elements.message;
      const message = String(input.value || "").trim();
      if (!message) return;
      const text = message.toLocaleLowerCase("vi");
      input.value = "";
      if (/(tối ưu|xếp lại|sắp xếp|thứ tự|đổi lịch)/.test(text)) {
        await handleAssistantPrompt("optimize", message);
      } else if (/(gợi ý|thêm|bớt|bỏ|quán|địa điểm)/.test(text)) {
        await handleAssistantPrompt("suggest", message);
      } else {
        addAssistantMessage("user", message);
        addAssistantMessage("assistant", "Mình chưa xử lý được câu hỏi tự do ở bản này. Bạn có thể chọn “Tối ưu lịch trình” hoặc “Gợi ý thêm / bớt điểm”; hai thao tác đó sẽ dùng AI hiện có và tính toán lại bằng backend.");
      }
    }
  } catch (error) {
    reportError(error);
  }
});

document.addEventListener("change", async (event) => {
  const target = event.target;
  try {
    if (target.dataset.action === "toggle-must-visit") {
      const item = state.bucket?.items?.find((entry) => entry.placeId === target.dataset.placeId);
      if (item) await updateBucketItem(item.placeId, { mustVisit: target.checked });
    } else if (target.dataset.action === "update-note") {
      await updateBucketItem(target.dataset.placeId, { note: target.value });
    } else if (target.dataset.action === "edit-duration") {
      const stops = [...(state.estimate?.stops || [])].map((stop) => ({
        ...stop,
        visitDurationMinutes: stop.id === target.dataset.stopId
          ? Number(target.value)
          : stop.visitDurationMinutes
      }));
      if (stops.some((stop) => !Number.isInteger(stop.visitDurationMinutes) || stop.visitDurationMinutes <= 0)) {
        throw new Error("Thời lượng ghé mỗi điểm phải là số phút lớn hơn 0.");
      }
      await saveStopEdits(stops);
    } else if (target.id === "constraints-form") {
      render();
    }
  } catch (error) {
    reportError(error);
    render();
  }
});

document.addEventListener("input", (event) => {
  const target = event.target;
  if (target.id !== "catalog-query") return;
  state.query = target.value;
  clearTimeout(window.catalogSearchTimer);
  window.catalogSearchTimer = setTimeout(() => loadPlaces().catch(reportError), 320);
});

document.querySelector(".mobile-menu-button")?.addEventListener("click", (event) => {
  const header = document.querySelector(".site-header");
  const open = header.classList.toggle("menu-open");
  event.currentTarget.setAttribute("aria-expanded", String(open));
});

document.querySelectorAll("dialog").forEach((dialog) => {
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) closeDialog(dialog);
  });
});

window.addEventListener("leaflet-ready", () => {
  if (state.page === "itinerary" && state.estimate) renderRouteMap();
  if (document.getElementById("custom-place-dialog")?.open) renderCustomPlaceMap();
});

init();
