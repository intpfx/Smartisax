(() => {
  var __defProp = Object.defineProperty;
  var __getOwnPropNames = Object.getOwnPropertyNames;
  var __getOwnPropDesc = Object.getOwnPropertyDescriptor;
  var __hasOwnProp = Object.prototype.hasOwnProperty;
  function __accessProp(key) {
    return this[key];
  }
  var __toCommonJS = (from) => {
    var entry = (__moduleCache ??= new WeakMap).get(from), desc;
    if (entry)
      return entry;
    entry = __defProp({}, "__esModule", { value: true });
    if (from && typeof from === "object" || typeof from === "function") {
      for (var key of __getOwnPropNames(from))
        if (!__hasOwnProp.call(entry, key))
          __defProp(entry, key, {
            get: __accessProp.bind(from, key),
            enumerable: !(desc = __getOwnPropDesc(from, key)) || desc.enumerable
          });
    }
    __moduleCache.set(from, entry);
    return entry;
  };
  var __moduleCache;

  // apps/SmartisaxShell/assets-src/shell.ts
  var exports_shell = {};
  var OPENFREEMAP_STYLE = "https://tiles.openfreemap.org/styles/liberty";
  var DEFAULT_MAP_ZOOM = 15.4;
  var mapCanvas = document.getElementById("mapCanvas");
  var mapError = document.getElementById("mapError");
  var mapErrorDetail = document.getElementById("mapErrorDetail");
  var mapBridge = window.SmartisaxMap;
  var map = null;
  var mapReady = false;
  var currentLocation = null;
  var userLocationElement = null;
  var visualHeading = null;
  var headingPollId = null;
  function parseHeadingStatus(raw) {
    try {
      return JSON.parse(raw);
    } catch (_error) {
      return { ok: false };
    }
  }
  function normalizeHeading(value, fallback) {
    if (typeof value !== "number" || !Number.isFinite(value))
      return fallback;
    return (value % 360 + 360) % 360;
  }
  function shortestHeadingDelta(from, to) {
    const delta = (to - from + 540) % 360 - 180;
    return delta === -180 ? 180 : delta;
  }
  function updateHeading(heading) {
    const normalized = normalizeHeading(heading, currentLocation?.heading ?? 0);
    if (currentLocation)
      currentLocation = { ...currentLocation, heading: normalized };
    visualHeading = visualHeading === null ? normalized : visualHeading + shortestHeadingDelta(visualHeading, normalized);
    userLocationElement?.style.setProperty("--heading", `${visualHeading}deg`);
  }
  function showMapError(reason) {
    if (mapCanvas)
      mapCanvas.hidden = true;
    if (mapError)
      mapError.hidden = false;
    if (mapErrorDetail)
      mapErrorDetail.textContent = reason;
  }
  function resolveMapLocation() {
    return new Promise((resolve, reject) => {
      if (!navigator.geolocation) {
        reject(new Error("GPS is unavailable in this WebView"));
        return;
      }
      navigator.geolocation.getCurrentPosition((position) => resolve({
        coordinate: [position.coords.longitude, position.coords.latitude],
        heading: normalizeHeading(position.coords.heading, 0)
      }), (error) => reject(new Error(error.message || "GPS lookup failed")), { enableHighAccuracy: true, maximumAge: 60000, timeout: 5000 });
    });
  }
  function installHeadingPolling() {
    if (!mapBridge || headingPollId !== null)
      return;
    const poll = () => {
      const status = parseHeadingStatus(mapBridge.getHeadingStatus());
      if (status.ok !== false && status.available !== false && typeof status.heading === "number") {
        updateHeading(status.heading);
      }
    };
    poll();
    headingPollId = window.setInterval(poll, 180);
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden)
        poll();
    });
  }
  function addUserLocationMarker(location) {
    if (!map || !window.maplibregl || userLocationElement)
      return;
    const element = document.createElement("div");
    element.className = "user-location-marker";
    element.setAttribute("aria-hidden", "true");
    for (const className of ["user-location-accuracy", "user-location-bearing", "user-location-puck"]) {
      const part = document.createElement("span");
      part.className = className;
      element.append(part);
    }
    userLocationElement = element;
    updateHeading(location.heading);
    new window.maplibregl.Marker({ element, anchor: "center" }).setLngLat(location.coordinate).addTo(map);
    installHeadingPolling();
  }
  async function initializeMap() {
    const maplibregl = window.maplibregl;
    if (!mapCanvas || !maplibregl) {
      showMapError("MapLibre vendor unavailable");
      return;
    }
    if (typeof maplibregl.supported === "function" && !maplibregl.supported()) {
      showMapError("WebGL is unavailable");
      return;
    }
    let location;
    try {
      location = await resolveMapLocation();
    } catch (error) {
      showMapError(error instanceof Error ? error.message : "Map initialization failed");
      return;
    }
    currentLocation = location;
    try {
      map = new maplibregl.Map({
        container: mapCanvas,
        style: OPENFREEMAP_STYLE,
        center: location.coordinate,
        zoom: DEFAULT_MAP_ZOOM,
        pitch: 0,
        bearing: 0,
        attributionControl: false,
        cooperativeGestures: false,
        renderWorldCopies: false
      });
      map.on("load", () => {
        mapReady = true;
        if (mapError)
          mapError.hidden = true;
        if (mapCanvas)
          mapCanvas.hidden = false;
        addUserLocationMarker(location);
      });
      map.on("error", () => {
        if (!mapReady)
          showMapError("Map tiles failed to load");
      });
    } catch (error) {
      showMapError(error instanceof Error ? error.message : "Map initialization failed");
    }
  }
  window.addEventListener("resize", () => map?.resize());
  initializeMap();
})();
