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


def exactly_one_source(directory: Path, stem: str) -> Path:
    candidates = [directory / f"{stem}.java", directory / f"{stem}.kt"]
    existing = [path for path in candidates if path.is_file()]
    require(len(existing) == 1, f"exactly one {stem} source")
    return existing[0]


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
    match = re.search(
        rf"\b(?:(?:void|boolean|int|long|String)\s+|(?:override\s+)?fun\s+){re.escape(name)}\s*\(",
        code_mask(text),
    )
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


def callback_body(text: str, callback: str) -> str:
    """Resolve a braced callback or a named top-level function."""
    stripped = code_mask(callback).strip()
    if re.fullmatch(r"[A-Za-z_$][\w$]*", stripped):
        return function_body(text, stripped)
    arrow = stripped.find("=>")
    function_match = re.search(r"\bfunction\s*\(", stripped)
    callback_start = arrow if arrow >= 0 else function_match.start() if function_match else -1
    if callback_start < 0 or "{" not in stripped[callback_start:]:
        return ""
    return extract_block_after(callback, callback_start)


def event_listener_callbacks(text: str, event_name: str) -> list[str]:
    """Return callback arguments only for registrations executed at module load."""
    callbacks: list[str] = []
    for target in ("window.addEventListener", "document.addEventListener"):
        for start, arguments in call_arguments(text, target):
            if source_depth_at(text, start) != 0 or has_top_level_return_before(text, start):
                continue
            parts = split_call_arguments(arguments)
            if len(parts) >= 2 and parts[0].strip("'\"") == event_name:
                callbacks.append(parts[1])
    return callbacks


def live_top_level_calls(body: str, call_name: str) -> list[tuple[int, str]]:
    """Return top-level calls that are not preceded by an unconditional return."""
    return [
        (start, arguments)
        for start, arguments in call_arguments(body, call_name)
        if source_depth_at(body, start) == 0 and not has_top_level_return_before(body, start)
    ]


def has_live_top_level_call(body: str, call_name: str) -> bool:
    return bool(live_top_level_calls(body, call_name))


def compact_code(text: str) -> str:
    return re.sub(r"\s+", "", code_mask(text))


def is_live_guard(condition: str) -> bool:
    """Reject trivially constant guard escape hatches."""
    compact = compact_code(condition).lower()
    return bool(compact) and not any(
        marker in compact
        for marker in ("||true", "true||", "&&false", "false&&")
    ) and compact not in {"true", "false", "!false", "!!true"}


def is_exact_busy_drag_condition(condition: str) -> bool:
    """Accept only the intended busy-or-dragging predicate, with no escape hatch."""
    return compact_code(condition) in {
        "isBusy||isDockDragging()",
        "isDockDragging()||isBusy",
    }


def has_leading_busy_drag_defer_guard(body: str) -> bool:
    """Require each refresh entry point to defer before it reads or renders."""
    for condition, branch, start in braced_if_blocks(body):
        if (
            source_depth_at(body, start) != 0
            or compact_code(body[:start])
            or not is_exact_busy_drag_condition(condition)
            or has_top_level_return_before(body, start)
        ):
            continue
        branch_masked = code_mask(branch)
        pending = [
            match
            for match in re.finditer(r"\bpendingStatusRefresh\s*=\s*true\s*;", branch_masked)
            if source_depth_at(branch, match.start()) == 0
        ]
        returns = [
            match
            for match in re.finditer(r"\breturn\s*;", branch_masked)
            if source_depth_at(branch, match.start()) == 0
        ]
        if any(
            pending_match.end() <= returned.start()
            and not has_top_level_return_before(branch, pending_match.start())
            for pending_match in pending
            for returned in returns
        ):
            return True
    return False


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


def css_declarations(rule: str) -> dict[str, str]:
    declarations: dict[str, str] = {}
    for declaration in rule.split(";"):
        if ":" not in declaration:
            continue
        name, value = declaration.split(":", 1)
        declarations[name.strip().lower()] = re.sub(r"\s+", " ", value.strip().lower())
    return declarations


def effective_css(css: str, selector: str, width: int) -> dict[str, str]:
    effective: dict[str, str] = {}
    for rule in css_rules(css, selector):
        effective.update(css_declarations(rule))
    for limit in (360,):
        if width <= limit:
            for block in css_media_blocks(css, f"@media (max-width: {limit}px)"):
                for rule in css_rules(block, selector):
                    effective.update(css_declarations(rule))
    return effective


def is_solid_css_color(value: str) -> bool:
    normalized = re.sub(r"\s+", " ", value.strip().lower())
    compact = normalized.replace(" ", "")
    if compact in {"none", "transparent", "inherit", "initial", "unset", "revert", "revert-layer"}:
        return False
    hexadecimal = re.fullmatch(r"#([0-9a-f]{3,8})", compact)
    if hexadecimal:
        digits = hexadecimal.group(1)
        if len(digits) in {3, 6}:
            return True
        if len(digits) == 4:
            return digits[-1] == "f"
        if len(digits) == 8:
            return digits[-2:] == "ff"
        return False
    functional = re.fullmatch(r"(rgba?|hsla?)\((.*)\)", normalized)
    if functional:
        name, arguments = functional.groups()
        alpha: str | None = None
        if "/" in arguments:
            arguments, alpha = (part.strip() for part in arguments.rsplit("/", 1))
        comma_separated = "," in arguments
        components = [part.strip() for part in arguments.split("," if comma_separated else " ") if part.strip()]
        if name in {"rgba", "hsla"} and alpha is None and comma_separated:
            if len(components) != 4:
                return False
            alpha = components.pop()
        if name in {"rgba", "hsla"} and alpha is None:
            return False
        if len(components) != 3:
            return False
        number = r"[+-]?(?:\d+(?:\.\d*)?|\.\d+)"
        if name.startswith("rgb"):
            components_valid = all(re.fullmatch(rf"{number}%?", component) for component in components)
        else:
            components_valid = bool(
                re.fullmatch(rf"{number}(?:deg|grad|rad|turn)?", components[0])
                and re.fullmatch(rf"{number}%", components[1])
                and re.fullmatch(rf"{number}%", components[2])
            )
        opaque_alpha = alpha is None or bool(re.fullmatch(r"(?:1(?:\.0*)?|100(?:\.0*)?%)", alpha))
        return components_valid and opaque_alpha
    # A variable name cannot prove that the resolved color is opaque. Keep this
    # contract deliberately local: Dock drag/expanded rules must name a color
    # whose alpha can be verified from the declaration itself.
    return False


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
    """Require statusChanged to be a single, pure structural comparison."""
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
    compact = compact_code(body)
    expected = {
        f"returnJSON.stringify({left})!==JSON.stringify({right});",
        f"returnJSON.stringify({right})!==JSON.stringify({left});",
    }
    return compact in expected


def has_scoped_change_only_rendering(shell_ts: str) -> bool:
    scopes = (
        ("refreshThemeStatus", "themeMode", "renderThemeStatus"),
        ("refreshQuickToggleStatus", "quickToggleStatus", "renderQuickToggleStatus"),
        ("refreshPortalStatus", "portalStatus", "renderPortal"),
        ("refreshAgentStatus", "agentStatus", "renderAgent"),
        ("refreshWirelessStatus", "wirelessStatus", "renderWirelessStatus"),
    )
    if not has_structural_status_changed(shell_ts):
        return False
    for refresh, current, render in scopes:
        body = function_body(shell_ts, refresh)
        if not has_leading_busy_drag_defer_guard(body) or not has_change_gate(body, current, render):
            return False
    return True


def has_debounce_scheduler(shell_ts: str) -> bool:
    scheduler = function_body(shell_ts, "scheduleStatusRefresh")
    masked = code_mask(scheduler)
    top_pending = [
        match
        for match in re.finditer(r"\bpendingStatusRefresh\s*=\s*true\s*;", masked)
        if source_depth_at(scheduler, match.start()) == 0
        and not has_top_level_return_before(scheduler, match.start())
    ]
    busy_branches = [
        (block, start)
        for condition, block, start in braced_if_blocks(scheduler)
        if is_exact_busy_drag_condition(condition)
        and source_depth_at(scheduler, start) == 0
        and not has_top_level_return_before(scheduler, start)
    ]
    busy_defer = False
    for block, branch_start in busy_branches:
        block_code = code_mask(block)
        returns = [
            match
            for match in re.finditer(r"\breturn\s*;", block_code)
            if source_depth_at(block, match.start()) == 0
        ]
        if top_pending and top_pending[0].end() <= branch_start and returns:
            busy_defer = True
            break
    timeout_assignments = [
        match
        for match in re.finditer(r"\b([A-Za-z_$][\w$]*)\s*=\s*(?:window\.)?setTimeout\s*\(", masked)
        if source_depth_at(scheduler, match.start()) == 0
        and not has_top_level_return_before(scheduler, match.start())
    ]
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
        and not has_top_level_return_before(action, action_flush)
        and not has_top_level_return_before(finish_drag, drag_flush)
    )


def has_action_busy_drag_deferral(shell_ts: str) -> bool:
    """Do not let a UI action start or repaint while the Dock is dragging."""
    return has_leading_busy_drag_defer_guard(function_body(shell_ts, "runAction"))


def has_stable_quick_toggle_dom(shell_ts: str) -> bool:
    """Require status refreshes to patch the existing quick-toggle subtree."""
    masked = code_mask(shell_ts)
    render = function_body(shell_ts, "renderQuickToggles")
    ensure = function_body(shell_ts, "ensureQuickToggleView")
    if not render or not ensure or "quickToggles.replaceChildren" in masked:
        return False
    compact_ensure = compact_code(ensure)
    compact_render = compact_code(render)
    guarded_singleton = (
        "if(quickToggleView){returnquickToggleView;}" in compact_ensure
        and "quickToggleView=view;" in compact_ensure
        and "returnview;" in compact_ensure
    )
    built_once = (
        'document.createElement("button")' in ensure
        and "quickToggles.append(" in ensure
        and 'document.createElement("button")' not in render
    )
    patched_in_place = all(
        marker in compact_render
        for marker in (
            "constview=ensureQuickToggleView();",
            "view.buttons.get(definition.key)",
            "button.disabled=",
            "nodes.state.textContent=quickToggleStateLabel(item);",
        )
    ) and 'button.classList.toggle("is-on"' in render
    return guarded_singleton and built_once and patched_in_place


