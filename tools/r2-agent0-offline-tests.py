#!/usr/bin/env python3
"""Offline contract checks for Smartisax Agent v0.agent0-vision-loop."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "apps" / "SmartisaxShell" / "src" / "com" / "smartisax" / "browser"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"error: {message}")


def collect_contract_failure(condition: bool, message: str, failures: list[str]) -> None:
    if not condition:
        failures.append(message)


def require_contracts(failures: list[str]) -> None:
    if failures:
        raise SystemExit(
            "error: v0.agent0.16 Shell regression contracts missing:\n"
            + "\n".join(f"- {failure}" for failure in failures)
        )


def matching_brace(text: str, opening: int) -> int:
    """Return the matching brace while ignoring strings and comments."""
    require(opening >= 0 and text[opening] == "{", "missing opening brace")
    depth = 0
    quote = ""
    escaped = False
    line_comment = False
    block_comment = False
    index = opening
    while index < len(text):
        char = text[index]
        following = text[index + 1] if index + 1 < len(text) else ""
        if line_comment:
            if char == "\n":
                line_comment = False
        elif block_comment:
            if char == "*" and following == "/":
                block_comment = False
                index += 1
        elif quote:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == quote:
                quote = ""
        elif char in {"'", '"', "`"}:
            quote = char
        elif char == "/" and following == "/":
            line_comment = True
            index += 1
        elif char == "/" and following == "*":
            block_comment = True
            index += 1
        elif char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return index
        index += 1
    raise SystemExit("error: unclosed source block")


def extract_block_after(text: str, start: int) -> str:
    opening = text.find("{", start)
    require(opening >= 0, "missing source block")
    return text[opening + 1 : matching_brace(text, opening)]


def function_body(text: str, name: str) -> str:
    match = re.search(rf"\bfunction\s+{re.escape(name)}\s*\(", text)
    return extract_block_after(text, match.start()) if match else ""


def method_body(text: str, name: str) -> str:
    match = re.search(rf"\b(?:void|boolean|int|long|String)\s+{re.escape(name)}\s*\(", text)
    return extract_block_after(text, match.start()) if match else ""


def event_listener_body(text: str, event_name: str) -> str:
    match = re.search(
        rf"(?:document|window)\.addEventListener\(\s*['\"]{re.escape(event_name)}['\"]",
        text,
    )
    return extract_block_after(text, match.start()) if match else ""


def css_rules(css: str, selector: str) -> list[str]:
    """Return declaration blocks for an exact selector, never a global substring."""
    rules: list[str] = []
    position = 0
    while True:
        opening = css.find("{", position)
        if opening < 0:
            return rules
        header_start = max(css.rfind("}", 0, opening), css.rfind("{", 0, opening)) + 1
        header = css[header_start:opening].strip()
        closing = matching_brace(css, opening)
        if not header.startswith("@") and selector in {part.strip() for part in header.split(",")}:
            rules.append(css[opening + 1 : closing])
        position = closing + 1


def css_media_blocks(css: str, query: str) -> list[str]:
    blocks: list[str] = []
    position = 0
    while True:
        start = css.find(query, position)
        if start < 0:
            return blocks
        opening = css.find("{", start)
        if opening < 0:
            return blocks
        blocks.append(css[opening + 1 : matching_brace(css, opening)])
        position = opening + 1


def has_change_gate(body: str, render_name: str) -> bool:
    """A status refresh must return before its renderer when equality holds."""
    gate = re.search(r"if\s*\(\s*!\s*statusChanged\s*\([\s\S]*?\)\s*\)\s*\{?\s*return\s*;", body)
    render = body.find(f"{render_name}(")
    return bool(gate and render >= 0 and gate.start() < render)


def has_scoped_change_only_rendering(shell_ts: str) -> bool:
    scopes = (
        ("refreshThemeStatus", "renderThemeStatus"),
        ("refreshQuickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "renderPortal"),
        ("refreshAgentStatus", "renderAgent"),
        ("refreshWirelessStatus", "renderWirelessStatus"),
    )
    return all(has_change_gate(function_body(shell_ts, refresh), render) for refresh, render in scopes)


def has_deferred_refresh_flow(shell_ts: str) -> bool:
    scheduler = function_body(shell_ts, "scheduleStatusRefresh")
    action = function_body(shell_ts, "runAction")
    finish_drag = function_body(shell_ts, "finishDrag")
    scheduled = (
        "pendingStatusRefresh = true" in scheduler
        and "setTimeout" in scheduler
        and "LIFECYCLE_REFRESH_DEBOUNCE_MS" in scheduler
    )
    deferred = "isBusy || isDockDragging()" in scheduler and "flushPendingStatusRefresh" in scheduler
    action_flush = action.find("flushPendingStatusRefresh()") > action.find("setBusy(false)") >= 0
    drag_flush = finish_drag.find("flushPendingStatusRefresh()") > finish_drag.find("is-dragging\")") >= 0
    return scheduled and deferred and action_flush and drag_flush


def has_running_polling(shell_ts: str) -> bool:
    start = function_body(shell_ts, "startStatusPolling")
    stop = function_body(shell_ts, "stopStatusPolling")
    agent_guard = re.search(r"if\s*\(\s*agentStatus\.running\s*\)[\s\S]{0,240}?setInterval", start)
    portal_guard = re.search(r"if\s*\(\s*portalStatus\.running\s*\)[\s\S]{0,240}?setInterval", start)
    teardown = all(token in stop for token in ("clearInterval(agentPollId)", "clearInterval(portalPollId)"))
    return bool(agent_guard and portal_guard and teardown)


def has_visibility_polling_wiring(shell_ts: str) -> bool:
    visibility = event_listener_body(shell_ts, "visibilitychange")
    hidden_stop = re.search(r"if\s*\(\s*document\.hidden\s*\)[\s\S]*?stopStatusPolling\s*\(", visibility)
    visible_start = "startStatusPolling()" in visibility and "document.hidden" in visibility
    return bool(hidden_stop and visible_start)


def has_lifecycle_dispatch(shell_activity: str) -> bool:
    resume = method_body(shell_activity, "onResume")
    focus = method_body(shell_activity, "onWindowFocusChanged")
    dispatch = method_body(shell_activity, "dispatchShellLifecycleEvent")
    focus_gate = re.search(r"if\s*\([^)]*hasFocus[^)]*\)[\s\S]*?dispatchShellLifecycleEvent\s*\(", focus)
    dispatches_resume = "dispatchShellLifecycleEvent()" in resume
    shell_only = '"smartisax:resume"' in dispatch and "isShellUrl(webView.getUrl())" in dispatch
    return bool(dispatches_resume and focus_gate and shell_only)


def has_raf_drag_batching(shell_ts: str) -> bool:
    scheduler = function_body(shell_ts, "scheduleDragUpdate")
    cancel = function_body(shell_ts, "cancelPendingDragFrame")
    finish_drag = function_body(shell_ts, "finishDrag")
    pointer_finish = function_body(shell_ts, "finish")
    touch_finish = function_body(shell_ts, "touchFinish")
    scheduled_update = "requestAnimationFrame" in scheduler and "updateDrag(" in scheduler
    cancellation = "cancelAnimationFrame" in cancel and "dragAnimationFrame" in cancel
    completion = (
        "cancelPendingDragFrame()" in finish_drag
        and "finishDrag()" in pointer_finish
        and "finishDrag()" in touch_finish
        and '"pointercancel", finish' in shell_ts
        and '"touchcancel", touchFinish' in shell_ts
    )
    return scheduled_update and cancellation and completion


def has_dock_css_contract(shell_css: str) -> bool:
    dragging = css_rules(shell_css, ".map-home.is-dragging .tool-dock")
    expanded = css_rules(shell_css, '.map-home[data-dock-snap="expanded"] .tool-dock')
    return all("backdrop-filter: none" in rule for rule in (dragging + expanded)) and bool(dragging and expanded)


def has_brightness_css_contract(shell_css: str) -> bool:
    brightness = css_rules(shell_css, ".quick-brightness")
    labels = css_rules(shell_css, ".quick-brightness-label")
    narrow = css_media_blocks(shell_css, "@media (max-width: 360px)")
    base_layout = any("grid-template-columns: max-content minmax(96px, 1fr) max-content" in rule for rule in brightness)
    labels_unclipped = bool(labels) and all("text-overflow" not in rule and "overflow: hidden" not in rule for rule in labels)
    narrow_layout = any(
        any("grid-template-columns: minmax(0, 1fr) max-content" in rule for rule in css_rules(block, ".quick-brightness"))
        for block in narrow
    )
    return base_layout and labels_unclipped and narrow_layout


def has_camera_truth_only(shell_bridge: str) -> bool:
    source = re.sub(r"//.*?$|/\*[\s\S]*?\*/", "", shell_bridge, flags=re.MULTILINE)
    aliases = {"torch_state"}
    aliases.update(
        match.group(1)
        for match in re.finditer(
            r"\b([A-Za-z_$][\w$]*)\s*=\s*['\"]torch_state['\"]",
            source,
            flags=re.IGNORECASE,
        )
        if "torch" in match.group(1).lower()
    )
    write_call = re.compile(r"\b(?:put|write|set|insert|update|save|store)[A-Za-z_$\d]*\s*\(", re.IGNORECASE)
    torch_write = False
    for alias in aliases:
        for match in re.finditer(rf"\b{re.escape(alias)}\b|['\"]{re.escape(alias)}['\"]", source):
            statement_start = max(source.rfind(";", 0, match.start()), source.rfind("{", 0, match.start())) + 1
            statement_end = source.find(";", match.end())
            statement = source[statement_start : statement_end if statement_end >= 0 else len(source)]
            if write_call.search(statement):
                torch_write = True
                break
        if torch_write:
            break
    callback = method_body(source, "onTorchModeChanged")
    callback_truth = "torchEnabled = enabled" in callback and "CameraManager.TorchCallback" in source
    return not torch_write and callback_truth


def run_contract_helper_self_tests() -> None:
    scoped_bad = "".join(f"function {name}() {{ statusChanged(a, b); {render}(); }}" for name, render in (
        ("refreshThemeStatus", "renderThemeStatus"), ("refreshQuickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "renderPortal"), ("refreshAgentStatus", "renderAgent"),
        ("refreshWirelessStatus", "renderWirelessStatus"),
    ))
    scoped_good = "".join(f"function {name}() {{ if (!statusChanged(a, b)) return; {render}(); }}" for name, render in (
        ("refreshThemeStatus", "renderThemeStatus"), ("refreshQuickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "renderPortal"), ("refreshAgentStatus", "renderAgent"),
        ("refreshWirelessStatus", "renderWirelessStatus"),
    ))
    require(not has_scoped_change_only_rendering(scoped_bad), "self-test: marker-only scoped render accepted")
    require(has_scoped_change_only_rendering(scoped_good), "self-test: gated scoped render rejected")

    deferred_bad = """
