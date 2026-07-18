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


def matching_parenthesis(text: str, opening: int) -> int:
    """Return the matching parenthesis while ignoring strings and comments."""
    require(opening >= 0 and text[opening] == "(", "missing opening parenthesis")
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
        elif char == "(":
            depth += 1
        elif char == ")":
            depth -= 1
            if depth == 0:
                return index
        index += 1
    raise SystemExit("error: unclosed source call")


def code_mask(text: str) -> str:
    """Mask strings and comments while preserving source positions and newlines."""
    masked = list(text)
    quote = ""
    escaped = False
    line_comment = False
    block_comment = False
    index = 0
    while index < len(text):
        char = text[index]
        following = text[index + 1] if index + 1 < len(text) else ""
        if line_comment:
            if char == "\n":
                line_comment = False
            else:
                masked[index] = " "
        elif block_comment:
            masked[index] = " " if char != "\n" else "\n"
            if char == "*" and following == "/":
                if index + 1 < len(text):
                    masked[index + 1] = " "
                block_comment = False
                index += 1
        elif quote:
            masked[index] = " " if char != "\n" else "\n"
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == quote:
                quote = ""
        elif char in {"'", '"', "`"}:
            quote = char
            masked[index] = " "
        elif char == "/" and following == "/":
            line_comment = True
            masked[index] = " "
            masked[index + 1] = " "
            index += 1
        elif char == "/" and following == "*":
            block_comment = True
            masked[index] = " "
            masked[index + 1] = " "
            index += 1
        index += 1
    return "".join(masked)


def call_arguments(text: str, call_name: str) -> list[tuple[int, str]]:
    calls: list[tuple[int, str]] = []
    masked = code_mask(text)
    for match in re.finditer(rf"\b{re.escape(call_name)}\s*\(", masked):
        opening = masked.find("(", match.start())
        closing = matching_parenthesis(text, opening)
        calls.append((match.start(), text[opening + 1 : closing]))
    return calls


def split_call_arguments(arguments: str) -> list[str]:
    """Split call arguments at top-level commas."""
    parts: list[str] = []
    start = 0
    round_depth = 0
    square_depth = 0
    curly_depth = 0
    quote = ""
    escaped = False
    index = 0
    while index < len(arguments):
        char = arguments[index]
        if quote:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == quote:
                quote = ""
        elif char in {"'", '"', "`"}:
            quote = char
        elif char == "(":
            round_depth += 1
        elif char == ")":
            round_depth -= 1
        elif char == "[":
            square_depth += 1
        elif char == "]":
            square_depth -= 1
        elif char == "{":
            curly_depth += 1
        elif char == "}":
            curly_depth -= 1
        elif char == "," and round_depth == square_depth == curly_depth == 0:
            parts.append(arguments[start:index].strip())
            start = index + 1
        index += 1
    parts.append(arguments[start:].strip())
    return parts


def source_depth_at(text: str, position: int) -> int:
    """Return curly-brace nesting depth at a source position."""
    depth = 0
    quote = ""
    escaped = False
    line_comment = False
    block_comment = False
    index = 0
    while index < min(position, len(text)):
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
        index += 1
    return depth


def braced_if_blocks(text: str) -> list[tuple[str, str, int]]:
    """Return (condition, body, start) for braced if statements."""
    blocks: list[tuple[str, str, int]] = []
    masked = code_mask(text)
    for match in re.finditer(r"\bif\s*\(", masked):
        condition_open = masked.find("(", match.start())
        condition_close = matching_parenthesis(text, condition_open)
        block_open = condition_close + 1
        while block_open < len(text) and text[block_open].isspace():
            block_open += 1
        if block_open < len(text) and text[block_open] == "{":
            block_close = matching_brace(text, block_open)
            blocks.append((text[condition_open + 1 : condition_close], text[block_open + 1 : block_close], match.start()))
    return blocks


def top_level_guard_at(text: str, position: int) -> str | None:
    """Return the top-level if condition directly containing a depth-one position."""
    for condition, _, start in braced_if_blocks(text):
        if source_depth_at(text, start) != 0:
            continue
        condition_open = code_mask(text).find("(", start)
        condition_close = matching_parenthesis(text, condition_open)
        block_open = condition_close + 1
        while block_open < len(text) and text[block_open].isspace():
            block_open += 1
        if block_open < position < matching_brace(text, block_open):
            return condition
    return None


def has_top_level_return_before(text: str, position: int) -> bool:
    """Reject an unconditional top-level return before a live target.

    A braced guard naturally increases the source depth. An unbraced
    ``if (...) return;`` remains at depth zero, so explicitly recognize that
    conditional form rather than mistaking a change-only gate for an
    unconditional early exit.
    """
    masked = code_mask(text)
    for returned in re.finditer(r"\breturn\b(?:\s+[^;]+)?\s*;", masked[:position]):
        if source_depth_at(text, returned.start()) != 0:
            continue
        conditionally_guarded = False
        for guarded in re.finditer(r"\bif\s*\(", masked[: returned.start()]):
            condition_open = masked.find("(", guarded.start())
            condition_close = matching_parenthesis(text, condition_open)
            if condition_close < returned.start() and not masked[condition_close + 1 : returned.start()].strip():
                conditionally_guarded = True
        if not conditionally_guarded:
            return True
    return False