def has_quick_toggle_settle_refresh(shell_ts: str) -> bool:
    """Require async switches to settle through a targeted, bounded refresh."""
    refresh = compact_code(function_body(shell_ts, "refreshQuickToggleStatus"))
    action = compact_code(function_body(shell_ts, "runQuickToggleAction"))
    settle = compact_code(function_body(shell_ts, "scheduleQuickToggleSettleRefresh"))
    busy = compact_code(function_body(shell_ts, "setBusy"))
    return all(
        (
            "constQUICK_TOGGLE_SETTLE_DELAY_MS=" in compact_code(shell_ts),
            "constQUICK_TOGGLE_SETTLE_MAX_ATTEMPTS=" in compact_code(shell_ts),
            "letquickTogglePendingKey:string|null=null;" in compact_code(shell_ts),
            "if(quickTogglePendingKey!==null){return;}" in refresh,
            "quickTogglePendingKey=key;" in action,
            "scheduleQuickToggleSettleRefresh(key,expectedEnabled);" in action,
            "native.getQuickToggleStatus.bind(native)" in settle,
            "attempt+1>=QUICK_TOGGLE_SETTLE_MAX_ATTEMPTS" in settle,
            "scheduleQuickToggleSettleRefresh(key,expectedEnabled,attempt+1);" in settle,
            "quickTogglePendingKey===quickKey" in busy,
        )
    )


def has_matching_half_dock_height(shell_ts: str, shell_css: str) -> bool:
    """Keep drag snap math aligned with the declarative half-height CSS."""
    compact_ts = compact_code(shell_ts)
    half_rules = css_rules(shell_css, '.map-home[data-dock-snap="half"]')
    return (
        "constDOCK_HALF_VIEWPORT_RATIO=0.68;" in compact_ts
        and "constDOCK_HALF_MAX_PX=620;" in compact_ts
        and "half:Math.min(Math.round(viewport*DOCK_HALF_VIEWPORT_RATIO),DOCK_HALF_MAX_PX)" in compact_ts
        and any(css_declarations(rule).get("--dock-height") == "min(68dvh, 620px)" for rule in half_rules)
    )


def has_flush_pending_status_refresh(shell_ts: str) -> bool:
    body = function_body(shell_ts, "flushPendingStatusRefresh")
    if not body:
        return False
    masked = code_mask(body)
    reset = re.search(r"\bpendingStatusRefresh\s*=\s*false\s*;", masked)
    if (
        not reset
        or source_depth_at(body, reset.start()) != 0
        or has_top_level_return_before(body, reset.start())
    ):
        return False
    pending_guarded = False
    busy_drag_guarded = False
    for condition, branch, branch_start in braced_if_blocks(body):
        compact_condition = compact_code(condition)
        branch_returns = [
            match
            for match in re.finditer(r"\breturn\s*;", code_mask(branch))
            if source_depth_at(branch, match.start()) == 0
        ]
        if (
            source_depth_at(body, branch_start) == 0
            and is_live_guard(condition)
            and "pendingStatusRefresh" in compact_condition
            and ("!pendingStatusRefresh" in compact_condition or "pendingStatusRefresh===false" in compact_condition)
            and branch_returns
            and branch_start < reset.start()
        ):
            pending_guarded = True
        if (
            source_depth_at(body, branch_start) == 0
            and is_exact_busy_drag_condition(condition)
            and branch_returns
            and branch_start < reset.start()
        ):
            busy_drag_guarded = True
    if not pending_guarded or not busy_drag_guarded:
        return False
    calls: list[int] = []
    expected = (
        "refreshThemeStatus",
        "refreshQuickToggleStatus",
        "refreshPortalStatus",
        "refreshAgentStatus",
        "refreshWirelessStatus",
    )
    for refresh in expected:
        refresh_calls = live_top_level_calls(body, refresh)
        if len(refresh_calls) != 1 or refresh_calls[0][0] <= reset.end():
            return False
        calls.append(refresh_calls[0][0])
    other_refreshes = re.findall(r"\b(refresh[A-Za-z_$\d]*)\s*\(", masked)
    return sorted(other_refreshes) == sorted(expected) and len(set(calls)) == len(expected)


def has_lifecycle_refresh_wiring(shell_ts: str) -> bool:
    resume_callbacks = event_listener_callbacks(shell_ts, "smartisax:resume")
    resume_wired = False
    for callback in resume_callbacks:
        if compact_code(callback) == "scheduleStatusRefresh":
            resume_wired = True
            break
        body = callback_body(shell_ts, callback)
        if has_live_top_level_call(body, "scheduleStatusRefresh"):
            resume_wired = True
            break
    visible_wired = False
    for callback in event_listener_callbacks(shell_ts, "visibilitychange"):
        body = callback_body(shell_ts, callback)
        for condition, branch, start in braced_if_blocks(body):
            if (
                source_depth_at(body, start) == 0
                and compact_code(condition) in {"!document.hidden", "document.hidden===false"}
                and is_live_guard(condition)
                and not has_top_level_return_before(body, start)
                and has_live_top_level_call(branch, "scheduleStatusRefresh")
            ):
                visible_wired = True
    return resume_wired and visible_wired and has_flush_pending_status_refresh(shell_ts)


def has_deferred_refresh_flow(shell_ts: str) -> bool:
    return (
        has_debounce_scheduler(shell_ts)
        and has_deferred_refresh_completion(shell_ts)
        and has_flush_pending_status_refresh(shell_ts)
    )


def has_running_polling(shell_ts: str) -> bool:
    start = function_body(shell_ts, "startStatusPolling")
    stop = function_body(shell_ts, "stopStatusPolling")
    stop_first = live_top_level_calls(start, "stopStatusPolling")
    hidden_guard_starts = []
    for condition, block, branch_start in braced_if_blocks(start):
        if (
            compact_code(condition) not in {"document.hidden", "document.hidden===true"}
            or source_depth_at(start, branch_start) != 0
            or not is_live_guard(condition)
            or has_top_level_return_before(start, branch_start)
        ):
            continue
        returns = [
            match
            for match in re.finditer(r"\breturn\s*;", code_mask(block))
            if source_depth_at(block, match.start()) == 0
            and not has_top_level_return_before(block, match.start())
        ]
        if returns:
            hidden_guard_starts.append(branch_start)
    guarded_blocks = [
        (condition, block, branch_start)
        for condition, block, branch_start in braced_if_blocks(start)
        if source_depth_at(start, branch_start) == 0
        and is_live_guard(condition)
        and not has_top_level_return_before(start, branch_start)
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
                if (
                    source_depth_at(block, assignment.start()) != 0
                    or has_top_level_return_before(block, assignment.start())
                ):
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
        for call_start, arguments in live_top_level_calls(stop, "clearInterval")
        if len(split_call_arguments(arguments)) == 1
        and not has_top_level_return_before(stop, call_start)
    }
    teardown = {"agentPollId", "portalPollId"}.issubset(cleared_handles)
    interval_starts = [
        assignment.start()
        for assignment in re.finditer(r"\b(?:agentPollId|portalPollId)\s*=\s*(?:window\.)?setInterval\s*\(", code_mask(start))
    ]
    first_interval = min(interval_starts) if interval_starts else len(start)
    top_level_call_starts = [
        match.start()
        for match in re.finditer(r"\b([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*\(", code_mask(start))
        if match.group(1) not in {"if", "for", "while", "switch", "catch", "function"}
        and source_depth_at(start, match.start()) == 0
        and not has_top_level_return_before(start, match.start())
    ]
    stop_is_first_live_call = bool(
        len(stop_first) == 1
        and top_level_call_starts
        and stop_first[0][0] == min(top_level_call_starts)
    )
    hidden_guard_after_stop_before_intervals = bool(
        len(stop_first) == 1
        and any(
            stop_first[0][0] < branch_start < first_interval
            for branch_start in hidden_guard_starts
        )
    )
    return (
        len(stop_first) == 1
        and stop_is_first_live_call
        and stop_first[0][0] < first_interval
        and hidden_guard_after_stop_before_intervals
        and agent_guard
        and portal_guard
        and teardown
        and len(call_arguments(start, "setInterval")) == 2
    )


def has_refresh_polling_rearm(shell_ts: str) -> bool:
    for refresh_name, status_name in (
        ("refreshAgentStatus", "agentStatus"),
        ("refreshPortalStatus", "portalStatus"),
    ):
        body = function_body(shell_ts, refresh_name)
        masked = code_mask(body)
        assignments = [
            match
            for match in re.finditer(rf"\b{re.escape(status_name)}\s*=\s*[^;]+;", masked)
            if source_depth_at(body, match.start()) == 0
            and not has_top_level_return_before(body, match.start())
        ]
        starts = live_top_level_calls(body, "startStatusPolling")
        if not assignments or len(starts) != 1 or starts[0][0] <= assignments[-1].end():
            return False
    return True


