import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";
const context = vm.createContext({});
vm.runInContext(
  readFileSync(
    new URL("../src/main/assets/music/music-search-orbit.js", import.meta.url),
    "utf8",
  ),
  context,
);
const orbit = context.SmartisaxSearchOrbit;
const plain = (value) => JSON.parse(JSON.stringify(value));

test("Gift results rotate around a fixed query with provider result zero directly above it", () => {
  const layout = orbit.resolveMusicSearchOrbitLayout(8, 0);
  assert.deepEqual(plain(layout.items.map((s) => s.angle)), [
    -135,
    -90,
    -45,
    0,
    45,
  ]);
  assert.deepEqual(plain(layout.results.map((s) => s.index)), [2, 1, 0, 3]);
  assert.equal(layout.results.find((s) => s.angle === -45).selected, true);
  for (let rotation = -225; rotation <= 90; rotation += .5) {
    const next = orbit.resolveMusicSearchOrbitLayout(8, rotation);
    assert.equal(next.query.angle, 0);
    assert.equal(
      new Set(next.results.map((s) => s.index)).size,
      next.results.length,
    );
    assert.ok(next.results.every((s) => s.index >= 0 && s.index < 8));
  }
});

test("orbit drag unwraps pi, carries bounded momentum, and snaps to available songs", () => {
  assert.ok(
    Math.abs(
      orbit.resolveMusicSearchOrbitPointerDelta(
        Math.PI - .1,
        -Math.PI + .1,
        0,
        0,
      ) - .2,
    ) < 1e-8,
  );
  for (
    const [rotation, velocity, expected] of [
      [-52, 0, -45],
      [-52, -.18, -90],
      [-52, -4, -135],
      [-210, -4, -225],
      [82, 4, 90],
    ]
  ) {
    assert.equal(
      orbit.resolveMusicSearchOrbitReleaseRotation(rotation, velocity, 8),
      expected,
    );
  }
  assert.equal(orbit.isMusicSearchOrbitDrag(6.9, "touch"), false);
  assert.equal(orbit.isMusicSearchOrbitDrag(7, "touch"), true);
  assert.equal(orbit.isMusicSearchOrbitDrag(11.9, "mouse"), false);
  assert.equal(orbit.isMusicSearchOrbitDrag(12, "mouse"), true);
  assert.deepEqual(plain(orbit.accumulateMusicSearchWheel(23, 0, 4)), {
    accumulated: 0,
    direction: 1,
  });
  assert.equal(
    orbit.resolveMusicSearchCaretMode(true, true, 3, 3, 3),
    "native",
  );
  assert.equal(
    orbit.resolveMusicSearchCaretMode(true, false, 3, 3, 3),
    "block",
  );
  assert.equal(
    orbit.resolveMusicSearchOrbitKeyDirection("ArrowLeft", false),
    0,
  );
});

