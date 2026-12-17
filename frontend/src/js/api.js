/**
 * AI Trip Planner - API Client
 * Handles all backend communication with auth, refresh, and error handling
 */

const API_BASE = (import.meta.env?.VITE_API_BASE_URL || '').replace(/\/+$/, '');
const API_ROOT = `${API_BASE}/api/v1`;

const STORAGE_KEYS = {
  AUTH: 'aitripplanner.auth',
  SESSION: 'aitripplanner.sessionKey',
  TRIP: 'aitripplanner.currentTripId'
};

let authState = null;
let sessionKey = null;
let currentTripId = null;

  // ---- Load Stored State ----
  function loadStoredState() {
    try {
      const stored = localStorage.getItem(STORAGE_KEYS.AUTH);
      if (stored) {
        const parsed = JSON.parse(stored);
        if (parsed?.tokens?.accessToken) authState = parsed;
      }
    } catch (e) {
      authState = null;
    }

    sessionKey = localStorage.getItem(STORAGE_KEYS.SESSION);
    currentTripId = localStorage.getItem(STORAGE_KEYS.TRIP);
  }

  function saveAuth(auth) {
    authState = auth;
    if (auth) {
      localStorage.setItem(STORAGE_KEYS.AUTH, JSON.stringify(auth));
    } else {
      localStorage.removeItem(STORAGE_KEYS.AUTH);
    }
  }

  function saveSessionKey(key) {
    sessionKey = key;
    if (key) {
      localStorage.setItem(STORAGE_KEYS.SESSION, key);
    } else {
      localStorage.removeItem(STORAGE_KEYS.SESSION);
    }
  }

  function saveTripId(id) {
    currentTripId = id;
    if (id) {
      localStorage.setItem(STORAGE_KEYS.TRIP, id);
    } else {
      localStorage.removeItem(STORAGE_KEYS.TRIP);
    }
  }

  // ---- Request Helper ----
  async function request(path, options = {}, canRefresh = true, includeCredentials = true) {
    const headers = new Headers(options.headers || {});
    if (options.body && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    if (includeCredentials && authState?.tokens?.accessToken) {
      headers.set('Authorization', `Bearer ${authState.tokens.accessToken}`);
    }
    if (includeCredentials && sessionKey) {
      headers.set('X-Session-Key', sessionKey);
    }

    let response = await fetch(`${API_ROOT}${path}`, { ...options, headers });

    // Handle 401 with token refresh
    if (response.status === 401 && includeCredentials && canRefresh && authState?.tokens?.refreshToken) {
      try {
        const refreshResponse = await fetch(`${API_ROOT}/auth/refresh`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: authState.tokens.refreshToken })
        });

        const refreshEnvelope = await refreshResponse.json().catch(() => null);
        if (refreshResponse.ok && refreshEnvelope?.success && refreshEnvelope.data) {
          saveAuth(refreshEnvelope.data);
          // Retry original request
          return request(path, options, false, includeCredentials);
        }
      } catch (e) {
        // Refresh failed, will fall through to auth clearing
      }

      // Refresh failed - clear auth
      saveAuth(null);
      window.dispatchEvent(new CustomEvent('auth:logout'));
    }

    const envelope = await response.json().catch(() => null);

    if (!response.ok || envelope?.success === false) {
      const error = new Error(envelope?.message || `Request failed (${response.status})`);
      error.status = response.status;
      error.data = envelope?.data;
      throw error;
    }

    if (!envelope || !Object.prototype.hasOwnProperty.call(envelope, 'data')) {
      throw new Error('Invalid response format from server');
    }

    return envelope.data;
  }

  // ---- Auth API ----
  async function register(data) {
    return request('/auth/register', { method: 'POST', body: JSON.stringify(data) }, false);
  }

  async function login(data) {
    return request('/auth/login', { method: 'POST', body: JSON.stringify(data) }, false);
  }

  async function refreshToken(refreshToken) {
    return request('/auth/refresh', { method: 'POST', body: JSON.stringify({ refreshToken }) }, false);
  }

  async function logout(refreshToken) {
    try {
      await request('/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }) }, false);
    } finally {
      saveAuth(null);
      saveSessionKey(null);
      saveTripId(null);
    }
  }

  async function getCurrentUser() {
    return request('/auth/me');
  }

  // ---- Places API ----
  async function searchPlaces(params = {}) {
    const searchParams = new URLSearchParams();
    searchParams.set('page', params.page || '0');
    searchParams.set('size', params.size || '100');
    if (params.category) searchParams.set('category', params.category);
    if (params.city) searchParams.set('city', params.city);
    if (params.district) searchParams.set('district', params.district);
    if (params.q) searchParams.set('q', params.q);

    return request(`/places?${searchParams.toString()}`);
  }

  async function getPlace(id) {
    return request(`/places/${encodeURIComponent(id)}`);
  }

  async function createPlace(data) {
    return request('/places', { method: 'POST', body: JSON.stringify(data) });
  }

  async function updatePlace(id, data) {
    return request(`/places/${encodeURIComponent(id)}`, { method: 'PUT', body: JSON.stringify(data) });
  }

  async function deletePlace(id) {
    return request(`/places/${encodeURIComponent(id)}`, { method: 'DELETE' });
  }

  // ---- Trip Bucket API ----
  async function getBucket() {
    return request('/trip-bucket');
  }

  async function addToBucket(data) {
    return request('/trip-bucket/items', { method: 'POST', body: JSON.stringify(data) });
  }

  async function updateBucketItem(placeId, data) {
    return request(`/trip-bucket/items/${encodeURIComponent(placeId)}`, { method: 'PUT', body: JSON.stringify(data) });
  }

  async function removeBucketItem(placeId) {
    return request(`/trip-bucket/items/${encodeURIComponent(placeId)}`, { method: 'DELETE' });
  }

  async function syncGuestBucket() {
    return request('/trip-bucket/sync', { method: 'POST' });
  }

  // ---- Trips API ----
  async function listTrips() {
    return request('/trips');
  }

  async function createTrip(data) {
    return request('/trips', { method: 'POST', body: JSON.stringify(data) });
  }

  async function getTrip(id) {
    return request(`/trips/${encodeURIComponent(id)}`);
  }

  async function updateTripConstraints(id, data) {
    return request(`/trips/${encodeURIComponent(id)}/constraints`, { method: 'PUT', body: JSON.stringify(data) });
  }

  async function calculateTrip(id) {
    return request(`/trips/${encodeURIComponent(id)}/calculate`, { method: 'POST' });
  }

  async function getItinerary(id) {
    return request(`/trips/${encodeURIComponent(id)}/itinerary`);
  }

  async function updateTripStops(id, stops) {
    return request(`/trips/${encodeURIComponent(id)}/stops`, { method: 'PUT', body: JSON.stringify({ stops }) });
  }

  async function finalizeTrip(id) {
    return request(`/trips/${encodeURIComponent(id)}/finalize`, { method: 'POST' });
  }

  async function optimizeTrip(id) {
    return request(`/trips/${encodeURIComponent(id)}/optimize`, { method: 'POST' });
  }

  async function generateSuggestions(id) {
    return request(`/trips/${encodeURIComponent(id)}/suggestions`, { method: 'POST' });
  }

  async function listSuggestions(id) {
    return request(`/trips/${encodeURIComponent(id)}/suggestions`);
  }

  async function decideSuggestion(tripId, suggestionId, decision) {
    return request(`/trips/${encodeURIComponent(tripId)}/suggestions/${encodeURIComponent(suggestionId)}/decision`, {
      method: 'POST',
      body: JSON.stringify({ decision })
    });
  }

  async function shareTrip(id) {
    return request(`/trips/${encodeURIComponent(id)}/share`, { method: 'POST' });
  }

  async function revokeShare(id) {
    return request(`/trips/${encodeURIComponent(id)}/share`, { method: 'DELETE' });
  }

  async function getSharedTrip(token) {
    return request(`/shared-trips/${encodeURIComponent(token)}`, {}, false, false);
  }

  // ---- Utility Functions ----
  function getAuthState() { return authState; }
  function getSessionKey() { return sessionKey; }
  function getCurrentTripId() { return currentTripId; }
  function isAuthenticated() { return !!authState?.tokens?.accessToken; }
  function isGuest() { return !isAuthenticated() && !!sessionKey; }

  function clearAll() {
    saveAuth(null);
    saveSessionKey(null);
    saveTripId(null);
  }

  // ---- Init ----
  loadStoredState();

  // ---- Export ----
export const Api = {
  // Auth
  register,
  login,
  refreshToken,
  logout,
  getCurrentUser,

  // Places
  searchPlaces,
  getPlace,
  createPlace,
  updatePlace,
  deletePlace,

  // Bucket
  getBucket,
  addToBucket,
  updateBucketItem,
  removeBucketItem,
  syncGuestBucket,

  // Trips
  listTrips,
  createTrip,
  getTrip,
  updateTripConstraints,
  calculateTrip,
  getItinerary,
  updateTripStops,
  finalizeTrip,
  optimizeTrip,
  generateSuggestions,
  listSuggestions,
  decideSuggestion,
  shareTrip,
  revokeShare,
  getSharedTrip,

  // State
  getAuthState,
  getSessionKey,
  getCurrentTripId,
  isAuthenticated,
  isGuest,
  clearAll,

  // Helpers
  saveAuth,
  saveSessionKey,
  saveTripId
};