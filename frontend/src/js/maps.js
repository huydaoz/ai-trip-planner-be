/**
 * AI Trip Planner - Google Maps Integration
 * Custom styled map matching SoftUI theme with animated route drawing
 */

let map = null;
let markers = [];
let routePolyline = null;
let bounds = null;
let mapLoaded = false;
let loadPromise = null;

const MAP_STYLES = [
    {
      featureType: 'all',
      elementType: 'geometry',
      stylers: [{ color: '#e8ece9' }]
    },
    {
      featureType: 'all',
      elementType: 'labels.text.fill',
      stylers: [{ color: '#5a6a64' }]
    },
    {
      featureType: 'all',
      elementType: 'labels.text.stroke',
      stylers: [{ color: '#f0f3f1' }, { weight: 2 }]
    },
    {
      featureType: 'road',
      elementType: 'geometry',
      stylers: [{ color: '#d8ddd9' }]
    },
    {
      featureType: 'road',
      elementType: 'geometry.stroke',
      stylers: [{ color: '#c8ccc9' }]
    },
    {
      featureType: 'road.highway',
      elementType: 'geometry',
      stylers: [{ color: '#c8ccc9' }]
    },
    {
      featureType: 'water',
      elementType: 'geometry',
      stylers: [{ color: '#a8d8d6' }]
    },
    {
      featureType: 'water',
      elementType: 'labels.text.fill',
      stylers: [{ color: '#2a7f7a' }]
    },
    {
      featureType: 'landscape',
      elementType: 'geometry',
      stylers: [{ color: '#e8ece9' }]
    },
    {
      featureType: 'poi',
      elementType: 'geometry',
      stylers: [{ color: '#d8e8e6' }]
    },
    {
      featureType: 'poi.park',
      elementType: 'geometry',
      stylers: [{ color: '#c8e8c8' }]
    },
    {
      featureType: 'transit',
      elementType: 'geometry',
      stylers: [{ color: '#d8d8d8' }]
    }
  ];

  const DARK_MAP_STYLES = [
    { featureType: 'all', elementType: 'geometry', stylers: [{ color: '#0d1110' }] },
    { featureType: 'all', elementType: 'labels.text.fill', stylers: [{ color: '#9ab0a8' }] },
    { featureType: 'all', elementType: 'labels.text.stroke', stylers: [{ color: '#0d1110' }, { weight: 2 }] },
    { featureType: 'road', elementType: 'geometry', stylers: [{ color: '#1a221f' }] },
    { featureType: 'road', elementType: 'geometry.stroke', stylers: [{ color: '#141a18' }] },
    { featureType: 'road.highway', elementType: 'geometry', stylers: [{ color: '#141a18' }] },
    { featureType: 'water', elementType: 'geometry', stylers: [{ color: '#1a3a38' }] },
    { featureType: 'water', elementType: 'labels.text.fill', stylers: [{ color: '#4adee0' }] },
    { featureType: 'landscape', elementType: 'geometry', stylers: [{ color: '#0d1110' }] },
    { featureType: 'poi', elementType: 'geometry', stylers: [{ color: '#141a18' }] },
    { featureType: 'poi.park', elementType: 'geometry', stylers: [{ color: '#1a2a1a' }] },
    { featureType: 'transit', elementType: 'geometry', stylers: [{ color: '#141a18' }] }
  ];

  // ---- Load Google Maps API ----
  function loadGoogleMaps(apiKey) {
    if (mapLoaded) return Promise.resolve();
    if (loadPromise) return loadPromise;

    loadPromise = new Promise((resolve, reject) => {
      if (typeof google !== 'undefined' && google.maps) {
        mapLoaded = true;
        resolve();
        return;
      }

      const script = document.createElement('script');
      script.src = `https://maps.googleapis.com/maps/api/js?key=${apiKey}&libraries=marker&loading=async&callback=initMapCallback`;
      script.async = true;
      script.defer = true;

      window.initMapCallback = () => {
        mapLoaded = true;
        delete window.initMapCallback;
        resolve();
      };

      script.onerror = () => {
        loadPromise = null;
        reject(new Error('Failed to load Google Maps API'));
      };

      document.head.appendChild(script);
    });

    return loadPromise;
  }

  // ---- Initialize Map ----
  function initMap(container, options = {}) {
    if (!mapLoaded || !window.google?.maps) {
      throw new Error('Google Maps not loaded. Call loadGoogleMaps() first.');
    }

    const center = options.center || { lat: 21.0285, lng: 105.8542 };
    const zoom = options.zoom || 13;

    const mapOptions = {
      center,
      zoom,
      styles: document.documentElement.dataset.theme === 'dark' ? DARK_MAP_STYLES : MAP_STYLES,
      disableDefaultUI: true,
      zoomControl: true,
      zoomControlOptions: { position: google.maps.ControlPosition.RIGHT_CENTER },
      mapTypeControl: false,
      streetViewControl: false,
      fullscreenControl: false,
      gestureHandling: 'cooperative',
      scrollwheel: options.scrollwheel !== false,
      draggable: true,
      clickableIcons: false,
      mapId: options.mapId
    };

    map = new google.maps.Map(container, mapOptions);
    bounds = new google.maps.LatLngBounds();

    // Listen for theme changes
    window.addEventListener('theme:change', (e) => {
      if (map) {
        map.setOptions({ styles: e.detail.theme === 'dark' ? DARK_MAP_STYLES : MAP_STYLES });
        updateMarkerStyles();
      }
    });

    return map;
  }

  // ---- Markers ----
  function addMarkers(stops, origin) {
    clearMarkers();

    const allPoints = [];
    if (origin) allPoints.push({ lat: origin.lat, lng: origin.lng, isOrigin: true });
    stops.forEach((stop, index) => {
      allPoints.push({ lat: stop.lat, lng: stop.lng, stop, index });
    });

    allPoints.forEach((point, index) => {
      const marker = createMarker(point, index);
      markers.push(marker);
      if (point.lat && point.lng) bounds.extend(new google.maps.LatLng(point.lat, point.lng));
    });

    // Fit bounds
    if (allPoints.length > 1) {
      map.fitBounds(bounds, { top: 80, right: 80, bottom: 80, left: 80 });
    } else if (allPoints.length === 1) {
      map.setCenter(new google.maps.LatLng(allPoints[0].lat, allPoints[0].lng));
      map.setZoom(15);
    }
  }

  function createMarker(point, index) {
    const isOrigin = point.isOrigin;
    const label = isOrigin ? '⌖' : String(index);
    const color = isOrigin ? '#e11d48' : '#2a7f7a';

    // Use AdvancedMarkerElement if available (new API)
    if (google.maps.marker?.AdvancedMarkerElement) {
      const pin = document.createElement('div');
      pin.className = `map-marker ${isOrigin ? 'origin' : ''}`;
      pin.style.cssText = `
        width: 36px; height: 36px;
        background: ${color};
        border-radius: 50% 50% 50% 0;
        transform: rotate(-45deg);
        display: flex; align-items: center; justify-content: center;
        box-shadow: 0 4px 12px rgba(0,0,0,0.3);
        transition: transform 0.2s cubic-bezier(0.2, 0.8, 0.2, 1);
        cursor: pointer;
      `;
      pin.innerHTML = `<span style="transform: rotate(45deg); color: white; font-size: 14px; font-weight: 600;">${label}</span>`;

      pin.addEventListener('mouseenter', () => pin.style.transform = 'rotate(-45deg) scale(1.15)');
      pin.addEventListener('mouseleave', () => pin.style.transform = 'rotate(-45deg) scale(1)');

      const marker = new google.maps.marker.AdvancedMarkerElement({
        map,
        position: { lat: point.lat, lng: point.lng },
        content: pin,
        title: isOrigin ? 'Điểm xuất phát' : `${index}. ${point.stop?.name || 'Điểm dừng'}`
      });

      // Add click listener for info window
      if (point.stop) {
        marker.addListener('click', () => showInfoWindow(point.stop, index));
      }

      return marker;
    }

    // Fallback to legacy Marker
    return new google.maps.Marker({
      map,
      position: { lat: point.lat, lng: point.lng },
      label: { text: label, color: 'white', fontSize: '12px', fontWeight: '600' },
      icon: {
        path: google.maps.SymbolPath.CIRCLE,
        scale: 14,
        fillColor: color,
        fillOpacity: 1,
        strokeColor: 'white',
        strokeWeight: 2
      },
      title: isOrigin ? 'Điểm xuất phát' : `${index}. ${point.stop?.name || 'Điểm dừng'}`
    });
  }

  function updateMarkerStyles() {
    // Markers will be recreated on next render
  }

  function clearMarkers() {
    markers.forEach(m => {
      if (typeof m.setMap === 'function') m.setMap(null);
      else if (m.map !== undefined) m.map = null;
    });
    markers = [];
    bounds = new google.maps.LatLngBounds();
  }

  // ---- Route Polyline ----
  function drawRoute(points, options = {}) {
    clearRoute();

    if (points.length < 2) return;

    const path = points.map(p => new google.maps.LatLng(p.lat, p.lng));

    routePolyline = new google.maps.Polyline({
      map,
      path,
      strokeColor: options.color || '#2a7f7a',
      strokeWeight: options.weight || 4,
      strokeOpacity: options.opacity || 0.85,
      geodesic: true,
      icons: [{
        icon: {
          path: 'M 0,-1 0,1',
          strokeOpacity: 1,
          strokeColor: '#2a7f7a',
          strokeWeight: 2
        },
        offset: '0',
        repeat: '20px'
      }]
    });

    // Animate route drawing
    if (options.animate !== false && window.Motion) {
      animateRouteDrawing(path);
    }
  }

  function animateRouteDrawing(path) {
    if (!routePolyline) return;

    let progress = 0;
    const totalLength = google.maps.geometry.spherical.computeLength(path);
    const duration = 1200;
    const startTime = performance.now();

    function animate() {
      const elapsed = performance.now() - startTime;
      progress = Math.min(elapsed / duration, 1);
      const eased = 1 - Math.pow(1 - progress, 3); // easeOutCubic

      const currentLength = totalLength * eased;
      const partialPath = getPartialPath(path, currentLength);

      routePolyline.setPath(partialPath);

      if (progress < 1) {
        requestAnimationFrame(animate);
      }
    }

    requestAnimationFrame(animate);
  }

  function getPartialPath(path, targetLength) {
    if (targetLength <= 0) return [path[0]];

    let accumulated = 0;
    const result = [path[0]];

    for (let i = 1; i < path.length; i++) {
      const segmentLength = google.maps.geometry.spherical.computeDistanceBetween(path[i - 1], path[i]);
      if (accumulated + segmentLength >= targetLength) {
        const ratio = (targetLength - accumulated) / segmentLength;
        const lat = path[i - 1].lat() + (path[i].lat() - path[i - 1].lat()) * ratio;
        const lng = path[i - 1].lng() + (path[i].lng() - path[i - 1].lng()) * ratio;
        result.push(new google.maps.LatLng(lat, lng));
        break;
      }
      accumulated += segmentLength;
      result.push(path[i]);
    }

    return result;
  }

  function clearRoute() {
    if (routePolyline) {
      routePolyline.setMap(null);
      routePolyline = null;
    }
  }

  // ---- Info Window ----
  let infoWindow = null;

  function showInfoWindow(stop, index) {
    if (!map) return;

    if (!infoWindow) {
      infoWindow = new google.maps.InfoWindow({ maxWidth: 300 });
    }

    const content = document.createElement('div');
    content.className = 'map-info-window';
    content.style.padding = '8px';
    content.innerHTML = `
      <div style="font-weight: 600; color: var(--ink); margin-bottom: 4px;">${index}. ${stop.name}</div>
      <div style="font-size: 13px; color: var(--ink-muted);">${stop.category || ''}</div>
      <div style="font-size: 12px; color: var(--ink-subtle); margin-top: 4px;">${stop.address || ''}</div>
      <div style="font-size: 12px; color: var(--accent); margin-top: 4px;">◷ ${formatMinutes(stop.visitDurationMinutes)}</div>
    `;

    infoWindow.setContent(content);
    infoWindow.open(map, markers[index + 1] || markers[0]); // +1 because origin is first
  }

  function closeInfoWindow() {
    if (infoWindow) infoWindow.close();
  }

  // ---- Utility ----
  function formatMinutes(minutes) {
    if (!minutes) return '--';
    const m = Number(minutes);
    if (m < 60) return `${m} phút`;
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}p` : `${h} giờ`;
  }

  function setCenter(lat, lng, zoom) {
    if (map) {
      map.setCenter({ lat, lng });
      if (zoom) map.setZoom(zoom);
    }
  }

  function getMap() { return map; }
  function isLoaded() { return mapLoaded; }

  // ---- Export ----
export const Maps = {
  loadGoogleMaps,
  initMap,
  addMarkers,
  drawRoute,
  clearMarkers,
  clearRoute,
  showInfoWindow,
  closeInfoWindow,
  setCenter,
  getMap,
  isLoaded
};