function hudHarness() {
  let now = 0, nextTimer = 0;
  const timers = new Map(), calls = [];
  const schedule = (fn, delay = 0) => {
    timers.set(++nextTimer, { fn, at: now + delay });
    return nextTimer;
  };
  class Element {
    constructor(tag = "div") {
      this.tagName = tag;
      this.children = [];
      this.parentElement = null;
      this.listeners = new Map();
      this.attrs = new Map();
      this.dataset = {};
      this.value = "";
      this.style = { setProperty() {} };
      this.classList = { add() {} };
      this.capture = new Set();
      this.selectionStart = 0;
      this.selectionEnd = 0;
      this.hidden = false;
    }
    addEventListener(type, fn) {
      const set = this.listeners.get(type) || new Set();
      set.add(fn);
      this.listeners.set(type, set);
    }
    removeEventListener(type, fn) {
      this.listeners.get(type)?.delete(fn);
    }
    append(...nodes) {
      for (const n of nodes) {
        n.remove();
        n.parentElement = this;
        this.children.push(n);
      }
    }
    remove() {
      if (this.parentElement) {
        this.parentElement.children = this.parentElement.children.filter((n) =>
          n !== this
        );
      }
      this.parentElement = null;
    }
    replaceChildren(...nodes) {
      for (const n of [...this.children]) n.remove();
      this.append(...nodes);
    }
    closest(selector) {
      if (selector.split(",").map((s) => s.trim()).includes(this.tagName)) {
        return this;
      }
      return this.parentElement?.closest(selector) || null;
    }
    querySelector(selector) {
      for (const n of this.children) {
        if (n.tagName === selector) return n;
        const found = n.querySelector(selector);
        if (found) return found;
      }
      return null;
    }
    setAttribute(name, value) {
      this.attrs.set(name, value);
    }
    removeAttribute(name) {
      this.attrs.delete(name);
    }
    getBoundingClientRect() {
      return { left: 24, top: 600, width: 12, height: 12 };
    }
    hasPointerCapture(id) {
      return this.capture.has(id);
    }
    setPointerCapture(id) {
      this.capture.add(id);
    }
    releasePointerCapture(id) {
      this.capture.delete(id);
    }
    focus() {
      doc.activeElement = this;
    }
    blur() {
      if (doc.activeElement === this) doc.activeElement = null;
    }
  }
  const win = new Element("window");
  win.Element = Element;
  win.ResizeObserver = class {
    observe() {}
    disconnect() {}
  };
  win.requestAnimationFrame = schedule;
  win.cancelAnimationFrame = (id) => timers.delete(id);
  const doc = {
    defaultView: win,
    activeElement: null,
    createElement: (tag) => {
      const el = new Element(tag);
      el.ownerDocument = doc;
      return el;
    },
    createTextNode: (text) => {
      const el = new Element("#text");
      el.textContent = text;
      return el;
    },
  };
  const root = doc.createElement("section"),
    input = doc.createElement("input"),
    results = doc.createElement("div"),
    dot = doc.createElement("button");
  const ctx = vm.createContext({
    setTimeout: schedule,
    clearTimeout: (id) => timers.delete(id),
    requestAnimationFrame: schedule,
    cancelAnimationFrame: (id) => timers.delete(id),
  });
  vm.runInContext(
    readFileSync(
      new URL(
        "../src/main/assets/music/music-search-orbit.js",
        import.meta.url,
      ),
      "utf8",
    ),
    ctx,
  );
  const hud = ctx.SmartisaxSearchOrbit.init({
    root,
    input,
    results,
    dot,
    onQuery: (q) => calls.push(["query", q]),
    onSearch: (q) => calls.push(["search", q]),
    onSelect: (t) => calls.push(["select", t.id]),
    onClose: () => calls.push(["close"]),
  });
  function fire(target, type, patch = {}) {
    const event = {
      type,
      target,
      pointerId: 1,
      isPrimary: true,
      button: 0,
      pointerType: "touch",
      clientX: 80,
      clientY: 606,
      timeStamp: now,
      detail: 1,
      preventDefault() {},
      stopPropagation() {
        this.stopped = true;
      },
      ...patch,
    };
    if (type.startsWith("pointer") || type === "lostpointercapture") {
      for (const fn of win.listeners.get(type) || []) {
        fn(event);
      }
    }
    for (let n = target; n; n = n.parentElement) {
      for (const fn of n.listeners.get(type) || []) fn(event);
      if (type === "click") n.onclick?.(event);
      if (event.stopped) break;
    }
  }
  return {
    hud,
    root,
    input,
    results,
    dot,
    calls,
    fire,
    tick(delta = 1) {
      now += delta;
      for (const [id, t] of [...timers]) {
        if (t.at <= now) {
          timers.delete(id);
          t.fn();
        }
      }
    },
    buttons() {
      const found = [];
      function visit(n) {
        if (n.tagName === "button") found.push(n);
        n.children.forEach(visit);
      }
      visit(root);
      return found;
    },
  };
}

