// Presentation boundary tests execute the actual packaged entry, gestures and HUD.
// A small event/element host replaces browser I/O; these are not rendering tests.
import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

function presentation() {
  let now = 0, timerID = 0;
  const timers = new Map(), messages = [], preloads = [];
  const schedule = (fn, delay = 0) => {
    timers.set(++timerID, { fn, at: now + delay });
    return timerID;
  };
  class Element {
    constructor(tag = "div") {
      this.tagName = tag;
      this.children = [];
      this.parentElement = null;
      this.dataset = {};
      this.attrs = {};
      this.value = "";
      this.className = "";
      this.listeners = new Map();
      this.capture = new Set();
      this.style = {
        setProperty: (key, value) => {
          this.style[key] = value;
        },
      };
      this.classList = {
        add: (...names) => {
          this.className += " " + names.join(" ");
        },
        remove: (name) => {
          this.className = this.className.split(" ").filter((n) => n !== name)
            .join(" ");
        },
      };
    }
    addEventListener(type, fn) {
      const group = this.listeners.get(type) || new Set();
      group.add(fn);
      this.listeners.set(type, group);
    }
    removeEventListener(type, fn) {
      this.listeners.get(type)?.delete(fn);
    }
    append(...nodes) {
      for (const node of nodes) {
        node.remove();
        node.parentElement = this;
        this.children.push(node);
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
    querySelectorAll(selector) {
      const names = selector.startsWith(".")
        ? selector.slice(1).split(".")
        : null;
      const found = [];
      for (const n of this.children) {
        if (
          names
            ? names.every((c) => n.className.split(" ").includes(c))
            : n.tagName === selector
        ) found.push(n);
        found.push(...n.querySelectorAll(selector));
      }
      return found;
    }
    querySelector(selector) {
      return this.querySelectorAll(selector)[0] || null;
    }
    setAttribute(key, value) {
      this.attrs[key] = value;
    }
    removeAttribute(key) {
      delete this.attrs[key];
    }
    getBoundingClientRect() {
      return { left: 24, top: 600, width: 12, height: 12 };
    }
    setPointerCapture(id) {
      this.capture.add(id);
    }
    hasPointerCapture(id) {
      return this.capture.has(id);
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
  class Input extends Element {
    constructor() {
      super("input");
    }
  }
  class Image extends Element {
    constructor() {
      super("img");
    }
    set src(value) {
      this.source = value;
      if (this.onload || this.onerror) preloads.push(this);
    }
    get src() {
      return this.source;
    }
  }
  const win = new Element("window");
  win.Element = Element;
  win.ResizeObserver = class {
    observe() {}
    disconnect() {}
  };
  const doc = new Element("document");
  doc.defaultView = win;
  doc.hidden = false;
  doc.fonts = { ready: Promise.resolve(), load: () => Promise.resolve() };
  doc.body = new Element("body");
  doc.body.ownerDocument = doc;
  doc.createElement = (tag) => {
    const node = tag === "input" ? new Input() : new Element(tag);
    node.ownerDocument = doc;
    return node;
  };
  doc.createTextNode = (text) => {
    const node = doc.createElement("#text");
    node.textContent = text;
    return node;
  };
  const ids = [
    "moon",
    "status",
    "fluid",
    "backdrop",
    "disc",
    "experience",
    "search",
    "query",
    "results",
    "dot",
    "title",
    "actions",
    "moon-control",
    "progress",
    "title-ink",
    "artist",
    "lyrics",
    "stage",
    "anchor",
  ];
  const nodes = Object.fromEntries(
    ids.map((id) => [
      id,
      doc.createElement(
        id === "query"
          ? "input"
          : id === "dot" || id === "title" || id === "moon-control"
          ? "button"
          : "div",
      ),
    ]),
  );
  doc.getElementById = (id) => nodes[id];
  nodes.actions.dataset.dotMotion = "idle";
  nodes.title.dataset.cacheState = "available";
  const geometry = { x: 200, y: 50, r: 100, centerX: 200, centerY: 50 };
  let rendererState = { status: "webgpu", enabled: true };
  const renderer = {
    setState(next) {
      rendererState = { ...rendererState, ...next };
    },
    snapshot: () => ({ ...rendererState }),
    pulse() {},
  };
  win.SmartisaxNative = {
    postMessage: (text) => messages.push(JSON.parse(text)),
  };
  const context = vm.createContext({
    window: win,
    document: doc,
    Image,
    HTMLInputElement: Input,
    innerWidth: 390,
    innerHeight: 844,
    console,
    matchMedia: () => ({ matches: false }),
    setTimeout: schedule,
    clearTimeout: (id) => timers.delete(id),
    requestAnimationFrame: schedule,
    cancelAnimationFrame: (id) => timers.delete(id),
    GiftRenderer: {
      geometry: () => geometry,
      create: (_canvas, options) => {
        options.onGeometry(geometry);
        return renderer;
      },
    },
    GiftTheme: {
      extract: async () => ({
        accentRgb: "132 148 201",
        accent: "rgb(132 148 201)",
      }),
    },
    GiftLyrics: { render() {} },
  });
  for (
    const file of ["music-gesture.js", "music-search-orbit.js", "music.js"]
  ) {
    vm.runInContext(
      readFileSync(
        new URL("../src/main/assets/music/" + file, import.meta.url),
        "utf8",
      ),
      context,
    );
  }
  function fire(id, type, patch = {}) {
    const node = nodes[id];
    const event = {
      type,
      target: node,
      isPrimary: true,
      pointerId: 1,
      pointerType: "touch",
      button: 0,
      clientX: 260,
      clientY: 60,
      detail: 1,
      preventDefault() {},
      stopPropagation() {
        this.stopped = true;
      },
      ...patch,
    };
    for (let n = node; n; n = n.parentElement) {
      for (const fn of n.listeners.get(type) || []) fn(event);
      if (event.stopped) break;
    }
  }
  return {
    messages,
    preloads,
    nodes,
    render: win.smartisaxRender,
    diagnostics: win.smartisaxDiagnostics,
    fire,
    tick(delta) {
      now += delta;
      for (const [id, t] of [...timers]) {
        if (t.at <= now) {
          timers.delete(id);
          t.fn();
        }
      }
    },
  };
}
const track = (id, artwork = "") => ({
  trackID: id,
  title: id,
  artwork,
  artworkTrackID: artwork ? id : "",
  surface: "fluid",
  visible: true,
  playing: false,
  currentTime: 55,
  duration: 200,
  lines: [],
  results: [],
  query: "",
  cacheState: "available",
  cacheProgress: 0,
  progress: .275,
});

test("late artwork completion cannot replace the latest selected song", async () => {
  const h = presentation();
  h.render(track("a", "cover-a"));
  h.render(track("b", "cover-b"));
  h.preloads[0].onload();
  await Promise.resolve();
  assert.equal(h.nodes.disc.querySelectorAll("img").length, 0);
  h.preloads[1].onload();
  await Promise.resolve();
  assert.equal(h.nodes.disc.querySelector("img").src, "cover-b");
  assert.equal(h.diagnostics().trackID, "b");
});

test("a failed artwork is not re-requested by identical native state ticks", async () => {
  const h = presentation();
  const state = track("a", "cover-fails");
  h.render(state);
  h.preloads[0].onerror();
  await Promise.resolve();
  for (let tick = 0; tick < 20; tick++) {
    h.render({ ...state, currentTime: 55 + tick * .1 });
  }
  assert.equal(
    h.preloads.length,
    1,
    "retry must require a new artwork source or explicit retry",
  );
});

test("paused long hold crosses the presentation bridge only as a surface command", async () => {
  const h = presentation();
  h.render(track("a", "cover-a"));
  h.preloads[0].onload();
  await Promise.resolve();
  h.messages.length = 0;
  h.fire("moon-control", "pointerdown");
  h.tick(520);
  h.fire("moon-control", "pointerup");
  h.fire("moon-control", "click");
  assert.deepEqual(h.messages, [{
    action: "surface",
    trackID: "a",
    surface: "artwork",
  }]);
  assert.equal(h.diagnostics().playing, false);
  assert.equal(h.diagnostics().currentTime, 55);
});

test("changing track consumes the pending moon hold before it can command the new song", () => {
  const h = presentation();
  h.render(track("a"));
  h.fire("moon-control", "pointerdown");
  h.render(track("b"));
  h.messages.length = 0;
  h.tick(600);
  h.fire("moon-control", "pointerup");
  h.fire("moon-control", "click");
  assert.deepEqual(h.messages, []);
});

test("search activity reaches the Gift dot motion state", () => {
  const h = presentation();
  h.render({ ...track("a"), searching: true });
  assert.equal(h.nodes.actions.dataset.dotMotion, "searching");
});

test("new artwork metadata cannot make the outgoing cover eligible for a long hold", async () => {
  const h = presentation();
  h.render(track("a", "cover-a"));
  h.preloads[0].onload();
  await Promise.resolve();
  // Native has resolved B's URL, but B's image has not loaded into the page.
  h.render(track("b", "cover-b"));
  h.messages.length = 0;
  h.fire("moon-control", "pointerdown");
  h.tick(520);
  h.fire("moon-control", "pointerup");
  h.fire("moon-control", "click");
  assert.deepEqual(h.messages, [], "the outgoing A cover is not B artwork");
  assert.equal(h.diagnostics().surface, "fluid");
});
