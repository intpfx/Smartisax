// Gift/src/music-lyrics.ts and MusicLyricStage.tsx. Full-screen choreography.
(() => {
  const TIMESTAMP = /\[(\d{1,3}):(\d{2}(?:\.\d{1,3})?)\]/g;
  const CREDIT_LINE = /^(?:作词|作曲|编曲|制作人|录音|混音|母带|吉他|贝斯|鼓|和声|弦乐|笛子|萧|二胡|古筝|琵琶|小提琴|大提琴|键盘|配唱|人声编辑|监制|策划|出品|发行|OP|SP)\s*[:：]/i;
  const roots = new WeakMap();
  function parseLrc(source) {
    const lines = [];
    for (const rawLine of source.split(/\r?\n/)) {
      const matches = [...rawLine.matchAll(TIMESTAMP)];
      if (!matches.length) continue;
      const text = rawLine.replace(TIMESTAMP, '').trim();
      if (!text || CREDIT_LINE.test(text)) continue;
      for (const match of matches) {
        const time = Number(match[1]) * 60 + Number(match[2]);
        if (Number.isFinite(time)) lines.push({ time, text });
      }
    }
    return lines.sort((left, right) => left.time - right.time);
  }
  function parse(lyric, translation = '') {
    const key = (time) => Math.round(time * 100) / 100;
    const translations = new Map(parseLrc(translation).map((line) => [key(line.time), line.text]));
    return parseLrc(lyric).map((line) => ({ ...line,
      ...(translations.get(key(line.time)) ? { translation: translations.get(key(line.time)) } : {}),
    }));
  }
  function activeIndex(lines, time) {
    let low = 0, high = lines.length - 1, active = -1;
    while (low <= high) {
      const middle = Math.floor((low + high) / 2);
      if (lines[middle].time <= time) { active = middle; low = middle + 1; }
      else high = middle - 1;
    }
    return active;
  }
  const stageAt = (index) => ['whisper', 'handwritten', 'scatter'][Math.floor(Math.max(0, index) / 4) % 3];
  function describe({ lines = [], currentTime = 0 } = {}) {
    if (!lines.length) return null;
    const index = activeIndex(lines, currentTime), stage = stageAt(index);
    const current = lines[Math.max(0, index)] || lines[lines.length - 1];
    return { index, stage, font: stage === 'scatter' ? 'climax' : 'regular', text: current.text,
      glyphs: Array.from(current.text),
      previous: stage === 'whisper' ? lines[Math.max(0, index) - 1]?.text || '' : '',
      next: stage !== 'scatter' ? lines[Math.max(0, index) + 1]?.text || '' : '',
      translation: current.translation || '',
    };
  }
  function render(root, input = {}) {
    if (!root) return;
    const model = describe(input), key = JSON.stringify(model);
    if (roots.get(root) === key) return;
    roots.set(root, key);
    if (!model) { root.replaceChildren(); root.removeAttribute('data-lyric-stage');
      root.removeAttribute('data-lyric-font'); return; }
    const doc = root.ownerDocument;
    function paragraph(className, text) {
      const p = doc.createElement('p'); p.className = className; p.textContent = text; return p;
    }
    root.classList.add('music-lyrics-stage');
    root.dataset.lyricFont = model.font; root.dataset.lyricStage = model.stage;
    root.setAttribute('aria-label', '同步歌词');
    const scene = doc.createElement('div'); scene.className = `music-lyric-scene is-${model.stage}`;
    if (model.stage === 'whisper') scene.append(paragraph('music-lyric-previous', model.previous));
    const current = paragraph(`music-lyric-${model.stage}`, '');
    current.setAttribute('aria-label', model.text);
    current.append(...model.glyphs.map((glyph, index) => {
      const span = doc.createElement('span');
      span.className = `music-lyric-glyph${glyph === ' ' ? ' is-space' : ''}`;
      span.setAttribute('aria-hidden', 'true'); span.style.setProperty('--music-glyph-index', String(index));
      span.textContent = glyph === ' ' ? '\u00a0' : glyph; return span;
    }));
    scene.append(current);
    if (model.stage !== 'scatter') {
      scene.append(paragraph(model.stage === 'whisper' ? 'music-lyric-next' : 'music-lyric-answer', model.next));
    }
    if (model.translation) scene.append(paragraph('music-lyric-translation', model.translation));
    const spoken = paragraph('visually-hidden', model.text); spoken.setAttribute('aria-live', 'polite');
    root.replaceChildren(scene, spoken);
  }
  globalThis.GiftLyrics = Object.freeze({ parse, activeIndex, stageAt, describe, render });
})();
