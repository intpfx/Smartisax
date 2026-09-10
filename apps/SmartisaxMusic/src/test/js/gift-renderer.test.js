const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assets = path.resolve(__dirname, '../../main/assets/music');
function load(...files) {
  const context = vm.createContext({ console, performance, setTimeout, clearTimeout });
  for (const file of files) vm.runInContext(fs.readFileSync(path.join(assets, file), 'utf8'), context);
  return context;
}
const close = (actual, expected, tolerance = 1e-8) => assert.ok(Math.abs(actual - expected) < tolerance,
  `${actual} differs from ${expected}`);

test('Gift monumental portrait and landscape share the original clipped moon geometry', () => {
  const { GiftRenderer: renderer } = load('gift-renderer.js');
  const portrait = renderer.geometry(390, 844), landscape = renderer.geometry(844, 390);
  close(portrait.x, 414.44); close(portrait.y, 0); close(portrait.r, 573.92);
  close(landscape.x, 527.3); close(landscape.y, 46.8); close(landscape.r, 296.4);
  const halfway = renderer.orientationFrame(portrait, landscape, 410);
  close(halfway.x, portrait.x + (landscape.x - portrait.x) * .9375);
  assert.equal(halfway.centerX, halfway.x);
  assert.equal(halfway.centerY, halfway.y);
  close(renderer.orientationFrame(portrait, landscape, 820).r, landscape.r);
  close(renderer.orientationFrame(portrait, landscape, 0, true).r, landscape.r);
});

test('the moon freezes/shrinks independently of the progress geometry and pulse decays', () => {
  const { GiftRenderer: renderer } = load('gift-renderer.js');
  let size = 1;
  for (let frame = 0; frame < 240; frame++) size = renderer.playbackScale(size, false, 1 / 60);
  assert.equal(size, .84);
  close(renderer.geometry(390, 844).r, 573.92);
  assert.equal(renderer.pulseFrame(0).amplitude, 0);
  assert.ok(renderer.pulseFrame(216).amplitude > 1);
  assert.equal(renderer.pulseFrame(900).amplitude, 0);
  assert.equal(renderer.pulseFrame(216, true).amplitude, 0);
});

test('uniforms preserve 23 fractal iterations, neutral sensors, actual touch origin and common center', () => {
  const { GiftRenderer: renderer, GIFT_DREAM_SHADER: shader } = load('gift-renderer.js');
  const values = new Float32Array(36), moon = renderer.geometry(390, 844);
  renderer.packUniforms(values, { width: 780, height: 1688, cssWidth: 390, cssHeight: 844,
    clock: 9.25, scale: .84, moon, pulse: { amplitude: 1, x: -.12, y: .2, progress: .24 } });
  assert.deepEqual(Array.from(values.slice(4, 16)), Array(12).fill(0));
  assert.deepEqual(Array.from(values.slice(20, 24)), [1, 1, 1, 1]);
  assert.equal(values[25], 1); assert.equal(values[26], 23);
  close(values[16], 1); close(values[17], -.12, 1e-6); close(values[18], .2, 1e-6);
  close(values[32], .26, 1e-6); close(values[33], .5); close(values[34], .68 * .84, 1e-6);
  assert.match(shader, /fn fragmentFull/);
  assert.match(shader, /let lightDirection = normalize\(vec3f\(-0\.62, 0\.42, 0\.72\)\)/);
});

test('highest quality uses Gift raster cap, then applies resolution tier', () => {
  const { GiftRenderer: renderer } = load('gift-renderer.js');
  const high = renderer.canvasSize(1440, 900, 2), low = renderer.canvasSize(1440, 900, 2, .5);
  assert.ok(high.width * high.height <= 1500000);
  close(low.width / high.width, .5, .001); close(low.height / high.height, .5, .001);
});

