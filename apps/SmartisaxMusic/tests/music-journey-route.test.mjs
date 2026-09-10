import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

// Execute the real Android test's JS route generator; no phone or renderer is mocked as proof of acceptance.
const journeySource = readFileSync(
  new URL("../src/androidTest/java/com/smartisax/music/MusicJourneyTest.kt", import.meta.url),
  "utf8",
);
const routeSource = journeySource.match(
  /private fun dragMoonTo\(seconds: Double\) \{[\s\S]*?evaluateObject\("""([\s\S]*?)"""\.trimIndent\(\)\)/,
)?.[1];
assert.ok(routeSource, "The Android test must expose its actual circular route generator");
const gestureSource = readFileSync(
  new URL("../src/main/assets/music/music-gesture.js", import.meta.url),
  "utf8",
);
const geometry = { centerX: 459.36, centerY: 0, r: 636.48 };
const duration = 266.342;

function route(currentTime, target) {
  const element = { contains: () => false };
  return vm.runInNewContext(routeSource.replaceAll("$seconds", String(target)), {
    innerWidth: 432,
    innerHeight: 936,
    window: {
      smartisaxDiagnostics: () => ({ currentTime, duration, renderer: { geometry } }),
    },
    document: {
      getElementById: () => element,
      elementFromPoint: () => element,
    },
  });
}

function replay(points, currentTime) {
  const listeners = new Map(), captured = new Set(), seeks = [], toggles = [];
  const context = vm.createContext({ setTimeout: () => 1, clearTimeout() {} });
  vm.runInContext(gestureSource, context);
  context.SmartisaxMoonGesture.init({
    element: {
      addEventListener: (name, handler) => listeners.set(name, handler),
      removeEventListener() {},
      setPointerCapture: (id) => captured.add(id),
      hasPointerCapture: (id) => captured.has(id),
      releasePointerCapture: (id) => captured.delete(id),
    },
    getGeometry: () => geometry,
    getState: () => ({ currentTime, duration, surface: "fluid", hasArtwork: true, playing: false }),
    onSeek: (seconds) => seeks.push(seconds),
    onToggle: () => toggles.push("play"),
    onSurfaceToggle: () => toggles.push("cover"),
    onFluidTap: () => toggles.push("ripple"),
  });
  function fire(type, point) {
    listeners.get(type)?.({
      pointerId: 1, isPrimary: true, button: 0, detail: 1,
      clientX: point.x, clientY: point.y, preventDefault() {},
    });
  }
  fire("pointerdown", points[0]);
  for (const point of points.slice(1)) fire("pointermove", point);
  fire("pointerup", points.at(-1));
  fire("click", points.at(-1));
  return { seeks, toggles, captured };
}

test("R2 recorded seek uses a 48 CSSpx safe inset instead of the former 19.65px edge start", () => {
  const result = route(4.54, 55.1);
  assert.equal(result.marginCssPx, 48);
  assert.equal(result.points.length, 33);
  for (const point of result.points) {
    assert.ok(point.x > 48 && point.x < 432 - 48 && point.y > 48 && point.y < 936 - 48);
  }
});

test("safe circular touch routes preserve the requested seek for common 1.5–8s starts", () => {
  for (const target of [54.93, 55.1]) {
    for (let currentTime = 1.5; currentTime <= 8; currentTime += 0.25) {
      const result = route(currentTime, target);
      assert.equal(result.marginCssPx, 48);
      const actual = replay(result.points, currentTime);
      assert.equal(actual.seeks.length, 32);
      assert.ok(Math.abs(actual.seeks.at(-1) - target) < 1e-10, `${currentTime}s → ${target}s`);
      assert.deepEqual(actual.toggles, []);
      assert.equal(actual.captured.size, 0);
    }
  }
});

test("an impossible 1s-to-lyric safe arc reports its boundary rather than falling back to the system edge", () => {
  for (const target of [54.93, 55.1]) {
    const result = route(1, target);
    assert.equal(result.points, undefined);
    assert.equal(result.marginCssPx, 48);
    assert.match(result.error, /48 CSSpx edge margin/);
    assert.match(result.error, /from 1s/);
    assert.ok(result.error.includes(`${target}s`));
    assert.match(result.error, /432x936/);
  }
});
