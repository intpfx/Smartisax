// Gift MusicMoonControl.tsx interaction port; standalone Android player owns no exit gesture.
(function (global) {
  function unwrap(current, previous) {
    let delta = current - previous;
    while (delta > Math.PI) delta -= Math.PI * 2;
    while (delta < -Math.PI) delta += Math.PI * 2;
    return delta;
  }
  function seek(startFraction, radians) {
    return Math.min(1, Math.max(0, startFraction + radians / (Math.PI * 2)));
  }
  function init(
    {
      element,
      getState,
      getGeometry,
      onToggle,
      onSurfaceToggle,
      onSeek,
      onFluidTap,
      onScrubbingChange = () => {},
      onHoldState = () => {},
    },
  ) {
    const removers = [];
    let pointer = null,
      suppressClick = false,
      holdTimer = 0,
      completionTimer = 0;
    function listen(type, handler) {
      element.addEventListener(type, handler);
      removers.push(() => element.removeEventListener(type, handler));
    }
    function finish(event) {
      if (!pointer || event.pointerId !== pointer.id) return;
      const state = getState();
      const completed = pointer;
      clearTimeout(holdTimer);
      pointer = null;
      suppressClick = true;
      if (completed.scrubbing) {
        // A delivered move may be coalesced or predicted beyond the physical release point.
        // Commit the actual endpoint using the same frozen gesture geometry and time origin.
        if (!completed.held && completed.duration > 0) {
          const angle = Math.atan2(
            event.clientY - completed.centerY,
            event.clientX - completed.centerX,
          );
          const finalDelta = unwrap(angle, completed.lastAngle);
          if (finalDelta !== 0) {
            onSeek(
              seek(completed.startTime / completed.duration, completed.accumulated + finalDelta) *
                completed.duration,
            );
          }
        }
        onScrubbingChange(false);
      }
      if (!completed.held && !completed.moved) {
        onHoldState("idle");
        if (state.surface === "fluid") {
          onFluidTap({ clientX: event.clientX, clientY: event.clientY });
        }
        onToggle();
      }
      if (element.hasPointerCapture(event.pointerId)) {
        element.releasePointerCapture(event.pointerId);
      }
    }
    listen("pointerdown", (event) => {
      if (event.isPrimary === false || event.button !== 0 || pointer) return;
      suppressClick = false;
      clearTimeout(holdTimer);
      clearTimeout(completionTimer);
      const geometry = getGeometry();
      const state = getState();
      pointer = {
        id: event.pointerId,
        held: false,
        moved: false,
        scrubbing: false,
        centerX: geometry.centerX,
        centerY: geometry.centerY,
        lastAngle: Math.atan2(
          event.clientY - geometry.centerY,
          event.clientX - geometry.centerX,
        ),
        accumulated: 0,
        startTime: state.currentTime,
        duration: state.duration,
      };
      onHoldState(getState().hasArtwork ? "holding" : "idle");
      holdTimer = setTimeout(() => {
        if (!pointer) return;
        pointer.held = true;
        suppressClick = true;
        if (getState().hasArtwork) {
          onHoldState("complete");
          onSurfaceToggle();
        }
        completionTimer = setTimeout(() => onHoldState("idle"), 460);
      }, 520);
      element.setPointerCapture(event.pointerId);
    });
    listen("pointermove", (event) => {
      if (!pointer || event.pointerId !== pointer.id || pointer.held) return;
      const angle = Math.atan2(
        event.clientY - pointer.centerY,
        event.clientX - pointer.centerX,
      );
      pointer.accumulated += unwrap(angle, pointer.lastAngle);
      pointer.lastAngle = angle;
      if (!pointer.moved && Math.abs(pointer.accumulated) > .025) {
        pointer.moved = true;
        clearTimeout(holdTimer);
        onHoldState("idle");
        if (pointer.duration > 0) {
          pointer.scrubbing = true;
          onScrubbingChange(true);
        }
      }
      if (pointer.moved && pointer.duration > 0) {
        event.preventDefault();
        onSeek(
          seek(pointer.startTime / pointer.duration, pointer.accumulated) *
            pointer.duration,
        );
      }
    });
    listen("pointerup", finish);
    for (const type of ["pointercancel", "lostpointercapture"]) {
      listen(type, (event) => {
        if (pointer?.id === event.pointerId) {
          cancel();
        }
      });
    }
    listen("contextmenu", (event) => event.preventDefault());
    listen("click", (event) => {
      if (suppressClick && event.detail !== 0) {
        suppressClick = false;
        event.preventDefault();
        return;
      }
      onToggle();
    });
    function cancel() {
      clearTimeout(holdTimer);
      clearTimeout(completionTimer);
      const cancelled = pointer;
      pointer = null;
      suppressClick = true;
      if (cancelled?.scrubbing) onScrubbingChange(false);
      if (cancelled && element.hasPointerCapture(cancelled.id)) {
        element.releasePointerCapture(cancelled.id);
      }
      onHoldState("idle");
    }
    return {
      cancel,
      destroy() {
        cancel();
        removers.forEach((remove) => remove());
      },
    };
  }
  global.SmartisaxMoonGesture = { init, unwrap, seek };
})(globalThis);