test('lyrics use four-line acts, retain translation and never invent a placeholder song', () => {
  const { GiftLyrics: lyrics } = load('music-lyrics.js');
  assert.equal(lyrics.describe({ lines: [] }), null);
  const lines = lyrics.parse('[00:01.00]作词：测试\n[00:02.00]甲乙\n[00:03.00]丙 丁', '[00:02.00]First');
  assert.equal(lines.length, 2); assert.equal(lines[0].translation, 'First');
  assert.equal(lyrics.activeIndex(lines, 0), -1);
  assert.equal(lyrics.describe({ lines, currentTime: 0 }).text, '甲乙');
  assert.equal(lyrics.describe({ lines, currentTime: 3 }).text, '丙 丁');
  for (let index = -1; index < 100; index++) {
    assert.equal(lyrics.stageAt(index), ['whisper', 'handwritten', 'scatter'][Math.floor(Math.max(0, index) / 4) % 3]);
  }
  const stageLines = Array.from({ length: 12 }, (_, index) => ({ time: index, text: `第${index}句` }));
  assert.equal(lyrics.describe({ lines: stageLines, currentTime: 0 }).previous, '');
  assert.equal(lyrics.describe({ lines: stageLines, currentTime: 4 }).previous, '');
  assert.equal(lyrics.describe({ lines: stageLines, currentTime: 4 }).next, '第5句');
  assert.equal(lyrics.describe({ lines: stageLines, currentTime: 8 }).next, '');
  assert.equal(lyrics.describe({ lines: stageLines, currentTime: 8 }).font, 'climax');
});

test('palette ignores transparent/dark/neutral samples and derives real cover color', () => {
  const { GiftTheme: theme } = load('music-theme.js');
  assert.equal(theme.fromPixels([255, 0, 0, 0]).source, 'fallback');
  assert.equal(theme.fromPixels([0, 0, 0, 255]).source, 'fallback');
  assert.equal(theme.fromPixels([130, 130, 130, 255]).source, 'fallback');
  assert.equal(theme.fromPixels([180, 40, 50, 255]).source, 'artwork');
  assert.equal(theme.resolve(null).accentRgb, '132 148 201');
});

function runtime({ chooseAdapter, deferGPU = false } = {}) {
  let now = 0, nextFrame = 1, callbackCount = 0, submissions = 0, devices = 0;
  let uploads = 0, textures = 0;
  const callbacks = new Map(), listeners = new Map(), statuses = [], completions = [];
  const doc = { hidden: false, addEventListener() {}, removeEventListener() {} };
  const reduced = { matches: false, addEventListener() {}, removeEventListener() {} };
  const view = { innerWidth: 390, innerHeight: 844, devicePixelRatio: 1,
    matchMedia: () => reduced, requestAnimationFrame: (fn) => { const id = nextFrame++; callbacks.set(id, fn); return id; },
    cancelAnimationFrame: (id) => callbacks.delete(id), addEventListener: (name, fn) => listeners.set(name, fn),
    removeEventListener: (name) => listeners.delete(name), navigator: { gpu: {
      getPreferredCanvasFormat: () => 'bgra8unorm', requestAdapter: async () => ({ requestDevice: async () => {
        devices++;
        return { createShaderModule: () => ({ getCompilationInfo: async () => ({ messages: [] }) }),
          createRenderPipelineAsync: async () => ({ getBindGroupLayout() {} }),
          createBuffer: () => ({ destroy() {} }), createBindGroup() {}, addEventListener() {},
          lost: new Promise(() => {}), destroy() {},
          queue: { writeBuffer() { uploads++; }, submit() { submissions++; },
            onSubmittedWorkDone: () => deferGPU ? new Promise((resolve, reject) => completions.push({ resolve, reject })) : Promise.resolve() },
          createCommandEncoder: () => ({ beginRenderPass: () => ({ setPipeline() {}, setBindGroup() {}, draw() {}, end() {} }), finish() {} }),
        };
      } }),
    } },
  };
  const requests = [], requestAdapter = view.navigator.gpu.requestAdapter;
  view.navigator.gpu.requestAdapter = async (options) => {
    requests.push(JSON.parse(JSON.stringify(options)));
    const adapter = { ...await requestAdapter(), info: { vendor: 'test-vendor' } };
    return chooseAdapter ? chooseAdapter(options, adapter) : adapter;
  };
  doc.defaultView = view;
  const canvas = { ownerDocument: doc, dataset: {}, clientWidth: 390, clientHeight: 844,
    getContext: () => ({ configure() {}, unconfigure() {}, getCurrentTexture: () => { textures++; return { createView() {} }; } }) };
  const context = vm.createContext({ console, performance: { now: () => now }, GPUBufferUsage: { UNIFORM: 64, COPY_DST: 8 } });
  vm.runInContext(fs.readFileSync(path.join(assets, 'gift-renderer.js'), 'utf8'), context);
  const renderer = context.GiftRenderer.create(canvas, { onStatus: (status) => statuses.push(status),
    onFirstFrame: () => callbackCount++ });
  return { renderer, canvas, view, statuses, requests,
    complete(error) {
      assert.ok(completions.length, 'a GPU completion must be pending');
      const job = completions.shift(); if (error) job.reject(error); else job.resolve();
    },
    tick: async (ms = 1000 / 60) => {
      for (let i = 0; i < 20; i++) await Promise.resolve();
      now += ms;
      const jobs = [...callbacks.values()]; callbacks.clear(); jobs.forEach((fn) => fn(now));
      for (let i = 0; i < 20; i++) await Promise.resolve();
    }, count: () => ({ submissions, devices, callbackCount, uploads, textures,
      pendingCompletions: completions.length, callbacks: callbacks.size }),
  };
}

