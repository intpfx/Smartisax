// Gift music-search-orbit.ts: literal JavaScript port of the orbital model.
(function (global) {
  const MUSIC_SEARCH_ORBIT_STEP_DEGREES = 45;
  const MUSIC_SEARCH_ORBIT_DRAG_THRESHOLD_PX = 12;
  const MUSIC_SEARCH_ORBIT_TOUCH_DRAG_THRESHOLD_PX = 7;
  const MUSIC_SEARCH_WHEEL_THRESHOLD_PX = 24;
  const MUSIC_SEARCH_ORBIT_SELECTION_SLOT = 2;
  const MUSIC_SEARCH_ORBIT_RADIAL_RADIANS_PER_PIXEL = 0.0075;
  function accumulateMusicSearchWheel(accumulated, deltaX, deltaY) {
    const delta = Math.abs(deltaY) >= Math.abs(deltaX) ? deltaY : deltaX;
    if (delta === 0) {
      return { accumulated, direction: 0 };
    }
    const next =
      accumulated !== 0 && Math.sign(accumulated) !== Math.sign(delta)
        ? delta
        : accumulated + delta;
    if (Math.abs(next) < MUSIC_SEARCH_WHEEL_THRESHOLD_PX) {
      return { accumulated: next, direction: 0 };
    }
    return { accumulated: 0, direction: next > 0 ? 1 : -1 };
  }
  function resolveMusicSearchCaretMode(
    focused,
    composing,
    selectionStart,
    selectionEnd,
    valueLength,
  ) {
    if (
      focused && !composing && selectionStart === valueLength &&
      selectionEnd === valueLength
    ) {
      return "block";
    }
    return "native";
  }
  function resolveMusicSearchDotMotion(searching, searchOpen, trackAvailable) {
    if (searching) {
      return "searching";
    }
    if (!searchOpen && !trackAvailable) {
      return "invite";
    }
    return "still";
  }
  function resolveMusicSearchOrbitKeyDirection(key, originatedFromDial) {
    if (!originatedFromDial) {
      return 0;
    }
    if (key === "ArrowUp" || key === "ArrowLeft") {
      return -1;
    }
    if (key === "ArrowDown" || key === "ArrowRight") {
      return 1;
    }
    return 0;
  }
  const MUSIC_SEARCH_ORBIT_START_DEGREES = -135;
  const MUSIC_SEARCH_ORBIT_QUERY_ORDER = 3;
  const MUSIC_SEARCH_ORBIT_SELECTED_ANGLE = -45;
  const MUSIC_SEARCH_ORBIT_QUERY_ANGLE = 0;
  const MUSIC_SEARCH_ORBIT_BOTTOM_ANGLE = 45;
  const MUSIC_SEARCH_ORBIT_OVERSCAN_MIN_ANGLE = -180;
  const MUSIC_SEARCH_ORBIT_OVERSCAN_MAX_ANGLE = 90;
  const MUSIC_SEARCH_ORBIT_LABEL_TILTS = [-55, -30, -8, 0, 0];
  const MUSIC_SEARCH_ORBIT_EDGE_BLURS = [1.8, 0.6, 0, 0, 1.8];
  function isMusicSearchOrbitDrag(distancePixels, pointerType = "mouse") {
    const threshold = pointerType === "touch"
      ? MUSIC_SEARCH_ORBIT_TOUCH_DRAG_THRESHOLD_PX
      : MUSIC_SEARCH_ORBIT_DRAG_THRESHOLD_PX;
    return distancePixels >= threshold;
  }
  function resolveMusicSearchOrbitPointerDelta(
    previousAngleRadians,
    nextAngleRadians,
    deltaX,
    deltaY,
  ) {
    let angularDelta = nextAngleRadians - previousAngleRadians;
    if (angularDelta > Math.PI) {
      angularDelta -= Math.PI * 2;
    }
    if (angularDelta < -Math.PI) {
      angularDelta += Math.PI * 2;
    }
    const middleAngle = previousAngleRadians + angularDelta * 0.5;
    const horizontalRadialWeight = Math.abs(Math.cos(middleAngle));
    const verticalRadialWeight = Math.abs(Math.sin(middleAngle));
    const radialPixels = horizontalRadialWeight >= verticalRadialWeight
      ? -deltaX * horizontalRadialWeight
      : deltaY * verticalRadialWeight;
    return angularDelta +
      radialPixels * MUSIC_SEARCH_ORBIT_RADIAL_RADIANS_PER_PIXEL;
  }
  function clampMusicSearchOrbitRotation(rotationDegrees, resultCount) {
    if (resultCount <= 0) {
      return 0;
    }
    const maximumRotation = MUSIC_SEARCH_ORBIT_SELECTION_SLOT *
      MUSIC_SEARCH_ORBIT_STEP_DEGREES;
    const minimumRotation =
      (MUSIC_SEARCH_ORBIT_SELECTION_SLOT - (resultCount - 1)) *
      MUSIC_SEARCH_ORBIT_STEP_DEGREES;
    return Math.max(
      minimumRotation,
      Math.min(maximumRotation, rotationDegrees),
    );
  }
  function resolveMusicSearchOrbitInitialRotation(resultCount) {
    return clampMusicSearchOrbitRotation(0, resultCount);
  }
  function resolveMusicSearchOrbitRotation(
    startRotationDegrees,
    accumulatedAngleRadians,
    resultCount,
  ) {
    return clampMusicSearchOrbitRotation(
      startRotationDegrees + accumulatedAngleRadians * 180 / Math.PI,
      resultCount,
    );
  }
  function snapMusicSearchOrbitRotation(rotationDegrees, resultCount) {
    return clampMusicSearchOrbitRotation(
      Math.round(rotationDegrees / MUSIC_SEARCH_ORBIT_STEP_DEGREES) *
        MUSIC_SEARCH_ORBIT_STEP_DEGREES,
      resultCount,
    );
  }
  function resolveMusicSearchOrbitReleaseRotation(
    rotationDegrees,
    angularVelocityDegreesPerMillisecond,
    resultCount,
  ) {
    const momentum = Math.max(
      -MUSIC_SEARCH_ORBIT_STEP_DEGREES * 2,
      Math.min(
        MUSIC_SEARCH_ORBIT_STEP_DEGREES * 2,
        angularVelocityDegreesPerMillisecond * 220,
      ),
    );
    return snapMusicSearchOrbitRotation(
      rotationDegrees + momentum,
      resultCount,
    );
  }
  function resolveMusicSearchOrbitSelectedIndex(resultCount, rotationDegrees) {
    if (resultCount <= 0) {
      return -1;
    }
    const rotation = clampMusicSearchOrbitRotation(
      rotationDegrees,
      resultCount,
    );
    const queuePosition = Math.max(
      0,
      Math.min(
        resultCount - 1,
        Math.round(
          MUSIC_SEARCH_ORBIT_SELECTION_SLOT -
            rotation / MUSIC_SEARCH_ORBIT_STEP_DEGREES,
        ),
      ),
    );
    return resolveMusicSearchResultIndex(queuePosition, resultCount);
  }
  function resolveMusicSearchResultIndex(queuePosition, resultCount) {
    const upperResultCount = Math.min(
      MUSIC_SEARCH_ORBIT_SELECTION_SLOT + 1,
      resultCount,
    );
    return queuePosition < upperResultCount
      ? upperResultCount - 1 - queuePosition
      : queuePosition;
  }
  function clampUnit(value) {
    return Math.max(0, Math.min(1, value));
  }
  function resolveMusicSearchResultAngle(logicalPosition) {
    if (logicalPosition <= MUSIC_SEARCH_ORBIT_SELECTION_SLOT) {
      return MUSIC_SEARCH_ORBIT_START_DEGREES +
        logicalPosition * MUSIC_SEARCH_ORBIT_STEP_DEGREES;
    }
    if (logicalPosition < MUSIC_SEARCH_ORBIT_QUERY_ORDER) {
      return MUSIC_SEARCH_ORBIT_SELECTED_ANGLE +
        (logicalPosition - MUSIC_SEARCH_ORBIT_SELECTION_SLOT) *
          (MUSIC_SEARCH_ORBIT_BOTTOM_ANGLE - MUSIC_SEARCH_ORBIT_SELECTED_ANGLE);
    }
    return MUSIC_SEARCH_ORBIT_BOTTOM_ANGLE +
      (logicalPosition - MUSIC_SEARCH_ORBIT_QUERY_ORDER) *
        MUSIC_SEARCH_ORBIT_STEP_DEGREES;
  }
  function resolveMusicSearchResultOpacity(angle) {
    const edgeOpacity = angle < MUSIC_SEARCH_ORBIT_START_DEGREES
      ? clampUnit(
        (angle - MUSIC_SEARCH_ORBIT_OVERSCAN_MIN_ANGLE) /
          MUSIC_SEARCH_ORBIT_STEP_DEGREES,
      )
      : angle > MUSIC_SEARCH_ORBIT_BOTTOM_ANGLE
      ? clampUnit(
        (MUSIC_SEARCH_ORBIT_OVERSCAN_MAX_ANGLE - angle) /
          MUSIC_SEARCH_ORBIT_STEP_DEGREES,
      )
      : 1;
    const queryOcclusion = clampUnit(
      Math.abs(angle - MUSIC_SEARCH_ORBIT_QUERY_ANGLE) /
        (MUSIC_SEARCH_ORBIT_STEP_DEGREES / 2),
    );
    return edgeOpacity * queryOcclusion;
  }
  function resolveMusicSearchResultBlur(angle) {
    let edgeBlur = 0;
    const upperSoftAngle = MUSIC_SEARCH_ORBIT_START_DEGREES +
      MUSIC_SEARCH_ORBIT_STEP_DEGREES;
    if (angle <= upperSoftAngle) {
      edgeBlur = 0.6 +
        clampUnit((upperSoftAngle - angle) / MUSIC_SEARCH_ORBIT_STEP_DEGREES) *
          1.2;
    } else if (angle < MUSIC_SEARCH_ORBIT_SELECTED_ANGLE) {
      edgeBlur = clampUnit(
        (MUSIC_SEARCH_ORBIT_SELECTED_ANGLE - angle) /
          MUSIC_SEARCH_ORBIT_STEP_DEGREES,
      ) * 0.6;
    } else if (angle >= MUSIC_SEARCH_ORBIT_QUERY_ANGLE) {
      edgeBlur = clampUnit(
        (angle - MUSIC_SEARCH_ORBIT_QUERY_ANGLE) /
          (MUSIC_SEARCH_ORBIT_BOTTOM_ANGLE - MUSIC_SEARCH_ORBIT_QUERY_ANGLE),
      ) * 1.8;
    }
    const queryOcclusion = 1 -
      clampUnit(
        Math.abs(angle - MUSIC_SEARCH_ORBIT_QUERY_ANGLE) /
          (MUSIC_SEARCH_ORBIT_STEP_DEGREES / 2),
      );
    return Math.round(Math.max(edgeBlur, queryOcclusion * 2.2) * 1000) / 1000;
  }
  function resolveMusicSearchLabelTilt(angle) {
    if (angle <= -90) {
      return -30 + (angle + 90) * 25 / 45;
    }
    if (angle < MUSIC_SEARCH_ORBIT_SELECTED_ANGLE) {
      return -8 + (angle - MUSIC_SEARCH_ORBIT_SELECTED_ANGLE) * 22 / 45;
    }
    if (angle < 0) {
      return angle * 8 / 45;
    }
    return 0;
  }
  function resolveMusicSearchOrbitSlots(resultCount, rotationDegrees) {
    const rotation = clampMusicSearchOrbitRotation(
      rotationDegrees,
      resultCount,
    );
    const selectedIndex = resolveMusicSearchOrbitSelectedIndex(
      resultCount,
      rotation,
    );
    return Array.from(
      { length: Math.max(0, resultCount) },
      (_, queuePosition) => {
        const index = resolveMusicSearchResultIndex(queuePosition, resultCount);
        const logicalPosition = queuePosition +
          rotation / MUSIC_SEARCH_ORBIT_STEP_DEGREES;
        const angle = resolveMusicSearchResultAngle(logicalPosition);
        const opacity = resolveMusicSearchResultOpacity(angle);
        return {
          kind: "result",
          index,
          visibleOrder: (angle - MUSIC_SEARCH_ORBIT_START_DEGREES) /
            MUSIC_SEARCH_ORBIT_STEP_DEGREES,
          angle,
          labelTilt: resolveMusicSearchLabelTilt(angle),
          edgeBlur: resolveMusicSearchResultBlur(angle),
          opacity,
          radiusRatio: 1,
          selected: index === selectedIndex,
        };
      },
    ).filter((slot) => slot.opacity > 0);
  }
  function resolveMusicSearchOrbitLayout(resultCount, rotationDegrees) {
    const query = {
      kind: "query",
      index: null,
      visibleOrder: MUSIC_SEARCH_ORBIT_QUERY_ORDER,
      angle: MUSIC_SEARCH_ORBIT_QUERY_ANGLE,
      labelTilt: MUSIC_SEARCH_ORBIT_LABEL_TILTS[MUSIC_SEARCH_ORBIT_QUERY_ORDER],
      edgeBlur: MUSIC_SEARCH_ORBIT_EDGE_BLURS[MUSIC_SEARCH_ORBIT_QUERY_ORDER],
      opacity: 1,
      radiusRatio: 1,
      selected: false,
    };
    const results = resolveMusicSearchOrbitSlots(resultCount, rotationDegrees);
    return {
      items: [...results, query].sort((left, right) =>
        left.angle - right.angle || (left.kind === "query" ? 1 : -1)
      ),
      query,
      results,
    };
  }

  // The model above retains Gift's angles, slot ordering, occlusion, momentum and thresholds.
  // This adapter changes only React/HTMLAudio ownership to the native Android MediaSession bridge.
  function init(
    {
      root,
      input,
      results,
      dot,
      onQuery,
      onSearch,
      onSelect,
      onClose = () => {},
    },
  ) {
    const doc = root.ownerDocument;
    const win = doc.defaultView;
    const removers = [];
    let opened = false;
    let destroyed = false;
    let tracks = [];
    let trackKey = "";
    let resultOrder = "";
    let rotation = 0;
    let wheelAccumulation = 0;
    let drag = null;
    let suppressSelection = false;
    let debounceTimer = 0;
    let composing = false;
    let query = input.value || "";
    let lastSubmitted = null;
    let focusFrame = 0;
    const rows = new Map();
    const rowParts = new Map();
    const form = input.closest("form") || doc.createElement("form");
    const querySlot = doc.createElement("li");
    const queryRow = doc.createElement("div");
    const caretTrack = doc.createElement("span");
    const caretText = doc.createElement("span");
    const caret = doc.createElement("span");
    const queue = doc.createElement("ol");
    root.classList.add("music-search-panel");
    root.hidden = true;
    results.classList.add("music-search-dial");
    results.setAttribute("role", "group");
    results.setAttribute(
      "aria-label",
      "搜索结果星盘，可拖拽、滚轮或方向键旋转查看更多歌曲",
    );
    queue.className = "music-search-queue";
    queue.setAttribute("aria-label", "搜索输入与结果");
    querySlot.dataset.kind = "query";
    querySlot.className = "music-search-slot music-search-query-slot";
    form.classList.add("music-search-queue-control");
    form.dataset.kind = "query";
    queryRow.className = "music-search-row";
    input.classList.add("music-search-queue-title");
    input.type = "search";
    input.maxLength = 80;
    input.autocomplete = "off";
    input.setAttribute("aria-label", "歌曲、歌手或专辑");
    if (!input.placeholder) input.placeholder = "歌曲、歌手或专辑";
    caretTrack.className =
      "music-search-retro-caret-track music-search-queue-title";
    caretTrack.setAttribute("aria-hidden", "true");
    caret.className = "music-search-retro-caret";
    caretTrack.append(caretText, caret);
    queryRow.append(input, caretTrack);
    form.replaceChildren(queryRow);
    querySlot.append(form);
    queue.append(querySlot);
    results.replaceChildren(queue);
    root.append(results);

    function listen(target, name, fn, options) {
      target.addEventListener(name, fn, options);
      removers.push(() => target.removeEventListener(name, fn, options));
    }
    function caretMode(focused = doc.activeElement === input) {
      caretText.textContent = input.value;
      queryRow.dataset.caretMode = resolveMusicSearchCaretMode(
        focused,
        composing,
        input.selectionStart,
        input.selectionEnd,
        input.value.length,
      );
    }
    function placeSlot(element, slot) {
      element.style.setProperty(
        "--music-search-item-angle",
        `${slot.angle}deg`,
      );
      element.style.setProperty(
        "--music-search-label-tilt",
        `${slot.labelTilt}deg`,
      );
      element.style.setProperty(
        "--music-search-edge-blur",
        `${slot.edgeBlur}px`,
      );
      element.style.setProperty("--music-search-item-opacity", slot.opacity);
      element.style.setProperty(
        "--music-search-item-radius",
        `calc(var(--music-search-radius) * ${slot.radiusRatio})`,
      );
    }
    function position() {
      if (!opened || destroyed) return;
      const origin = dot.getBoundingClientRect();
      const bounds = root.getBoundingClientRect();
      root.style.setProperty(
        "--music-search-origin-left",
        `${origin.left + origin.width / 2 - bounds.left}px`,
      );
      root.style.setProperty(
        "--music-search-origin-bottom",
        `${bounds.height - (origin.top + origin.height / 2 - bounds.top)}px`,
      );
    }
    function layout() {
      const slots = resolveMusicSearchOrbitLayout(tracks.length, rotation);
      placeSlot(querySlot, slots.query);
      const visible = new Set(slots.results.map((slot) => slot.index));
      for (const [index, row] of rows) {
        row.hidden = !visible.has(index);
        row.querySelector("button").tabIndex = row.hidden ? -1 : 0;
      }
      for (const slot of slots.results) {
        const row = rows.get(slot.index);
        if (!row) continue;
        placeSlot(row, slot);
        const button = row.querySelector("button");
        if (slot.selected) button.setAttribute("aria-current", "true");
        else button.removeAttribute("aria-current");
      }
      results.dataset.canRotate = String(tracks.length > 1);
      results.tabIndex = tracks.length > 1 ? 0 : -1;
    }
    function updateRows(nextTracks) {
      tracks = nextTracks;
      tracks.forEach((track, index) => {
        const row = rows.get(index);
        const { button, name, meta } = rowParts.get(index);
        row.dataset.source = track.cached ? "local" : "online";
        const accent =
          Array.isArray(track.accent) && track.accent.length === 3 &&
            track.accent.every(Number.isFinite)
            ? track.accent.map((value) =>
              Math.round(Math.min(255, Math.max(0, value)))
            ).join(" ")
            : "";
        row.style.setProperty("--music-result-accent-rgb", accent);
        name.textContent = track.name;
        const artists = Array.isArray(track.artists)
          ? track.artists.join(" / ")
          : track.artists;
        meta.textContent = `· ${artists || "未知音乐人"}`;
        button.setAttribute(
          "aria-label",
          `播放 ${track.name}，${artists || "未知音乐人"}${
            track.cached ? "（本地缓存）" : ""
          }`,
        );
      });
    }
    function refreshRows(nextTracks) {
      rows.forEach((row) => row.remove());
      rows.clear();
      rowParts.clear();
      nextTracks.forEach((_track, index) => {
        const row = doc.createElement("li");
        row.className = "music-search-slot";
        row.dataset.kind = "result";
        const button = doc.createElement("button");
        button.type = "button";
        button.className = "music-search-queue-control";
        button.dataset.kind = "result";
        const title = doc.createElement("strong");
        title.className = "music-search-queue-title music-search-result-line";
        const name = doc.createTextNode("");
        const meta = doc.createElement("span");
        meta.className = "music-search-queue-meta music-search-result-meta";
        title.append(name, meta);
        button.append(title);
        button.onclick = (event) => {
          if (
            (suppressSelection && event.detail !== 0) || !opened || destroyed ||
            rows.get(index) !== row
          ) return;
          onSelect(tracks[index]);
        };
        row.append(button);
        queue.append(row);
        rows.set(index, row);
        rowParts.set(index, { button, name, meta });
      });
      updateRows(nextTracks);
      rotation = resolveMusicSearchOrbitInitialRotation(tracks.length);
      layout();
    }
    function completeDrag(pointerId, cancelled = false) {
      if (!drag || drag.pointerId !== pointerId) return;
      const completed = drag;
      drag = null;
      suppressSelection = completed.moved || cancelled;
      if (completed.moved) {
        rotation = resolveMusicSearchOrbitReleaseRotation(
          completed.rotation,
          cancelled ? 0 : completed.velocity,
          tracks.length,
        );
      }
      root.dataset.dragging = "false";
      if (root.hasPointerCapture(pointerId)) {
        root.releasePointerCapture(pointerId);
      }
      layout();
    }
    function cancelDrag() {
      if (drag) completeDrag(drag.pointerId, true);
      drag = null;
      root.dataset.dragging = "false";
    }
    function submit(force = false) {
      clearTimeout(debounceTimer);
      if (destroyed || !opened || composing) return;
      const next = input.value.trim();
      if (!force && next === lastSubmitted) return;
      lastSubmitted = next;
      wheelAccumulation = 0;
      rotation = resolveMusicSearchOrbitInitialRotation(tracks.length);
      layout();
      onSearch(next);
    }
    function changed() {
      query = input.value;
      caretMode();
      onQuery(query);
      clearTimeout(debounceTimer);
      if (!composing) debounceTimer = setTimeout(() => submit(), 220);
    }
    function step(direction) {
      wheelAccumulation = 0;
      rotation = snapMusicSearchOrbitRotation(
        rotation - direction * MUSIC_SEARCH_ORBIT_STEP_DEGREES,
        tracks.length,
      );
      layout();
    }
    listen(input, "input", changed);
    listen(input, "focus", () => caretMode(true));
    listen(input, "blur", () => {
      composing = false;
      caretMode(false);
    });
    listen(input, "select", () => caretMode());
    listen(input, "keyup", () => caretMode());
    listen(input, "keydown", (event) => {
      // The input method owns Enter until its candidate text is committed.
      if (event.key !== "Enter" || composing || event.isComposing) return;
      event.preventDefault();
      input.blur();
      submit(true);
    });
    listen(input, "compositionstart", () => {
      composing = true;
      clearTimeout(debounceTimer);
      caretMode();
    });
    listen(input, "compositionend", () => {
      composing = false;
      changed();
    });
    listen(form, "submit", (event) => {
      event.preventDefault();
      if (!composing) {
        input.blur();
        submit(true);
      }
    });
    listen(root, "keydown", (event) => {
      if (
        event.key === "Escape" && opened && !composing && !event.isComposing
      ) {
        event.preventDefault();
        clearTimeout(debounceTimer);
        cancelDrag();
        onClose();
        return;
      }
      const direction = resolveMusicSearchOrbitKeyDirection(
        event.key,
        event.target === results,
      );
      if (direction) {
        event.preventDefault();
        step(direction);
      }
    });
    listen(root, "wheel", (event) => {
      if (!opened || tracks.length <= 1) return;
      event.preventDefault();
      const next = accumulateMusicSearchWheel(
        wheelAccumulation,
        event.deltaX,
        event.deltaY,
      );
      wheelAccumulation = next.accumulated;
      if (next.direction) step(next.direction);
    }, { passive: false });
    listen(root, "pointerdown", (event) => {
      if (!opened || !event.isPrimary || event.button !== 0 || drag) return;
      const target = event.target instanceof win.Element ? event.target : root;
      const bounds = dot.getBoundingClientRect();
      const centerX = bounds.left + bounds.width / 2;
      const centerY = bounds.top + bounds.height / 2;
      wheelAccumulation = 0;
      suppressSelection = false;
      drag = {
        pointerId: event.pointerId,
        startX: event.clientX,
        startY: event.clientY,
        centerX,
        centerY,
        lastAngle: Math.atan2(event.clientY - centerY, event.clientX - centerX),
        lastX: event.clientX,
        lastY: event.clientY,
        accumulated: 0,
        startRotation: rotation,
        rotation,
        velocity: 0,
        lastTime: event.timeStamp,
        pointerType: event.pointerType,
        editable: target.closest("input"),
        moved: false,
      };
      if (!target.closest("input, button")) {
        root.setPointerCapture(event.pointerId);
      }
    });
    listen(root, "pointermove", (event) => {
      if (!drag || drag.pointerId !== event.pointerId) return;
      const angle = Math.atan2(
        event.clientY - drag.centerY,
        event.clientX - drag.centerX,
      );
      drag.accumulated += resolveMusicSearchOrbitPointerDelta(
        drag.lastAngle,
        angle,
        event.clientX - drag.lastX,
        event.clientY - drag.lastY,
      );
      drag.lastAngle = angle;
      drag.lastX = event.clientX;
      drag.lastY = event.clientY;
      if (!drag.moved) {
        const distance = Math.hypot(
          event.clientX - drag.startX,
          event.clientY - drag.startY,
        );
        if (!isMusicSearchOrbitDrag(distance, drag.pointerType)) return;
        drag.moved = true;
        suppressSelection = true;
        drag.editable?.blur();
        root.dataset.dragging = "true";
        if (!root.hasPointerCapture(event.pointerId)) {
          root.setPointerCapture(event.pointerId);
        }
      }
      event.preventDefault();
      const next = resolveMusicSearchOrbitRotation(
        drag.startRotation,
        drag.accumulated,
        tracks.length,
      );
      const elapsed = Math.max(8, event.timeStamp - drag.lastTime);
      const instantaneousVelocity = (next - drag.rotation) / elapsed;
      drag.velocity = drag.velocity * .68 + instantaneousVelocity * .32;
      drag.lastTime = event.timeStamp;
      drag.rotation = next;
      rotation = next;
      layout();
    });
    for (const type of ["pointerup", "pointercancel", "lostpointercapture"]) {
      listen(
        win,
        type,
        (event) => completeDrag(event.pointerId, type !== "pointerup"),
        true,
      );
    }
    listen(win, "blur", cancelDrag);
    listen(win, "resize", position);
    const resize = new win.ResizeObserver(position);
    resize.observe(root);
    resize.observe(dot);
    layout();
    caretMode();

    return {
      setOpen(value) {
        if (destroyed || opened === Boolean(value)) return;
        opened = Boolean(value);
        root.hidden = !opened;
        root.dataset.open = String(opened);
        clearTimeout(debounceTimer);
        cancelAnimationFrame(focusFrame);
        cancelDrag();
        wheelAccumulation = 0;
        if (!opened) {
          input.blur();
          return;
        }
        rotation = resolveMusicSearchOrbitInitialRotation(tracks.length);
        layout();
        position();
        focusFrame = requestAnimationFrame(() => {
          if (opened && !destroyed) {
            input.focus({ preventScroll: true });
            caretMode();
          }
        });
        // Empty search resolves SmartisaxMusic's own local catalogue. It never reads Gift's OPFS.
        if (!input.value.trim()) submit(true);
      },
      render(next) {
        if (destroyed) return;
        root.dataset.searching = String(Boolean(next.searching));
        let queryChanged = false;
        if (
          typeof next.query === "string" &&
          (!opened || doc.activeElement !== input)
        ) {
          queryChanged = query.trim() !== next.query.trim();
          query = next.query;
          if (input.value !== query) input.value = query;
          caretMode();
        }
        const nextTracks = Array.isArray(next.results) ? next.results : [];
        const key = JSON.stringify(nextTracks);
        if (key !== trackKey) {
          trackKey = key;
          const order = JSON.stringify(nextTracks.map((track) => track.id));
          if (order !== resultOrder) {
            resultOrder = order;
            cancelDrag();
            refreshRows(nextTracks);
          } else {
            // Cached cover palettes arrive independently of the user's dial gesture.
            // Keep the same controls, rotation and pointer capture for metadata-only updates.
            updateRows(nextTracks);
          }
        }
        if (queryChanged) {
          cancelDrag();
          rotation = resolveMusicSearchOrbitInitialRotation(tracks.length);
          layout();
        }
        if (opened) position();
      },
      destroy() {
        destroyed = true;
        clearTimeout(debounceTimer);
        cancelAnimationFrame(focusFrame);
        cancelDrag();
        removers.forEach((remove) => remove());
        resize.disconnect();
        rows.clear();
        rowParts.clear();
      },
    };
  }

  global.SmartisaxSearchOrbit = {
    init,
    accumulateMusicSearchWheel,
    isMusicSearchOrbitDrag,
    resolveMusicSearchCaretMode,
    resolveMusicSearchDotMotion,
    resolveMusicSearchOrbitKeyDirection,
    resolveMusicSearchOrbitInitialRotation,
    resolveMusicSearchOrbitLayout,
    resolveMusicSearchOrbitPointerDelta,
    resolveMusicSearchOrbitReleaseRotation,
    resolveMusicSearchOrbitRotation,
    resolveMusicSearchOrbitSelectedIndex,
    resolveMusicSearchOrbitSlots,
    snapMusicSearchOrbitRotation,
  };
})(globalThis);
