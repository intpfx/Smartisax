import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

function harness(statePatch = {}) {
  const timers = new Map();
  let timerId = 0, now = 0;
  const context = vm.createContext({
    setTimeout: (fn, delay) => {
      timers.set(++timerId, { fn, at: now + delay });
      return timerId;
    },
    clearTimeout: (id) => timers.delete(id),
  });
  vm.runInContext(
    readFileSync(
      new URL("../src/main/assets/music/music-gesture.js", import.meta.url),
      "utf8",
    ),
    context,
  );
  const listeners = new Map();
  const captures = new Set();
  const element = {
    addEventListener: (type, fn) => listeners.set(type, fn),
    removeEventListener: (type) => listeners.delete(type),
    setPointerCapture: (id) => captures.add(id),
    hasPointerCapture: (id) => captures.has(id),
    releasePointerCapture: (id) => captures.delete(id),
  };
  const events = [];
  const geometry = { centerX: 200, centerY: 50 };
  const state = {
    currentTime: 30,
    duration: 120,
    trackAvailable: true,
    hasArtwork: true,
    surface: "fluid",
    ...statePatch,
  };
  const api = context.SmartisaxMoonGesture.init({
    element,
    getState: () => state,
    getGeometry: () => geometry,
    onToggle: () => events.push(["toggle"]),
    onSurfaceToggle: () => events.push(["surface"]),
    onSeek: (value) => events.push(["seek", value]),
    onFluidTap: ({ clientX, clientY }) =>
      events.push(["pulse", clientX, clientY]),
    onScrubbingChange: (value) => events.push(["scrub", value]),
    onHoldState: (value) => events.push(["hold", value]),
  });
  return {
    state,
    geometry,
    events,
    api,
    fire(type, patch = {}) {
      const event = {
        type,
        pointerId: 1,
        isPrimary: true,
        button: 0,
        clientX: 230,
        clientY: 90,
        detail: 1,
        preventDefault() {},
        stopPropagation() {},
        ...patch,
      };
      listeners.get(type)?.(event);
    },
    tick(delta) {
      now += delta;
      for (const [id, timer] of [...timers]) {
        if (timer.at <= now) {
          timers.delete(id);
          timer.fn();
        }
      }
    },
  };
}

test("a moon tap pulses at the real touch position and toggles once despite its trailing click", () => {
  const h = harness();
  h.fire("pointerdown");
  h.fire("pointerup", { clientX: 231, clientY: 91 });
  h.fire("click");
  assert.deepEqual(h.events.filter((e) => e[0] !== "hold"), [
    ["pulse", 231, 91],
    ["toggle"],
  ]);
  h.fire("click", { detail: 0 });
  assert.equal(
    h.events.filter((e) => e[0] === "toggle").length,
    2,
    "keyboard activation works",
  );
});

test("520ms hold switches surface while playing or paused, keeps transport and consumes release", () => {
  for (const playing of [true, false]) {
    const h = harness({ playing });
    h.fire("pointerdown");
    h.tick(519);
    assert.equal(h.events.some((e) => e[0] === "surface"), false);
    h.tick(1);
    h.fire("pointerup");
    h.fire("click");
    assert.deepEqual(h.events.filter((e) => e[0] !== "hold"), [["surface"]]);
    assert.equal(h.state.currentTime, 30);
    assert.equal(h.state.playing, playing);
  }
});

test("scrubbing release commits its real endpoint when the last move overshoots or undershoots it", () => {
  const startTime = 5.875, duration = 266.342, target = 55.1;
  const endpoint = (target - startTime) / duration * Math.PI * 2;
  const point = (angle) => ({
    clientX: 200 + 100 * Math.cos(angle),
    clientY: 50 + 100 * Math.sin(angle),
  });
  for (const lastMoveError of [0.647, -0.647]) {
    const h = harness({ currentTime: startTime, duration, playing: false });
    h.fire("pointerdown", point(0));
    h.fire("pointermove", point(endpoint + lastMoveError / duration * Math.PI * 2));
    const preview = h.events.findLast((event) => event[0] === "seek")[1];
    assert.ok(Math.abs(preview - (target + lastMoveError)) < 1e-10);
    h.fire("pointerup", point(endpoint));
    h.fire("click");
    const seeks = h.events.filter((event) => event[0] === "seek");
    assert.ok(Math.abs(seeks.at(-1)[1] - target) < 1e-10, `last move error ${lastMoveError}s`);
    assert.equal(seeks.length, 2);
    assert.deepEqual(h.events.filter((event) => ["toggle", "surface", "pulse"].includes(event[0])), []);
    assert.deepEqual(h.events.filter((event) => event[0] === "scrub"), [["scrub", true], ["scrub", false]]);
  }
});