test('core adapter stays preferred and its selected level/vendor are observable', async () => {
  const app = runtime(); await app.tick();
  assert.deepEqual(app.requests, [{ powerPreference: 'low-power' }]);
  assert.equal(app.renderer.snapshot().featureLevel, 'core');
  assert.equal(app.renderer.snapshot().adapterVendor, 'test-vendor');
  assert.equal(app.renderer.snapshot().status, 'webgpu');
  app.renderer.destroy();
});

test('unavailable Core never attempts Compatibility even when that adapter would be exposed', async () => {
  const app = runtime({ chooseAdapter: (options, adapter) => options.featureLevel === 'compatibility' ? adapter : null });
  await app.tick();
  assert.deepEqual(app.requests, [{ powerPreference: 'low-power' },
    { powerPreference: 'low-power' }]);
  assert.equal(app.renderer.snapshot().featureLevel, null);
  assert.equal(app.renderer.snapshot().adapterVendor, null);
  assert.equal(app.renderer.snapshot().status, 'unavailable');
  assert.equal(app.renderer.snapshot().detail.message, 'WebGPU did not provide an adapter.');
  assert.equal(app.count().devices, 0);
  assert.equal(app.count().submissions, 0);
  app.renderer.destroy();
});

test('all-null adapters finish bounded retries without requesting a device', async () => {
  const app = runtime({ chooseAdapter: () => null }); await app.tick();
  assert.deepEqual(app.requests.map((options) => options.featureLevel ?? 'core'),
    ['core', 'core']);
  const snapshot = app.renderer.snapshot();
  assert.equal(snapshot.status, 'unavailable');
  assert.equal(snapshot.detail.message, 'WebGPU did not provide an adapter.');
  assert.equal(snapshot.featureLevel, null);
  assert.equal(snapshot.adapterVendor, null);
  assert.equal(app.count().devices, 0);
  assert.equal(app.count().callbacks, 0);
  app.renderer.destroy();
});

test('destroy during Core adapter acquisition prevents device creation and retries', async () => {
  for (const result of ['adapter', 'null']) {
    let finish;
    const app = runtime({ chooseAdapter: (options, adapter) => {
      return new Promise((resolve) => { finish = () => resolve(result === 'adapter' ? adapter : null); });
    } });
    await app.tick();
    assert.equal(typeof finish, 'function');
    app.renderer.destroy(); finish(); await app.tick();
    assert.equal(app.count().devices, 0);
    assert.equal(app.requests.length, 1);
    assert.equal(app.renderer.snapshot().status, 'destroyed');
    assert.equal(app.renderer.snapshot().featureLevel, null);
    assert.equal(app.count().callbacks, 0);
  }
});

test('GPU backpressure bounds uploads/textures/submissions while coalescing the latest visual state', async () => {
  const app = runtime({ deferGPU: true }); await app.tick();
  app.renderer.setState({ playing: true });
  app.canvas.clientWidth = 844; app.canvas.clientHeight = 390; app.renderer.resize();
  for (let update = 0; update < 120; update++) {
    app.renderer.setState({ scrubbing: true, progress: update / 120 }); await app.tick();
  }
  assert.equal(app.count().submissions, 1);
  assert.equal(app.count().uploads, 1);
  assert.equal(app.count().textures, 1);
  assert.equal(app.count().pendingCompletions, 1);
  assert.equal(app.renderer.snapshot().inFlight, 1);
  assert.equal(app.count().callbacks, 0);
  app.complete(); await app.tick();
  assert.equal(app.count().submissions, 2);
  assert.equal(app.renderer.snapshot().completedFrames, 1);
  close(app.renderer.snapshot().uniform[2], 119 / 120 * 36, 1e-5);
  close(app.renderer.snapshot().geometry.x, 527.3);
  assert.equal(app.count().callbackCount, 1);
  app.renderer.destroy();
});

