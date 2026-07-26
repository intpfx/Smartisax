type Coordinate = [number, number];

type MapLocation = {
  coordinate: Coordinate;
  heading: number;
};

interface SmartisaxMap {
  getHeadingStatus(): string;
}

interface HeadingStatus {
  ok?: boolean;
  available?: boolean;
  heading?: number | null;
}

interface MapInstance {
  on(eventName: string, listener: () => void): void;
  resize(): void;
}

interface MapLibreMarker {
  setLngLat(coordinate: Coordinate): MapLibreMarker;
  addTo(map: MapInstance): MapLibreMarker;
}

interface MapLibreGlobal {
  Map: new (options: Record<string, unknown>) => MapInstance;
  Marker: new (options?: Record<string, unknown>) => MapLibreMarker;
  supported?: () => boolean;
}

declare global {
  interface Window {
    SmartisaxMap?: SmartisaxMap;
    maplibregl?: MapLibreGlobal;
  }
}

const OPENFREEMAP_STYLE = "https://tiles.openfreemap.org/styles/liberty";
const DEFAULT_MAP_ZOOM = 15.4;
const mapCanvas = document.getElementById("mapCanvas") as HTMLElement | null;
const mapError = document.getElementById("mapError") as HTMLElement | null;
const mapErrorDetail = document.getElementById("mapErrorDetail") as HTMLElement | null;
const mapBridge = window.SmartisaxMap;

let map: MapInstance | null = null;
let mapReady = false;
let currentLocation: MapLocation | null = null;
let userLocationElement: HTMLElement | null = null;
let visualHeading: number | null = null;
let headingPollId: number | null = null;

function parseHeadingStatus(raw: string): HeadingStatus {
  try {
    return JSON.parse(raw) as HeadingStatus;
  } catch (_error) {
    return { ok: false };
  }
}

function normalizeHeading(value: unknown, fallback: number): number {
  if (typeof value !== "number" || !Number.isFinite(value)) return fallback;
  return ((value % 360) + 360) % 360;
}

function shortestHeadingDelta(from: number, to: number): number {
  const delta = ((to - from + 540) % 360) - 180;
  return delta === -180 ? 180 : delta;
}

function updateHeading(heading: number): void {
  const normalized = normalizeHeading(heading, currentLocation?.heading ?? 0);
  if (currentLocation) currentLocation = { ...currentLocation, heading: normalized };
  visualHeading = visualHeading === null
    ? normalized
    : visualHeading + shortestHeadingDelta(visualHeading, normalized);
  userLocationElement?.style.setProperty("--heading", `${visualHeading}deg`);
}

function showMapError(reason: string): void {
  if (mapCanvas) mapCanvas.hidden = true;
  if (mapError) mapError.hidden = false;
  if (mapErrorDetail) mapErrorDetail.textContent = reason;
}

function resolveMapLocation(): Promise<MapLocation> {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error("GPS is unavailable in this WebView"));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({
        coordinate: [position.coords.longitude, position.coords.latitude],
        heading: normalizeHeading(position.coords.heading, 0),
      }),
      (error) => reject(new Error(error.message || "GPS lookup failed")),
      { enableHighAccuracy: true, maximumAge: 60_000, timeout: 5_000 },
    );
  });
}

function installHeadingPolling(): void {
  if (!mapBridge || headingPollId !== null) return;
  const poll = (): void => {
    const status = parseHeadingStatus(mapBridge.getHeadingStatus());
    if (status.ok !== false && status.available !== false && typeof status.heading === "number") {
      updateHeading(status.heading);
    }
  };
  poll();
  headingPollId = window.setInterval(poll, 180);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) poll();
  });
}

function addUserLocationMarker(location: MapLocation): void {
  if (!map || !window.maplibregl || userLocationElement) return;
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
  new window.maplibregl.Marker({ element, anchor: "center" })
    .setLngLat(location.coordinate)
    .addTo(map);
  installHeadingPolling();
}

async function initializeMap(): Promise<void> {
  const maplibregl = window.maplibregl;
  if (!mapCanvas || !maplibregl) {
    showMapError("MapLibre vendor unavailable");
    return;
  }
  if (typeof maplibregl.supported === "function" && !maplibregl.supported()) {
    showMapError("WebGL is unavailable");
    return;
  }

  let location: MapLocation;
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
      renderWorldCopies: false,
    });
    map.on("load", () => {
      mapReady = true;
      if (mapError) mapError.hidden = true;
      if (mapCanvas) mapCanvas.hidden = false;
      addUserLocationMarker(location);
    });
    map.on("error", () => {
      if (!mapReady) showMapError("Map tiles failed to load");
    });
  } catch (error) {
    showMapError(error instanceof Error ? error.message : "Map initialization failed");
  }
}

window.addEventListener("resize", () => map?.resize());
void initializeMap();

export {};
