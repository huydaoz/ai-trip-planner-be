/**
 * AI Trip Planner - Bucket Page
 * Trip bucket with items, constraints form, create trip
 */

let bucket = null;
let selectedPace = 'BALANCED';
let placesInBucket = [];

const PACE_OPTIONS = [
    { value: 'RELAXED', label: 'Thư thả', desc: 'Nhiều thời gian nghỉ, chậm rãi' },
    { value: 'BALANCED', label: 'Cân bằng', desc: 'Độ dốc vừa phải, phù hợp đa số' },
    { value: 'INTENSIVE', label: 'Năng động', desc: 'Tối ưu thời gian, ít nghỉ hơn' }
  ];

  const TRANSPORT_OPTIONS = [
    { value: 'MOTORBIKE', label: 'Xe máy', speed: 25 },
    { value: 'CAR', label: 'Ô tô / Taxi', speed: 20 },
    { value: 'WALK_TAXI', label: 'Đi bộ / Taxi', speed: 18 }
  ];

  const HANOI_ORIGIN = { name: 'Hồ Hoàn Kiếm, Hà Nội', latitude: 21.0285, longitude: 105.8542 };

  async function render(container) {
    try {
      bucket = await Api.getBucket();
      placesInBucket = bucket?.items || [];

      container.innerHTML = `
        <div class="page-bucket fx-page-in">
          ${renderHeader()}
          <div class="bucket-layout">
            <section class="card bucket-panel">${renderBucketPanel()}</section>
            <form class="card constraints-panel" id="constraints-form">${renderConstraintsForm()}</form>
          </div>
        </div>
      `;

      attachListeners(container);

      if (window.Motion) {
        window.Motion.mountCards(container);
      }
    } catch (error) {
      console.error('Bucket render error:', error);
      container.innerHTML = renderErrorState();
    }
  }

  function renderHeader() {
    return `
      <div class="page-header">
        <div class="page-header-content">
          <p class="eyebrow">BƯỚC 1 · CHỌN ĐIỂM ĐẾN</p>
          <h1 class="page-header-title">Giỏ hành trình của bạn</h1>
          <p class="page-header-subtitle">Đặt ràng buộc vừa đủ — phần còn lại, cùng AI xếp thành một ngày thật đẹp</p>
        </div>
        <div class="page-header-actions">
          <a href="/places" class="btn btn-outline" data-link>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/></svg>
            Thêm địa điểm
          </a>
        </div>
      </div>
    `;
  }

  function renderBucketPanel() {
    const totalVisitMinutes = placesInBucket.reduce((sum, item) => sum + (item.averageVisitMinutes || 0), 0);

    return `
      <div class="panel-heading">
        <div>
          <h2>Những nơi muốn ghé</h2>
          <p class="muted">${placesInBucket.length} điểm đã chọn · có thể đổi Must-visit bất cứ lúc nào</p>
        </div>
        <span class="trip-status">${placesInBucket.length} ĐIỂM</span>
      </div>
      ${placesInBucket.length ? `
        <div class="bucket-items" id="bucket-items">
          ${placesInBucket.map(item => renderBucketItem(item)).join('')}
        </div>
      ` : `
        <div class="empty-state" style="padding: var(--space-8);">
          <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M6 2L3 6v14a2 2 0 002 2h14a2 2 0 002-2V6l-3-4z"/>
            <path d="M3 6h18"/><path d="M16 10a4 4 0 01-8 0"/>
          </svg>
          <h3 class="empty-state-title">Giỏ đang trống</h3>
          <p class="empty-state-text">Hãy chọn một vài nơi bạn muốn khám phá</p>
          <a href="/places" class="btn btn-primary mt-4" data-link>Khám phá địa điểm</a>
        </div>
      `}
      <div class="bucket-total">
        <span>Tổng thời lượng ghé thăm (chưa gồm di chuyển)</span>
        <strong>${formatMinutes(totalVisitMinutes)}</strong>
      </div>
    `;
  }

  function renderBucketItem(item) {
    const address = item.address ? ` · ${escapeHtml(item.address)}` : '';
    return `
      <article class="bucket-item" data-place-id="${item.placeId}">
        <div class="bucket-item-icon" aria-hidden="true">${getCategoryIcon(item.category)}</div>
        <div class="bucket-item-info">
          <h3>${escapeHtml(item.name)}</h3>
          <p>${escapeHtml(getCategoryLabel(item.category))} · ${formatMinutes(item.averageVisitMinutes)}${address}</p>
        </div>
        <button class="btn btn-ghost btn-sm remove-item" data-action="remove-bucket-item" data-place-id="${item.placeId}" aria-label="Xóa ${escapeHtml(item.name)} khỏi giỏ">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 01-2 2H7a2 2 0 01-2-2V6m3 0V4a2 2 0 012-2h4a2 2 0 012 2v2"/></svg>
        </button>
        <div class="bucket-item-controls">
          <input type="text" maxlength="1000" data-action="update-note" data-place-id="${item.placeId}" placeholder="Ghi chú riêng cho điểm này..." value="${escapeHtml(item.note || '')}" aria-label="Ghi chú cho ${escapeHtml(item.name)}">
          <label class="must-toggle">
            <input type="checkbox" data-action="toggle-must-visit" data-place-id="${item.placeId}" ${item.mustVisit ? 'checked' : ''}>
            <span class="toggle-slider"></span>
            ★ Must-visit
          </label>
        </div>
      </article>
    `;
  }

  function renderConstraintsForm() {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    tomorrow.setHours(8, 30, 0, 0);

    return `
      <div class="panel-heading">
        <div>
          <p class="eyebrow">BƯỚC 2 · THIẾT LẬP</p>
          <h2>Ràng buộc chuyến đi</h2>
          <p class="muted">Thời gian linh hoạt từ vài tiếng đến vài ngày</p>
        </div>
      </div>
      <div class="form-field">
        <label for="trip-name">Tên kế hoạch</label>
        <input type="text" id="trip-name" name="name" maxlength="200" placeholder="Ví dụ: Cuối tuần thong thả">
      </div>
      <div class="form-field">
        <label for="origin-name">Điểm xuất phát</label>
        <input type="text" id="origin-name" name="originName" value="${escapeHtml(HANOI_ORIGIN.name)}" required>
      </div>
      <div class="form-grid">
        <div class="form-field">
          <label for="origin-latitude">Vĩ độ</label>
          <input type="number" id="origin-latitude" name="originLatitude" step="0.000001" min="-90" max="90" value="${HANOI_ORIGIN.latitude}" required>
        </div>
        <div class="form-field">
          <label for="origin-longitude">Kinh độ</label>
          <input type="number" id="origin-longitude" name="originLongitude" step="0.000001" min="-180" max="180" value="${HANOI_ORIGIN.longitude}" required>
        </div>
      </div>
      <div class="form-field">
        <label for="start-datetime">Ngày giờ khởi hành</label>
        <input type="datetime-local" id="start-datetime" name="startDatetime" value="${formatDateTimeLocal(tomorrow)}" required>
      </div>
      <div class="form-field">
        <label for="budget-value">Quỹ thời gian</label>
        <div class="budget-row">
          <input type="number" id="budget-value" name="budget" min="1" max="72" value="6" required>
          <select id="budget-unit" name="budgetUnit" aria-label="Đơn vị thời gian">
            <option value="hours" selected>Giờ</option>
            <option value="days">Ngày</option>
          </select>
        </div>
      </div>
      <div class="form-field">
        <label for="transport-mode">Phương tiện</label>
        <select id="transport-mode" name="transportMode">
          ${TRANSPORT_OPTIONS.map(t => `<option value="${t.value}">${t.label}</option>`).join('')}
        </select>
      </div>
      <div class="form-field">
        <span class="field-label">Nhịp độ</span>
        <div class="pace-options" id="pace-options">
          ${PACE_OPTIONS.map(p => `
            <button type="button" class="pace-option ${selectedPace === p.value ? 'active' : ''}" data-action="select-pace" data-pace="${p.value}" aria-pressed="${selectedPace === p.value}">
              <span class="pace-label">${p.label}</span>
              <span class="pace-desc">${p.desc}</span>
            </button>
          `).join('')}
        </div>
        <input type="hidden" name="pace" value="${selectedPace}">
      </div>
      <p class="form-note">Điểm xuất phát mặc định là Hồ Hoàn Kiếm. Hãy chỉnh tọa độ nếu bạn khởi hành ở nơi khác.</p>
      <div class="form-actions">
        <button type="submit" class="btn btn-primary" ${placesInBucket.length ? '' : 'disabled'}>
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/><path d="M17 10l-5 5-5-5"/></svg>
          Tạo hành trình & tính lịch
        </button>
        <button type="button" class="btn btn-outline" data-action="open-assistant">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l1.5 4.5 4.5.5L14 10l1.5 4.5L12 14.5l-1.5 4.5L8 10l4.5-.5z"/></svg>
          Hỏi trợ lý AI
        </button>
      </div>
    `;
  }

  function attachListeners(container) {
    // Form submit
    const form = container.querySelector('#constraints-form');
    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      if (!form.reportValidity()) return;
      await createTrip(form);
    });

    // Pace options
    container.querySelectorAll('[data-action="select-pace"]').forEach(btn => {
      btn.addEventListener('click', () => {
        selectedPace = btn.dataset.pace;
        form.querySelector('input[name="pace"]').value = selectedPace;
        container.querySelectorAll('.pace-option').forEach(b => b.classList.toggle('active', b === btn));
      });
    });

    // Remove bucket item
    container.querySelectorAll('[data-action="remove-bucket-item"]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const placeId = btn.dataset.placeId;
        await removeBucketItem(placeId);
      });
    });

    // Toggle must-visit
    container.querySelectorAll('[data-action="toggle-must-visit"]').forEach(input => {
      input.addEventListener('change', async () => {
        const placeId = input.dataset.placeId;
        const item = placesInBucket.find(i => i.placeId === placeId);
        if (item) {
          await updateBucketItem(placeId, { mustVisit: input.checked });
        }
      });
    });

    // Update note
    container.querySelectorAll('[data-action="update-note"]').forEach(input => {
      let timeout;
      input.addEventListener('input', () => {
        clearTimeout(timeout);
        timeout = setTimeout(async () => {
          const placeId = input.dataset.placeId;
          const item = placesInBucket.find(i => i.placeId === placeId);
          if (item) {
            await updateBucketItem(placeId, { note: input.value });
          }
        }, 500);
      });
    });

    // Open assistant
    container.querySelector('[data-action="open-assistant"]')?.addEventListener('click', () => {
      showAssistantDialog();
    });
  }

  async function createTrip(form) {
    const formData = new FormData(form);
    const budgetValue = Number(formData.get('budget'));
    const budgetUnit = formData.get('budgetUnit');
    const budgetMinutes = budgetValue * (budgetUnit === 'days' ? 1440 : 60);

    const payload = {
      name: formData.get('name').trim() || null,
      originName: formData.get('originName').trim(),
      originLatitude: Number(formData.get('originLatitude')),
      originLongitude: Number(formData.get('originLongitude')),
      startDatetime: new Date(formData.get('startDatetime')).toISOString(),
      budgetMinutes,
      transportMode: formData.get('transportMode'),
      pace: formData.get('pace')
    };

    const submitBtn = form.querySelector('button[type="submit"]');
    Components.setButtonLoading(submitBtn, true);

    try {
      const trip = await Api.createTrip(payload);
      Api.saveTripId(trip.id);

      Components.Toast.success('Đang tính toán lịch trình...');
      const estimate = await Api.calculateTrip(trip.id);

      Router.navigate(`/trips/${trip.id}`);
    } catch (error) {
      Components.Toast.error(error.message);
    } finally {
      Components.setButtonLoading(submitBtn, false);
    }
  }

  async function removeBucketItem(placeId) {
    try {
      await Api.removeBucketItem(placeId);
      placesInBucket = placesInBucket.filter(i => i.placeId !== placeId);
      renderBucketItems();
      Components.Toast.success('Đã xóa địa điểm khỏi giỏ');
    } catch (error) {
      Components.Toast.error(error.message);
    }
  }

  async function updateBucketItem(placeId, changes) {
    try {
      const item = placesInBucket.find(i => i.placeId === placeId);
      if (!item) return;

      await Api.updateBucketItem(placeId, {
        mustVisit: changes.mustVisit ?? item.mustVisit,
        note: changes.note ?? item.note
      });

      Object.assign(item, changes);
    } catch (error) {
      Components.Toast.error(error.message);
    }
  }

  function renderBucketItems() {
    const container = document.getElementById('bucket-items');
    const totalEl = document.querySelector('.bucket-total strong');
    if (container) {
      container.innerHTML = placesInBucket.map(item => renderBucketItem(item)).join('');
      attachBucketItemListeners(container);
    }
    if (totalEl) {
      const totalVisitMinutes = placesInBucket.reduce((sum, item) => sum + (item.averageVisitMinutes || 0), 0);
      totalEl.textContent = formatMinutes(totalVisitMinutes);
    }

    // Update submit button state
    const submitBtn = document.querySelector('#constraints-form button[type="submit"]');
    if (submitBtn) submitBtn.disabled = placesInBucket.length === 0;
  }

  function attachBucketItemListeners(container) {
    container.querySelectorAll('[data-action="remove-bucket-item"]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const placeId = btn.dataset.placeId;
        await removeBucketItem(placeId);
      });
    });

    container.querySelectorAll('[data-action="toggle-must-visit"]').forEach(input => {
      input.addEventListener('change', async () => {
        const placeId = input.dataset.placeId;
        const item = placesInBucket.find(i => i.placeId === placeId);
        if (item) await updateBucketItem(placeId, { mustVisit: input.checked });
      });
    });

    container.querySelectorAll('[data-action="update-note"]').forEach(input => {
      let timeout;
      input.addEventListener('input', () => {
        clearTimeout(timeout);
        timeout = setTimeout(async () => {
          const placeId = input.dataset.placeId;
          const item = placesInBucket.find(i => i.placeId === placeId);
          if (item) await updateBucketItem(placeId, { note: input.value });
        }, 500);
      });
    });
  }

  function showAssistantDialog() {
    const content = `
      <div class="assistant-dialog">
        <div id="assistant-messages" class="assistant-messages"></div>
        <form class="assistant-input-form" id="assistant-form">
          <input type="text" id="assistant-input" placeholder="Nhập yêu cầu: ví dụ 'Tối ưu lịch trình', 'Gợi ý thêm quán ăn'..." autocomplete="off">
          <button type="submit" class="btn btn-primary btn-sm">Gửi</button>
        </form>
      </div>
    `;

    const dialog = Components.Dialog.create({
      title: 'Trợ lý AI',
      content,
      size: 'default',
      showCancel: false,
      onConfirm: () => {}
    });
    dialog.open();

    const messagesContainer = dialog.element.querySelector('#assistant-messages');
    const form = dialog.element.querySelector('#assistant-form');
    const input = dialog.element.querySelector('#assistant-input');

    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const message = input.value.trim();
      if (!message) return;

      addMessage('user', message);
      input.value = '';

      const text = message.toLowerCase();
      if (/(tối ưu|xếp lại|sắp xếp|thứ tự|đổi lịch)/.test(text)) {
        await handleOptimize();
      } else if (/(gợi ý|thêm|bớt|bỏ|quán|địa điểm)/.test(text)) {
        await handleSuggest();
      } else {
        addMessage('assistant', 'Mình chưa xử lý được câu hỏi tự do. Bạn có thể chọn "Tối ưu lịch trình" hoặc "Gợi ý thêm/bớt điểm".');
      }
    });

    function addMessage(role, text) {
      const div = document.createElement('div');
      div.className = `chat-bubble ${role === 'user' ? 'user-bubble' : 'assistant-bubble'}`;
      div.textContent = text;
      messagesContainer.appendChild(div);
      messagesContainer.scrollTop = messagesContainer.scrollHeight;
    }

    async function handleOptimize() {
      if (!Api.getCurrentTripId()) {
        addMessage('assistant', 'Hãy tạo hành trình trước khi yêu cầu tối ưu.');
        return;
      }
      try {
        addMessage('assistant', 'Đang tối ưu thứ tự các điểm dừng...');
        await Api.optimizeTrip(Api.getCurrentTripId());
        addMessage('assistant', 'Đã tối ưu xong! Bạn có thể xem lại lịch trình.');
        Components.Toast.success('AI đã tối ưu thứ tự và backend tính lại lịch trình');
      } catch (error) {
        addMessage('assistant', `Lỗi: ${error.message}`);
        Components.Toast.error(error.message);
      }
    }

    async function handleSuggest() {
      if (!Api.getCurrentTripId()) {
        addMessage('assistant', 'Hãy tạo hành trình trước khi yêu cầu gợi ý.');
        return;
      }
      try {
        addMessage('assistant', 'Đang tìm gợi ý thêm/bớt điểm...');
        await Api.generateSuggestions(Api.getCurrentTripId());
        addMessage('assistant', 'Đã có gợi ý mới! Hãy xem ở trang lịch trình.');
        Components.Toast.success('Đã tạo gợi ý từ AI');
      } catch (error) {
        addMessage('assistant', `Lỗi: ${error.message}`);
        Components.Toast.error(error.message);
      }
    }
  }

  function formatMinutes(minutes) {
    if (!minutes) return '--';
    const m = Number(minutes);
    if (m < 60) return `${m} phút`;
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}p` : `${h} giờ`;
  }

  function formatDateTimeLocal(date) {
    const offset = date.getTimezoneOffset() * 60000;
    return new Date(date.getTime() - offset).toISOString().slice(0, 16);
  }

  function getCategoryLabel(category) {
    const labels = { LANDMARK: 'Điểm nổi tiếng', FOOD: 'Quán ăn', CAFE: 'Cà phê', ENTERTAINMENT: 'Giải trí' };
    return labels[category] || 'Địa điểm';
  }

  function getCategoryIcon(category) {
    const icons = { LANDMARK: '🏛️', FOOD: '🍜', CAFE: '☕', ENTERTAINMENT: '🎡' };
    return icons[category] || '📍';
  }

  function escapeHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  }

  function renderErrorState() {
    return `
      <div class="empty-state" style="padding: var(--space-12);">
        <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><circle cx="12" cy="12" r="10"/><path d="M12 8v4M12 16h.01"/></svg>
        <h3 class="empty-state-title">Không thể tải giỏ hành trình</h3>
        <p class="empty-state-text">Vui lòng thử tải lại trang</p>
        <button class="btn btn-primary mt-4" onclick="window.location.reload()">Tải lại</button>
      </div>
    `;
  }

export { render };