function scheduleStatusRefresh() { pendingStatusRefresh = true; }
function runAction() { setBusy(false); }
function finishDrag() { root.classList.remove("is-dragging"); }
"""
    deferred_good = """
function scheduleStatusRefresh() { pendingStatusRefresh = true; if (isBusy || isDockDragging()) { return; } setTimeout(flushPendingStatusRefresh, LIFECYCLE_REFRESH_DEBOUNCE_MS); flushPendingStatusRefresh(); }
function runAction() { setBusy(false); flushPendingStatusRefresh(); }
function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
"""
    require(not has_deferred_refresh_flow(deferred_bad), "self-test: dead debounce markers accepted")
    require(has_deferred_refresh_flow(deferred_good), "self-test: deferred refresh flow rejected")

    polling_bad = """
function startStatusPolling() { agentStatus.running; portalStatus.running; setInterval(poll, 1000); }
function stopStatusPolling() { clearInterval(agentPollId); }
document.addEventListener("visibilitychange", () => { startStatusPolling(); });
"""
    polling_good = """
function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(pollAgent, 1000); } if (portalStatus.running) { portalPollId = setInterval(pollPortal, 2000); } }
function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
document.addEventListener("visibilitychange", () => { if (document.hidden) { stopStatusPolling(); } else { startStatusPolling(); } });
"""
    require(not (has_running_polling(polling_bad) and has_visibility_polling_wiring(polling_bad)), "self-test: unguarded polling accepted")
    require(has_running_polling(polling_good) and has_visibility_polling_wiring(polling_good), "self-test: guarded polling rejected")

    lifecycle_bad = """
