/**
 * AI Trip Planner - UI Components Library
 * Reusable components: Dialog, Toast, Dropdown, Select, Tabs, etc.
 */

// ---- Dialog Component ----
class Dialog {
    constructor(options = {}) {
      this.options = {
        title: '',
        content: '',
        size: 'default', // compact, default, wide, media
        closable: true,
        onClose: null,
        onConfirm: null,
        confirmText: 'Xác nhận',
        cancelText: 'Hủy',
        showCancel: true,
        ...options
      };
      this.element = null;
      this.resolvePromise = null;
    }

    static create(options) {
      return new Dialog(options);
    }

    static alert(message, title = 'Thông báo') {
      return new Promise(resolve => {
        const dialog = new Dialog({
          title,
          content: `<p>${message}</p>`,
          showCancel: false,
          confirmText: 'Đóng',
          onConfirm: resolve
        });
        dialog.open();
      });
    }

    static confirm(message, title = 'Xác nhận') {
      return new Promise(resolve => {
        const dialog = new Dialog({
          title,
          content: `<p>${message}</p>`,
          confirmText: 'Đồng ý',
          cancelText: 'Hủy',
          onConfirm: () => resolve(true),
          onClose: () => resolve(false)
        });
        dialog.open();
      });
    }

    open() {
      return new Promise(resolve => {
        this.resolvePromise = resolve;
        this.render();
        document.body.appendChild(this.element);
        document.body.style.overflow = 'hidden';

        // Animate in
        requestAnimationFrame(() => {
          this.element.classList.add('open');
          if (window.Motion) {
            window.Motion.dialogIn(this.element.querySelector('.dialog'));
            window.Motion.backdropIn(this.element.querySelector('.dialog-overlay'));
          }
        });

        // Focus trap
        this.setupFocusTrap();
      });
    }

    close(result) {
      if (!this.element) return;

      this.element.classList.remove('open');

      const cleanup = () => {
        this.element.remove();
        document.body.style.overflow = '';
        if (this.options.onClose) this.options.onClose(result);
        if (this.resolvePromise) this.resolvePromise(result);
      };

      if (window.Motion && !window.Motion.reduced()) {
        window.Motion.animate(this.element.querySelector('.dialog'), [
          { opacity: 1, transform: 'translateY(0)' },
          { opacity: 0, transform: 'translateY(10px)' }
        ], { duration: 160, easing: 'cubic-bezier(0.4, 0, 1, 1)' }).then(cleanup);

        window.Motion.animate(this.element.querySelector('.dialog-overlay'), [
          { opacity: 1 },
          { opacity: 0 }
        ], { duration: 120 });
      } else {
        cleanup();
      }
    }

    render() {
      const sizeClass = {
        compact: 'dialog-compact',
        default: '',
        wide: 'dialog-wide',
        media: 'dialog-media'
      }[this.options.size] || '';

      this.element = document.createElement('div');
      this.element.className = 'dialog-overlay';
      this.element.innerHTML = `
        <div class="dialog ${sizeClass} fx-dialog-in" role="dialog" aria-modal="true" aria-labelledby="dialog-title">
          <div class="dialog-header">
            <h3 id="dialog-title" class="dialog-title">${this.options.title}</h3>
            ${this.options.closable ? `
              <button class="dialog-close" aria-label="Đóng" data-action="close">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M18 6L6 18M6 6l12 12"/>
                </svg>
              </button>
            ` : ''}
          </div>
          <div class="dialog-body">${this.options.content}</div>
          <div class="dialog-footer">
            ${this.options.showCancel ? `
              <button class="btn btn-outline" data-action="cancel">${this.options.cancelText}</button>
            ` : ''}
            <button class="btn btn-primary" data-action="confirm">${this.options.confirmText}</button>
          </div>
        </div>
      `;

      // Event listeners
      this.element.querySelector('[data-action="close"]')?.addEventListener('click', () => this.close(false));
      this.element.querySelector('[data-action="cancel"]')?.addEventListener('click', () => this.close(false));
      this.element.querySelector('[data-action="confirm"]')?.addEventListener('click', () => this.close(true));

      // Close on backdrop click
      this.element.addEventListener('click', (e) => {
        if (e.target === this.element) this.close(false);
      });

      // Close on Escape
      this.escapeHandler = (e) => { if (e.key === 'Escape') this.close(false); };
      document.addEventListener('keydown', this.escapeHandler);
    }

    setupFocusTrap() {
      const focusable = this.element.querySelectorAll(
        'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
      );
      const first = focusable[0];
      const last = focusable[focusable.length - 1];

      this.focusHandler = (e) => {
        if (e.key !== 'Tab') return;
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      };
      this.element.addEventListener('keydown', this.focusHandler);
      first?.focus();
    }

    updateContent(content) {
      const body = this.element?.querySelector('.dialog-body');
      if (body) body.innerHTML = content;
    }

