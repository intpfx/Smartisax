#!/usr/bin/env node
// Test-only browser host. Serves the real packaged assets with an injected QA bridge.
// No private Gift state, Android cache, cookies or credentials are read or forwarded.
import { createServer } from 'node:http';
import { readFile, writeFile, mkdir, realpath } from 'node:fs/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { Readable } from 'node:stream';

const repository = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const moduleRoot = path.join(repository, 'apps/SmartisaxMusic');
export const ASSETS = path.join(moduleRoot, 'src/main/assets/music');
export const QA = path.join(moduleRoot, 'src/test/fixtures/browser-preview');
export const FIXTURE = path.join(repository, 'hard-rom/inspect/smartisax-music-gift-20260910/browser-fixture');
export const CATALOG = 'https://music-api.gdstudio.xyz/api.php';
const TARGET_ID = '2143283731';
const TYPES = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8',
  '.woff2': 'font/woff2', '.jpg': 'image/jpeg', '.png': 'image/png', '.json': 'application/json' };

export function assetUrl(raw) {
  const url = new URL(raw);
  if (url.protocol !== 'https:' || !(url.hostname === 'music.126.net' || url.hostname.endsWith('.music.126.net')) ||
      url.username || url.password || (url.port && url.port !== '443')) throw new Error('Untrusted public media URL');
  return url;
}

async function publicFetch(url, options = {}, limit = 3) {
  for (let attempt = 0; attempt <= limit; attempt++) {
    const response = await fetch(url, { ...options, redirect: 'manual', signal: options.signal || AbortSignal.timeout(30000) });
    if (response.status >= 300 && response.status < 400 && response.headers.get('location')) {
      const next = new URL(response.headers.get('location'), url);
      url = assetUrl(next.href); await response.body?.cancel(); continue;
    }
    if (!response.ok) { await response.body?.cancel(); throw new Error(`Public source HTTP ${response.status}`); }
    return response;
  }
  throw new Error('Too many public media redirects');
}

async function boundedBytes(response, maximum) {
  const reader = response.body.getReader(), parts = [];
  let length = 0;
  try {
    while (true) {
      const { done, value } = await reader.read(); if (done) break;
      length += value.length;
      if (length > maximum) throw new Error('Public response exceeds fixture size bound');
      parts.push(value);
    }
  } finally { await reader.cancel().catch(() => {}); }
  return Buffer.concat(parts, length);
}

export function catalogUrl(type, params = {}) {
  if (!['search', 'lyric', 'pic', 'url'].includes(type)) throw new Error('Unknown catalog request');
  const url = new URL(CATALOG); url.searchParams.set('types', type); url.searchParams.set('source', 'netease');
  if (type === 'search') {
    const name = String(params.query || '').trim().slice(0, 160);
    if (!name) throw new Error('Empty search query');
    url.searchParams.set('name', name); url.searchParams.set('count', '8'); url.searchParams.set('pages', '1');
  } else {
    const id = String(params.id || ''); if (!/^\d{1,32}$/.test(id)) throw new Error('Invalid public song ID');
    url.searchParams.set('id', id);
    if (type === 'pic') url.searchParams.set('size', '500');
    if (type === 'url') url.searchParams.set('br', '128');
  }
  return url;
}

async function catalog(type, params) {
  const response = await publicFetch(catalogUrl(type, params), { headers: { Accept: 'application/json' } }, 0);
  return JSON.parse((await boundedBytes(response, 512 * 1024)).toString('utf8'));
}

export async function prepareFixture() {
  const search = await catalog('search', { query: '名字 李荣浩' });
  if (!Array.isArray(search)) throw new Error('Search did not return an array');
  const track = search.find((entry) => String(entry.id) === TARGET_ID);
  if (!track || track.name !== '名字' || !track.artist?.includes('李荣浩')) throw new Error('Expected public reference track was not found');
  const [lyrics, picture] = await Promise.all([
    catalog('lyric', { id: track.lyric_id || track.id }),
    catalog('pic', { id: track.pic_id }),
  ]);
  if (typeof lyrics.lyric !== 'string') throw new Error('Missing real LRC response');
  const coverUrl = assetUrl(picture.url);
  const coverResponse = await publicFetch(coverUrl);
  // NetEase currently labels this JPEG as image/jpg (rather than image/jpeg).
  const declaredType = coverResponse.headers.get('content-type')?.split(';')[0];
  const contentType = declaredType === 'image/jpg' ? 'image/jpeg' : declaredType;
  if (!['image/jpeg', 'image/png'].includes(contentType)) throw new Error('Unexpected cover media type');
  const cover = await boundedBytes(coverResponse, 8 * 1024 * 1024);
  const extension = contentType === 'image/png' ? 'png' : 'jpg';
  const manifest = { fixture: 'test-only public catalog reference, not Android playback/cache acceptance',
    fetchedAt: new Date().toISOString(), source: CATALOG, query: '名字 李荣浩', track,
    cover: { file: `cover.${extension}`, source: coverUrl.href, contentType,
      bytes: cover.length, sha256: createHash('sha256').update(cover).digest('hex') },
    lyric: { file: 'lyrics.json', sha256: createHash('sha256').update(JSON.stringify(lyrics)).digest('hex') },
    visualReference: { currentTime: 54.93, duration: 266.342729, playing: false,
      durationEvidence: 'Current task measured this duration from the real Gift browser audio element on 2026-09-10; browser playback mode rechecks HTMLAudioElement metadata.' },
  };
  await mkdir(FIXTURE, { recursive: true });
  await writeFile(path.join(FIXTURE, `cover.${extension}`), cover);
  await writeFile(path.join(FIXTURE, 'search.json'), JSON.stringify(search, null, 2));
  await writeFile(path.join(FIXTURE, 'lyrics.json'), JSON.stringify(lyrics));
  await writeFile(path.join(FIXTURE, 'manifest.json'), JSON.stringify(manifest, null, 2));
  console.log(JSON.stringify({ prepared: FIXTURE, trackID: track.id, coverBytes: cover.length,
    lyricCharacters: lyrics.lyric.length, audioDownloaded: false, serverStarted: false }, null, 2));
  return manifest;
}

