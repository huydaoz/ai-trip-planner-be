/**
 * AI Trip Planner - Main Entry Point
 * Initializes app, sets up routing, and handles global state
 */

import '../css/theme.css';
import '../css/motion.css';
import '../css/components.css';
import '../css/layout.css';
import '../css/pages.css';

import { Router } from './router.js';
import { Api } from './api.js';
import { Theme } from './theme.js';
import { Motion } from './motion.js';
import { Components } from './components.js';
import { Maps } from './maps.js';
import { render as renderDashboard } from './pages/dashboard.js';
import { render as renderPlaces } from './pages/places.js';
import { render as renderBucket } from './pages/bucket.js';
import { render as renderItinerary } from './pages/itinerary.js';
import { render as renderAccount } from './pages/account.js';
import { render as renderAdmin, adminGuard } from './pages/admin.js';

// ---- Global State ----
const appState = {
  currentPage: null,
  isInitialized: false
};

// ---- Route Definitions ----
const routes = {
  '/': renderDashboard,
  '/dashboard': renderDashboard,
  '/places': renderPlaces,
  '/bucket': renderBucket,
  '/trips/:id': renderItinerary,
  '/account': renderAccount,
  '/admin': renderAdmin,
  '/admin/*': renderAdmin
};

// ---- Initialize Routing ----
Object.entries(routes).forEach(([path, renderFn]) => {
  Router.addRoute(path, ({ container, params }) => renderFn(container, { params }));
});

// Navigation guards
Router.beforeEach(async ({ path }) => {
  // Admin routes - require ADMIN role
  if (path.startsWith('/admin')) {
    return adminGuard();
  }

  // Check auth for protected routes
  const protectedRoutes = ['/bucket', '/trips', '/account'];
  const isProtected = protectedRoutes.some(r => path.startsWith(r));

  if (isProtected && !Api.isAuthenticated() && !Api.isGuest() && path !== '/account') {
    // Allow guest access to bucket and trips via session key
    return true;
  }
  return true;
});

Router.afterEach(({ path }) => {
  appState.currentPage = path;
  updateActiveNav(path);
  window.scrollTo({ top: 0, behavior: 'smooth' });
});

// ---- Navigation Helpers ----
function updateActiveNav(path) {
  document.querySelectorAll('.nav-link').forEach(link => {
    const href = link.getAttribute('href');
    const isActive = href === path || (path.startsWith('/trips') && href === '/trips');
    link.classList.toggle('active', isActive);
    link.setAttribute('aria-current', isActive ? 'page' : 'false');
  });
}

// ---- Initialize App ----
async function initApp() {
  if (appState.isInitialized) return;
  appState.isInitialized = true;

  // Handle shared trip links
  const shareToken = new URLSearchParams(window.location.search).get('share');
  if (shareToken) {
    try {
      const shared = await Api.getSharedTrip(shareToken);
      // Store shared trip data and render
      window.__SHARED_TRIP__ = shared;
      Router.navigate(`/trips/shared/${shareToken}`, true);
      return;
    } catch (error) {
      console.error('Failed to load shared trip:', error);
    }
  }

  // Initialize auth state
  if (Api.isAuthenticated()) {
    try {
      const user = await Api.getCurrentUser();
      Api.saveAuth({ ...Api.getAuthState(), user });
    } catch (error) {
      if (error.status === 401) Api.saveAuth(null);
    }
  }

  // Load bucket for guest session
  try {
    await Api.getBucket();
  } catch (error) {
    console.warn('Bucket load failed:', error.message);
  }

  // Initialize router (handles initial route)
  Router.init();

  // Setup global event listeners
  setupGlobalListeners();

  // Announce ready
  window.dispatchEvent(new CustomEvent('app:ready'));
}

function setupGlobalListeners() {
  // Mobile menu toggle
  const mobileMenuBtn = document.querySelector('.mobile-menu-btn');
  const siteNav = document.querySelector('.site-nav');
  const navOverlay = document.querySelector('.nav-overlay');

  mobileMenuBtn?.addEventListener('click', () => {
    const open = siteNav.classList.toggle('open');
    mobileMenuBtn.setAttribute('aria-expanded', open);
    navOverlay?.classList.toggle('visible', open);
  });

  navOverlay?.addEventListener('click', () => {
    siteNav?.classList.remove('open');
    mobileMenuBtn?.setAttribute('aria-expanded', 'false');
    navOverlay.classList.remove('visible');
  });

  // Close mobile nav on link click
  document.addEventListener('click', (e) => {
    const link = e.target.closest('.nav-link');
    if (link && window.innerWidth < 768) {
      siteNav?.classList.remove('open');
      mobileMenuBtn?.setAttribute('aria-expanded', 'false');
      navOverlay?.classList.remove('visible');
    }
  });

  // Keyboard navigation for mobile menu
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      siteNav?.classList.remove('open');
      mobileMenuBtn?.setAttribute('aria-expanded', 'false');
      navOverlay?.classList.remove('visible');
      // Close any open dialogs
      document.querySelectorAll('dialog[open]').forEach(d => d.close());
    }
  });

  // Auth state changes
  window.addEventListener('auth:logout', () => {
    Router.navigate('/');
  });

  // Theme changes - update map if visible
  window.addEventListener('theme:change', () => {
    const mapContainer = document.getElementById('route-map');
    if (mapContainer && Maps.getMap()) {
      // Map styles are updated automatically via theme:change listener in maps.js
    }
  });

  // Handle page visibility for animations
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
      Motion.finish();
    }
  });
}

// ---- Utility Functions ----
function formatDate(isoString) {
  if (!isoString) return 'Chưa đặt ngày';
  return new Date(isoString).toLocaleDateString('vi-VN', {
    weekday: 'short', day: '2-digit', month: '2-digit'
  });
}

function formatMinutes(minutes) {
  if (!minutes) return '0 phút';
  const m = Number(minutes);
  if (m < 60) return `${m} phút`;
  const h = Math.floor(m / 60), rem = m % 60;
  return rem ? `${h}h ${rem}p` : `${h} giờ`;
}

function escapeHtml(str) {
  return String(str ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));
}

// ---- Export for debugging ----
window.App = {
  state: appState,
  Api,
  Theme,
  Motion,
  Components,
  Maps,
  Router
};

// ---- Auto Initialize ----
if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', initApp);
} else {
  initApp();
}

// ---- Service Worker Registration (for PWA) ----
if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {
      // SW registration failed - not critical
    });
  });
}