def has_action_polling_rearm(shell_ts: str) -> bool:
    """Require action-return polling to rebuild after pending status is flushed."""
    action = function_body(shell_ts, "runAction")
    masked = code_mask(action)
    finally_match = re.search(r"\bfinally\s*\{", masked)
    if not finally_match:
        return False
    opening = masked.find("{", finally_match.start())
    closing = matching_brace(action, opening)
    finalizer = action[opening + 1 : closing]
    finalizer_masked = code_mask(finalizer)

    not_busy = next(
        (
            match
            for match in re.finditer(r"\bisBusy\s*=\s*false\s*;", finalizer_masked)
            if source_depth_at(finalizer, match.start()) == 0
        ),
        None,
    )
    pending = next(
        (
            match
            for match in re.finditer(r"\bpendingStatusRefresh\s*=\s*true\s*;", finalizer_masked)
            if source_depth_at(finalizer, match.start()) == 0
        ),
        None,
    )
    controls = live_top_level_calls(finalizer, "setBusy")
    flushes = live_top_level_calls(finalizer, "flushPendingStatusRefresh")
    starts = live_top_level_calls(finalizer, "startStatusPolling")
    if not not_busy or not pending or len(controls) != 1 or len(flushes) != 1 or len(starts) != 1:
        return False
    if compact_code(controls[0][1]) != "false":
        return False
    return (
        not_busy.start()
        < controls[0][0]
        < pending.start()
        < flushes[0][0]
        < starts[0][0]
        and not has_top_level_return_before(finalizer, starts[0][0])
    )