void onResume() { dispatchShellLifecycleEvent(); }
void onWindowFocusChanged(boolean hasFocus) { dispatchShellLifecycleEvent(); }
void dispatchShellLifecycleEvent() { String marker = "smartisax:resume"; }
"""
    lifecycle_good = """
void onResume() { dispatchShellLifecycleEvent(); }
void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { dispatchShellLifecycleEvent(); } }
void dispatchShellLifecycleEvent() { if (isShellUrl(webView.getUrl())) { webView.evaluateJavascript("smartisax:resume", null); } }
"""
    require(not has_lifecycle_dispatch(lifecycle_bad), "self-test: unfocused lifecycle dispatch accepted")
    require(has_lifecycle_dispatch(lifecycle_good), "self-test: focused lifecycle dispatch rejected")

    raf_bad = """
function scheduleDragUpdate() { requestAnimationFrame(() => {}); }
function cancelPendingDragFrame() { cancelAnimationFrame(dragAnimationFrame); }
function finishDrag() {}
function finish() { finishDrag(); }
function touchFinish() { finishDrag(); }
window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
"""
    raf_good = """
function scheduleDragUpdate() { requestAnimationFrame(() => updateDrag(42)); }
function cancelPendingDragFrame() { cancelAnimationFrame(dragAnimationFrame); }
function finishDrag() { cancelPendingDragFrame(); }
function finish() { finishDrag(); }
function touchFinish() { finishDrag(); }
window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
"""
    require(not has_raf_drag_batching(raf_bad), "self-test: unused RAF callback accepted")
    require(has_raf_drag_batching(raf_good), "self-test: RAF completion cancellation rejected")

    css_bad = """
