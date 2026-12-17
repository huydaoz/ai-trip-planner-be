/**
 * AI Trip Planner - Theme Manager
 * Handles light/dark mode, accent colors, and persistence
 */

const THEME_KEY = 'aitripplanner.theme';
const ACCENT_KEY = 'aitripplanner.accent';
const MOTION_KEY = 'aitripplanner.motion';

const ACCENTS = [
    { id: 'teal', name: 'Teal', color: '#2a7f7a' },
    { id: 'cyan', name: 'Cyan', color: '#0ea5a5' },
    { id: 'violet', name: 'Violet', color: '#7c3aed' },
    { id: 'amber', name: 'Amber', color: '#d97706' },
    { id: 'rose', name: 'Rose', color: '#e11d48' }
  ];

  let currentTheme = 'light';
  let currentAccent = 'teal';
  let currentMotion = 'normal';

  // ---- DOM Elements ----
  let themeToggleBtn = null;
  let themeDropdown = null;
  let accentButtons = [];

  // ---- Initialize ----
  function init() {
    loadPreferences();
    applyTheme();
    applyAccent();
    applyMotion();
    setupEventListeners();
    updateUI();
  }

  // ---- Load/Save Preferences ----
  function loadPreferences() {
    try {
      currentTheme = localStorage.getItem(THEME_KEY) || 'light';
      currentAccent = localStorage.getItem(ACCENT_KEY) || 'teal';
      currentMotion = localStorage.getItem(MOTION_KEY) || 'normal';
    } catch (e) {
      // Fallback to system preference
      currentTheme = window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }
  }

  function savePreferences() {
    try {
      localStorage.setItem(THEME_KEY, currentTheme);
      localStorage.setItem(ACCENT_KEY, currentAccent);
      localStorage.setItem(MOTION_KEY, currentMotion);
    } catch (e) {
      console.warn('Failed to save theme preferences');
    }
  }

  // ---- Apply Theme ----
  function applyTheme() {
    document.documentElement.dataset.theme = currentTheme;
    // Update meta theme-color for mobile browsers
    let metaThemeColor = document.querySelector('meta[name="theme-color"]');
    if (!metaThemeColor) {
      metaThemeColor = document.createElement('meta');
      metaThemeColor.name = 'theme-color';
      document.head.appendChild(metaThemeColor);
    }
    metaThemeColor.content = currentTheme === 'dark' ? '#0d1110' : '#e8ece9';
  }

  function applyAccent() {
    document.documentElement.dataset.accent = currentAccent;
  }

  function applyMotion() {
    document.documentElement.dataset.motion = currentMotion;
  }

  // ---- Theme Actions ----
  function toggleTheme() {
    currentTheme = currentTheme === 'light' ? 'dark' : 'light';
    applyTheme();
    savePreferences();
    updateUI();
    dispatchChangeEvent();
  }

  function setTheme(theme) {
    if (theme !== 'light' && theme !== 'dark') return;
    currentTheme = theme;
    applyTheme();
    savePreferences();
    updateUI();
    dispatchChangeEvent();
  }

  function setAccent(accentId) {
    const accent = ACCENTS.find(a => a.id === accentId);
    if (!accent) return;
    currentAccent = accentId;
    applyAccent();
    savePreferences();
    updateUI();
    dispatchChangeEvent();
  }

  function setMotion(motion) {
    if (motion !== 'normal' && motion !== 'reduced') return;
    currentMotion = motion;
    applyMotion();
    savePreferences();
    dispatchChangeEvent();
  }

  // ---- Event Dispatch ----
  function dispatchChangeEvent() {
    window.dispatchEvent(new CustomEvent('theme:change', {
      detail: { theme: currentTheme, accent: currentAccent, motion: currentMotion }
    }));
  }

  // ---- UI Updates ----
  function updateUI() {
    // Update theme toggle button
    if (themeToggleBtn) {
      const icon = themeToggleBtn.querySelector('[data-theme-icon]');
      if (icon) {
        icon.innerHTML = currentTheme === 'light'
          ? '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg>'
          : '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>';
      }
      themeToggleBtn.setAttribute('aria-label', currentTheme === 'light' ? 'Chuyển sang giao diện tối' : 'Chuyển sang giao diện sáng');
    }

    // Update accent buttons
    accentButtons.forEach(btn => {
      const accentId = btn.dataset.accent;
      btn.classList.toggle('active', accentId === currentAccent);
      btn.setAttribute('aria-pressed', accentId === currentAccent);
    });
  }

  // ---- Event Listeners ----
  function setupEventListeners() {
    // Theme toggle button
    themeToggleBtn = document.querySelector('[data-action="toggle-theme"]');
    if (themeToggleBtn) {
      themeToggleBtn.addEventListener('click', toggleTheme);
    }

    // Accent buttons
    accentButtons = Array.from(document.querySelectorAll('[data-action="set-accent"]'));
    accentButtons.forEach(btn => {
      btn.addEventListener('click', () => setAccent(btn.dataset.accent));
    });

    // Theme dropdown (if exists)
    themeDropdown = document.querySelector('[data-theme-dropdown]');
    if (themeDropdown) {
      const lightBtn = themeDropdown.querySelector('[data-theme="light"]');
      const darkBtn = themeDropdown.querySelector('[data-theme="dark"]');
      if (lightBtn) lightBtn.addEventListener('click', () => setTheme('light'));
      if (darkBtn) darkBtn.addEventListener('click', () => setTheme('dark'));
    }

    // Motion preference
    const motionToggle = document.querySelector('[data-action="toggle-motion"]');
    if (motionToggle) {
      motionToggle.addEventListener('change', (e) => setMotion(e.target.checked ? 'reduced' : 'normal'));
      motionToggle.checked = currentMotion === 'reduced';
    }

    // System theme change listener
    window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', (e) => {
      // Only auto-switch if user hasn't set a preference
      if (!localStorage.getItem(THEME_KEY)) {
        currentTheme = e.matches ? 'dark' : 'light';
        applyTheme();
        updateUI();
        dispatchChangeEvent();
      }
    });

    // Listen for motion preference changes
    window.matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', (e) => {
      if (!localStorage.getItem(MOTION_KEY)) {
        currentMotion = e.matches ? 'reduced' : 'normal';
        applyMotion();
        dispatchChangeEvent();
      }
    });
  }

  // ---- Public API ----
  window.Theme = {
    init,
    getTheme: () => currentTheme,
    getAccent: () => currentAccent,
    getMotion: () => currentMotion,
    setTheme,
    setAccent,
    setMotion,
    toggleTheme,
    accents: ACCENTS,
    onChange: (callback) => {
      window.addEventListener('theme:change', (e) => callback(e.detail));
    }
  };

  // Auto-init when DOM ready
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }

export const Theme = {
  init,
  getTheme: () => currentTheme,
  getAccent: () => currentAccent,
  getMotion: () => currentMotion,
  setTheme,
  setAccent,
  setMotion,
  toggleTheme,
  accents: ACCENTS,
  onChange: (callback) => {
    window.addEventListener('theme:change', (e) => callback(e.detail));
  }
};