def has_visibility_polling_wiring(shell_ts: str) -> bool:
    for callback in event_listener_callbacks(shell_ts, "visibilitychange"):
        visibility = callback_body(shell_ts, callback)
        hidden_branches = [
            (block, start)
            for condition, block, start in braced_if_blocks(visibility)
            if compact_code(condition) in {"document.hidden", "document.hidden===true"}
            and source_depth_at(visibility, start) == 0
            and is_live_guard(condition)
            and not has_top_level_return_before(visibility, start)
        ]
        if not hidden_branches:
            continue
        hidden, hidden_start = hidden_branches[0]
        hidden_stops = live_top_level_calls(hidden, "stopStatusPolling")
        hidden_returns = [
            match
            for match in re.finditer(r"\breturn\s*;", code_mask(hidden))
            if source_depth_at(hidden, match.start()) == 0
        ]
        hidden_stops_and_returns = bool(
            len(hidden_stops) == 1
            and hidden_returns
            and hidden_stops[0][0] < hidden_returns[0].start()
            and not call_arguments(hidden, "startStatusPolling")
            and not call_arguments(hidden, "scheduleStatusRefresh")
        )
        branch_start = visibility.find(hidden)
        branch_end = branch_start + len(hidden)
        visible_starts = [call for call in live_top_level_calls(visibility, "startStatusPolling") if call[0] >= branch_end]
        visible_schedules = [call for call in live_top_level_calls(visibility, "scheduleStatusRefresh") if call[0] >= branch_end]
        if hidden_stops_and_returns and visible_schedules and visible_starts:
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
        and not has_top_level_return_before(resume, match.start())
    ]
    dispatches_resume = bool(resume_dispatches)
    focus_branches = [
        block
        for condition, block, start in braced_if_blocks(focus)
        if re.fullmatch(r"\s*hasFocus\s*", condition)
        and source_depth_at(focus, start) == 0
        and not has_top_level_return_before(focus, start)
    ]
    focus_dispatches = sum(
        1
        for block in focus_branches
        for match in re.finditer(r"\bdispatchShellLifecycleEvent\s*\(\s*\)", block)
        if source_depth_at(block, match.start()) == 0
        and not has_top_level_return_before(block, match.start())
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
        and is_live_guard(condition)
        and "||" not in compact_code(condition)
        and not has_top_level_return_before(dispatch, start)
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
                    and is_live_guard(condition)
                    and "||" not in compact_condition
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
        raf_callback_body = (
            extract_block_after(callback, callback_start)
            if callback_start >= 0 and "{" in callback_masked[callback_start:]
            else ""
        )
        callback_body_masked = code_mask(raf_callback_body)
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
            and source_depth_at(raf_callback_body, cleared) == 0
            and source_depth_at(raf_callback_body, update.start()) == 0
            and not has_top_level_return_before(raf_callback_body, update.start())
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
    finish_cancel_calls = live_top_level_calls(finish_drag, "cancelPendingDragFrame")
    finish_cancels = len(finish_cancel_calls) == 1
    cancel_position = finish_cancel_calls[0][0] if finish_cancels else -1
    finish_masked = code_mask(finish_drag)
    read_or_snap_before_cancel = bool(
        cancel_position >= 0
        and re.search(
            r"\bpendingDrag(?:ClientY|Coordinate)\b|\b(?:updateDrag|snap[A-Za-z_$\d]*)\s*\(",
            finish_masked[:cancel_position],
        )
    )
    finish_cancels_before_read_or_snap = finish_cancels and not read_or_snap_before_cancel
    pointer_finishes = len(live_top_level_calls(pointer_finish, "finishDrag")) == 1
    touch_finishes = len(live_top_level_calls(touch_finish, "finishDrag")) == 1

    def callback_parameter(callback: str) -> str:
        name = compact_code(callback)
        if re.fullmatch(r"[A-Za-z_$][\w$]*", name):
            signature = re.search(
                rf"\bfunction\s+{re.escape(name)}\s*\(\s*([A-Za-z_$][\w$]*)",
                code_mask(shell_ts),
            )
            return signature.group(1) if signature else ""
        signature = re.search(r"(?:\(\s*)?([A-Za-z_$][\w$]*)[^=]*=>", code_mask(callback))
        return signature.group(1) if signature else ""

    def listener_uses(event_name: str, finish_name: str | None = None) -> bool:
        for callback in event_listener_callbacks(shell_ts, event_name):
            if finish_name is not None:
                if compact_code(callback) == finish_name:
                    body = function_body(shell_ts, finish_name)
                    if has_live_top_level_call(body, "finishDrag"):
                        return True
                continue
            body = callback_body(shell_ts, callback)
            schedules = live_top_level_calls(body, "scheduleDragUpdate")
            direct_updates = call_arguments(body, "updateDrag")
            if len(schedules) != 1:
                continue
            scheduled_parts = split_call_arguments(schedules[0][1])
            if len(scheduled_parts) != 1:
                continue
            scheduled_coordinate = compact_code(scheduled_parts[0])
            parameter = callback_parameter(callback)
            coordinate_ok = scheduled_coordinate == f"{parameter}.clientY"
            if event_name == "touchmove":
                touch_match = re.fullmatch(r"([A-Za-z_$][\w$]*)\.clientY", scheduled_coordinate)
                coordinate_ok = bool(
                    touch_match
                    and re.search(
                        rf"\b(?:const|let)\s+{re.escape(touch_match.group(1))}\s*=\s*changedTouch\s*\(\s*{re.escape(parameter)}\s*\)",
                        code_mask(body),
                    )
                )
            if (
                not direct_updates
                and coordinate_ok
            ):
                return True
        return False

    moves = (
        listener_uses("pointermove")
        and listener_uses("touchmove")
    )
    normal_wiring = listener_uses("pointerup", "finish") and listener_uses("touchend", "touchFinish")
    cancel_wiring = listener_uses("pointercancel", "finish") and listener_uses("touchcancel", "touchFinish")
    completion = (
        finish_cancels_before_read_or_snap
        and pointer_finishes
        and touch_finishes
        and normal_wiring
        and cancel_wiring
    )
    return single_frame_guard and pending_before_guard and scheduled_update and cancellation and moves and completion


def has_dock_css_contract(shell_css: str) -> bool:
    states = (
        ".tool-dock",
        ".map-home.is-dragging .tool-dock",
        '.map-home[data-dock-snap="expanded"] .tool-dock',
    )
    for state in states:
        rules = css_rules(shell_css, state)
        if not rules or not any(css_declarations(rule).get("backdrop-filter") == "none" for rule in rules):
            return False
        for theme in ("light", "dark"):
            themed = css_rules(shell_css, f':root[data-theme="{theme}"] {state}')
            colors = [
                declarations.get("background-color") or declarations.get("background", "")
                for declarations in map(css_declarations, themed)
            ]
            if not any(is_solid_css_color(color) for color in colors if color):
                return False
    return True


def has_brightness_css_contract(shell_css: str) -> bool:
    selectors = (".quick-brightness", ".quick-brightness-label", ".quick-brightness-mode")
    for width in (360, 412, 432):
        effective = {selector: effective_css(shell_css, selector, width) for selector in selectors}
        expected_tracks = (
            "minmax(0, 1fr) max-content"
            if width == 360
            else "max-content minmax(96px, 1fr) max-content"
        )
        if effective[".quick-brightness"].get("grid-template-columns") != expected_tracks:
            return False
        if width == 360 and effective[".quick-brightness-label"].get("grid-column") not in {
            "1 / -1",
            "1/-1",
        }:
            return False
        for selector in selectors:
            declarations = effective[selector]
            if declarations.get("overflow") in {"hidden", "clip"}:
                return False
            if declarations.get("text-overflow") in {"ellipsis", "clip"}:
                return False
            for property_name in ("width", "min-width", "max-width"):
                value = declarations.get(property_name, "")
                if value and value not in {"auto", "0", "0px", "100%", "none"}:
                    return False
    return True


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
    callback_truth = False
    masked_source = code_mask(source)
    callback_pattern = (
        r"(?:\bnew\s+CameraManager\.TorchCallback|\bobject\s*:\s*CameraManager\.TorchCallback)"
        r"\s*\(\s*\)\s*\{"
    )
    for callback_match in re.finditer(callback_pattern, masked_source):
        opening = masked_source.find("{", callback_match.start())
        callback_class = source[opening + 1 : matching_brace(source, opening)]
        signature = re.search(
            r"(?:\bvoid\s+onTorchModeChanged\s*\(\s*String\s+[A-Za-z_$][\w$]*\s*,\s*boolean\s+([A-Za-z_$][\w$]*)\s*\)"
            r"|\boverride\s+fun\s+onTorchModeChanged\s*\(\s*[A-Za-z_$][\w$]*\s*:\s*String\s*,\s*([A-Za-z_$][\w$]*)\s*:\s*Boolean\s*\))",
            code_mask(callback_class),
        )
        if not signature:
            continue
        enabled_name = signature.group(1) or signature.group(2)
        method = method_body(callback_class, "onTorchModeChanged")
        assignments = [
            match
            for match in re.finditer(
                rf"\btorchEnabled\s*=\s*{re.escape(enabled_name)}\s*;?",
                code_mask(method),
            )
            if source_depth_at(method, match.start()) == 0
            and not has_top_level_return_before(method, match.start())
        ]
        if len(assignments) == 1:
            callback_truth = True
            break
    return not torch_write and callback_truth


def has_post_check_format_result(shell_ts: str) -> bool:
    body = function_body(shell_ts, "formatResult")
    for condition, branch, start in braced_if_blocks(body):
        if (
            source_depth_at(body, start) != 0
            or compact_code(condition) not in {"result.postActionCheck", "result.postActionCheck!=null", "result.postActionCheck!==null"}
            or not is_live_guard(condition)
            or has_top_level_return_before(body, start)
        ):
            continue
        returned = re.search(r"\breturn\s+([`'\"][^;]*post-check:[^;]*);", branch)
        if returned and source_depth_at(branch, returned.start()) == 0 and not has_top_level_return_before(branch, returned.start()):
            return True
    return False


def has_visible_agent_transcript(shell_ts: str, shell_html: str) -> bool:
    body = function_body(shell_ts, "renderAgent")
    html_element = re.search(r"<([a-zA-Z][\w-]*)\b[^>]*\bid=['\"]agentTranscript['\"][^>]*>", shell_html)
    if not body or not html_element or re.search(r"\bhidden\b|display\s*:\s*none", html_element.group(0), re.IGNORECASE):
        return False
    binding = next(
        (
            match
            for match in re.finditer(
                r"\b(?:const|let)\s+([A-Za-z_$][\w$]*)\s*=\s*(?:byId(?:<[^;>]+>)?|document\.getElementById)\s*\(\s*['\"]agentTranscript['\"]\s*\)",
                shell_ts,
            )
            if re.match(r"\s*(?:const|let)\b", code_mask(shell_ts)[match.start() :])
            and source_depth_at(shell_ts, match.start()) == 0
        ),
        None,
    )
    if not binding or not has_post_check_format_result(shell_ts):
        return False
    element_name = binding.group(1)
    masked = code_mask(body)
    for assignment in re.finditer(
        r"\b(?:const|let)\s+([A-Za-z_$][\w$]*)\s*=\s*[^;]*\bstatus\.transcript\b[^;]*\.slice\s*\([^;]*\)\.map\s*\(",
        masked,
    ):
        if source_depth_at(body, assignment.start()) != 0 or has_top_level_return_before(body, assignment.start()):
            continue
        items_name = assignment.group(1)
        map_open = masked.find("(", masked.find(".map", assignment.start()))
        map_close = matching_parenthesis(body, map_open)
        map_callback = body[map_open + 1 : map_close]
        callback_masked = code_mask(map_callback)
        entry_match = re.search(r"(?:\(\s*)?([A-Za-z_$][\w$]*)[^=]*=>", callback_masked)
        if not entry_match:
            continue
        entry_name = entry_match.group(1)
        mapped_body = callback_body(shell_ts, map_callback)
        formatted_flow = False
        for condition, branch, branch_start in braced_if_blocks(mapped_body):
            if (
                compact_code(condition) not in {f"{entry_name}.result", f"{entry_name}.result!=null", f"{entry_name}.result!==null"}
                or not is_live_guard(condition)
                or has_top_level_return_before(mapped_body, branch_start)
            ):
                continue
            formatted = re.search(
                rf"\b([A-Za-z_$][\w$]*)\.textContent\s*=\s*formatResult\s*\(\s*{re.escape(entry_name)}\.result\s*\)\s*;",
                code_mask(branch),
            )
            if not formatted or has_top_level_return_before(branch, formatted.start()):
                continue
            formatted_name = formatted.group(1)
            for append_match in re.finditer(r"\b([A-Za-z_$][\w$]*)\.append\s*\(", code_mask(branch)):
                opening = code_mask(branch).find("(", append_match.start())
                closing = matching_parenthesis(branch, opening)
                if (
                    source_depth_at(branch, append_match.start()) == 0
                    and not has_top_level_return_before(branch, append_match.start())
                    and re.search(rf"\b{re.escape(formatted_name)}\b", code_mask(branch[opening + 1 : closing]))
                    and re.search(rf"\breturn\s+{re.escape(append_match.group(1))}\s*;", code_mask(mapped_body))
                ):
                    formatted_flow = True
                    break
        replaces_items = any(
            compact_code(arguments) in {f"...{items_name}", items_name}
            for method in (f"{element_name}.replaceChildren", f"{element_name}.append")
            for _, arguments in live_top_level_calls(body, method)
        )
        if formatted_flow and replaces_items:
            return True
    return False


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
        f"function {name}() {{ if (isBusy || isDockDragging()) {{ pendingStatusRefresh = true; return; }} "
        f"const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; "
        f"{current} = nextStatus; {render}(); }}"
        for name, current, render in scopes
    )
    scoped_bad = structural_status_changed + "".join(
        f"function {name}() {{ if (isBusy || isDockDragging()) {{ pendingStatusRefresh = true; return; }} "
        f"const nextStatus = readStatus(); if (false) {{ if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; {render}(); }} }}"
        for name, current, render in scopes
    )
    scoped_good = structural_status_changed + scoped_functions
    scoped_marker_bad = structural_status_changed + "".join(
        f'function {name}() {{ if (isBusy || isDockDragging()) {{ pendingStatusRefresh = true; return; }} '
        f'const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; const marker = "{render}()"; }}'
        for name, current, render in scopes
    )
    scoped_constant_true_bad = "function statusChanged(left, right) { return true; }" + scoped_functions
    scoped_constant_false_bad = "function statusChanged(left, right) { return false; }" + scoped_functions
    scoped_mutating_bad = "function statusChanged(left, right) { left = normalize(left); return JSON.stringify(left) !== JSON.stringify(right); }" + scoped_functions
    scoped_unreachable_bad = structural_status_changed + "".join(
        f"function {name}() {{ if (isBusy || isDockDragging()) {{ pendingStatusRefresh = true; return; }} "
        f"const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; {current} = nextStatus; return; {render}(); }}"
        for name, current, render in scopes
    )
    scoped_no_entry_guard_bad = structural_status_changed + "".join(
        f"function {name}() {{ const nextStatus = readStatus(); if (!statusChanged({current}, nextStatus)) return; "
        f"{current} = nextStatus; {render}(); }}"
        for name, current, render in scopes
    )
    scoped_and_guard_bad = scoped_good.replace(
        "if (isBusy || isDockDragging())",
        "if (isBusy && isDockDragging())",
    )
    scoped_constant_guard_bad = scoped_good.replace(
        "if (isBusy || isDockDragging())",
        "if (isBusy || isDockDragging() || true)",
    )
    require(not has_scoped_change_only_rendering(scoped_bad), "self-test: if(false) scoped render accepted")
    require(not has_scoped_change_only_rendering(scoped_marker_bad), "self-test: renderer string marker accepted")
    require(not has_scoped_change_only_rendering(scoped_constant_true_bad), "self-test: constant-true statusChanged accepted")
    require(not has_scoped_change_only_rendering(scoped_constant_false_bad), "self-test: constant-false statusChanged accepted")
    require(not has_scoped_change_only_rendering(scoped_mutating_bad), "self-test: mutating statusChanged accepted")
    require(not has_scoped_change_only_rendering(scoped_unreachable_bad), "self-test: unreachable scoped renderer accepted")
    require(not has_scoped_change_only_rendering(scoped_no_entry_guard_bad), "self-test: refresh entry without busy/drag defer guard accepted")
    require(not has_scoped_change_only_rendering(scoped_and_guard_bad), "self-test: refresh entry busy-and-dragging guard accepted")
    require(not has_scoped_change_only_rendering(scoped_constant_guard_bad), "self-test: refresh entry constant-true guard accepted")
    require(has_scoped_change_only_rendering(scoped_good), "self-test: straight-line scoped render rejected")

    deferred_bad = """
    const marker = "LIFECYCLE_REFRESH_DEBOUNCE_MS flushPendingStatusRefresh";
    function scheduleStatusRefresh() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => {}, LIFECYCLE_REFRESH_DEBOUNCE_MS); flushPendingStatusRefresh(); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); }
    """
    deferred_good = """
    function scheduleStatusRefresh() { pendingStatusRefresh = true; if (isBusy || isDockDragging()) { return; } clearTimeout(lifecycleRefreshTimer); lifecycleRefreshTimer = setTimeout(() => { lifecycleRefreshTimer = null; flushPendingStatusRefresh(); }, LIFECYCLE_REFRESH_DEBOUNCE_MS); }
    function flushPendingStatusRefresh() { if (!pendingStatusRefresh) { return; } if (isBusy || isDockDragging()) { return; } pendingStatusRefresh = false; refreshThemeStatus(); refreshQuickToggleStatus(); refreshPortalStatus(); refreshAgentStatus(); refreshWirelessStatus(); }
    function runAction() { isBusy = false; setBusy(false); flushPendingStatusRefresh(); }
    function finishDrag() { root.classList.remove("is-dragging"); flushPendingStatusRefresh(); }
    window.addEventListener("smartisax:resume", scheduleStatusRefresh);
    document.addEventListener("visibilitychange", () => { if (!document.hidden) { scheduleStatusRefresh(); } });
    """
    require(not has_deferred_refresh_flow(deferred_bad), "self-test: empty timeout/immediate flush accepted")
    require(has_deferred_refresh_flow(deferred_good), "self-test: deferred refresh flow rejected")

    action_drag_good = """
    function runAction() { if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; } performAction(); }
    """
    action_drag_busy_only_bad = """
    function runAction() { if (isBusy) { pendingStatusRefresh = true; return; } performAction(); }
    """
    require(has_action_busy_drag_deferral(action_drag_good), "self-test: action busy/drag deferral rejected")
    require(
        not has_action_busy_drag_deferral(action_drag_busy_only_bad),
        "self-test: action guard that ignores Dock dragging accepted",
    )

    deferred_and_guard_bad = deferred_good.replace(
        "if (isBusy || isDockDragging())",
        "if (isBusy && isDockDragging())",
    )
    deferred_constant_guard_bad = deferred_good.replace(
        "if (isBusy || isDockDragging())",
        "if (isBusy || isDockDragging() || true)",
    )
    deferred_negated_guard_bad = deferred_good.replace(
        "if (isBusy || isDockDragging())",
        "if (!isBusy || !isDockDragging())",
    )
    deferred_schedule_and_bad = deferred_good.replace(
        "pendingStatusRefresh = true; if (isBusy || isDockDragging())",
        "pendingStatusRefresh = true; if (isBusy && isDockDragging())",
    )
    deferred_flush_and_bad = deferred_good.replace(
        "if (!pendingStatusRefresh) { return; } if (isBusy || isDockDragging())",
        "if (!pendingStatusRefresh) { return; } if (isBusy && isDockDragging())",
    )
    require(not has_deferred_refresh_flow(deferred_and_guard_bad), "self-test: busy-and-dragging deferred refresh guard accepted")
    require(not has_deferred_refresh_flow(deferred_constant_guard_bad), "self-test: constant-true deferred refresh guard accepted")
    require(not has_deferred_refresh_flow(deferred_negated_guard_bad), "self-test: negated deferred refresh guard accepted")
    require(not has_deferred_refresh_flow(deferred_schedule_and_bad), "self-test: schedule busy-and-dragging guard accepted")
    require(not has_deferred_refresh_flow(deferred_flush_and_bad), "self-test: flush busy-and-dragging guard accepted")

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
    lifecycle_marker_bad = deferred_good.replace(
        'window.addEventListener("smartisax:resume", scheduleStatusRefresh);',
        'const marker = "window.addEventListener(smartisax:resume, scheduleStatusRefresh)";',
    )
    lifecycle_visible_bad = deferred_good.replace(
        'if (!document.hidden) { scheduleStatusRefresh(); }',
        'if (!document.hidden) { const marker = "scheduleStatusRefresh()"; }',
    )
    flush_unused_bad = deferred_good.replace(
        'function flushPendingStatusRefresh() { if (!pendingStatusRefresh) { return; } if (isBusy || isDockDragging()) { return; } pendingStatusRefresh = false; refreshThemeStatus(); refreshQuickToggleStatus(); refreshPortalStatus(); refreshAgentStatus(); refreshWirelessStatus(); }',
        'function flushPendingStatusRefresh() { pendingStatusRefresh = false; } function unusedRefreshHelper() { refreshThemeStatus(); refreshQuickToggleStatus(); refreshPortalStatus(); refreshAgentStatus(); refreshWirelessStatus(); }',
    )
    flush_reset_bad = deferred_good.replace("pendingStatusRefresh = false;", "pendingStatusRefresh = true;", 1)
    lifecycle_nested_bad = deferred_good.replace(
        'window.addEventListener("smartisax:resume", scheduleStatusRefresh);\n    document.addEventListener("visibilitychange", () => { if (!document.hidden) { scheduleStatusRefresh(); } });',
        'function neverCalled() { window.addEventListener("smartisax:resume", scheduleStatusRefresh); '
        'document.addEventListener("visibilitychange", () => { if (!document.hidden) { scheduleStatusRefresh(); } }); }',
    )
    require(has_lifecycle_refresh_wiring(deferred_good), "self-test: lifecycle refresh listener wiring rejected")
    require(not has_lifecycle_refresh_wiring(lifecycle_marker_bad), "self-test: lifecycle listener string marker accepted")
    require(not has_lifecycle_refresh_wiring(lifecycle_visible_bad), "self-test: visibility marker refresh accepted")
    require(not has_lifecycle_refresh_wiring(lifecycle_nested_bad), "self-test: non-top-level lifecycle listeners accepted")
    require(not has_flush_pending_status_refresh(flush_unused_bad), "self-test: unused five-domain refresh helper accepted")
    require(not has_flush_pending_status_refresh(flush_reset_bad), "self-test: pending refresh reset omitted")

    polling_bad = """
    function startStatusPolling() { if (agentStatus.running) { agentPollId = setInterval(refreshAgentStatus, 7); } if (portalStatus.running) { portalPollId = setInterval(refreshPortalStatus, 9); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    document.addEventListener("visibilitychange", () => { if (document.hidden) { stopStatusPolling(); startStatusPolling(); return; } startStatusPolling(); });
    """
    polling_good = """
    function startStatusPolling() { stopStatusPolling(); if (document.hidden) { return; } if (agentStatus.running) { agentPollId = setInterval(refreshAgentStatus, AGENT_POLL_INTERVAL_MS); } if (portalStatus.running) { portalPollId = setInterval(() => refreshPortalStatus(), PORTAL_POLL_INTERVAL_MS); } }
    function stopStatusPolling() { clearInterval(agentPollId); clearInterval(portalPollId); }
    function refreshAgentStatus() { const nextAgent = readAgent(); if (!statusChanged(agentStatus, nextAgent)) return; agentStatus = nextAgent; renderAgent(); startStatusPolling(); }
    function refreshPortalStatus() { const nextPortal = readPortal(); if (!statusChanged(portalStatus, nextPortal)) return; portalStatus = nextPortal; renderPortal(); startStatusPolling(); }
    document.addEventListener("visibilitychange", () => { if (document.hidden) { stopStatusPolling(); return; } scheduleStatusRefresh(); startStatusPolling(); });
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
    require(has_refresh_polling_rearm(polling_good), "self-test: status-change polling re-arm rejected")
    polling_hidden_debounce_rearm_bad = polling_good.replace(
        "stopStatusPolling(); if (document.hidden) { return; }",
        "stopStatusPolling();",
        1,
    )
    polling_no_rearm_bad = polling_good.replace("renderAgent(); startStatusPolling();", "renderAgent();").replace(
        "renderPortal(); startStatusPolling();", "renderPortal();"
    )
    polling_dead_start_bad = polling_good.replace(
        "function startStatusPolling() { stopStatusPolling();",
        "function startStatusPolling() { return; stopStatusPolling();",
    )
    polling_dead_stop_bad = polling_good.replace(
        "function stopStatusPolling() { clearInterval(agentPollId);",
        "function stopStatusPolling() { return; clearInterval(agentPollId);",
    )
    visibility_marker_bad = polling_good.replace(
        "scheduleStatusRefresh(); startStatusPolling();",
        'const marker = "scheduleStatusRefresh() startStatusPolling()";',
    )
    require(not has_refresh_polling_rearm(polling_no_rearm_bad), "self-test: polling without status-change re-arm accepted")
    require(not has_running_polling(polling_dead_start_bad), "self-test: unreachable start polling targets accepted")
    require(not has_running_polling(polling_dead_stop_bad), "self-test: unreachable stop polling targets accepted")
    require(
        not has_running_polling(polling_hidden_debounce_rearm_bad),
        "self-test: pending hidden-page debounce can re-arm polling",
    )
    require(not has_visibility_polling_wiring(visibility_marker_bad), "self-test: visibility string markers accepted")

    action_polling_good = """
    function runAction() {
      if (isBusy || isDockDragging()) { pendingStatusRefresh = true; return; }
      try { performAction(); }
      finally { isBusy = false; setBusy(false); pendingStatusRefresh = true; flushPendingStatusRefresh(); startStatusPolling(); scheduleStatusRefresh(); }
    }
    """
    action_polling_missing_bad = action_polling_good.replace("startStatusPolling();", "")
    require(has_action_polling_rearm(action_polling_good), "self-test: action polling re-arm rejected")
    require(
        not has_action_polling_rearm(action_polling_missing_bad),
        "self-test: action return without polling re-arm accepted",
    )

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
    lifecycle_true_guard_bad = lifecycle_good.replace(
        "webView != null && isShellUrl(webView.getUrl())",
        "webView != null && isShellUrl(webView.getUrl()) || true",
    )
    lifecycle_dead_resume_bad = lifecycle_good.replace(
        "void onResume() { dispatchShellLifecycleEvent(); }",
        "void onResume() { return; dispatchShellLifecycleEvent(); }",
    )
    require(not has_lifecycle_dispatch(lifecycle_true_guard_bad), "self-test: constant-true lifecycle guard accepted")
    require(not has_lifecycle_dispatch(lifecycle_dead_resume_bad), "self-test: unreachable onResume dispatch accepted")

    raf_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }
    function move(event) { if (!dragging) return; scheduleDragUpdate(event.clientY); }
    function touchMove(event) { const touch = changedTouch(event); if (!touch) return; scheduleDragUpdate(touch.clientY); }
    function finish(event) { finishDrag(); }
    function touchFinish(event) { finishDrag(); }
    window.addEventListener("pointermove", move); window.addEventListener("touchmove", touchMove);
    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    raf_good = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { return; } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }
    function move(event) { if (!dragging) return; scheduleDragUpdate(event.clientY); }
    function touchMove(event) { const touch = changedTouch(event); if (!touch) return; scheduleDragUpdate(touch.clientY); }
    function finish(event) { finishDrag(); }
    function touchFinish(event) { finishDrag(); }
    window.addEventListener("pointermove", move); window.addEventListener("touchmove", touchMove);
    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_bad), "self-test: unassigned RAF handle accepted")
    raf_each_move_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_each_move_bad), "self-test: per-move RAF scheduling accepted")
    raf_dead_guard_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { if (false) { return; } } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_dead_guard_bad), "self-test: dead RAF handle guard accepted")
    raf_unreachable_update_bad = """
    function scheduleDragUpdate(clientY) { pendingDragClientY = clientY; if (dragAnimationFrame !== null) { return; } dragAnimationFrame = requestAnimationFrame(() => { dragAnimationFrame = null; return; updateDrag(pendingDragClientY); }); }
    function cancelPendingDragFrame() { if (dragAnimationFrame !== null) { cancelAnimationFrame(dragAnimationFrame); dragAnimationFrame = null; } }
    function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }
    function finish() { finishDrag(); }
    function touchFinish() { finishDrag(); }
    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);
    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);
    """
    require(not has_raf_drag_batching(raf_unreachable_update_bad), "self-test: unreachable RAF update accepted")
    require(has_raf_drag_batching(raf_good), "self-test: RAF completion cancellation rejected")
    raf_move_direct_bad = raf_good.replace(
        "scheduleDragUpdate(event.clientY);",
        "scheduleDragUpdate(event.clientY); updateDrag(event.clientY);",
    )
    raf_dead_finish_bad = raf_good.replace(
        "function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }",
        "function finishDrag() { return; cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }",
    )
    raf_missing_normal_bad = raf_good.replace(
        'window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);',
        "",
    )
    raf_late_cancel_bad = raf_good.replace(
        "function finishDrag() { cancelPendingDragFrame(); const finalY = pendingDragClientY; snapDock(finalY); }",
        "function finishDrag() { const finalY = pendingDragClientY; snapDock(finalY); cancelPendingDragFrame(); }",
    )
    raf_nested_listeners_bad = raf_good.replace(
        'window.addEventListener("pointermove", move); window.addEventListener("touchmove", touchMove);\n'
        '    window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish);\n'
        '    window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish);',
        'function neverCalled() { window.addEventListener("pointermove", move); window.addEventListener("touchmove", touchMove); '
        'window.addEventListener("pointerup", finish); window.addEventListener("touchend", touchFinish); '
        'window.addEventListener("pointercancel", finish); window.addEventListener("touchcancel", touchFinish); }',
    )
    require(not has_raf_drag_batching(raf_move_direct_bad), "self-test: move helper plus direct updateDrag accepted")
    require(not has_raf_drag_batching(raf_dead_finish_bad), "self-test: unreachable drag cancellation accepted")
    require(not has_raf_drag_batching(raf_missing_normal_bad), "self-test: drag cancellation without normal completion wiring accepted")
    require(not has_raf_drag_batching(raf_late_cancel_bad), "self-test: finishDrag reads/snaps before cancelling RAF accepted")
    require(not has_raf_drag_batching(raf_nested_listeners_bad), "self-test: non-top-level drag listeners accepted")

    css_bad = """