def function_body(text: str, name: str) -> str:
    match = re.search(rf"\bfunction\s+{re.escape(name)}\s*\(", code_mask(text))
    return extract_block_after(text, match.start()) if match else ""


def method_body(text: str, name: str) -> str:
    match = re.search(rf"\b(?:void|boolean|int|long|String)\s+{re.escape(name)}\s*\(", code_mask(text))
    return extract_block_after(text, match.start()) if match else ""


def event_listener_bodies(text: str, event_name: str) -> list[str]:
    masked = code_mask(text)
    return [
        extract_block_after(text, match.start())
        for match in re.finditer(
            rf"(?:document|window)\.addEventListener\(\s*['\"]{re.escape(event_name)}['\"]",
            text,
        )
        if masked[match.start() : match.start() + len(match.group(0))].strip()
    ]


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


def has_change_gate(body: str, current_name: str, render_name: str) -> bool:
    """Require a live, top-level next/gate/assign/render sequence."""
    masked = code_mask(body)
    next_matches = [
        match
        for match in re.finditer(r"\b(?:const|let)\s+(next[A-Za-z_$\d]*)\s*=\s*[^;]*\([^;]*;", masked)
        if source_depth_at(body, match.start()) == 0
    ]
    renderer_calls = re.findall(r"\b(render[A-Za-z_$\d]*)\s*\(", masked)
    if renderer_calls != [render_name]:
        return False
    for next_match in next_matches:
        next_name = next_match.group(1)
        gate_pattern = re.compile(
            rf"if\s*\(\s*!\s*statusChanged\s*\(\s*{re.escape(current_name)}\s*,\s*{re.escape(next_name)}\s*\)\s*\)"
            r"\s*(?:\{\s*return\s*;\s*\}|return\s*;)"
        )
        assignment_pattern = re.compile(rf"\b{re.escape(current_name)}\s*=\s*{re.escape(next_name)}\s*;")
        render_pattern = re.compile(rf"\b{re.escape(render_name)}\s*\(")
        gates = [match for match in gate_pattern.finditer(masked) if source_depth_at(body, match.start()) == 0]
        assignments = [match for match in assignment_pattern.finditer(masked) if source_depth_at(body, match.start()) == 0]
        renders = [match for match in render_pattern.finditer(masked) if source_depth_at(body, match.start()) == 0]
        if any(
            next_match.end() <= gate.start() < assignment.start() < render.start()
            and not has_top_level_return_before(body, render.start())
            for gate in gates
            for assignment in assignments
            for render in renders
        ):
            return True
    return False


def has_structural_status_changed(shell_ts: str) -> bool:
    """Require statusChanged to perform a real structural comparison."""
    signature = re.search(
        r"\bfunction\s+statusChanged\s*\(\s*"
        r"([A-Za-z_$][\w$]*)(?:\s*:\s*[^,)]+)?\s*,\s*"
        r"([A-Za-z_$][\w$]*)(?:\s*:\s*[^)]+)?\s*\)"
        r"(?:\s*:\s*[^\{]+)?",
        code_mask(shell_ts),
    )
    if not signature:
        return False
    left, right = signature.groups()
    body = function_body(shell_ts, "statusChanged")
    masked = code_mask(body)
    comparisons = [
        match
        for match in re.finditer(
            rf"\breturn\s+(?:"
            rf"JSON\.stringify\s*\(\s*{re.escape(left)}\s*\)\s*!==?\s*JSON\.stringify\s*\(\s*{re.escape(right)}\s*\)"
            rf"|JSON\.stringify\s*\(\s*{re.escape(right)}\s*\)\s*!==?\s*JSON\.stringify\s*\(\s*{re.escape(left)}\s*\)"
            rf")\s*;",
            masked,
        )
        if source_depth_at(body, match.start()) == 0
    ]
    return len(comparisons) == 1 and not has_top_level_return_before(body, comparisons[0].start())