test("opening the transparent HUD resolves own cached catalogue and a clean result tap selects once", () => {
  const h = hudHarness();
  h.hud.render({
    results: [{ id: "song", name: "名字", artists: ["李荣浩"], cached: true }],
  });
  h.hud.setOpen(true);
  h.tick();
  assert.equal(h.root.hidden, false);
  assert.deepEqual(h.calls, [["search", ""]]);
  const button = h.buttons()[0];
  h.fire(button, "pointerdown");
  h.fire(button, "pointerup");
  h.fire(button, "click");
  assert.deepEqual(h.calls.at(-1), ["select", "song"]);
  h.hud.setOpen(false);
  assert.equal(h.root.hidden, true);
  h.hud.destroy();
});

test("cancelled result touch never selects and a drag consumes delayed click until a new touch", () => {
  const h = hudHarness();
  h.hud.render({
    results: Array.from(
      { length: 8 },
      (_, i) => ({ id: String(i), name: "歌曲" + i, artists: [] }),
    ),
  });
  h.hud.setOpen(true);
  h.tick();
  const button = h.buttons()[0];
  h.fire(button, "pointerdown");
  h.fire(button, "pointercancel");
  h.tick(300);
  h.fire(button, "click");
  assert.equal(
    h.calls.some((c) => c[0] === "select"),
    false,
    "cancel must consume click",
  );
  h.fire(button, "pointerdown");
  h.fire(h.root, "pointermove", { clientX: 110, timeStamp: 30 });
  h.fire(button, "pointerup", { timeStamp: 45 });
  h.tick(300);
  h.fire(button, "click");
  assert.equal(
    h.calls.some((c) => c[0] === "select"),
    false,
    "drag must consume delayed click",
  );
  h.fire(button, "pointerdown");
  h.fire(button, "pointerup");
  h.fire(button, "click");
  assert.deepEqual(h.calls.at(-1), ["select", "0"]);
});

test("escape closes search without sending pending text, while IME only searches final committed query", () => {
  const h = hudHarness();
  h.hud.setOpen(true);
  h.tick();
  h.calls.length = 0;
  h.fire(h.input, "compositionstart");
  h.input.value = "名";
  h.fire(h.input, "input");
  h.tick(300);
  assert.equal(h.calls.some((c) => c[0] === "search"), false);
  h.input.value = "名字";
  h.fire(h.input, "compositionend");
  h.tick(219);
  assert.equal(h.calls.some((c) => c[0] === "search"), false);
  h.tick(1);
  assert.deepEqual(h.calls.at(-1), ["search", "名字"]);
  h.input.value = "关闭前";
  h.fire(h.input, "input");
  h.fire(h.input, "keydown", { key: "Escape" });
  assert.deepEqual(h.calls.at(-1), ["close"]);
  h.hud.setOpen(false);
  h.tick(300);
  assert.equal(
    h.calls.some((c) => c[0] === "search" && c[1] === "关闭前"),
    false,
  );
});

test("late cover, cached and palette metadata keep the rotated song and its focused control", () => {
  const h = hudHarness();
  const tracks = Array.from(
    { length: 8 },
    (_, i) => ({ id: String(i), name: "歌曲" + i, artists: [], cached: false }),
  );
  h.hud.render({ results: tracks });
  h.hud.setOpen(true);
  h.tick();
  h.fire(h.root, "wheel", { deltaX: 0, deltaY: 60 });
  const selected = () =>
    h.buttons().find((button) => button.attrs.get("aria-current") === "true");
  const control = selected();
  assert.match(control.attrs.get("aria-label"), /歌曲3/);
  control.focus();
  h.hud.render({
    results: tracks.map((track, i) =>
      i === 3
        ? {
          ...track,
          name: "歌曲三",
          cached: true,
          artwork: "cover-3",
          accent: [132, 148, 201],
        }
        : track
    ),
  });
  assert.ok(
    selected() === control,
    "metadata updates preserve the currently selected control",
  );
  assert.match(control.attrs.get("aria-label"), /歌曲三.*本地缓存/);
  assert.equal(control.ownerDocument.activeElement, control);
  h.fire(control, "click", { detail: 0 });
  assert.deepEqual(h.calls.at(-1), ["select", "3"]);
});