.map-home.is-dragging .tool-dock { transition: none; }
.map-home[data-dock-snap="expanded"] .tool-dock { max-height: 100dvh; }
.somewhere { backdrop-filter: none; grid-template-columns: max-content minmax(96px, 1fr) max-content; }
.quick-brightness-label { overflow: hidden; }
@media (max-width: 360px) { .other { grid-template-columns: minmax(0, 1fr) max-content; } }
"""
    css_good = """
.tool-dock { backdrop-filter: none; }
.map-home.is-dragging .tool-dock { backdrop-filter: none; }
.map-home[data-dock-snap="expanded"] .tool-dock { backdrop-filter: none; }
:root[data-theme="light"] .tool-dock { background-color: #f7f7f7; }
:root[data-theme="dark"] .tool-dock { background-color: #171a19; }
:root[data-theme="light"] .map-home.is-dragging .tool-dock,
:root[data-theme="light"] .map-home[data-dock-snap="expanded"] .tool-dock { background-color: #f7f7f7; }
:root[data-theme="dark"] .map-home.is-dragging .tool-dock,
:root[data-theme="dark"] .map-home[data-dock-snap="expanded"] .tool-dock { background-color: #171a19; }
.quick-brightness { grid-template-columns: max-content minmax(96px, 1fr) max-content; }
.quick-brightness-label, .quick-brightness-mode { white-space: nowrap; min-width: 0; }
@media (max-width: 360px) {
  .quick-brightness { grid-template-columns: minmax(0, 1fr) max-content; }
  .quick-brightness-label { grid-column: 1 / -1; }
}
"""
    require(not (has_dock_css_contract(css_bad) and has_brightness_css_contract(css_bad)), "self-test: global CSS markers accepted")
    require(has_dock_css_contract(css_good) and has_brightness_css_contract(css_good), "self-test: scoped CSS contract rejected")
    css_alpha_bad = css_good.replace("#f7f7f7", "rgba(247, 247, 247, 0.8)")
    css_variable_alpha_bad = (
        ':root { --dock-solid-background: rgba(247, 247, 247, 0.8); }\n'
        + css_good.replace("#f7f7f7", "var(--dock-solid-background)")
    )
    css_overflow_bad = css_good.replace("white-space: nowrap; min-width: 0;", "white-space: nowrap; min-width: 500px; overflow: hidden; text-overflow: ellipsis;")
    require(not has_dock_css_contract(css_alpha_bad), "self-test: translucent themed Dock background accepted")
    require(
        not has_dock_css_contract(css_variable_alpha_bad),
        "self-test: translucent Dock color hidden behind a CSS variable accepted",
    )
    require(not has_brightness_css_contract(css_overflow_bad), "self-test: deterministic width overflow contract accepted")
    for solid_color in (
        "#f7f7f7",
        "#ffff",
        "#f7f7f7ff",
        "rgb(247, 247, 247)",
        "rgb(247 247 247)",
        "rgba(247, 247, 247, 1)",
        "rgba(247 247 247 / 100%)",
        "hsl(120 10% 90%)",
        "hsla(120, 10%, 90%, 100%)",
    ):
        require(is_solid_css_color(solid_color), f"self-test: valid solid color rejected: {solid_color}")
    for non_solid_color in (
        "none",
        "transparent",
        "inherit",
        "initial",
        "unset",
        "revert",
        "rgba(247, 247, 247, 0.8)",
        "rgba(247 247 247)",
        "rgb(not-a-color)",
        "#f7f7f780",
        "var(--dock-solid-background)",
        "var(--dock-solid-background, #f7f7f7)",
        "var(--dock-background)",
    ):
        require(not is_solid_css_color(non_solid_color), f"self-test: non-solid color accepted: {non_solid_color}")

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
    torch_dead_callback_bad = torch_good.replace(
        "void onTorchModeChanged(String id, boolean enabled) { torchEnabled = enabled; }",
        "void onTorchModeChanged(String id, boolean enabled) { return; torchEnabled = enabled; }",
    )
    require(not has_camera_truth_only(torch_dead_callback_bad), "self-test: unreachable Camera callback assignment accepted")

    transcript_bad = """
    const markers = "status.transcript formatResult renderReadout";
    function renderAgent(status) { if (false) { renderReadout(agentReadout, status.transcript.map(formatResult)); } renderReadout(agentReadout, []); }
    """
    transcript_good = """
    const agentTranscript = byId<HTMLOListElement>("agentTranscript");
    function formatResult(result) { if (result.postActionCheck) { return `post-check: ${result.postActionCheck.reason || "ok"}`; } return result.type || "result"; }
    function renderAgent(status) {
      const items = (status.transcript || []).slice(-5).map((entry) => {
        const li = document.createElement("li");
        if (entry.result) {
          const resultLine = document.createElement("div");
          resultLine.textContent = formatResult(entry.result);
          li.append(resultLine);
        }
        return li;
      });
      agentTranscript.replaceChildren(...items);
    }
    """
    transcript_html = '<ol id="agentTranscript" class="transcript"></ol>'
    transcript_no_flow_bad = transcript_good.replace(
        "resultLine.textContent = formatResult(entry.result);",
        "formatResult(entry.result); resultLine.textContent = 'marker';",
    )
    transcript_post_marker_bad = transcript_good.replace(
        'if (result.postActionCheck) { return `post-check: ${result.postActionCheck.reason || "ok"}`; }',
        'if (result.postActionCheck) { const marker = "post-check:"; return result.type; }',
    )
    require(not has_visible_agent_transcript(transcript_bad, transcript_html), "self-test: marker/dead transcript accepted")
    require(has_visible_agent_transcript(transcript_good, transcript_html), "self-test: rendered transcript rejected")
    require(not has_visible_agent_transcript(transcript_no_flow_bad, transcript_html), "self-test: unused transcript formatter accepted")
    require(not has_visible_agent_transcript(transcript_post_marker_bad, transcript_html), "self-test: post-check marker-only formatter accepted")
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
    provider_source = (SRC / "SmartisaxAgentProvider.kt").read_text(encoding="utf-8")
    runtime = provider_source[
        provider_source.index("internal class SmartisaxAgentRuntime private constructor("):
    ]
    config = provider_source
    providers = provider_source
    require(not (SRC / "SmartisaxAgentRuntime.java").exists(), "deleted Java Agent Runtime owner")
    require(
        provider_source.count("internal class SmartisaxAgentRuntime private constructor(") == 1,
        "exactly one co-located internal SmartisaxAgentRuntime owner",
    )
    require(not (SRC / "SmartisaxAgentConfig.kt").exists(), "deleted standalone Agent Config owner")
    require(not (SRC / "SmartisaxAgentProviders.java").exists(), "deleted Java Agent Providers owner")
    capture_path = exactly_one_source(SRC, "SmartisaxAgentProvider")
    require(capture_path.suffix == ".kt", "Kotlin SmartisaxAgentProvider container")
    capture = capture_path.read_text(encoding="utf-8")
    require(
        capture.count("internal class SmartisaxScreenCapture private constructor()") == 1,
        "exactly one co-located internal SmartisaxScreenCapture owner",
    )
    require(not (SRC / "SmartisaxScreenCapture.java").exists(), "deleted Java ScreenCapture owner")
    require(not (SRC / "SmartisaxScreenCapture.kt").exists(), "no standalone Kotlin ScreenCapture owner")
    java_sources = list((ROOT / "apps" / "SmartisaxShell" / "src").rglob("*.java"))
    kotlin_sources = list((ROOT / "apps" / "SmartisaxShell" / "src").rglob("*.kt"))
    require(len(java_sources) == 1, "exactly one Java production source")
    require(
        sum(len(path.read_text(encoding="utf-8").splitlines()) for path in java_sources)
        == 217,
        "exactly 217 Java production lines",
    )
    require(len(kotlin_sources) == 31, "exactly 31 Kotlin production sources")
    one_step_path = exactly_one_source(SRC, "SmartisaxOneStepController")
    require(one_step_path.suffix == ".kt", "Kotlin SmartisaxOneStepController owner")
    one_step = one_step_path.read_text(encoding="utf-8")
    accessibility_path = exactly_one_source(SRC, "SmartisaxAccessibilityService")
    require(
        accessibility_path.suffix == ".kt",
        "Kotlin SmartisaxAccessibilityService owner",
    )
    accessibility = accessibility_path.read_text(encoding="utf-8")
    input_controller_path = exactly_one_source(SRC, "SmartisaxInputController")
    require(input_controller_path.suffix == ".kt", "Kotlin SmartisaxInputController owner")
    input_controller = input_controller_path.read_text(encoding="utf-8")
    shell_activity = (SRC / "ShellActivity.java").read_text(encoding="utf-8")
    shell_bridge_path = exactly_one_source(SRC, "ShellBridge")
    shell_bridge = shell_bridge_path.read_text(encoding="utf-8")
    momentary_controls = (SRC / "controls" / "MomentaryControls.kt").read_text(encoding="utf-8")
    momentary_gateway = (SRC / "platform" / "MomentaryControlsGateway.kt").read_text(encoding="utf-8")
    theme_heading_contract = (SRC / "controls" / "ThemeHeadingContract.kt").read_text(encoding="utf-8")
    theme_controller = (SRC / "controls" / "ThemeController.kt").read_text(encoding="utf-8")
    heading_controller = (SRC / "controls" / "HeadingController.kt").read_text(encoding="utf-8")
    system_theme_gateway = (SRC / "platform" / "SystemThemeGateway.kt").read_text(encoding="utf-8")
    heading_sensor_gateway = (SRC / "platform" / "HeadingSensorGateway.kt").read_text(encoding="utf-8")
    quick_controls_contract = (SRC / "controls" / "QuickControlsContract.kt").read_text(encoding="utf-8")
    brightness_controller = (SRC / "controls" / "BrightnessController.kt").read_text(encoding="utf-8")
    quick_controls_controller = (SRC / "controls" / "QuickControlsController.kt").read_text(encoding="utf-8")
    quick_settings_gateway = (SRC / "platform" / "QuickControlsSettingsGateway.kt").read_text(encoding="utf-8")
    quick_hardware_gateway = (SRC / "platform" / "QuickControlsHardwareGateway.kt").read_text(encoding="utf-8")
    quick_system_gateway = (SRC / "platform" / "QuickControlsSystemGateway.kt").read_text(encoding="utf-8")
    wireless_adb_controller = (SRC / "controls" / "WirelessAdbController.kt").read_text(encoding="utf-8")
    wireless_adb_contract = (SRC / "platform" / "WirelessAdbContract.kt").read_text(encoding="utf-8")
    root_command_executor = (SRC / "platform" / "RootCommandExecutor.kt").read_text(encoding="utf-8")
    settings_gateway = (SRC / "platform" / "SettingsGateway.kt").read_text(encoding="utf-8")
    adb_binder_gateway = (SRC / "platform" / "AdbBinderGateway.kt").read_text(encoding="utf-8")
    wireless_network_gateway = (SRC / "platform" / "WirelessNetworkGateway.kt").read_text(encoding="utf-8")
    device_portal_path = exactly_one_source(SRC, "DevicePortalService")
    require(device_portal_path.suffix == ".kt", "Kotlin DevicePortalService owner")
    device_portal = device_portal_path.read_text(encoding="utf-8")
    smartisax_manifest = (ROOT / "apps" / "SmartisaxShell" / "AndroidManifest.xml").read_text(encoding="utf-8")
    shell_ts = (ROOT / "apps" / "SmartisaxShell" / "assets-src" / "shell.ts").read_text(encoding="utf-8")
    shell_html = (ROOT / "apps" / "SmartisaxShell" / "assets" / "shell" / "index.html").read_text(encoding="utf-8")
    shell_css = (ROOT / "apps" / "SmartisaxShell" / "assets" / "shell" / "shell.css").read_text(encoding="utf-8")

    require("const val MAX_STEPS = 5" in runtime, "max step cap")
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
    require(
        '"one_step"' in runtime
        and '"com.smartisax.browser.SmartisaxOneStepController"' in runtime
        and '"handle"' in runtime,
        "one_step runtime action",
    )
    require('"click_node"' in runtime and "SmartisaxAccessibilityService.clickNode" in runtime, "click_node runtime action")
    require("accessibilityTree" in runtime and "accessibilityTree" in providers, "accessibility tree step prompt")
    require("android.accessibilityservice.AccessibilityService" in (ROOT / "apps" / "SmartisaxShell" / "AndroidManifest.xml").read_text(encoding="utf-8"), "accessibility service manifest")
    require("canRetrieveWindowContent" in (ROOT / "apps" / "SmartisaxShell" / "res" / "xml" / "smartisax_accessibility_service.xml").read_text(encoding="utf-8"), "accessibility service config")
    require(
        "AccessibilityNodeInfo.ACTION_CLICK" in accessibility,
        "accessibility click execution",
    )
    require(
        "Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES" in accessibility,
        "accessibility auto-enable attempt",
    )
    require("MAX_NODES = 120" in accessibility, "accessibility compact tree bound")
    require(
        "AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS" in accessibility,
        "interactive window retrieval flag",
    )
    require("service.windows" in accessibility, "accessibility getWindows collection")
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
    require('MessageDigest.getInstance("SHA-256")' in capture, "observation fingerprint")
    require("visualSignature" in capture and "materiallyDifferent" in capture,
            "visual signature material-change detector")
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
    require("lowercase(Locale.getDefault())" in providers, "provider default-locale mock behavior")
    require("connectTimeout = 6000" in providers, "provider connect timeout bound")
    require("readTimeout = 20000" in providers, "provider read timeout bound")
    require("paused_provider_error" in runtime, "provider error transcript pause")
    require("provider_network_guard" in runtime, "provider network guard marker")
    require("providerRequestGuard" in runtime, "provider request guard policy marker")
    stop_portal = extract_block_after(device_portal, device_portal.index("private fun stopPortal()"))
    require(
        'state.snapshotStopped("")' in stop_portal,
        "normal Portal disable must not publish an error",
    )
    version_name = re.search(r'android:versionName="([^"]+)"', smartisax_manifest)
    version_code = re.search(r'android:versionCode="([^"]+)"', smartisax_manifest)
    require(version_name is not None and version_code is not None, "Smartisax manifest version")
    require(
        f'{version_name.group(1)} / {version_code.group(1)}' in shell_ts,
        "Shell settings version must match the Smartisax manifest",
    )
    require(shell_bridge_path.suffix == ".kt", "ShellBridge Kotlin source selected")
    require(
        shell_bridge.count("ShellJsonAdapter.wirelessAdb(") == 3
        and "WirelessAdbController.create(context)" in shell_bridge,
        "ShellBridge Wireless ADB Kotlin controller delegation",
    )
    require(
        shell_bridge.count("ShellJsonAdapter.quickControls(") == 3
        and "QuickControlsController.create(context, momentaryControlsController)" in shell_bridge,
        "ShellBridge Quick Controls Kotlin controller delegation",
    )
    require(
        shell_bridge.count("ShellJsonAdapter.theme(") == 2
        and shell_bridge.count("ShellJsonAdapter.heading(") == 1
        and shell_bridge.index("headingController.start()")
            < shell_bridge.index("ShellJsonAdapter.heading(headingController.status())"),
        "Theme and Heading controller delegation/order",
    )
    require(
        "@Volatile private var screenshoting = false" in momentary_controls
        and "MomentaryControlsContract.SCREENSHOT_THREAD" in momentary_controls
        and "MomentaryControlsContract.LOCK_THREAD" in momentary_controls
        and "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)" in momentary_controls,
        "Momentary controller ownership and root fallback",
    )
    inject_pattern = (
        r'getDeclaredMethod\(\s*"injectInputEvent"\s*,\s*'
        r'InputEvent::class\.java\s*,\s*Int::class\.javaPrimitiveType\s*,?\s*\)'
    )
    require(
        'Class.forName("android.hardware.input.InputManager")' in momentary_gateway
        and 'getDeclaredMethod("getInstance")' in momentary_gateway
        and len(re.findall(inject_pattern, momentary_gateway)) == 1
        and "inputManagerInstance" not in momentary_gateway
        and "injectInputEventMethod" not in momentary_gateway,
        "Momentary gateway performs uncached per-event InputManager reflection",
    )
    require(
        "internal object SmartisaxAgentConfigFacade" in config
        and "SmartisaxAgentConfigFacade.save(context, json)" in shell_bridge,
        "ShellBridge Agent Config same-file facade",
    )
    require(
        'fun requestsDark(mode: String?): Boolean = mode == DARK' in theme_heading_contract
        and "const val SMALL_DELTA_DEGREES = 0.7f" in theme_heading_contract
        and "const val NORMAL_SMOOTHING = 0.18f" in theme_heading_contract
        and "const val LARGE_DELTA_DEGREES = 45f" in theme_heading_contract
        and "const val LARGE_DELTA_SMOOTHING = 0.34f" in theme_heading_contract
        and "if (delta == -180f) 180f else delta" in theme_heading_contract,
        "Theme Heading frozen strict-input and circular-math contract",
    )
    require(
        "gateway.requestNightMode(ThemeHeadingContract.requestsDark(mode))" in theme_controller
        and theme_controller.count("gateway.snapshot()") >= 3
        and "gateway.snapshot().toState(ok = false, error = error.toString())" in theme_controller,
        "Theme immediate snapshot and second-snapshot error semantics",
    )
    require(
        "private val lock = Any()" in heading_controller
        and heading_controller.count("synchronized(lock)") == 5
        and "gateway.headingFromRotationVector(values)" in heading_controller
        and "ThemeHeadingContract.smoothHeading" in heading_controller
        and "samples += 1" in heading_controller,
        "Heading single-lock sample/state ownership",
    )
    require(
        "access.uiModeService() as UiModeManager?" in system_theme_gateway
        and system_theme_gateway.index("access::readNightMode")
            < system_theme_gateway.index("access.configurationUiMode()"),
        "Theme legacy cast and snapshot read order",
    )
    require(
        "context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?" in heading_sensor_gateway
        and heading_sensor_gateway.index("access.sensorManager() as SensorManager?")
            < heading_sensor_gateway.index("access.mainHandler()")
        and "SensorManager.SENSOR_DELAY_UI" in heading_sensor_gateway
        and "Sensor.TYPE_ROTATION_VECTOR" in heading_sensor_gateway
        and "Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR" in heading_sensor_gateway
        and "Sensor.TYPE_GAME_ROTATION_VECTOR" in heading_sensor_gateway
        and "SensorManager.AXIS_Y" in heading_sensor_gateway
        and "SensorManager.AXIS_MINUS_X" in heading_sensor_gateway
        and "SensorManager.AXIS_MINUS_Y" in heading_sensor_gateway,
        "Heading cached manager-handler order sensor order delay and display remap",
    )
    for migrated_owner in (
        "implements SensorEventListener", "SensorManager", "SensorEvent", "headingLock",
        "headingSensor", "headingStatusJson(", "headingFromRotationVector(", "displayRotation(",
        "systemThemeJson(", "currentThemeMode(", "normalizeHeading(", "shortestHeadingDelta(",
    ):
        require(migrated_owner not in shell_bridge, f"ShellBridge no longer owns {migrated_owner}")
    require(
        '"wifi",' in quick_controls_contract
        and '"recordScreen",' in quick_controls_contract
        and 'setOf("screenshot", "lockScreen")' in quick_controls_contract
        and 'const val WIFI_ENABLE_SCRIPT = "svc wifi enable"' in quick_controls_contract
        and 'const val NOTIFICATION_CHANNEL = "smartisax_quick_controls"' in quick_controls_contract,
        "Quick Controls frozen ordered constants remain centralized",
    )
    require(
        "fun set(rawValue: String?): ControlAction" in brightness_controller
        and "legacyTrim(rawValue).toInt().coerceIn(1, 255)" in brightness_controller
        and "settings.putBrightnessFloat(value)" in brightness_controller
        and "hardware.setTemporaryBrightness(value)" in brightness_controller,
        "Kotlin brightness controller preserves clamp and persistent-first order",
    )
    require(
        "QuickControlsContract.ORDERED_KEYS.map(::toggleState)" in quick_controls_controller
        and "momentary.scheduleScreenshot()" in quick_controls_controller
        and "momentary.scheduleLockScreen()" in quick_controls_controller
        and "mergeFallback(" in quick_controls_controller,
        "Kotlin Quick Controls controller preserves order momentary seam and fallback composition",
    )
    require(
        "Settings.Global.getInt" in quick_settings_gateway
        and "Settings.System.putFloat" in quick_settings_gateway
        and "QuickControlsContract.SCREEN_BRIGHTNESS_FLOAT_SETTING" in quick_settings_gateway
        and "QuickControlsContract.FEATURE_PHONE_MODE_SETTING" in quick_settings_gateway,
        "Quick Controls Settings gateway owns frozen namespaces",
    )
    require(
        "QuickControlsContract.SET_WIFI_ENABLED_METHOD" in quick_hardware_gateway
        and "QuickControlsContract.SET_POWER_SAVE_ENABLED_METHOD" in quick_hardware_gateway
        and "QuickControlsContract.SET_AIRPLANE_MODE_METHOD" in quick_hardware_gateway
        and "manager.setTorchMode(cameraId, enabled)" in quick_hardware_gateway,
        "Quick Controls hardware gateway owns native and hidden operations",
    )
    require(
        "QuickControlsContract.PROTECT_EYES_ACTION" in quick_system_gateway
        and "QuickControlsContract.READ_MODE_URI" in quick_system_gateway
        and "QuickControlsContract.NOTIFICATION_CHANNEL" in quick_system_gateway
        and "QuickControlsContract.SCREEN_RECORDER_ACTIVITY" in quick_system_gateway,
        "Quick Controls system gateway owns Smartisan intents providers and notifications",
    )
    for removed_wireless_adb_owner in (
        "ADB_DESCRIPTOR",
        "CURRENT_WIFI_BSSID_SENTINEL",
        "ADB_ALLOW_WIRELESS_DEBUGGING",
        "ADB_DENY_WIRELESS_DEBUGGING",
        "ADB_GET_WIRELESS_PORT",
        "STATUS_SCRIPT",
        "PORT_PATTERN",
        "private Status privilegedStatus()",
        "private Status rootStatus()",
        "private static int parsePort(",
    ):
        require(
            removed_wireless_adb_owner not in shell_bridge,
            f"ShellBridge no longer owns {removed_wireless_adb_owner}",
        )
    require(
        'private val executable: String = "/system/bin/kp"' in root_command_executor
        and "ProcessBuilder(executable, \"-c\", script)" in root_command_executor
        and 'ControlAction("root", 124, "$output\\ntimeout")' in root_command_executor
        and 'ControlAction("root", 125, error.toString())' in root_command_executor,
        "Kotlin root executor preserves kp exit and output semantics",
    )
    require(
        "Settings.Global.getInt" in settings_gateway
        and "Settings.Global.putInt" in settings_gateway
        and "WirelessAdbContract.SETTING_KEY" in settings_gateway,
        "Wireless ADB settings gateway owns only Global setting access",
    )
    require(
        "WirelessAdbContract.ADB_SERVICE" in adb_binder_gateway
        and "WirelessAdbContract.ADB_DESCRIPTOR" in adb_binder_gateway
        and "WirelessAdbContract.ADB_ALLOW_WIRELESS_DEBUGGING" in adb_binder_gateway
        and "WirelessAdbContract.ADB_DENY_WIRELESS_DEBUGGING" in adb_binder_gateway
        and "WirelessAdbContract.ADB_GET_WIRELESS_PORT" in adb_binder_gateway
        and "reply.recycle()" in adb_binder_gateway
        and "data.recycle()" in adb_binder_gateway,
        "Wireless ADB Binder gateway preserves raw transaction contract",
    )
    require(
        "REDACTED_WIFI_MAC" in wireless_network_gateway
        and 'NetworkInterface.getByName("wlan0")' in wireless_network_gateway,
        "Wireless network gateway preserves BSSID and wlan0 filtering",
    )
    require(
        "WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL" in wireless_adb_controller
        and "adb.allowWirelessDebugging(true, bssid)" in wireless_adb_controller
        and "WirelessAdbContract.BSSID_SCRIPT" in wireless_adb_controller
        and "WirelessAdbContract.STATUS_SCRIPT" in wireless_adb_controller
        and "WirelessAdbContract.ENABLE_SCRIPT" in wireless_adb_controller
        and "WirelessAdbContract.DISABLE_SCRIPT" in wireless_adb_controller,
        "Wireless ADB controller preserves privileged order and exact fallbacks",
    )
    require(
        'const val SETTING_KEY = "adb_wifi_enabled"' in wireless_adb_contract
        and 'const val ADB_SERVICE = "adb"' in wireless_adb_contract
        and 'const val ADB_DESCRIPTOR = "android.debug.IAdbManager"' in wireless_adb_contract,
        "Wireless ADB constants remain centralized",
    )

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
        and debounce_scheduler
        and has_lifecycle_refresh_wiring(shell_ts),
        "250ms lifecycle refresh debounce",
        contract_failures,
    )
    collect_contract_failure(
        debounce_scheduler and deferred_completion and has_action_busy_drag_deferral(shell_ts),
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
        and has_running_polling(shell_ts)
        and has_refresh_polling_rearm(shell_ts)
        and has_action_polling_rearm(shell_ts),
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
        "opaque non-blurred Dock surfaces in every snap state",
        contract_failures,
    )
    collect_contract_failure(
        has_stable_quick_toggle_dom(shell_ts),
        "stable in-place quick-toggle DOM updates",
        contract_failures,
    )
    collect_contract_failure(
        has_quick_toggle_settle_refresh(shell_ts),
        "targeted bounded settling for asynchronous quick toggles",
        contract_failures,
    )
    collect_contract_failure(
        has_matching_half_dock_height(shell_ts, shell_css),
        "matching JavaScript and CSS half-height Dock geometry",
        contract_failures,
    )
    collect_contract_failure(
        has_brightness_css_contract(shell_css),
        "unclipped brightness labels with narrow-width fallback",
        contract_failures,
    )
    collect_contract_failure(
        has_camera_truth_only(shell_bridge + "\n" + quick_hardware_gateway),
        "Camera callback is the sole Smartisax flashlight state truth",
        contract_failures,
    )
    collect_contract_failure(
        has_visible_agent_transcript(shell_ts, shell_html),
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