export async function resolveAsset(relative) {
  if (!relative || relative.includes('\0') || relative.includes('\\') || relative.split('/').some((part) => part === '..')) throw new Error('Invalid asset path');
  const resolved = await realpath(path.resolve(ASSETS, relative));
  if (!resolved.startsWith(`${await realpath(ASSETS)}${path.sep}`)) throw new Error('Asset escapes packaged music directory');
  if (!TYPES[path.extname(resolved)]) throw new Error('Asset type is not served');
  return resolved;
}

function reply(response, body, contentType, code = 200) {
  response.writeHead(code, { 'Content-Type': contentType, 'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff', 'Referrer-Policy': 'no-referrer' });
  response.end(body);
}

export function createPreviewServer({ port = 8046 } = {}) {
  return createServer(async (request, response) => {
    try {
      if (!['GET', 'HEAD'].includes(request.method)) return reply(response, 'Read-only preview', 'text/plain', 405);
      if (![`127.0.0.1:${port}`, `localhost:${port}`].includes(request.headers.host)) return reply(response, 'Loopback host required', 'text/plain', 403);
      const url = new URL(request.url, `http://127.0.0.1:${port}`);
      if (url.pathname === '/') return reply(response, await readFile(path.join(QA, 'index.html')), TYPES['.html']);
      if (url.pathname === '/__qa/bridge.js') return reply(response, await readFile(path.join(QA, 'bridge.js')), TYPES['.js']);
      if (url.pathname === '/__qa/fixture') {
        const [manifest, lyrics, search] = await Promise.all(['manifest.json', 'lyrics.json', 'search.json'].map(async (name) => JSON.parse(await readFile(path.join(FIXTURE, name), 'utf8'))));
        return reply(response, JSON.stringify({ manifest, lyrics, search }), TYPES['.json']);
      }
      if (url.pathname.startsWith('/fixture/')) {
        const manifest = JSON.parse(await readFile(path.join(FIXTURE, 'manifest.json'), 'utf8'));
        if (url.pathname !== `/fixture/${manifest.cover.file}`) throw new Error('Unknown fixture asset');
        return reply(response, await readFile(path.join(FIXTURE, manifest.cover.file)), manifest.cover.contentType);
      }
      if (url.pathname.startsWith('/music/')) {
        const file = await resolveAsset(decodeURIComponent(url.pathname.slice('/music/'.length)));
        const body = await readFile(file);
        if (path.basename(file) === 'index.html') {
          // Injection exists only in this response; no packaged file is rewritten.
          return reply(response, body.toString('utf8').replace('<head>', '<head>\n<script src="/__qa/bridge.js"></script>'), TYPES['.html']);
        }
        return reply(response, body, TYPES[path.extname(file)]);
      }
      const params = { id: url.searchParams.get('id'), query: url.searchParams.get('query') };
      if (url.pathname === '/api/music/search') return reply(response, JSON.stringify(await catalog('search', params)), TYPES['.json']);
      if (url.pathname === '/api/music/lyric') return reply(response, JSON.stringify(await catalog('lyric', params)), TYPES['.json']);
      if (url.pathname === '/api/music/picture' || url.pathname === '/api/music/audio') {
        const audio = url.pathname.endsWith('/audio');
        const resolved = await catalog(audio ? 'url' : 'pic', params);
        const headers = {};
        if (audio && /^bytes=\d+-\d*$/.test(request.headers.range || '')) headers.Range = request.headers.range;
        const upstream = await publicFetch(assetUrl(resolved.url), { headers });
        const contentType = upstream.headers.get('content-type') || (audio ? 'audio/mpeg' : 'image/jpeg');
        const outputHeaders = { 'Content-Type': contentType, 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' };
        for (const name of ['content-length', 'content-range', 'accept-ranges']) {
          if (upstream.headers.has(name)) outputHeaders[name] = upstream.headers.get(name);
        }
        response.writeHead(upstream.status, outputHeaders);
        const stream = Readable.fromWeb(upstream.body);
        response.on('close', () => stream.destroy()); stream.on('error', () => response.destroy());
        stream.pipe(response); return;
      }
      reply(response, 'Not found', 'text/plain', 404);
    } catch (error) {
      if (!response.headersSent) reply(response, JSON.stringify({ error: error.message }), TYPES['.json'], 502);
      else response.destroy();
    }
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href) {
  if (process.argv.includes('--prepare')) await prepareFixture();
  else {
    const portArg = process.argv.find((argument) => argument.startsWith('--port='));
    const port = portArg ? Number(portArg.slice(7)) : 8046;
    if (!Number.isInteger(port) || port < 1024 || port > 65535) throw new Error('Invalid preview port');
    await readFile(path.join(FIXTURE, 'manifest.json')); // Explicit --prepare is required before serving.
    const server = createPreviewServer({ port });
    server.listen(port, '127.0.0.1', () => console.log(`Test-only SmartisaxMusic browser preview: http://127.0.0.1:${port}/\nDirect 54.93s paused fixture: http://127.0.0.1:${port}/music/index.html?time=54.93&surface=fluid`));
    for (const signal of ['SIGINT', 'SIGTERM']) process.once(signal, () => server.close(() => process.exit(0)));
  }
}
