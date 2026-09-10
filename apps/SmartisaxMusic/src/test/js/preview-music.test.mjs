import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import vm from 'node:vm';
import { assetUrl, catalogUrl, resolveAsset, ASSETS } from '../../../../../tools/preview-music.mjs';

test('preview exposes only packaged assets and rejects traversal without starting a listener', async () => {
  assert.equal(await resolveAsset('index.html'), `${ASSETS}/index.html`);
  await assert.rejects(resolveAsset('../private.txt'));
  await assert.rejects(resolveAsset('/etc/passwd'));
  await assert.rejects(resolveAsset('index.html\0'));
});

test('preview media resolver accepts only the same public HTTPS NetEase allowlist as the app', () => {
  assert.equal(assetUrl('https://p2.music.126.net/cover.jpg').hostname, 'p2.music.126.net');
  for (const value of ['http://p2.music.126.net/a', 'https://music.126.net.evil.test/a',
    'https://127.0.0.1/private', 'https://user:secret@music.126.net/a', 'https://music.126.net:9000/a']) {
    assert.throws(() => assetUrl(value));
  }
});

test('preview catalog cannot become an arbitrary URL or private-credential proxy', () => {
  const search = catalogUrl('search', { query: '名字 李荣浩', source: 'anything' });
  assert.equal(search.origin, 'https://music-api.gdstudio.xyz');
  assert.equal(search.searchParams.get('source'), 'netease');
  assert.equal(search.searchParams.get('count'), '8');
  assert.equal(catalogUrl('lyric', { id: '2143283731' }).searchParams.get('types'), 'lyric');
  assert.throws(() => catalogUrl('url', { id: 'https://private.test' }));
  assert.throws(() => catalogUrl('private', { id: '1' }));
});

test('paused reference binds artwork to the normalized track ID and republishes after image readiness without audio', async () => {
  const published = [], timers = [];
  let playCalls = 0;
  class AudioStub {
    paused = true; currentTime = 0; duration = NaN;
    addEventListener() {} pause() {} play() { playCalls++; return Promise.resolve(); }
  }
  class ImageStub { decode() { return Promise.resolve(); } }
  const fixture = {
    manifest: { track: { id: 2143283731, name: '名字', artist: ['李荣浩'], album: '黑马', pic_id: '123' },
      cover: { file: 'cover.jpg' }, visualReference: { currentTime: 54.93, duration: 266.342729 } },
    lyrics: { lyric: '[00:54.93]因为害怕回忆之中该死的承诺' }, search: [],
  };
  const window = { addEventListener() {}, smartisaxRender: (state) => published.push({ ...state }) };
  const context = vm.createContext({ window, location: { href: 'http://127.0.0.1:8046/music/index.html', origin: 'http://127.0.0.1:8046' },
    Audio: AudioStub, Image: ImageStub, URL, console, parent: { postMessage() {} },
    document: { getElementById: () => null, addEventListener() {} }, setTimeout: (callback) => timers.push(callback),
    GiftLyrics: { parse: () => [] }, fetch: async () => ({ ok: true, json: async () => fixture }) });
  vm.runInContext(await readFile(new URL('../fixtures/browser-preview/bridge.js', import.meta.url), 'utf8'), context);
  window.SmartisaxNative.postMessage(JSON.stringify({ action: 'ready' }));
  for (let index = 0; index < 20; index++) await Promise.resolve();
  assert.equal(published.length, 1);
  assert.equal(published[0].trackID, '2143283731');
  assert.equal(published[0].artworkTrackID, published[0].trackID);
  assert.equal(published[0].currentTime, 54.93); assert.equal(published[0].playing, false);
  assert.equal(timers.length, 1); timers.shift()();
  assert.equal(published.length, 2); assert.equal(published[1].artworkTrackID, '2143283731');
  assert.equal(playCalls, 0);
});
