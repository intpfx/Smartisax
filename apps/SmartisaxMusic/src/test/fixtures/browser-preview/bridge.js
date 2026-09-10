/* TEST ONLY: injected by tools/preview-music.mjs, never packaged in the APK.
 * The initial time/duration are a labelled visual fixture. Playing state is set
 * only by a real HTMLAudioElement. Android Media3/cache is not simulated. */
(() => {
  const url = new URL(location.href), audio = new Audio();
  audio.preload = 'metadata';
  let state = { visible: true, playing: false, loading: false, trackID: '', title: '', artist: '', album: '',
    artwork: '', artworkTrackID: '', currentTime: 54.93, duration: 266.342729, progress: 0,
    surface: url.searchParams.get('surface') === 'artwork' ? 'artwork' : 'fluid', cacheState: 'available', cacheProgress: 0,
    query: '', searching: false, results: [], lines: [], message: '' };
  let mode = 'visual-fixture', selection = 0, searchSequence = 0, searchAbort = null, initialized = false;
  let pendingSeek = null, sourceTrack = '', cacheFixture = false;
  const resultTracks = new Map();
  function publish() {
    state.progress = state.duration > 0 ? Math.min(1, Math.max(0, state.currentTime / state.duration)) : 0;
    window.smartisaxRender?.(state);
    const label = mode === 'browser-audio' ? '浏览器 HTMLAudioElement · 非 Android 原生音频' : '视觉夹具 · 未播放音频';
    const badge = document.getElementById('preview-fixture-label');
    if (badge) badge.textContent = label + (cacheFixture ? ' · 模拟缓存外观' : '');
    parent.postMessage({ type: 'smartisax-preview-state', state: { ...state, lines: undefined, results: undefined },
      mode, cacheFixture, audio: { paused: audio.paused, currentTime: audio.currentTime,
        duration: Number.isFinite(audio.duration) ? audio.duration : null } }, location.origin);
  }
  function normalize(track) {
    return { id: String(track.id), name: track.name || '', artists: track.artist || track.artists || [],
      album: track.album || '', pictureId: String(track.pic_id || ''), lyricId: String(track.lyric_id || track.id), cached: false };
  }
  async function publishAfterArtworkLoad(trackID, source) {
    if (!source) return;
    const image = new Image(); image.src = source;
    try { await image.decode(); } catch { return; }
    // The native host continues reporting state after image.onload. A paused
    // fixture has no audio timeupdate events, so provide one bounded follow-up
    // after the presentation client's own image callback has committed.
    setTimeout(() => {
      if (state.trackID === trackID && state.artworkTrackID === trackID && state.artwork === source) publish();
    }, 100);
  }
  async function json(path, signal) {
    const response = await fetch(path, { signal });
    if (!response.ok) throw new Error((await response.json()).error || `HTTP ${response.status}`);
    return response.json();
  }
  function currentAudioTime() {
    if (mode !== 'browser-audio') return;
    if (Number.isFinite(audio.duration) && audio.duration > 0) state.duration = audio.duration;
    state.currentTime = audio.currentTime;
    state.playing = !audio.paused && !audio.ended && audio.readyState >= 2;
    publish();
  }
  audio.addEventListener('loadedmetadata', () => {
    if (Number.isFinite(audio.duration)) state.duration = audio.duration;
    if (pendingSeek !== null) { audio.currentTime = Math.min(pendingSeek, audio.duration || pendingSeek); pendingSeek = null; }
    currentAudioTime();
  });
  for (const event of ['playing', 'pause', 'timeupdate', 'seeked', 'durationchange', 'ended']) audio.addEventListener(event, currentAudioTime);
  audio.addEventListener('waiting', () => { state.playing = false; publish(); });
  audio.addEventListener('error', () => { state.playing = false; state.loading = false;
    state.message = '浏览器音频加载失败；未证明 Android 播放成功'; publish(); });
  function beginAudio() {
    if (!state.trackID) return;
    mode = 'browser-audio'; cacheFixture = false; state.message = '';
    if (sourceTrack !== state.trackID) {
      sourceTrack = state.trackID; pendingSeek = state.currentTime;
      audio.src = `/api/music/audio?id=${encodeURIComponent(state.trackID)}`;
    }
    // Called synchronously from the actual moon/button click before any await.
    const request = audio.play();
    request?.catch((error) => { state.playing = false; state.message = `浏览器播放未开始：${error.name}`; publish(); });
    publish();
  }
  async function search(query) {
    const sequence = ++searchSequence;
    searchAbort?.abort(); searchAbort = new AbortController();
    state.query = String(query || '').slice(0, 160); state.results = [];
    if (!state.query.trim()) { state.searching = false; publish(); return; }
    state.searching = true; state.message = ''; publish();
    try {
      const tracks = await json(`/api/music/search?query=${encodeURIComponent(state.query)}`, searchAbort.signal);
      if (sequence !== searchSequence) return;
      state.results = tracks.map(normalize); state.results.forEach((track) => resultTracks.set(track.id, track));
    } catch (error) { if (sequence !== searchSequence || error.name === 'AbortError') return; state.message = '公开搜索失败，请稍后重试'; }
    if (sequence === searchSequence) { state.searching = false; publish(); }
  }
  async function selectTrack(id) {
    const track = resultTracks.get(String(id)); if (!track) return;
    const token = ++selection;
    audio.pause(); audio.removeAttribute('src'); audio.load(); sourceTrack = '';
    state = { ...state, trackID: track.id, title: track.name, artist: track.artists.join(' / '), album: track.album,
      currentTime: 0, duration: 0, lines: [], artwork: '', artworkTrackID: '', cacheState: 'available', cacheProgress: 0,
      loading: true, playing: false, message: '' };
    beginAudio(); // User selection starts real browser audio; metadata remains authoritative.
    try {
      const lyrics = await json(`/api/music/lyric?id=${encodeURIComponent(track.lyricId)}`);
      if (token !== selection) return;
      state.lines = GiftLyrics.parse(lyrics.lyric || '', lyrics.tlyric || '');
      if (track.pictureId) { state.artwork = `/api/music/picture?id=${encodeURIComponent(track.pictureId)}`; state.artworkTrackID = track.id; }
    } catch { if (token === selection) state.message = '公开歌词/封面加载失败'; }
    if (token === selection) { state.loading = false; publish();
      void publishAfterArtworkLoad(state.trackID, state.artwork); }
  }
  async function ready() {
    if (initialized) { publish(); return; } initialized = true;
    try {
      const fixture = await json('/__qa/fixture');
      const track = normalize(fixture.manifest.track);
      fixture.search.map(normalize).forEach((item) => resultTracks.set(item.id, item));
      state = { ...state, trackID: track.id, title: track.name, artist: track.artists.join(' / '), album: track.album,
        artwork: `/fixture/${fixture.manifest.cover.file}`, artworkTrackID: track.id,
        currentTime: Number(url.searchParams.get('time') || fixture.manifest.visualReference.currentTime),
        duration: fixture.manifest.visualReference.duration,
        lines: GiftLyrics.parse(fixture.lyrics.lyric || '', fixture.lyrics.tlyric || '') };
      if (!Number.isFinite(state.currentTime)) state.currentTime = 54.93;
      publish();
      void publishAfterArtworkLoad(track.id, state.artwork);
    } catch (error) { state.message = `视觉夹具读取失败：${error.message}`; publish(); }
  }
  function command(body) {
    switch (body.action) {
      case 'ready': void ready(); break;
      case 'toggle':
        if (body.trackID !== state.trackID) break;
        if (!audio.paused) audio.pause(); else beginAudio(); break;
      case 'seek': {
        const seconds = Number(body.seconds);
        if (body.trackID !== state.trackID || !Number.isFinite(seconds)) break;
        state.currentTime = Math.max(0, Math.min(state.duration, seconds));
        if (mode === 'browser-audio' && audio.readyState >= 1) audio.currentTime = state.currentTime;
        else pendingSeek = state.currentTime;
        publish(); break;
      }
      case 'surface': if (body.trackID === state.trackID && state.artwork) {
        state.surface = body.surface === 'artwork' ? 'artwork' : 'fluid'; publish();
      } break;
      case 'query': searchAbort?.abort(); searchSequence++; state.query = String(body.query || '').slice(0, 160);
        state.results = []; state.searching = false; state.message = ''; publish(); break;
      case 'search': void search(body.query); break;
      case 'search-visibility': if (body.open) void search(state.query); break;
      case 'select': void selectTrack(body.id); break;
      case 'cache': state.message = '浏览器 QA 不执行 Android 缓存；仅外观夹具可切换缓存状态'; publish(); break;
    }
  }
  window.SmartisaxNative = Object.freeze({ postMessage(raw) {
    try { command(JSON.parse(raw)); } catch (error) { console.error('Preview bridge rejected command', error); }
  } });
  window.PreviewMusic = Object.freeze({
    snapshot: () => ({ ...state, mode, cacheFixture, audioPaused: audio.paused, audioTime: audio.currentTime }),
    pauseAt(seconds = 54.93) {
      audio.pause(); mode = 'visual-fixture'; state.playing = false; state.message = '';
      state.currentTime = Math.max(0, Math.min(state.duration, Number(seconds))); pendingSeek = state.currentTime; publish();
    },
    surface(value) { state.surface = value === 'artwork' ? 'artwork' : 'fluid'; publish(); },
    cacheAppearance(value) {
      if (!['available', 'saving', 'saved', 'removing'].includes(value)) return;
      cacheFixture = true; state.cacheState = value; state.cacheProgress = value === 'saving' ? .55 : value === 'saved' ? 1 : 0;
      state.message = ''; publish();
    },
    play: beginAudio, pause: () => audio.pause(),
  });
  window.addEventListener('message', (event) => {
    if (event.origin !== location.origin || event.source !== parent || event.data?.type !== 'smartisax-preview-command') return;
    const { action, value } = event.data;
    if (action === 'time') PreviewMusic.pauseAt(value);
    if (action === 'surface') PreviewMusic.surface(value);
    if (action === 'cache') PreviewMusic.cacheAppearance(value);
    if (action === 'play') PreviewMusic.play();
    if (action === 'pause') PreviewMusic.pause();
  });
  document.addEventListener('DOMContentLoaded', () => {
    const badge = document.createElement('aside'); badge.id = 'preview-fixture-label';
    badge.style.cssText = 'position:fixed;top:6px;left:8px;z-index:1000;max-width:90vw;font:10px/1.3 system-ui;color:#efefef;background:#151923b8;padding:3px 6px;border-radius:3px;pointer-events:none;';
    badge.textContent = '视觉夹具 · 未播放音频'; document.body.append(badge);
  });
  window.addEventListener('pagehide', () => { audio.pause(); searchAbort?.abort(); });
})();