def has_scoped_change_only_rendering(shell_ts: str) -> bool:
    scopes = (
        ("refreshThemeStatus", "themeMode", "renderThemeStatus"),
        ("refreshQuickToggleStatus", "quickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "portalStatus", "renderPortal"),
        ("refreshAgentStatus", "agentStatus", "renderAgent"),
        ("refreshWirelessStatus", "wirelessStatus", "renderWirelessStatus"),
    )
    return has_structural_status_changed(shell_ts) and all(
        has_change_gate(function_body(shell_ts, refresh), current, render)
        for refresh, current, render in scopes
    )


def has_debounce_scheduler(shell_ts: str) -> bool:
    scheduler = function_body(shell_ts, "scheduleStatusRefresh")
    masked = code_mask(scheduler)
    busy_branches = [
        block
        for condition, block, start in braced_if_blocks(scheduler)
        if "isBusy" in condition and "isDockDragging()" in condition
        and source_depth_at(scheduler, start) == 0
        and "false" not in re.sub(r"\s+", "", condition).lower()
    ]
    busy_defer = False
    for block in busy_branches:
        block_code = code_mask(block)
        pending_assignments = [
            match
            for match in re.finditer(r"\bpendingStatusRefresh\s*=\s*true\s*;", block_code)
            if source_depth_at(block, match.start()) == 0
        ]
        returns = [
            match
            for match in re.finditer(r"\breturn\s*;", block_code)
            if source_depth_at(block, match.start()) == 0
        ]
        if any(pending.end() <= returned.start() for pending in pending_assignments for returned in returns):
            busy_defer = True
            break
    timeout_assignments = list(
        re.finditer(r"\b([A-Za-z_$][\w$]*)\s*=\s*(?:window\.)?setTimeout\s*\(", masked)
    )
    timeout_calls = call_arguments(scheduler, "setTimeout")
    if not busy_defer or len(timeout_assignments) != 1 or len(timeout_calls) != 1:
        return False
    assignment = timeout_assignments[0]
    handle_name = assignment.group(1)
    opening = masked.find("(", assignment.start())
    closing = matching_parenthesis(scheduler, opening)
    parts = split_call_arguments(scheduler[opening + 1 : closing])
    if len(parts) != 2 or parts[1] != "LIFECYCLE_REFRESH_DEBOUNCE_MS":
        return False

    clear_before = False
    for start, arguments in call_arguments(scheduler, "clearTimeout"):
        if start >= assignment.start() or split_call_arguments(arguments) != [handle_name]:
            continue
        depth = source_depth_at(scheduler, start)
        if depth == 0:
            clear_before = True
            break
        guard = top_level_guard_at(scheduler, start) if depth == 1 else None
        compact_guard = re.sub(r"\s+", "", code_mask(guard or ""))
        live_handle_guard = compact_guard in {
            handle_name,
            f"{handle_name}!==null",
            f"{handle_name}!=null",
        }
        if (
            guard is not None
            and live_handle_guard
        ):
            clear_before = True
            break
    if not clear_before:
        return False

    callback = parts[0]
    callback_masked = code_mask(callback)
    arrow = callback_masked.find("=>")
    function_match = re.search(r"\bfunction\s*\(", callback_masked)
    callback_start = arrow if arrow >= 0 else function_match.start() if function_match else -1
    if callback_start < 0 or "{" not in callback_masked[callback_start:]:
        return False
    callback_body = extract_block_after(callback, callback_start)
    callback_code = code_mask(callback_body)
    resets = [
        match
        for match in re.finditer(rf"\b{re.escape(handle_name)}\s*=\s*null\s*;", callback_code)
        if source_depth_at(callback_body, match.start()) == 0
    ]
    flushes = [
        start
        for start, arguments in call_arguments(callback_body, "flushPendingStatusRefresh")
        if split_call_arguments(arguments) == [""] and source_depth_at(callback_body, start) == 0
    ]
    if not any(
        reset.start() < flush and not has_top_level_return_before(callback_body, flush)
        for reset in resets
        for flush in flushes
    ):
        return False

    without_callback = scheduler[:opening] + " " * (closing - opening + 1) + scheduler[closing + 1 :]
    return not call_arguments(without_callback, "flushPendingStatusRefresh")


def has_deferred_refresh_completion(shell_ts: str) -> bool:
    action = function_body(shell_ts, "runAction")
    finish_drag = function_body(shell_ts, "finishDrag")
    action_not_busy = action.find("isBusy = false")
    action_controls = action.find("setBusy(false)")
    action_flush = action.find("flushPendingStatusRefresh()")
    drag_removed = finish_drag.find('classList.remove("is-dragging")')
    drag_flush = finish_drag.find("flushPendingStatusRefresh()")
    return (
        0 <= action_not_busy < action_controls < action_flush
        and 0 <= drag_removed < drag_flush
    )


def has_deferred_refresh_flow(shell_ts: str) -> bool:
    return has_debounce_scheduler(shell_ts) and has_deferred_refresh_completion(shell_ts)


def has_running_polling(shell_ts: str) -> bool:
    start = function_body(shell_ts, "startStatusPolling")
    stop = function_body(shell_ts, "stopStatusPolling")
    guarded_blocks = [
        (condition, block, branch_start)
        for condition, block, branch_start in braced_if_blocks(start)
        if source_depth_at(start, branch_start) == 0
    ]

    def has_positive_running_guard(condition: str, status_name: str) -> bool:
        compact = re.sub(r"\s+", "", code_mask(condition))
        running = rf"{re.escape(status_name)}(?:\?\.|\.)running"
        if not re.search(running, compact):
            return False
        if re.search(rf"!+{running}", compact):
            return False
        if re.search(rf"{running}(?:===|==)false", compact):
            return False
        if re.search(rf"{running}(?:!==|!=)true", compact):
            return False
        return "false" not in compact.lower() and "||" not in compact

    def callback_refreshes(callback: str, refresh_name: str) -> bool:
        if code_mask(callback).strip() == refresh_name:
            return True
        callback_masked = code_mask(callback)
        arrow = callback_masked.find("=>")
        function_match = re.search(r"\bfunction\s*\(", callback_masked)
        callback_start = arrow if arrow >= 0 else function_match.start() if function_match else -1
        if callback_start < 0:
            return False
        opening = callback_masked.find("{", callback_start)
        if opening >= 0:
            callback_scope = extract_block_after(callback, callback_start)
        else:
            callback_scope = callback[callback_start + (2 if arrow >= 0 else 0) :]
        return any(
            split_call_arguments(arguments) == [""]
            and source_depth_at(callback_scope, start) == 0
            and not has_top_level_return_before(callback_scope, start)
            for start, arguments in call_arguments(callback_scope, refresh_name)
        )

    def guarded_interval(status_name: str, handle_name: str, refresh_name: str, interval_name: str) -> bool:
        for condition, block, _ in guarded_blocks:
            if not has_positive_running_guard(condition, status_name):
                continue
            block_masked = code_mask(block)
            for assignment in re.finditer(
                rf"\b{re.escape(handle_name)}\s*=\s*(?:window\.)?setInterval\s*\(",
                block_masked,
            ):
                if source_depth_at(block, assignment.start()) != 0:
                    continue
                opening = block_masked.find("(", assignment.start())
                closing = matching_parenthesis(block, opening)
                parts = split_call_arguments(block[opening + 1 : closing])
                if (
                    len(parts) == 2
                    and parts[1] == interval_name
                    and callback_refreshes(parts[0], refresh_name)
                ):
                    return True
        return False

    agent_guard = guarded_interval(
        "agentStatus",
        "agentPollId",
        "refreshAgentStatus",
        "AGENT_POLL_INTERVAL_MS",
    )
    portal_guard = guarded_interval(
        "portalStatus",
        "portalPollId",
        "refreshPortalStatus",
        "PORTAL_POLL_INTERVAL_MS",
    )
    cleared_handles = {
        split_call_arguments(arguments)[0]
        for _, arguments in call_arguments(stop, "clearInterval")
        if len(split_call_arguments(arguments)) == 1
    }
    teardown = {"agentPollId", "portalPollId"}.issubset(cleared_handles)
    return (
        agent_guard
        and portal_guard
        and teardown
        and len(call_arguments(start, "setInterval")) == 2
    )


def has_visibility_polling_wiring(shell_ts: str) -> bool:
    for visibility in event_listener_bodies(shell_ts, "visibilitychange"):
        hidden_branches = [
            block
            for condition, block, _ in braced_if_blocks(visibility)
            if re.fullmatch(r"\s*document\.hidden\s*", condition)
        ]
        if not hidden_branches:
            continue
        hidden = hidden_branches[0]
        hidden_stops_and_returns = (
            "stopStatusPolling()" in hidden
            and "return;" in hidden
            and "startStatusPolling()" not in hidden
        )
        branch_start = visibility.find(hidden)
        branch_end = branch_start + len(hidden)
        visible_starts = [
            match
            for match in re.finditer(r"\bstartStatusPolling\s*\(\s*\)", visibility)
            if match.start() >= branch_end and source_depth_at(visibility, match.start()) == 0
        ]
        if hidden_stops_and_returns and visible_starts:
            return True
    return False


def has_lifecycle_dispatch(shell_activity: str) -> bool:
    resume = method_body(shell_activity, "onResume")
    focus = method_body(shell_activity, "onWindowFocusChanged")
    dispatch = method_body(shell_activity, "dispatchShellLifecycleEvent")
    resume_dispatches = [
        match
        for match in re.finditer(r"\bdispatchShellLifecycleEvent\s*\(\s*\)", resume)
        if source_depth_at(resume, match.start()) == 0
    ]
    dispatches_resume = bool(resume_dispatches)
    focus_branches = [
        block
        for condition, block, start in braced_if_blocks(focus)
        if re.fullmatch(r"\s*hasFocus\s*", condition)
        and source_depth_at(focus, start) == 0
    ]
    focus_dispatches = sum(
        1
        for block in focus_branches
        for match in re.finditer(r"\bdispatchShellLifecycleEvent\s*\(\s*\)", block)
        if source_depth_at(block, match.start()) == 0
    )
    focus_only = focus_dispatches > 0 and len(
        re.findall(r"\bdispatchShellLifecycleEvent\s*\(\s*\)", focus)
    ) == focus_dispatches

    shell_guard_blocks = [
        block
        for condition, block, start in braced_if_blocks(dispatch)
        if source_depth_at(dispatch, start) == 0
        and "isShellUrl(webView.getUrl())" in re.sub(r"\s+", "", code_mask(condition))
        and "!isShellUrl" not in re.sub(r"\s+", "", code_mask(condition))
        and "false" not in re.sub(r"\s+", "", code_mask(condition)).lower()
        and any(
            null_guard in re.sub(r"\s+", "", code_mask(condition))
            for null_guard in ("webView!=null", "null!=webView")
        )
    ]
    actual_js = "window.dispatchEvent(new Event('smartisax:resume'))"
    guarded_post = False
    for block in shell_guard_blocks:
        for post_start, post_arguments in call_arguments(block, "webView.post"):
            if source_depth_at(block, post_start) != 0:
                continue
            post_masked = code_mask(post_arguments)
            arrow = post_masked.find("->")
            if arrow < 0 or post_masked.find("{", arrow) < 0:
                continue
            runnable = extract_block_after(post_arguments, arrow)
            for condition, inner, inner_start in braced_if_blocks(runnable):
                compact_condition = re.sub(r"\s+", "", code_mask(condition))
                inner_guard = (
                    source_depth_at(runnable, inner_start) == 0
                    and "isShellUrl(webView.getUrl())" in compact_condition
                    and "!isShellUrl" not in compact_condition
                    and "false" not in compact_condition.lower()
                    and any(null_guard in compact_condition for null_guard in ("webView!=null", "null!=webView"))
                    and not has_top_level_return_before(runnable, inner_start)
                )
                if not inner_guard:
                    continue
                for evaluate_start, evaluate_arguments in call_arguments(inner, "webView.evaluateJavascript"):
                    parts = split_call_arguments(evaluate_arguments)
                    if (
                        source_depth_at(inner, evaluate_start) == 0
                        and not has_top_level_return_before(inner, evaluate_start)
                        and len(parts) == 2
                        and actual_js in parts[0]
                    ):
                        guarded_post = True
                        break
    return dispatches_resume and focus_only and guarded_post


def has_raf_drag_batching(shell_ts: str) -> bool:
    scheduler = function_body(shell_ts, "scheduleDragUpdate")
    cancel = function_body(shell_ts, "cancelPendingDragFrame")
    finish_drag = function_body(shell_ts, "finishDrag")
    pointer_finish = function_body(shell_ts, "finish")
    touch_finish = function_body(shell_ts, "touchFinish")
    scheduler_masked = code_mask(scheduler)
    assignment = re.search(
        r"\bdragAnimationFrame\s*=\s*(?:window\.)?requestAnimationFrame\s*\(",
        scheduler_masked,
    )
    single_frame_guard = False
    pending_before_guard = False
    if assignment and len(call_arguments(scheduler, "requestAnimationFrame")) == 1:
        for condition, block, branch_start in braced_if_blocks(scheduler):
            compact_condition = re.sub(r"\s+", "", code_mask(condition))
            live_handle = compact_condition in {
                "dragAnimationFrame",
                "dragAnimationFrame!==null",
                "dragAnimationFrame!=null",
            }
            live_return = any(
                source_depth_at(block, returned.start()) == 0
                for returned in re.finditer(r"\breturn\s*;", code_mask(block))
            )
            if (
                live_handle
                and live_return
                and source_depth_at(scheduler, branch_start) == 0
                and branch_start < assignment.start()
            ):
                pending_matches = [
                    match
                    for match in re.finditer(
                        r"\b(pendingDrag(?:ClientY|Coordinate))\s*=\s*[A-Za-z_$][\w$]*\s*;",
                        scheduler_masked[:branch_start],
                    )
                    if source_depth_at(scheduler, match.start()) == 0
                ]
                single_frame_guard = True
                pending_before_guard = bool(pending_matches)
                break
    scheduled_update = False
    if assignment:
        opening = scheduler_masked.find("(", assignment.start())
        closing = matching_parenthesis(scheduler, opening)
        callback = scheduler[opening + 1 : closing]
        callback_masked = code_mask(callback)
        arrow = callback_masked.find("=>")
        function_match = re.search(r"\bfunction\s*\(", callback_masked)
        callback_start = arrow if arrow >= 0 else function_match.start() if function_match else -1
        callback_body = (
            extract_block_after(callback, callback_start)
            if callback_start >= 0 and "{" in callback_masked[callback_start:]
            else ""
        )
        callback_body_masked = code_mask(callback_body)
        cleared_match = re.search(r"\bdragAnimationFrame\s*=\s*null\s*;", callback_body_masked)
        cleared = cleared_match.start() if cleared_match else -1
        update = re.search(r"\bupdateDrag\s*\(\s*([A-Za-z_$][\w$]*)\s*\)", callback_body_masked)
        pending_assignment = re.search(
            r"\b(pendingDrag(?:ClientY|Coordinate))\s*=\s*[A-Za-z_$][\w$]*\s*;",
            scheduler_masked[: assignment.start()],
        )
        latest_coordinate = False
        if pending_assignment and update:
            pending_name = pending_assignment.group(1)
            update_name = update.group(1)
            latest_coordinate = update_name == pending_name or bool(
                re.search(
                    rf"\b(?:const|let)\s+{re.escape(update_name)}\s*=\s*{re.escape(pending_name)}\s*;",
                    callback_body_masked[: update.start()],
                )
            )
        scheduled_update = bool(
            source_depth_at(scheduler, assignment.start()) == 0
            and update
            and latest_coordinate
            and 0 <= cleared < update.start()
            and source_depth_at(callback_body, cleared) == 0
            and source_depth_at(callback_body, update.start()) == 0
            and not has_top_level_return_before(callback_body, update.start())
        )
    cancellation = False
    for condition, block, _ in braced_if_blocks(cancel):
        compact_condition = re.sub(r"\s+", "", condition)
        handle_is_live = compact_condition in {
            "dragAnimationFrame",
            "dragAnimationFrame!==null",
            "dragAnimationFrame!=null",
        }
        if not handle_is_live:
            continue
        cancel_call = block.find("cancelAnimationFrame(dragAnimationFrame)")
        clear = block.find("dragAnimationFrame = null")
        if 0 <= cancel_call < clear:
            cancellation = True
            break
    if not cancellation:
        null_return = any(
            re.sub(r"\s+", "", condition) in {
                "dragAnimationFrame===null",
                "dragAnimationFrame==null",
            }
            and "return;" in block
            for condition, block, _ in braced_if_blocks(cancel)
        )
        cancel_call = cancel.find("cancelAnimationFrame(dragAnimationFrame)")
        clear = cancel.find("dragAnimationFrame = null")
        cancellation = null_return and 0 <= cancel_call < clear
    completion = (
        "cancelPendingDragFrame()" in finish_drag
        and "finishDrag()" in pointer_finish
        and "finishDrag()" in touch_finish
        and '"pointercancel", finish' in shell_ts
        and '"touchcancel", touchFinish' in shell_ts
    )
    return single_frame_guard and pending_before_guard and scheduled_update and cancellation and completion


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


def has_visible_agent_transcript(shell_ts: str) -> bool:
    body = function_body(shell_ts, "renderAgent")
    if not body:
        return False
    readout_calls = [
        arguments
        for start, arguments in call_arguments(body, "renderReadout")
        if source_depth_at(body, start) == 0 and "agentReadout" in arguments
    ]
    if not readout_calls:
        return False
    for arguments in readout_calls:
        if "status.transcript" in arguments and ".map(" in arguments and "formatResult(" in arguments:
            return True
    transcript_aliases: list[str] = []
    for match in re.finditer(r"\b(?:const|let)\s+([A-Za-z_$][\w$]*)\s*=\s*([^;]+);", body):
        if source_depth_at(body, match.start()) != 0:
            continue
        value = match.group(2)
        if "status.transcript" in value and ".map(" in value and "formatResult(" in value:
            transcript_aliases.append(match.group(1))
    return any(
        re.search(rf"\b{re.escape(alias)}\b", arguments)
        for alias in transcript_aliases
        for arguments in readout_calls
    )


def run_contract_helper_self_tests() -> None:
    scopes = (
        ("refreshThemeStatus", "themeMode", "renderThemeStatus"),
        ("refreshQuickToggleStatus", "quickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "portalStatus", "renderPortal"),
        ("refreshAgentStatus", "agentStatus", "renderAgent"),
        ("refreshWirelessStatus", "wirelessStatus", "renderWirelessStatus"),
    )
    structural_status_changed = (
        "function statusChanged(left: unknown, right: unknown): boolean { "
        "return JSON.stringify(left) !== JSON.stringify(right); }"
    )
    scoped_functions = "".join(
        f"function {name}() {{ const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; {render}(); }}"
        for name, current, render in scopes
    )
    scoped_bad = structural_status_changed + "".join(
        f"function {name}() {{ const nextStatus = readStatus(); if (false) {{ if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; {render}(); }} }}"
        for name, current, render in scopes
    )
    scoped_good = structural_status_changed + scoped_functions
    scoped_marker_bad = structural_status_changed + "".join(
        f'function {name}() {{ const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; const marker = "{render}()"; }}'
        for name, current, render in scopes
    )
    scoped_constant_true_bad = "function statusChanged(left, right) { return true; }" + scoped_functions
    scoped_constant_false_bad = "function statusChanged(left, right) { return false; }" + scoped_functions
    scoped_unreachable_bad = structural_status_changed + "".join(
        f"function {name}() {{ const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; return; {render}(); }}"
        for name, current, render in scopes
    )
    require(not has_scoped_change_only_rendering(scoped_bad), "self-test: if(false) scoped render accepted")
    require(not has_scoped_change_only_rendering(scoped_marker_bad), "self-test: renderer string marker accepted")
    require(not has_scoped_change_only_rendering(scoped_constant_true_bad), "self-test: constant-true statusChanged accepted")
    require(not has_scoped_change_only_rendering(scoped_constant_false_bad), "self-test: constant-false statusChanged accepted")
    require(not has_scoped_change_only_rendering(scoped_unreachable_bad), "self-test: unreachable scoped renderer accepted")
    require(has_scoped_change_only_rendering(scoped_good), "self-test: straight-line scoped render rejected")

    deferred_bad = """
    const marker = "LIFECYCLE_REFRESH_DEBOUNCE_MS flushPendingStatusRefresh";
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => {}, LIFECYCLE_REFRESH_DEBOUNCE_MS); flushPendingStatusRefresh(); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); }
    """
    deferred_good = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_bad), "self-test: empty timeout/immediate flush accepted")
    require(has_deferred_refresh_flow(deferred_good), "self-test: deferred refresh flow rejected")

    deferred_order_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { flushPendingStatusRefresh(); isBusy = false; setBusy(false); }
    function finishDrag() { flushPendingStatusRefresh(); root.classList.remove("is-dragging"); }
    """
    require(not has_deferred_refresh_flow(deferred_order_bad), "self-test: premature completion flush accepted")

    deferred_busy_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_busy_bad), "self-test: busy/drag branch without pending state accepted")

    deferred_unassigned_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_unassigned_bad), "self-test: unassigned debounce timer accepted")

    deferred_no_clear_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_no_clear_bad), "self-test: debounce without clearing previous handle accepted")

    deferred_wrong_clear_guard_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } if (lifecycleRefreshTimer === null) { clearTimeout(lifecycleRefreshTimer); } lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_wrong_clear_guard_bad), "self-test: non-live debounce clear guard accepted")

    deferred_marker_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; const marker = "flushPendingStatusRefresh()"; }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_marker_bad), "self-test: debounce callback string marker accepted")

    deferred_unreachable_flush_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; return; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_unreachable_flush_bad), "self-test: unreachable debounce flush accepted")

    deferred_multi_timer_bad = """
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); extraTimer = setTimeout(() => refreshThemeStatus(), LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    """
    require(not has_deferred_refresh_flow(deferred_multi_timer_bad), "self-test: multiple independent debounce timers accepted")

    polling_bad = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(refreshAgentStatus, 7); } if (portalStatus.running) { portalPollId = setInterval(refreshPortalStatus, 9); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    document.addEventListener("visibilitychange", () => { if (document.hidden) { stopStatusPolling(); startStatusPolling(); return; } startStatusPolling(); });
    """
    polling_good = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(refreshAgentStatus, AGENT_POLL_INTERVAL_MS); } if (portalStatus.running) { portalPollId = setInterval(() => refreshPortalStatus(), PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    document.addEventListener("visibilitychange", () => { if (!document.hidden) { pollHeading(); } });
    document.addEventListener("visibilitychange", () => { if (document.hidden) { stopStatusPolling(); return; } startStatusPolling(); });
    """
    polling_inverted_noop_bad = """
    function startStatusPolling() { if (!agentStatus.running) { agentPollId = setInterval(() => {}, AGENT_POLL_INTERVAL_MS); } if (!portalStatus.running) { portalPollId = setInterval(() => {}, PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    """
    polling_dead_callback_bad = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(() => { if (false) { refreshAgentStatus(); } }, AGENT_POLL_INTERVAL_MS); } if (portalStatus.running) { portalPollId = setInterval(() => { if (false) { refreshPortalStatus(); } }, PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    """
    polling_extra_timer_bad = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(refreshAgentStatus, AGENT_POLL_INTERVAL_MS); extraAgentPollId = setInterval(() => {}, AGENT_POLL_INTERVAL_MS); } if (portalStatus.running) { portalPollId = setInterval(refreshPortalStatus, PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    """
    polling_unreachable_refresh_bad = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(() => { return; refreshAgentStatus(); }, AGENT_POLL_INTERVAL_MS); } if (portalStatus.running) { portalPollId = setInterval(() => { return; refreshPortalStatus(); }, PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    """
    require(not has_running_polling(polling_bad), "self-test: 7ms/9ms polling accepted")
    require(not has_running_polling(polling_inverted_noop_bad), "self-test: inverted running guards/no-op polling accepted")
    require(not has_running_polling(polling_dead_callback_bad), "self-test: dead polling callbacks accepted")
    require(not has_running_polling(polling_extra_timer_bad), "self-test: extra polling timer accepted")
    require(not has_running_polling(polling_unreachable_refresh_bad), "self-test: unreachable polling refresh accepted")
    require(not has_visibility_polling_wiring(polling_bad), "self-test: hidden stop-then-start accepted")
    require(has_running_polling(polling_good) and has_visibility_polling_wiring(polling_good), "self-test: guarded polling rejected")

    lifecycle_bad = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { dispatchShellLifecycleEvent(); } }
    void dispatchShellLifecycleEvent() { if (isShellUrl(webView.getUrl())) { webView.post(() -> {}); String marker = "window.dispatchEvent(new Event('smartisax:resume')) evaluateJavascript"; } }
    """
    lifecycle_good = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { dispatchShellLifecycleEvent(); } }
    void dispatchShellLifecycleEvent() { if (webView != null && isShellUrl(webView.getUrl())) { webView.post(() -> { if (webView != null && isShellUrl(webView.getUrl())) { webView.evaluateJavascript("window.dispatchEvent(new Event('smartisax:resume'))", null); } }); } }
    """
    require(not has_lifecycle_dispatch(lifecycle_bad), "self-test: empty lifecycle post/string markers accepted")
    require(has_lifecycle_dispatch(lifecycle_good), "self-test: runnable lifecycle dispatch rejected")

    lifecycle_outer_only_bad = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { dispatchShellLifecycleEvent(); } }
    void dispatchShellLifecycleEvent() { if (webView != null && isShellUrl(webView.getUrl())) { webView.post(() -> { webView.evaluateJavascript("window.dispatchEvent(new Event('smartisax:resume'))", null); }); } }
    """
    require(not has_lifecycle_dispatch(lifecycle_outer_only_bad), "self-test: lifecycle dispatch without runnable re-guard accepted")

    lifecycle_unreachable_evaluate_bad = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { dispatchShellLifecycleEvent(); } }
    void dispatchShellLifecycleEvent() { if (webView != null && isShellUrl(webView.getUrl())) { webView.post(() -> { if (webView != null && isShellUrl(webView.getUrl())) { return; webView.evaluateJavascript("window.dispatchEvent(new Event('smartisax:resume'))", null); } }); } }
    """
    require(not has_lifecycle_dispatch(lifecycle_unreachable_evaluate_bad), "self-test: unreachable lifecycle evaluation accepted")

    lifecycle_unfocused_bad = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (hasFocus) { recordFocus(); } dispatchShellLifecycleEvent(); }
    void dispatchShellLifecycleEvent() { if (webView != null && isShellUrl(webView.getUrl())) { webView.post(() -> { if (webView != null && isShellUrl(webView.getUrl())) { webView.evaluateJavascript("window.dispatchEvent(new Event('smartisax:resume'))", null); } }); } }
    """
    require(not has_lifecycle_dispatch(lifecycle_unfocused_bad), "self-test: unfocused lifecycle dispatch accepted")

    lifecycle_dead_wrapper_bad = """
    void onResume() { dispatchShellLifecycleEvent(); }
    void onWindowFocusChanged(boolean hasFocus) { if (false) { if (hasFocus) { dispatchShellLifecycleEvent(); } } }
    void dispatchShellLifecycleEvent() { if (false) { if (webView != null && isShellUrl(webView.getUrl())) { webView.post(() -> { if (webView != null && isShellUrl(webView.getUrl())) { webView.evaluateJavascript("window.dispatchEvent(new Event('smartisax:resume'))", null); } }); } } }
    """
    require(not has_lifecycle_dispatch(lifecycle_dead_wrapper_bad), "self-test: dead wrapped lifecycle dispatch accepted")

    raf_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    raf_good = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { return; } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_bad), "self-test: unassigned RAF handle accepted")
    raf_each_move_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_each_move_bad), "self-test: per-move RAF scheduling accepted")
    raf_dead_guard_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { if (false) { return; } } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_dead_guard_bad), "self-test: dead RAF handle guard accepted")
    raf_unreachable_update_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { return; } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; return; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_unreachable_update_bad), "self-test: unreachable RAF update accepted")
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
    String key = "torch_state";
    void update() { Settings.System.putInt(resolver, key, 1); }
"""
    torch_good = """
CameraManager.TorchCallback callback = new CameraManager.TorchCallback() {
  void onTorchModeChanged(String id, boolean enabled) { torchEnabled = enabled; }
};
void update() { readSmartisanSetting("torch_state"); }
"""
    require(not has_camera_truth_only(torch_bad), "self-test: alternate torch_state write accepted")
    require(has_camera_truth_only(torch_good), "self-test: Camera callback truth rejected")

    transcript_bad = """
    const markers = "status.transcript formatResult renderReadout";
    function renderAgent(status) { if (false) { renderReadout(agentReadout, status.transcript.map(formatResult)); } renderReadout(agentReadout, []); }
    """
    transcript_good = """
    function renderAgent(status) { const transcriptRows = (status.transcript || []).map((entry) => formatResult(entry)); renderReadout(agentReadout, [{ key: "Transcript", value: transcriptRows.join("\\n") }]); }
    """
    require(not has_visible_agent_transcript(transcript_bad), "self-test: marker/dead transcript accepted")
    require(has_visible_agent_transcript(transcript_good), "self-test: rendered transcript rejected")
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

    debounce_scheduler = has_debounce_scheduler(shell_ts)
    deferred_completion = has_deferred_refresh_completion(shell_ts)
    contract_failures: list[str] = []
    collect_contract_failure(
        has_lifecycle_dispatch(shell_activity),
        "Shell lifecycle resume event dispatch from Activity resume/window focus",
        contract_failures,
    )
    collect_contract_failure(
        "const LIFECYCLE_REFRESH_DEBOUNCE_MS = 250" in shell_ts
        and debounce_scheduler,
        "250ms lifecycle refresh debounce",
        contract_failures,
    )
    collect_contract_failure(
        debounce_scheduler and deferred_completion,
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
        has_visible_agent_transcript(shell_ts),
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