test("metadata arriving during a pointer drag preserves capture and consumes the final click", () => {
  const h = hudHarness();
  const tracks = Array.from(
    { length: 8 },
    (_, i) => ({ id: String(i), name: "歌曲" + i, artists: [] }),
  );
  h.hud.render({ results: tracks });
  h.hud.setOpen(true);
  h.tick();
  const button = h.buttons()[3];
  h.fire(button, "pointerdown");
  h.fire(h.root, "pointermove", { clientX: 150, timeStamp: 30 });
  assert.equal(h.root.dataset.dragging, "true");
  assert.ok(h.root.hasPointerCapture(1));
  h.hud.render({
    results: tracks.map((track) => ({
      ...track,
      cached: true,
      accent: [120, 160, 190],
    })),
  });
  assert.equal(h.root.dataset.dragging, "true");
  assert.ok(h.root.hasPointerCapture(1));
  assert.ok(
    h.buttons()[3] === button,
    "captured drag must not lose its original result control",
  );
  h.fire(h.root, "pointermove", { clientX: 200, timeStamp: 60 });
  h.fire(button, "pointerup", { timeStamp: 75 });
  h.tick(300);
  h.fire(button, "click");
  assert.equal(h.calls.some((call) => call[0] === "select"), false);
});

test("substantive query and result order changes still reset the Gift orbit selection", () => {
  const h = hudHarness();
  const tracks = Array.from(
    { length: 8 },
    (_, i) => ({ id: String(i), name: "歌曲" + i, artists: [] }),
  );
  const selected = () =>
    h.buttons().find((button) => button.attrs.get("aria-current") === "true")
      ?.attrs.get("aria-label");
  h.hud.render({ query: "名字", results: tracks });
  h.hud.setOpen(true);
  h.tick();
  h.input.blur();
  h.fire(h.root, "wheel", { deltaX: 0, deltaY: 60 });
  assert.match(selected(), /歌曲3/);
  h.hud.render({ query: "  名字  ", results: tracks });
  assert.match(
    selected(),
    /歌曲3/,
    "whitespace alone does not change the search",
  );
  h.hud.render({ query: "黑马", results: tracks });
  assert.match(
    selected(),
    /歌曲0/,
    "new query starts from provider result zero",
  );
  h.fire(h.root, "wheel", { deltaX: 0, deltaY: 60 });
  h.hud.render({ query: "黑马", results: [...tracks].reverse() });
  assert.match(
    selected(),
    /歌曲7/,
    "new ordering starts from its first provider result",
  );
});

test("IME candidate Enter retains its native default action and only committed Enter submits search", () => {
  for (const referenceComposing of [true, false]) {
    const h = hudHarness();
    h.hud.setOpen(true);
    h.tick();
    h.calls.length = 0;
    if (referenceComposing) h.fire(h.input, "compositionstart");
    h.input.value = "名字";
    let prevented = false;
    h.fire(h.input, "keydown", {
      key: "Enter",
      isComposing: !referenceComposing,
      preventDefault() {
        prevented = true;
      },
    });
    assert.equal(
      prevented,
      false,
      "IME must receive its candidate-confirmation Enter",
    );
    assert.equal(h.calls.some((call) => call[0] === "search"), false);
    assert.ok(
      h.input.ownerDocument.activeElement === h.input,
      "IME input retains focus",
    );
    if (referenceComposing) h.fire(h.input, "compositionend");
    h.fire(h.input, "keydown", {
      key: "Enter",
      isComposing: false,
      preventDefault() {
        prevented = true;
      },
    });
    assert.equal(
      prevented,
      true,
      "committed Enter prevents browser form navigation",
    );
    assert.deepEqual(h.calls.filter((call) => call[0] === "search"), [[
      "search",
      "名字",
    ]]);
  }
});