test("release endpoint uses the pointer-down center, position and duration despite later state changes", () => {
  const h = harness({ currentTime: 30, duration: 120 });
  h.fire("pointerdown", { clientX: 300, clientY: 50 });
  h.fire("pointermove", { clientX: 200, clientY: 150 });
  h.geometry.centerX = 1200;
  h.geometry.centerY = 950;
  h.state.currentTime = 88;
  h.state.duration = 300;
  h.fire("pointerup", { clientX: 100, clientY: 50 });
  assert.equal(h.events.findLast((event) => event[0] === "seek")[1], 90);
  assert.equal(h.state.currentTime, 88, "gesture callbacks do not rewrite authoritative native state");
});

test("cancelled drags and held releases never commit a final seek", () => {
  for (const cause of ["pointercancel", "lostpointercapture", "cancel"]) {
    const h = harness();
    h.fire("pointerdown", { clientX: 300, clientY: 50 });
    h.fire("pointermove", { clientX: 200, clientY: 150 });
    const seeksBeforeCancel = h.events.filter((event) => event[0] === "seek");
    if (cause === "cancel") h.api.cancel();
    else h.fire(cause, { clientX: 100, clientY: 50 });
    h.fire("pointerup", { clientX: 100, clientY: 50 });
    h.fire("click");
    assert.deepEqual(h.events.filter((event) => event[0] === "seek"), seeksBeforeCancel);
    assert.equal(h.events.some((event) => event[0] === "toggle"), false);
  }
  const held = harness();
  held.fire("pointerdown", { clientX: 300, clientY: 50 });
  held.tick(520);
  held.fire("pointerup", { clientX: 100, clientY: 50 });
  held.fire("click");
  assert.deepEqual(held.events.filter((event) => event[0] !== "hold"), [["surface"]]);
});

test("holding without cover leaves the moon and playback unchanged, including release", () => {
  const h = harness({ hasArtwork: false });
  h.fire("pointerdown");
  h.tick(600);
  h.fire("pointerup");
  h.fire("click");
  assert.deepEqual(h.events.filter((e) => e[0] !== "hold"), []);
});

test("rotation accumulates through both pi crossings, one turn equals one song, and drag consumes hold and click", () => {
  for (const direction of [-1, 1]) {
    const h = harness({ currentTime: direction > 0 ? 0 : 120 });
    const point = (angle) => ({
      clientX: 200 + 100 * Math.cos(angle),
      clientY: 50 + 100 * Math.sin(angle),
    });
    const start = direction > 0 ? 3 : -3;
    h.fire("pointerdown", point(start));
    for (let step = 1; step <= 32; step++) {
      h.fire("pointermove", point(start + direction * step * Math.PI / 16));
    }
    h.tick(600);
    h.fire("pointerup", point(start + direction * Math.PI * 2));
    h.fire("click");
    const seeks = h.events.filter((e) => e[0] === "seek").map((e) => e[1]);
    assert.equal(seeks.length, 32);
    assert.ok(Math.abs(seeks[0] - (direction > 0 ? 3.75 : 116.25)) < 1e-8);
    assert.ok(Math.abs(seeks.at(-1) - (direction > 0 ? 120 : 0)) < 1e-8);
    assert.deepEqual(
      h.events.filter((e) => ["toggle", "surface", "pulse"].includes(e[0])),
      [],
    );
    assert.deepEqual(h.events.filter((e) => e[0] === "scrub"), [
      ["scrub", true],
      ["scrub", false],
    ]);
  }
});

test("cancel, capture loss, and view cancellation never become a tap or a late hold", () => {
  for (const cause of ["pointercancel", "lostpointercapture", "cancel"]) {
    const h = harness();
    h.fire("pointerdown");
    if (cause === "cancel") h.api.cancel();
    else h.fire(cause);
    h.tick(900);
    h.fire("pointerup");
    h.fire("click");
    assert.deepEqual(h.events.filter((e) => e[0] !== "hold"), []);
  }
  const h = harness();
  h.fire("pointerdown", { clientX: 300, clientY: 50 });
  h.fire("pointermove", { clientX: 200, clientY: 150 });
  h.api.cancel();
  assert.deepEqual(h.events.filter((e) => e[0] === "scrub"), [["scrub", true], [
    "scrub",
    false,
  ]]);
});