.map-home.is-dragging .tool-dock { transition: none; }
.map-home[data-dock-snap="expanded"] .tool-dock { max-height: 100dvh; }
.somewhere { backdrop-filter: none; grid-template-columns: max-content minmax(96px, 1fr) max-content; }
.quick-brightness-label { overflow: hidden; }
@media (max-width: 360px) { .other { grid-template-columns: minmax(0, 1fr) max-content; } }
"""
    css_good = """
.map-home.is-dragging .tool-dock { backdrop-filter: none; }
.map-home[data-dock-snap="expanded"] .tool-dock { backdrop-filter: none; }
.quick-brightness { grid-template-columns: max-content minmax(96px, 1fr) max-content; }
.quick-brightness-label { white-space: normal; }
@media (max-width: 360px) { .quick-brightness { grid-template-columns: minmax(0, 1fr) max-content; } }
"""
    require(not (has_dock_css_contract(css_bad) and has_brightness_css_contract(css_bad)), "self-test: global CSS markers accepted")
    require(has_dock_css_contract(css_good) and has_brightness_css_contract(css_good), "self-test: scoped CSS contract rejected")

    torch_bad = """
CameraManager.TorchCallback callback = new CameraManager.TorchCallback() {
  void onTorchModeChanged(String id, boolean enabled) { torchEnabled = enabled; }
};
String TORCH_STATE_KEY = "torch_state";
void update() { Settings.System.putInt(resolver, TORCH_STATE_KEY, 1); }
"""
    torch_good = """
