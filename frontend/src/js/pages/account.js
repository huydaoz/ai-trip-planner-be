/**
 * AI Trip Planner - Account Page
 * Profile, trip history, settings, theme toggle
 */

let auth = Api.getAuthState();
let trips = [];

export async function render(container) {
    auth = Api.getAuthState();
    container.innerHTML = `
      <div class="page-account fx-page-in">
        ${renderHeader()}
        ${auth ? renderLoggedIn() : renderLoggedOut()}
      </div>
    `;
    attachListeners(container);
    if (auth) loadTrips();
    if (window.Motion) window.Motion.mountCards(container);
  }

  function renderHeader() {
    return `
      <div class="page-header">
        <div class="page-header-content">
          <p class="eyebrow">CÁ NHÂN HÓA HÀNH TRÌNH</p>
          <h1 class="page-header-title">Tài khoản & Cài đặt</h1>
          <p class="page-header-subtitle">Quản lý hồ sơ, xem lịch sử chuyến đi và tùy chỉnh giao diện</p>
        </div>
      </div>
    `;
  }

  function renderLoggedOut() {
    return `
      <section class="card" style="max-width: 480px; margin: 0 auto;">
        <div class="card-body" style="text-align: center; padding: var(--space-10);">
          <div style="width: 80px; height: 80px; border-radius: 50%; background: var(--accent-light); color: var(--accent); display: flex; align-items: center; justify-content: center; margin: 0 auto var(--space-4); font-size: 32px;">👤</div>
          <h2>Chưa đăng nhập</h2>
          <p class="muted" style="margin: var(--space-2) 0 var(--space-6);">Đăng nhập để đồng bộ giỏ hành trình, lưu kế hoạch và truy cập từ mọi thiết bị</p>
          <div style="display: flex; gap: var(--space-3); justify-content: center; flex-wrap: wrap;">
            <button class="btn btn-primary" data-action="open-login">Đăng nhập</button>
            <button class="btn btn-outline" data-action="open-register">Đăng ký</button>
          </div>
          <p class="form-note" style="margin-top: var(--space-6);">Bạn vẫn có thể tiếp tục ở chế độ khách; giỏ sẽ được lưu trên thiết bị này.</p>
        </div>
      </section>
    `;
  }

  function renderLoggedIn() {
    return `
      <div class="account-grid">
        <section class="card profile-section">
          <div class="profile-header">
            <div class="avatar avatar-xl" style="background: var(--gradient-primary);">${auth.user?.displayName?.charAt(0).toUpperCase() || 'U'}</div>
            <div class="profile-info">
              <h2>${escapeHtml(auth.user?.displayName || 'Người dùng')}</h2>
              <p class="muted">${escapeHtml(auth.user?.email || '')}</p>
              <span class="badge badge-primary">${Api.isGuest() ? 'Chế độ khách' : 'Tài khoản đã xác thực'}</span>
            </div>
          </div>
          <div class="profile-actions">
            <button class="btn btn-outline" data-action="edit-profile">Chỉnh sửa hồ sơ</button>
            ${!Api.isGuest() ? `<button class="btn btn-ghost" data-action="logout">Đăng xuất</button>` : `<button class="btn btn-primary" data-action="open-login">Đăng nhập để đồng bộ</button>`}
          </div>
        </section>

        <section class="card settings-section">
          <h3 class="section-title" style="margin-bottom: var(--space-4);">Cài đặt giao diện</h3>
          <div class="settings-list">
            <label class="setting-item">
              <div class="setting-info">
                <div class="setting-icon" style="background: var(--accent-light); color: var(--accent);"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg></div>
                <div><strong>Giao diện</strong><span class="muted">Chọn chế độ sáng/tối</span></div>
              </div>
              <div class="theme-selector" id="theme-selector"></div>
            </label>
            <label class="setting-item">
              <div class="setting-info">
                <div class="setting-icon" style="background: var(--violet-light, var(--accent-light)); color: var(--violet, var(--accent));"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/></svg></div>
                <div><strong>Màu nhấn</strong><span class="muted">Thay đổi màu chủ đạo của ứng dụng</span></div>
              </div>
              <div class="accent-selector" id="accent-selector"></div>
            </label>
            <label class="setting-item">
              <div class="setting-info">
                <div class="setting-icon" style="background: var(--warning-bg); color: var(--warning-ink);"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 18a5 5 0 00-10 0"/><path d="M12 2v20"/><path d="M2 12h20"/></svg></div>
                <div><strong>Chuyển động</strong><span class="muted">Giảm animation cho hiệu năng tốt hơn</span></div>
              </div>
              <label class="toggle" id="motion-toggle"><input type="checkbox" data-action="toggle-motion"><span class="toggle-slider"></span></label>
            </label>
          </div>
        </section>
      </div>

      <section class="card history-section">
        <div class="section-header">
          <div><h2 class="section-title">Lịch sử hành trình</h2><p class="muted">${trips.length} kế hoạch đã lưu</p></div>
        </div>
        <div class="history-list" id="history-list">
          ${trips.length ? renderTripsList() : renderEmptyHistory()}
        </div>
      </section>
    `;
  }

  function renderTripsList() {
    return trips.map(trip => `
      <article class="history-item" data-trip-id="${trip.id}">
        <div class="history-info">
          <h3>${escapeHtml(trip.name || 'Kế hoạch không tên')}</h3>
          <p class="history-meta">${formatDate(trip.startDatetime)} · ${escapeHtml(trip.originName)} · ${formatMinutes(trip.totalEstimatedMinutes)} · ${getTransportLabel(trip.transportMode)}</p>
        </div>
        <div class="history-actions">
          <span class="badge badge-${trip.status === 'FINALIZED' ? 'success' : trip.status === 'OPTIMIZED' ? 'primary' : 'neutral'}">${getStatusLabel(trip.status)}</span>
          <button class="btn btn-ghost btn-sm" data-action="open-trip" data-trip-id="${trip.id}">Mở</button>
        </div>
      </article>
    `).join('');
  }

  function renderEmptyHistory() {
    return `<div class="empty-state"><svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 01-2 2H5a2 2 0 01-2-2V5a2 2 0 012-2h11"/></svg><h3 class="empty-state-title">Chưa có kế hoạch nào</h3><p class="empty-state-text">Tạo một chuyến đi đầu tiên nhé</p><a href="/bucket" class="btn btn-primary mt-4" data-link>Tạo hành trình mới</a></div>`;
  }

  function attachListeners(container) {
    // Auth actions
    container.querySelector('[data-action="open-login"]')?.addEventListener('click', () => showAuthDialog('login'));
    container.querySelector('[data-action="open-register"]')?.addEventListener('click', () => showAuthDialog('register'));
    container.querySelector('[data-action="logout"]')?.addEventListener('click', handleLogout);
    container.querySelector('[data-action="edit-profile"]')?.addEventListener('click', () => showAuthDialog('edit'));

    // Theme selector
    renderThemeSelector(container);
    renderAccentSelector(container);

    // Motion toggle
    const motionToggle = container.querySelector('[data-action="toggle-motion"]');
    if (motionToggle) {
      motionToggle.checked = document.documentElement.dataset.motion === 'reduced';
      motionToggle.addEventListener('change', (e) => {
        window.Theme?.setMotion(e.target.checked ? 'reduced' : 'normal');
      });
    }

    // History actions
    container.querySelectorAll('[data-action="open-trip"]').forEach(btn => {
      btn.addEventListener('click', () => Router.navigate(`/trips/${btn.dataset.tripId}`));
    });
  }

  function renderThemeSelector(container) {
    const theme = document.documentElement.dataset.theme || 'light';
    const selector = container.querySelector('#theme-selector');
    if (!selector) return;
    selector.innerHTML = `
      <div class="theme-options" role="radiogroup" aria-label="Chọn giao diện">
        <label class="theme-option ${theme === 'light' ? 'active' : ''}" data-theme="light">
          <div class="theme-preview light"></div>
          <span>Sáng</span>
        </label>
        <label class="theme-option ${theme === 'dark' ? 'active' : ''}" data-theme="dark">
          <div class="theme-preview dark"></div>
          <span>Tối</span>
        </label>
        <label class="theme-option ${theme === 'auto' ? 'active' : ''}" data-theme="auto">
          <div class="theme-preview auto"></div>
          <span>Hệ thống</span>
        </label>
      </div>
    `;
    selector.querySelectorAll('.theme-option').forEach(opt => {
      opt.addEventListener('click', () => {
        const t = opt.dataset.theme;
        document.documentElement.dataset.theme = t;
        localStorage.setItem('aitripplanner.theme', t);
        selector.querySelectorAll('.theme-option').forEach(o => o.classList.toggle('active', o.dataset.theme === t));
      });
    });
  }

  function renderAccentSelector(container) {
    const accent = document.documentElement.dataset.accent || 'teal';
    const accents = [
      { id: 'teal', name: 'Teal', color: '#2a7f7a' },
      { id: 'cyan', name: 'Cyan', color: '#0ea5a5' },
      { id: 'violet', name: 'Violet', color: '#7c3aed' },
      { id: 'amber', name: 'Amber', color: '#d97706' },
      { id: 'rose', name: 'Rose', color: '#e11d48' }
    ];
    const selector = container.querySelector('#accent-selector');
    if (!selector) return;
    selector.innerHTML = `
      <div class="accent-options" role="radiogroup" aria-label="Chọn màu nhấn">
        ${accents.map(a => `
          <label class="accent-option ${accent === a.id ? 'active' : ''}" data-accent="${a.id}" style="--accent-color: ${a.color};">
            <span class="accent-dot" style="background: ${a.color}"></span>
            <span>${a.name}</span>
          </label>
        `).join('')}
      </div>
    `;
    selector.querySelectorAll('.accent-option').forEach(opt => {
      opt.addEventListener('click', () => {
        const a = opt.dataset.accent;
        document.documentElement.dataset.accent = a;
        localStorage.setItem('aitripplanner.accent', a);
        selector.querySelectorAll('.accent-option').forEach(o => o.classList.toggle('active', o.dataset.accent === a));
      });
    });
  }

  async function loadTrips() {
    try {
      trips = await Api.listTrips();
      const listEl = document.getElementById('history-list');
      if (listEl) listEl.innerHTML = trips.length ? renderTripsList() : renderEmptyHistory();
    } catch (error) {
      console.error('Load trips error:', error);
    }
  }

  function showAuthDialog(mode) {
    const isLogin = mode === 'login';
    const isEdit = mode === 'edit';
    const content = `
      <form id="auth-form" class="auth-form">
        ${isEdit ? '' : `<div class="auth-tabs"><button type="button" class="auth-tab ${isLogin ? 'active' : ''}" data-action="switch-auth" data-mode="login">Đăng nhập</button><button type="button" class="auth-tab ${!isLogin ? 'active' : ''}" data-action="switch-auth" data-mode="register">Đăng ký</button></div>`}
        ${isEdit || !isLogin ? `<div class="form-field"><label for="auth-name">Họ tên</label><input type="text" id="auth-name" name="displayName" maxlength="120" ${!isLogin ? 'required' : ''} value="${escapeHtml(auth.user?.displayName || '')}"></div>` : ''}
        <div class="form-field"><label for="auth-email">Email</label><input type="email" id="auth-email" name="email" maxlength="320" autocomplete="email" required value="${escapeHtml(auth.user?.email || '')}" ${isEdit || isLogin ? 'readonly' : ''}></div>
        <div class="form-field"><label for="auth-password">Mật khẩu</label><input type="password" id="auth-password" name="password" minlength="8" maxlength="72" autocomplete="${isLogin ? 'current-password' : 'new-password'}" ${isEdit ? '' : 'required'} placeholder="${isEdit ? 'Để trống để không đổi' : ''}"></div>
        ${!isLogin && !isEdit ? `<div class="form-field"><label for="auth-confirm">Nhập lại mật khẩu</label><input type="password" id="auth-confirm" name="confirmPassword" minlength="8" maxlength="72" required></div>` : ''}
        <div class="dialog-footer" style="margin-top: var(--space-4); border-top: 1px solid var(--surface-hover); padding-top: var(--space-4);">
          <button type="button" class="btn btn-outline" data-action="cancel">Hủy</button>
          <button type="submit" class="btn btn-primary">${isLogin ? 'Đăng nhập & đồng bộ giỏ' : isEdit ? 'Lưu thay đổi' : 'Tạo tài khoản'}</button>
        </div>
      </form>
    `;

    const dialog = Components.Dialog.create({
      title: isLogin ? 'Chào mừng bạn trở lại' : isEdit ? 'Chỉnh sửa hồ sơ' : 'Tạo tài khoản mới',
      content,
      size: 'default',
      showCancel: false,
      onConfirm: () => {}
    });
    dialog.open();

    const form = dialog.element.querySelector('#auth-form');
    const tabs = dialog.element.querySelectorAll('.auth-tab');

    tabs.forEach(tab => tab.addEventListener('click', () => {
      tabs.forEach(t => t.classList.toggle('active', t === tab));
      const newMode = tab.dataset.mode;
      if (newMode !== mode) {
        dialog.close(false);
        showAuthDialog(newMode);
      }
    }));

    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      if (!form.reportValidity()) return;

      const data = new FormData(form);
      if (!isLogin && data.get('password') !== data.get('confirmPassword')) {
        Components.Toast.error('Mật khẩu nhập lại chưa khớp');
        return;
      }

      dialog.setLoading(true);
      try {
        if (isLogin) {
          await Api.login({ email: data.get('email').trim(), password: data.get('password') });
          Components.Toast.success('Đăng nhập thành công, giỏ đã được đồng bộ');
        } else if (isEdit) {
          // Note: backend doesn't have profile update endpoint yet
          Components.Toast.success('Tính năng cập nhật hồ sơ sắp có');
        } else {
          await Api.register({ email: data.get('email').trim(), password: data.get('password'), displayName: data.get('displayName').trim() });
          Components.Toast.success('Tài khoản đã được tạo');
        }
        dialog.close(true);
        auth = Api.getAuthState();
        const pageContainer = document.getElementById('page-container');
        await render(pageContainer);
      } catch (error) {
        Components.Toast.error(error.message);
      } finally {
        dialog.setLoading(false);
      }
    });
  }

  async function handleLogout() {
    const confirmed = await Components.Dialog.confirm('Bạn có chắc muốn đăng xuất?', 'Đăng xuất');
    if (!confirmed) return;

    try {
      const refreshToken = auth?.tokens?.refreshToken;
      await Api.logout(refreshToken);
      Components.Toast.success('Bạn đã đăng xuất');
      auth = null;
      const pageContainer = document.getElementById('page-container');
      await render(pageContainer);
    } catch (error) {
      Components.Toast.error(error.message);
    }
  }

  function getTransportLabel(mode) { return { MOTORBIKE: 'Xe máy', CAR: 'Ô tô / Taxi', WALK_TAXI: 'Đi bộ / Taxi' }[mode] || 'Phương tiện'; }
  function getStatusLabel(status) { return { DRAFT: 'Bản nháp', OPTIMIZED: 'Đã tối ưu', FINALIZED: 'Đã chốt' }[status] || status; }
  function formatMinutes(v) { if (!v) return '0 phút'; const n = Number(v); if (n < 60) return `${n} phút`; const h = Math.floor(n / 60), m = n % 60; return m ? `${h}h ${m}p` : `${h} giờ`; }
  function formatDate(v) { return v ? new Intl.DateTimeFormat('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' }).format(new Date(v)) : 'Chưa đặt ngày'; }
  function escapeHtml(s) { return String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }