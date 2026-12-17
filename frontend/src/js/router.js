/**
 * AI Trip Planner - Router
 * Simple SPA router with page transitions
 */

const routes = new Map();
let currentRoute = null;
let beforeEachGuards = [];
let afterEachHooks = [];

// ---- Route Registration ----
export function addRoute(path, handler) {
  routes.set(path, handler);
}

export function addRoutes(routeMap) {
  Object.entries(routeMap).forEach(([path, handler]) => addRoute(path, handler));
}

  // ---- Navigation Guards ----
  function beforeEach(guard) {
    beforeEachGuards.push(guard);
  }

  function afterEach(hook) {
    afterEachHooks.push(hook);
  }

  // ---- Path Matching ----
  function matchRoute(path) {
    // Exact match first
    if (routes.has(path)) return { handler: routes.get(path), params: {} };

    // Pattern matching for dynamic routes
    for (const [routePath, handler] of routes) {
      const regex = routePathToRegex(routePath);
      const match = path.match(regex);
      if (match) {
        const params = {};
        const paramNames = (routePath.match(/:(\w+)/g) || []).map(p => p.slice(1));
        paramNames.forEach((name, index) => {
          params[name] = match[index + 1];
        });
        return { handler, params };
      }
    }

    return null;
  }

  function routePathToRegex(path) {
    const escaped = path
      .replace(/[.+?^${}()|[\]\\]/g, '\\$&')
      .replace(/:(\w+)/g, '([^/]+)');
    return new RegExp(`^${escaped}$`);
  }

  // ---- Navigation ----
  async function navigate(path, replace = false) {
    const matched = matchRoute(path);

    if (!matched) {
      console.warn(`No route found for: ${path}`);
      return false;
    }

    // Run beforeEach guards
    for (const guard of beforeEachGuards) {
      const result = await guard({ path, params: matched.params, route: matched.handler });
      if (result === false) return false;
      if (typeof result === 'string') {
        return navigate(result, replace);
      }
    }

    // Update URL
    if (replace) {
      history.replaceState({ path }, '', path);
    } else {
      history.pushState({ path }, '', path);
    }

    // Get page container
    const container = document.getElementById('page-container');
    if (!container) return false;

    // Render new page with transition
    const oldContent = container.firstElementChild;
    try {
      await matched.handler({ container, params: matched.params, path });
    } catch (error) {
      console.error('Route handler error:', error);
      showError(container, error);
      return false;
    }

    const newContent = container.firstElementChild;

    // Page transition animation
    if (window.Motion && !window.Motion.reduced()) {
      await window.Motion.swapPages(oldContent, newContent);
    } else {
      if (oldContent) oldContent.remove();
    }

    currentRoute = { path, params: matched.params };

    // Run afterEach hooks
    for (const hook of afterEachHooks) {
      try {
        await hook({ path, params: matched.params });
      } catch (e) {
        console.error('afterEach hook error:', e);
      }
    }

    // Scroll to top
    window.scrollTo({ top: 0, behavior: 'smooth' });

    return true;
  }

  function showError(container, error) {
    container.innerHTML = `
      <div class="empty-state" style="padding: var(--space-12);">
        <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
          <circle cx="12" cy="12" r="10"/>
          <path d="M12 8v4M12 16h.01"/>
        </svg>
        <h3 class="empty-state-title">Đã xảy ra lỗi</h3>
        <p class="empty-state-text">${error.message || 'Không thể tải trang này'}</p>
        <button class="btn btn-primary mt-4" onclick="window.location.reload()">Tải lại trang</button>
      </div>
    `;
  }

  // ---- Browser Navigation ----
  function handlePopState(event) {
    if (event.state?.path) {
      navigate(event.state.path, true);
    }
  }

  // ---- Link Interception ----
  function interceptLinks() {
    document.addEventListener('click', (e) => {
      const link = e.target.closest('a[data-link]');
      if (!link) return;

      const href = link.getAttribute('href');
      if (!href || href.startsWith('http') || href.startsWith('#')) return;

      e.preventDefault();
      navigate(href);
    });
  }

  // ---- Initialize ----
  function init() {
    window.addEventListener('popstate', handlePopState);
    interceptLinks();

    // Handle initial load
    const initialPath = window.location.pathname || '/';
    navigate(initialPath, true);
  }

  // ---- Public API ----
export const Router = {
  addRoute,
  addRoutes,
  beforeEach,
  afterEach,
  navigate,
  getCurrentRoute: () => currentRoute,
  init
};