test('a paused repaint waits for the GPU then settles without extra frames', async () => {
  const app = runtime({ deferGPU: true }); await app.tick();
  app.renderer.setState({ scrubbing: true, progress: .25 });
  await app.tick(); assert.equal(app.count().submissions, 1);
  app.complete(); await app.tick();
  assert.equal(app.count().submissions, 2);
  close(app.renderer.snapshot().clock, 9);
  app.renderer.setState({ scrubbing: false });
  app.complete(); await app.tick();
  assert.equal(app.count().submissions, 3);
  app.complete(); await app.tick();
  for (let report = 0; report < 20; report++) {
    app.renderer.setState({ playing: false, progress: .25 }); await app.tick(100);
  }
  assert.equal(app.count().submissions, 3);
  assert.equal(app.renderer.snapshot().inFlight, 0);
  assert.equal(app.renderer.snapshot().completedFrames, 3);
  assert.equal(app.count().callbacks, 0);
  app.renderer.destroy();
});

test('retired GPU completions cannot schedule work after surface release or destruction', async () => {
  for (const destroy of [false, true]) {
    const app = runtime({ deferGPU: true }); await app.tick();
    app.renderer.setState({ playing: true });
    if (destroy) app.renderer.destroy(); else app.renderer.setState({ enabled: false });
    await app.tick(); app.complete(); await app.tick();
    assert.equal(app.count().submissions, 1);
    assert.equal(app.renderer.snapshot().completedFrames, 0);
    assert.equal(app.renderer.snapshot().inFlight, 0);
    assert.equal(app.renderer.snapshot().status, destroy ? 'destroyed' : 'suspended');
    assert.equal(app.count().callbacks, 0);
    assert.equal(app.count().callbackCount, 0);
    app.renderer.destroy();
  }
});

test('a rejected GPU completion stops rendering without reinitialization', async () => {
  const app = runtime({ deferGPU: true }); await app.tick();
  app.renderer.setState({ playing: true });
  app.complete(new Error('GPU queue failed')); await app.tick();
  const snapshot = app.renderer.snapshot();
  assert.equal(snapshot.status, 'unavailable');
  assert.equal(snapshot.detail.code, 'runtime-failed');
  assert.equal(snapshot.detail.message, 'GPU queue failed');
  assert.equal(app.count().devices, 1);
  assert.equal(app.count().submissions, 1);
  assert.equal(app.count().callbacks, 0);
  app.renderer.destroy();
});

test('visual suspend/recreate retains clock; paused progress messages do not advance fluid', async () => {
  const app = runtime(); await app.tick();
  app.renderer.setState({ playing: true });
  for (let frame = 0; frame < 10; frame++) await app.tick();
  app.renderer.setState({ playing: false });
  for (let frame = 0; frame < 240; frame++) await app.tick();
  const paused = app.renderer.snapshot();
  app.renderer.setState({ progress: .5 }); await app.tick();
  close(app.renderer.snapshot().clock, paused.clock);
  app.renderer.setState({ enabled: false }); await app.tick();
  app.renderer.setState({ enabled: true }); await app.tick();
  close(app.renderer.snapshot().clock, paused.clock);
  assert.equal(app.count().devices, 2);
  assert.equal(app.count().callbackCount, 2);
  app.renderer.setState({ scrubbing: true, progress: .25 }); await app.tick();
  close(app.renderer.snapshot().clock, 9);
  app.renderer.destroy(); assert.equal(app.count().callbacks, 0);
});

test('hiding visuals cancels frames without resetting state and orientation still animates with cover', async () => {
  const app = runtime(); await app.tick(); app.renderer.setState({ playing: true }); await app.tick();
  const before = app.renderer.snapshot().clock;
  app.renderer.setState({ visible: false }); await app.tick(10000);
  close(app.renderer.snapshot().clock, before); assert.equal(app.count().callbacks, 0);
  assert.equal(app.renderer.snapshot().state.playing, true);
  app.renderer.setState({ visible: true, enabled: false });
  app.canvas.clientWidth = 844; app.canvas.clientHeight = 390; app.renderer.resize();
  for (let frame = 0; frame < 52; frame++) await app.tick();
  close(app.renderer.snapshot().geometry.x, 527.3);
  close(app.renderer.snapshot().geometry.r, 296.4);
  app.renderer.destroy();
});

test('settled pause ignores periodic native playback reports instead of redrawing identical frames', async () => {
  const app = runtime(); await app.tick();
  const before = app.count().submissions;
  for (let report = 0; report < 20; report++) {
    app.renderer.setState({ playing: false, visible: true, enabled: true, progress: .42,
      scrubbing: false });
    await app.tick(100);
  }
  assert.equal(app.count().submissions, before);
  assert.equal(app.count().callbacks, 0);
  app.renderer.destroy();
});