CameraManager.TorchCallback callback = new CameraManager.TorchCallback() {
  void onTorchModeChanged(String id, boolean enabled) { torchEnabled = enabled; }
};
void update() { readSmartisanSetting("torch_state"); }
"""
    require(not has_camera_truth_only(torch_bad), "self-test: alternate torch_state write accepted")
    require(has_camera_truth_only(torch_good), "self-test: Camera callback truth rejected")
    print("PASS_TASK2_CONTRACT_HELPER_SELF_TESTS")


def extract_json_object(text: str) -> str:
    start = text.find("{")
    require(start >= 0, "missing json object")
    in_string = False
    escaped = False
    depth = 0
    for index, char in enumerate(text[start:], start=start):
        if escaped:
            escaped = False
            continue
        if char == "\\" and in_string:
            escaped = True
            continue
        if char == '"':
            in_string = not in_string
            continue
        if in_string:
            continue
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return text[start : index + 1]
    raise SystemExit("error: unclosed json object")


def validate_action(raw: str) -> dict:
    action = json.loads(extract_json_object(raw))
    if isinstance(action.get("action"), dict):
        action = action["action"]
    action_type = action.get("type") or action.get("action")
    aliases = {"onestep": "one_step", "sidebar": "one_step", "one_step_mode": "one_step"}
    action_type = aliases.get(str(action_type), action_type)
    require(action_type in {"click_node", "tap", "swipe", "key", "wait", "one_step", "finish", "ask_user"}, "action allowlist")
    for key in ("x", "y", "x1", "y1", "x2", "y2"):
        if key in action:
            require(0 <= int(action[key]) <= 10000, f"{key} normalized range")
    if action_type == "key":
        require(action.get("key") in {"BACK", "HOME"}, "key allowlist")
    if action_type == "one_step":
        operation = action.get("operation") or action.get("mode") or action.get("state")
        operation = {"open": "enter", "show": "enter", "right": "enter",
                     "close": "exit", "hide": "exit", "off": "exit"}.get(operation, operation)
        require(operation in {"enter", "exit"}, "one_step operation allowlist")
    if action_type == "click_node":
        require(str(action.get("nodeId", "")).startswith("n"), "click_node node id")
    return action


def main() -> None:
    runtime = (SRC / "SmartisaxAgentRuntime.java").read_text(encoding="utf-8")
    config = (SRC / "SmartisaxAgentConfig.java").read_text(encoding="utf-8")
    providers = (SRC / "SmartisaxAgentProviders.java").read_text(encoding="utf-8")
    capture = (SRC / "SmartisaxScreenCapture.java").read_text(encoding="utf-8")
    one_step = (SRC / "SmartisaxOneStepController.java").read_text(encoding="utf-8")
    accessibility = (SRC / "SmartisaxAccessibilityService.java").read_text(encoding="utf-8")
    input_controller = (SRC / "SmartisaxInputController.java").read_text(encoding="utf-8")
    shell_activity = (SRC / "ShellActivity.java").read_text(encoding="utf-8")
    shell_bridge = (SRC / "ShellBridge.java").read_text(encoding="utf-8")
    shell_ts = (ROOT / "apps" / "SmartisaxShell" / "assets-src" / "shell.ts").read_text(encoding="utf-8")
    shell_css = (ROOT / "apps" / "SmartisaxShell" / "assets" / "shell" / "shell.css").read_text(encoding="utf-8")

    require("static final int MAX_STEPS = 5" in runtime, "max step cap")
    require("uploadsScreenOnlyAfterManualStart" in runtime, "manual screenshot policy marker")
    require("storesScreenshots" in runtime and "false" in runtime, "no screenshot persistence marker")
    require("POST_ACTION_OBSERVE_DELAY_MS" in runtime, "post-action observation delay")
    require("finish_requires_verified_screen_change" in runtime, "finish gate after UI action")
    require("finishTargetVerification" in runtime, "target-aware finish policy marker")
    require("finish_target_verified" in runtime, "target-aware finish accepted reason")
    require("settings_target_visible" in runtime, "Settings target finish marker")
    require("foregroundPackageMatched" in runtime, "foreground target verification marker")
    require("accessibilityWindowMatched" in runtime, "accessibility window target marker")
    require("accessibilityPackageNodeMatched" in runtime, "accessibility package target marker")
    require("coordinate_edge_guard" in runtime, "edge coordinate guard")
    require("screen_freshness_guard" in runtime, "pre-action screen freshness guard")
    require("screen_changed_before_action" in runtime, "pre-action reobserve reason")
    require("skipped_reobserve_screen_changed" in runtime, "screen-changed reobserve status")
    require("coordinate_guard_after_screen_change_reobserve" in runtime, "coordinate guard reobserve reason")
    require("skipped_coordinate_guard_reobserve" in runtime, "coordinate guard reobserve status")
    require("MAX_REOBSERVE_SKIPS = 2" in runtime, "bounded reobserve skips")
    require("visualDistance" in runtime and "changedCells" in runtime, "material screen-change diff")
    require("repeated_tap_no_screen_change" in runtime, "repeated tap no-change pause")
    require("repeated_key_no_screen_change" in runtime, "repeated key no-change pause")
    require("repeated_node_no_screen_change" in runtime, "repeated node no-change pause")
    require("postActionCheck" in runtime, "post-action check status")
    require('"one_step"' in runtime and "SmartisaxOneStepController.handle" in runtime, "one_step runtime action")
    require('"click_node"' in runtime and "SmartisaxAccessibilityService.clickNode" in runtime, "click_node runtime action")
    require("accessibilityTree" in runtime and "accessibilityTree" in providers, "accessibility tree step prompt")
    require("android.accessibilityservice.AccessibilityService" in (ROOT / "apps" / "SmartisaxShell" / "AndroidManifest.xml").read_text(encoding="utf-8"), "accessibility service manifest")
    require("canRetrieveWindowContent" in (ROOT / "apps" / "SmartisaxShell" / "res" / "xml" / "smartisax_accessibility_service.xml").read_text(encoding="utf-8"), "accessibility service config")
    require("AccessibilityNodeInfo.ACTION_CLICK" in accessibility, "accessibility click execution")
    require("ENABLED_ACCESSIBILITY_SERVICES" in accessibility, "accessibility auto-enable attempt")
    require("MAX_NODES = 120" in accessibility, "accessibility compact tree bound")
    require("FLAG_RETRIEVE_INTERACTIVE_WINDOWS" in accessibility, "interactive window retrieval flag")
    require("getWindows()" in accessibility, "accessibility getWindows collection")
    require("android_accessibility_active_plus_windows" in accessibility, "active plus windows tree source marker")
    require("windowCount" in accessibility and "rootCount" in accessibility, "accessibility window/root summary")
    require("IWINDOW_MANAGER_REQUEST_ZOOM = 2001" in one_step, "One Step WindowManager transact code")
    require("PROGRAMMATIC_WAIT_MS" in one_step and "programmaticRetry" in one_step, "One Step bind wait retry")
    require("one_step_visibility_recovery_home_exit_enter" in one_step, "One Step visibility recovery marker")
    require("RECOVERY_HOME_SETTLE_MS" in one_step and "RECOVERY_ENTER_WAIT_MS" in one_step, "One Step recovery wait bounds")
    require("one_step_state_guard" in runtime, "One Step state guard")
    require("one_step_enter_not_visible" in one_step, "One Step enter failure reason")
    require("side_bar_zoom_type" in one_step and "sidebar_switch_status" in one_step, "One Step state feedback")
    require("right_edge_swipe" in one_step and "back_key" in one_step, "One Step gesture fallback")
    require("mimo-v2.5" in config, "MiMo V2.5 model default")
    require("deepseek-v4-flash" in config, "DeepSeek model default")
    require("https://api.xiaomimimo.com/v1/chat/completions" in config, "MiMo API URL")
    require("https://api.deepseek.com" in config, "DeepSeek API base URL")
    require("image/jpeg" in capture and "Base64.NO_WRAP" in capture, "JPEG base64 observation")
    require("MessageDigest.getInstance(\"SHA-256\")" in capture, "observation fingerprint")
    require("visualSignature" in capture and "materiallyDifferent" in capture, "visual signature material-change detector")
    require("KEYCODE_BACK" in input_controller and "KEYCODE_HOME" in input_controller, "key injection allowlist")
    require("Never request shell, root, adb, fastboot" in providers, "provider safety prompt")
    require("prefer click_node" in providers, "provider accessibility node preference")
    require("Use one_step with operation enter" in providers, "provider one_step enter prompt")
    require("systemState.oneStep.visible" in providers, "provider one_step state prompt")
    require("foreground.isSmartisaxShell" in providers, "provider Smartisax Shell foreground prompt")
    require("foreground/accessibility state already confirms the target app is visible" in providers, "provider target-aware finish prompt")
    require('"isSettings"' in one_step, "foreground Settings state marker")
    require("gear-shaped Settings icon" in providers, "provider Settings via One Step prompt")
    require("never return HOME again" in providers, "provider repeated HOME no-change prompt")
    require("postActionCheck.screenChanged=true" in providers, "provider finish-after-observe prompt")
    require("networkPreflight" in providers, "provider network preflight")
    require("provider_network_dns_unavailable" in providers, "provider DNS failure marker")
    require("provider_request_timeout" in providers, "provider timeout marker")
    require("setConnectTimeout(6000)" in providers, "provider connect timeout bound")
    require("setReadTimeout(20000)" in providers, "provider read timeout bound")
    require("paused_provider_error" in runtime, "provider error transcript pause")
    require("provider_network_guard" in runtime, "provider network guard marker")
    require("providerRequestGuard" in runtime, "provider request guard policy marker")

    contract_failures: list[str] = []
    collect_contract_failure(
        has_lifecycle_dispatch(shell_activity),
        "Shell lifecycle resume event dispatch from Activity resume/window focus",
        contract_failures,
    )
    collect_contract_failure(
        "const LIFECYCLE_REFRESH_DEBOUNCE_MS = 250" in shell_ts
        and has_deferred_refresh_flow(shell_ts),
        "250ms lifecycle refresh debounce",
        contract_failures,
    )
    collect_contract_failure(
        has_deferred_refresh_flow(shell_ts),
        "pending status refresh while busy or dragging",
        contract_failures,
    )
    collect_contract_failure(
        has_scoped_change_only_rendering(shell_ts),
        "scoped structural-equality status rendering",
        contract_failures,
    )
    collect_contract_failure(
        "const AGENT_POLL_INTERVAL_MS = 1_000" in shell_ts
        and "const PORTAL_POLL_INTERVAL_MS = 2_000" in shell_ts
        and has_running_polling(shell_ts),
        "running-only Agent and Portal polling",
        contract_failures,
    )
    collect_contract_failure(
        has_visibility_polling_wiring(shell_ts),
        "hidden-page status timer suspension",
        contract_failures,
    )
    collect_contract_failure(
        has_raf_drag_batching(shell_ts),
        "RAF-batched Dock drag updates with cancellation",
        contract_failures,
    )
    collect_contract_failure(
        has_dock_css_contract(shell_css),
        "non-blurred Dock drag and expanded surfaces",
        contract_failures,
    )
    collect_contract_failure(
        has_brightness_css_contract(shell_css),
        "unclipped brightness labels with narrow-width fallback",
        contract_failures,
    )
    collect_contract_failure(
        has_camera_truth_only(shell_bridge),
        "Camera callback is the sole Smartisax flashlight state truth",
        contract_failures,
    )
    collect_contract_failure(
        "formatResult" in shell_ts
        and "status.transcript" in shell_ts
        and "post-check:" in shell_ts,
        "visible Agent step result transcript",
        contract_failures,
    )
    require_contracts(contract_failures)

    require("one_step(" in shell_ts and "one-step:" in shell_ts, "visible One Step transcript")
    require("click_node(" in shell_ts and "A11y" in shell_ts, "visible accessibility transcript/status")
    require("roots /" in shell_ts and "windows" in shell_ts, "visible accessibility window/root status")

    validate_action('```json\n{"type":"tap","x":5000,"y":2500,"confidence":0.7}\n```')
    validate_action('{"action":{"type":"swipe","x1":5000,"y1":8000,"x2":5000,"y2":2000,"durationMs":450}}')
    validate_action('{"type":"key","key":"BACK","confidence":0.9}')
    validate_action('{"type":"one_step","operation":"enter","confidence":0.8}')
    validate_action('{"type":"sidebar","mode":"close","confidence":0.8}')
    validate_action('{"type":"click_node","nodeId":"n1234567890","confidence":0.9}')
    try:
        validate_action('{"type":"shell","command":"rm -rf /"}')
    except SystemExit:
        pass
    else:
        raise SystemExit("error: shell action was not rejected")

    print("PASS_AGENT0_OFFLINE_TESTS")


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        run_contract_helper_self_tests()
    else:
        main()