    setLoading(loading) {
      const confirmBtn = this.element?.querySelector('[data-action="confirm"]');
      if (confirmBtn) {
        confirmBtn.disabled = loading;
        confirmBtn.innerHTML = loading
          ? '<span class="spinner-sm"></span> Đang xử lý...'
          : this.options.confirmText;
      }
    }
  }

  // ---- Toast Component ----
  class Toast {
    static container = null;

    static init() {
      if (this.container) return;
      this.container = document.createElement('div');
      this.container.className = 'toast-container';
      this.container.id = 'toast-container';
      document.body.appendChild(this.container);
    }

    static show(message, type = 'success', duration = 3500) {
      this.init();

      const toast = document.createElement('div');
      toast.className = `toast ${type} fx-toast-in`;

      const icons = {
        success: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>',
        error: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M15 9l-6 6M9 9l6 6"/></svg>',
        warning: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><path d="M12 9v4M12 17h.01"/></svg>',
        info: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 16v-4M12 8h.01"/></svg>'
      };

      toast.innerHTML = `
        <span class="toast-icon">${icons[type] || icons.success}</span>
        <span class="toast-message">${message}</span>
        <button class="toast-close" aria-label="Đóng">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M18 6L6 18M6 6l12 12"/>
          </svg>
        </button>
      `;

      toast.querySelector('.toast-close').addEventListener('click', () => this.remove(toast));
      this.container.appendChild(toast);

      // Auto remove
      setTimeout(() => this.remove(toast), duration);

      return toast;
    }

    static remove(toast) {
      if (!toast.parentNode) return;
      toast.style.animation = 'fxToastIn 160ms cubic-bezier(0.4, 0, 1, 1) reverse';
      setTimeout(() => toast.remove(), 160);
    }

    static success(message, duration) { return this.show(message, 'success', duration); }
    static error(message, duration) { return this.show(message, 'error', duration); }
    static warning(message, duration) { return this.show(message, 'warning', duration); }
    static info(message, duration) { return this.show(message, 'info', duration); }
  }

  // ---- Dropdown Component ----
  class Dropdown {
    constructor(trigger, options = {}) {
      this.trigger = trigger;
      this.options = {
        items: [],
        align: 'right', // left, right
        onSelect: null,
        ...options
      };
      this.menu = null;
      this.open = false;
      this.init();
    }

    static create(trigger, options) {
      return new Dropdown(trigger, options);
    }

    init() {
      this.trigger.setAttribute('aria-haspopup', 'true');
      this.trigger.setAttribute('aria-expanded', 'false');
      this.trigger.addEventListener('click', (e) => {
        e.stopPropagation();
        this.toggle();
      });
    }

    setItems(items) {
      this.options.items = items;
      if (this.menu) this.renderMenu();
    }

    toggle() {
      this.open ? this.close() : this.openMenu();
    }

    openMenu() {
      if (this.open) return;
      this.renderMenu();
      document.body.appendChild(this.menu);
      this.positionMenu();
      this.menu.classList.add('open');
      this.trigger.setAttribute('aria-expanded', 'true');
      this.open = true;

      if (window.Motion) window.Motion.popoverIn(this.menu);

      // Close on outside click
      this.outsideHandler = (e) => {
        if (!this.menu.contains(e.target) && e.target !== this.trigger) this.close();
      };
      document.addEventListener('click', this.outsideHandler);

      // Close on Escape
      this.escapeHandler = (e) => { if (e.key === 'Escape') this.close(); };
      document.addEventListener('keydown', this.escapeHandler);
    }

    close() {
      if (!this.open) return;
      this.menu.classList.remove('open');
      this.trigger.setAttribute('aria-expanded', 'false');
      this.open = false;

      if (window.Motion && !window.Motion.reduced()) {
        window.Motion.animate(this.menu, [
          { opacity: 1, transform: 'translateY(0) scale(1)' },
          { opacity: 0, transform: 'translateY(-6px) scale(0.96)' }
        ], { duration: 120 }).then(() => this.menu.remove());
      } else {
        this.menu.remove();
      }

      document.removeEventListener('click', this.outsideHandler);
      document.removeEventListener('keydown', this.escapeHandler);
    }

    renderMenu() {
      this.menu = document.createElement('div');
      this.menu.className = 'dropdown-menu';
      this.menu.setAttribute('role', 'menu');

      this.options.items.forEach((item, index) => {
        const el = document.createElement('button');
        el.className = `dropdown-item ${item.danger ? 'danger' : ''} ${item.disabled ? 'disabled' : ''}`;
        el.setAttribute('role', 'menuitem');
        el.setAttribute('tabindex', '-1');
        if (item.disabled) el.disabled = true;
        el.innerHTML = `
          ${item.icon ? `<span class="item-icon">${item.icon}</span>` : ''}
          <span>${item.label}</span>
          ${item.shortcut ? `<span class="item-shortcut" style="margin-left:auto;color:var(--ink-subtle);font-size:var(--text-xs)">${item.shortcut}</span>` : ''}
        `;
        if (!item.disabled) {
          el.addEventListener('click', () => {
            this.options.onSelect?.(item, index);
            this.close();
          });
        }
        this.menu.appendChild(el);
      });

      if (this.options.items.some(i => i.divider)) {
        // Re-render with dividers
        this.menu.innerHTML = '';
        this.options.items.forEach((item, index) => {
          if (item.divider) {
            const div = document.createElement('div');
            div.className = 'dropdown-divider';
            this.menu.appendChild(div);
          } else {
            const el = document.createElement('button');
            el.className = `dropdown-item ${item.danger ? 'danger' : ''} ${item.disabled ? 'disabled' : ''}`;
            el.setAttribute('role', 'menuitem');
            el.setAttribute('tabindex', '-1');
            if (item.disabled) el.disabled = true;
            el.innerHTML = `
              ${item.icon ? `<span class="item-icon">${item.icon}</span>` : ''}
              <span>${item.label}</span>
            `;
            if (!item.disabled) {
              el.addEventListener('click', () => {
                this.options.onSelect?.(item, index);
                this.close();
              });
            }
            this.menu.appendChild(el);
          }
        });
      }
    }

    positionMenu() {
      const rect = this.trigger.getBoundingClientRect();
      const menuRect = this.menu.getBoundingClientRect();
      const viewportWidth = window.innerWidth;
      const viewportHeight = window.innerHeight;

      let left, top;

      if (this.options.align === 'right') {
        left = rect.right - menuRect.width;
        if (left < 8) left = 8;
        if (left + menuRect.width > viewportWidth - 8) left = viewportWidth - menuRect.width - 8;
      } else {
        left = rect.left;
        if (left + menuRect.width > viewportWidth - 8) left = viewportWidth - menuRect.width - 8;
      }

      top = rect.bottom + 6;
      if (top + menuRect.height > viewportHeight - 8) {
        top = rect.top - menuRect.height - 6;
      }

      this.menu.style.left = `${left}px`;
      this.menu.style.top = `${top}px`;
    }

    destroy() {
      this.close();
      this.trigger.removeEventListener('click', this.toggle);
    }
  }

  // ---- Tabs Component ----
  class Tabs {
    constructor(container, options = {}) {
      this.container = container;
      this.options = {
        tabs: [],
        activeIndex: 0,
        onChange: null,
        ...options
      };
      this.init();
    }

    static create(container, options) {
      return new Tabs(container, options);
    }

    init() {
      this.render();
      this.setActive(this.options.activeIndex);
    }

    setTabs(tabs) {
      this.options.tabs = tabs;
      this.render();
      this.setActive(0);
    }

    setActive(index) {
      const tabs = this.container.querySelectorAll('.tab-btn');
      const panels = this.container.querySelectorAll('.tab-panel');

      tabs.forEach((tab, i) => {
        tab.classList.toggle('active', i === index);
        tab.setAttribute('aria-selected', i === index);
      });

      panels.forEach((panel, i) => {
        panel.hidden = i !== index;
        if (i === index && window.Motion) {
          window.Motion.animate(panel, [
            { opacity: 0, transform: 'translateY(8px)' },
            { opacity: 1, transform: 'translateY(0)' }
          ], { duration: 160, easing: 'cubic-bezier(0.2, 0.8, 0.2, 1)' });
        }
      });

      this.options.activeIndex = index;
    }

    render() {
      const { tabs } = this.options;
      this.container.innerHTML = `
        <div class="tabs" role="tablist">
          ${tabs.map((tab, i) => `
            <button class="tab-btn" role="tab" data-tab-index="${i}" aria-selected="${i === this.options.activeIndex}" aria-controls="tabpanel-${i}">
              ${tab.icon ? `<span class="tab-icon">${tab.icon}</span>` : ''}
              <span class="tab-label">${tab.label}</span>
              ${tab.badge ? `<span class="badge badge-${tab.badge.type || 'neutral'}">${tab.badge.text}</span>` : ''}
            </button>
          `).join('')}
        </div>
        ${tabs.map((tab, i) => `
          <div class="tab-panel" id="tabpanel-${i}" role="tabpanel" ${i !== this.options.activeIndex ? 'hidden' : ''}>
            ${typeof tab.content === 'function' ? tab.content() : tab.content}
          </div>
        `).join('')}
      `;

      this.container.querySelectorAll('.tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
          const index = parseInt(btn.dataset.tabIndex, 10);
          this.setActive(index);
          this.options.onChange?.(index, tabs[index]);
        });
      });
    }
  }

  // ---- Confirm Action Helper ----
  async function confirmAction(message, options = {}) {
    return Dialog.confirm(message, options.title || 'Xác nhận');
  }

  // ---- Loading State Helper ----
  function setButtonLoading(button, loading, originalText = '') {
    if (loading) {
      button.dataset.originalText = button.innerHTML;
      button.disabled = true;
      button.innerHTML = '<span class="spinner-sm"></span> Đang xử lý...';
    } else {
      button.disabled = false;
      button.innerHTML = button.dataset.originalText || originalText;
    }
  }

  // ---- Export ----
export const Components = {
  Dialog,
  Toast,
  Dropdown,
  Tabs,
  confirmAction,
  setButtonLoading
};