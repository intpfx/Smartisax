(() => {
  var __defProp = Object.defineProperty;
  var __getOwnPropNames = Object.getOwnPropertyNames;
  var __getOwnPropDesc = Object.getOwnPropertyDescriptor;
  var __hasOwnProp = Object.prototype.hasOwnProperty;
  function __accessProp(key) {
    return this[key];
  }
  var __toCommonJS = (from) => {
    var entry = (__moduleCache ??= new WeakMap).get(from), desc;
    if (entry)
      return entry;
    entry = __defProp({}, "__esModule", { value: true });
    if (from && typeof from === "object" || typeof from === "function") {
      for (var key of __getOwnPropNames(from))
        if (!__hasOwnProp.call(entry, key))
          __defProp(entry, key, {
            get: __accessProp.bind(from, key),
            enumerable: !(desc = __getOwnPropDesc(from, key)) || desc.enumerable
          });
    }
    __moduleCache.set(from, entry);
    return entry;
  };
  var __moduleCache;

  // apps/SmartisaxShell/assets-src/shell.ts
  var exports_shell = {};
  var OPENFREEMAP_STYLE = "https://tiles.openfreemap.org/styles/liberty";
  var LOCAL_DEV_MAP_ANCHOR = [116.3975, 39.9087];
  var LOCAL_DEV_MAP_HEADING = 28;
  var DEFAULT_MAP_ZOOM = 15.4;
  var MAP_RECENTER_ZOOM_THRESHOLD = 0.65;
  var LIFECYCLE_REFRESH_DEBOUNCE_MS = 250;
  var AGENT_POLL_INTERVAL_MS = 1000;
  var PORTAL_POLL_INTERVAL_MS = 2000;
  var QUICK_TOGGLE_SETTLE_DELAY_MS = 250;
  var QUICK_TOGGLE_SETTLE_MAX_ATTEMPTS = 8;
  var DOCK_HALF_VIEWPORT_RATIO = 0.68;
  var DOCK_HALF_MAX_PX = 620;
  var QUICK_TOGGLE_DEFS = [
    { key: "wifi", labelKey: "quick.wifi", symbol: "Wi" },
    { key: "mobileData", labelKey: "quick.mobileData", symbol: "4G" },
    { key: "bluetooth", labelKey: "quick.bluetooth", symbol: "BT" },
    { key: "location", labelKey: "quick.location", symbol: "GPS" },
    { key: "autoBrightness", labelKey: "quick.autoBrightness", symbol: "A" },
    { key: "keepScreenOn", labelKey: "quick.keepScreenOn", symbol: "ON" },
    { key: "protectEyes", labelKey: "quick.protectEyes", symbol: "NS" },
    { key: "readingMode", labelKey: "quick.readingMode", symbol: "RD" },
    { key: "hotspot", labelKey: "quick.hotspot", symbol: "AP" },
    { key: "wirelessTnt", labelKey: "quick.wirelessTnt", symbol: "TNT" },
    { key: "autoRotate", labelKey: "quick.autoRotate", symbol: "RT" },
    { key: "dnd", labelKey: "quick.dnd", symbol: "DND" },
    { key: "powerSave", labelKey: "quick.powerSave", symbol: "PS" },
    { key: "vibrate", labelKey: "quick.vibrate", symbol: "VB" },
    { key: "mute", labelKey: "quick.mute", symbol: "MT" },
    { key: "flashlight", labelKey: "quick.flashlight", symbol: "FL" },
    { key: "airplane", labelKey: "quick.airplane", symbol: "AIR" },
    { key: "recordScreen", labelKey: "quick.recordScreen", symbol: "REC" },
    { key: "screenshot", labelKey: "quick.screenshot", symbol: "CAP" },
    { key: "lockScreen", labelKey: "quick.lockScreen", symbol: "LCK" }
  ];
  var PANEL_TITLE_KEYS = {
    settings: "panel.settings"
  };
  var TRANSLATIONS = {
    en: {
      "panel.settings": "Settings",
      "map.error.title": "Unable to render the map. Check network connection or GPS signal.",
      "map.recenter": "Recenter map",
      "search.label": "Dock search",
      "search.placeholder": "Type a message",
      "search.noResults": "No matching command",
      "search.hint": "Press Enter: {target}",
      "settings.language.eyebrow": "Language",
      "settings.language.title": "Interface",
      "settings.theme.eyebrow": "Appearance",
      "settings.theme.title": "Mode",
      "settings.theme.light": "Light",
      "settings.theme.dark": "Dark",
      "settings.section.quick": "Quick Switches",
      "settings.section.interface": "Interface",
      "settings.section.portal": "Device Portal",
      "settings.section.agent": "Smartisax Agent",
      "settings.action.refresh": "Refresh Status",
      "quick.brightness": "Brightness",
      "quick.manual": "Manual",
      "quick.status.momentary": "Tap",
      "quick.wifi": "Wi-Fi",
      "quick.mobileData": "Mobile Data",
      "quick.bluetooth": "Bluetooth",
      "quick.location": "Location",
      "quick.autoBrightness": "Auto Brightness",
      "quick.keepScreenOn": "Keep Screen On",
      "quick.protectEyes": "Night Shift",
      "quick.readingMode": "Reading Mode",
      "quick.hotspot": "Hotspot",
      "quick.wirelessTnt": "Wireless TNT",
      "quick.autoRotate": "Auto Rotate",
      "quick.dnd": "Do Not Disturb",
      "quick.powerSave": "Power Save",
      "quick.vibrate": "Vibrate",
      "quick.mute": "Mute",
      "quick.flashlight": "Flashlight",
      "quick.airplane": "Airplane",
      "quick.recordScreen": "Screen Record",
      "quick.screenshot": "Screenshot",
      "quick.lockScreen": "Lock Screen",
      "action.enable": "Enable",
      "action.disable": "Disable",
      "action.autoOn": "Auto On",
      "action.autoOff": "Auto Off",
      "action.save": "Save",
      "action.start": "Start",
      "action.stop": "Stop",
      "form.provider": "Provider",
      "form.mimoKey": "MiMo key",
      "form.deepSeekKey": "DeepSeek key",
      "form.goal": "Goal",
      "provider.auto": "Auto",
      "provider.mimo": "MiMo Vision",
      "provider.deepseek": "DeepSeek Text",
      "provider.mock": "Mock",
      "readout.portal": "Portal",
      "readout.agent": "Agent",
      "readout.adb": "Wi-Fi ADB",
      "readout.status": "Status",
      "readout.url": "URL",
      "readout.ip": "IP",
      "readout.port": "Port",
      "readout.pairCode": "Pair code",
      "readout.pairs": "Pairs",
      "readout.autoStart": "Auto start",
      "readout.started": "Started",
      "readout.reason": "Reason",
      "readout.lastAction": "Last action",
      "readout.error": "Error",
      "readout.connect": "Connect",
      "readout.bssid": "BSSID",
      "readout.backend": "Backend",
      "readout.enabled": "Enabled",
      "readout.action": "Action",
      "readout.log": "Log",
      "readout.provider": "Provider",
      "readout.selected": "Selected",
      "readout.step": "Step",
      "readout.oneStep": "One Step",
      "readout.a11y": "A11y",
      "readout.targets": "Targets",
      "readout.last": "Last",
      "settings.readout.language": "Language",
      "settings.readout.theme": "Mode",
      "settings.readout.version": "Version",
      "settings.value.dragOnly": "Drag handle only",
      "settings.value.zh": "Chinese",
      "settings.value.en": "English",
      "settings.value.light": "Light",
      "settings.value.dark": "Dark",
      "state.on": "On",
      "state.off": "Off",
      "state.busy": "Busy",
      "state.error": "Error",
      "state.running": "Running",
      "state.stopped": "Stopped",
      "state.enabled": "Enabled",
      "state.disabled": "Disabled",
      "state.active": "Active",
      "state.inactive": "Inactive",
      "state.idle": "Idle",
      "state.paused": "Paused",
      "state.stopping": "Stopping",
      "state.complete": "Complete",
      "state.loading": "Loading",
      "state.available": "Available",
      "state.unavailable": "Unavailable",
      "state.hidden": "hidden",
      "state.visible": "visible",
      "state.waiting": "enabled, waiting",
      "state.notConnected": "not connected",
      "state.notSelected": "not selected",
      "state.keySaved": "key saved",
      "state.keyNotSaved": "key not saved",
      "state.native": "Native",
      "state.mock": "Mock",
      "state.mockBrowser": "Mock browser",
      "state.nativeBridge": "Native WebView",
      "state.browserMock": "Browser mock",
      "state.stoppedPortal": "Stopped",
      "state.mapUnavailable": "Map unavailable",
      "unit.nodes": "nodes",
      "unit.oneStepApps": "One Step",
      "unit.settings": "Settings"
    },
    zh: {
      "panel.settings": "设置",
      "map.error.title": "未能渲染出地图 请检查网络连接或GPS信号",
      "map.recenter": "地图定位",
      "search.label": "Dock 搜索",
      "search.placeholder": "输入消息",
      "search.noResults": "没有匹配的命令",
      "search.hint": "回车执行：{target}",
      "settings.language.eyebrow": "语言",
      "settings.language.title": "界面语言",
      "settings.theme.eyebrow": "外观",
      "settings.theme.title": "明暗模式",
      "settings.theme.light": "亮色",
      "settings.theme.dark": "暗色",
      "settings.section.quick": "快捷开关",
      "settings.section.interface": "界面",
      "settings.section.portal": "设备 Portal",
      "settings.section.agent": "智能体",
      "settings.action.refresh": "刷新状态",
      "quick.brightness": "亮度",
      "quick.manual": "手动",
      "quick.status.momentary": "点击",
      "quick.wifi": "5R Wi-Fi",
      "quick.mobileData": "蜂窝移动数据",
      "quick.bluetooth": "蓝牙",
      "quick.location": "定位服务",
      "quick.autoBrightness": "自动亮度",
      "quick.keepScreenOn": "屏幕常亮",
      "quick.protectEyes": "夜间护眼",
      "quick.readingMode": "阅读模式",
      "quick.hotspot": "个人热点",
      "quick.wirelessTnt": "无线 TNT",
      "quick.autoRotate": "自动旋转屏幕",
      "quick.dnd": "防打扰模式",
      "quick.powerSave": "省电模式",
      "quick.vibrate": "振动",
      "quick.mute": "静音",
      "quick.flashlight": "手电筒",
      "quick.airplane": "飞行模式",
      "quick.recordScreen": "录屏模式",
      "quick.screenshot": "屏幕截图",
      "quick.lockScreen": "一键锁屏",
      "action.enable": "启用",
      "action.disable": "停用",
      "action.autoOn": "开机自启",
      "action.autoOff": "关闭自启",
      "action.save": "保存",
      "action.start": "启动",
      "action.stop": "停止",
      "form.provider": "服务商",
      "form.mimoKey": "MiMo 密钥",
      "form.deepSeekKey": "DeepSeek 密钥",
      "form.goal": "目标",
      "provider.auto": "自动",
      "provider.mimo": "MiMo 视觉",
      "provider.deepseek": "DeepSeek 文本",
      "provider.mock": "模拟",
      "readout.portal": "设备 Portal",
      "readout.agent": "智能体",
      "readout.adb": "无线 ADB",
      "readout.status": "状态",
      "readout.url": "URL",
      "readout.ip": "IP",
      "readout.port": "端口",
      "readout.pairCode": "配对码",
      "readout.pairs": "配对数",
      "readout.autoStart": "开机自启",
      "readout.started": "启动时间",
      "readout.reason": "原因",
      "readout.lastAction": "上次操作",
      "readout.error": "错误",
      "readout.connect": "连接地址",
      "readout.bssid": "BSSID",
      "readout.backend": "后端",
      "readout.enabled": "已启用",
      "readout.action": "操作",
      "readout.log": "日志",
      "readout.provider": "服务商",
      "readout.selected": "已选择",
      "readout.step": "步骤",
      "readout.oneStep": "一步",
      "readout.a11y": "无障碍",
      "readout.targets": "目标",
      "readout.last": "最近",
      "settings.readout.language": "语言",
      "settings.readout.theme": "模式",
      "settings.readout.version": "版本",
      "settings.value.dragOnly": "仅拖拽热区",
      "settings.value.zh": "中文",
      "settings.value.en": "英文",
      "settings.value.light": "亮色",
      "settings.value.dark": "暗色",
      "state.on": "开启",
      "state.off": "关闭",
      "state.busy": "处理中",
      "state.error": "错误",
      "state.running": "运行中",
      "state.stopped": "已停止",
      "state.enabled": "已启用",
      "state.disabled": "已停用",
      "state.active": "活跃",
      "state.inactive": "未激活",
      "state.idle": "空闲",
      "state.paused": "已暂停",
      "state.stopping": "停止中",
      "state.complete": "已完成",
      "state.loading": "加载中",
      "state.available": "可用",
      "state.unavailable": "不可用",
      "state.hidden": "隐藏",
      "state.visible": "可见",
      "state.waiting": "已启用，等待连接",
      "state.notConnected": "未连接",
      "state.notSelected": "未选择",
      "state.keySaved": "密钥已保存",
      "state.keyNotSaved": "未保存密钥",
      "state.native": "原生",
      "state.mock": "模拟",
      "state.mockBrowser": "浏览器模拟",
      "state.nativeBridge": "原生 WebView",
      "state.browserMock": "浏览器模拟",
      "state.stoppedPortal": "已停止",
      "state.mapUnavailable": "地图不可用",
      "unit.nodes": "节点",
      "unit.oneStepApps": "一步应用",
      "unit.settings": "设置"
    }
  };
  var hasNativeBridge = Boolean(window.SmartisaxNative);
  var native = window.SmartisaxNative ?? createMockNative();
  var appRoot = byId("appRoot");
  var mapCanvas = byId("mapCanvas");
  var mapError = byId("mapError");
  var mapErrorDetail = byId("mapErrorDetail");
  var toolDock = byId("toolDock");
  var dockHandle = byId("dockHandle");
  var mapRecenterButton = byId("mapRecenterButton");
  var dockSearchForm = byId("dockSearchForm");
  var dockSearchInput = byId("dockSearchInput");
  var dockSearchHint = byId("dockSearchHint");
  var portalReadout = byId("portalReadout");
  var agentReadout = byId("agentReadout");
  var agentTranscript = byId("agentTranscript");
  var settingsReadout = byId("settingsReadout");
  var quickToggles = byId("quickToggles");
  var settingsRefreshButton = byId("settingsRefreshButton");
  var mapAttribution = byId("mapAttribution");
  var agentProvider = byId("agentProvider");
  var mimoKeyInput = byId("mimoKeyInput");
  var deepSeekKeyInput = byId("deepSeekKeyInput");
  var agentGoal = byId("agentGoal");
  var activePanel = "settings";
  var activeSnap = "half";
  var map = null;
  var mapReady = false;
  var mapFailed = false;
  var mapFailureReason = "";
  var currentMapLocation = null;
  var userLocationElement = null;
  var userLocationVisualHeading = null;
  var headingPollId = null;
  var agentPollId = null;
  var portalPollId = null;
  var lifecycleRefreshTimer = null;
  var quickToggleSettleTimer = null;
  var quickTogglePendingKey = null;
  var quickToggleView = null;
  var pendingStatusRefresh = false;
  var agentLastPollAt = 0;
  var portalLastPollAt = 0;
  var portalStatus = {};
  var wirelessStatus = {};
  var agentStatus = {};
  var quickToggleStatus = {};
  var lastRefreshAt = 0;
  var isBusy = false;
  var locale = loadLocale();
  var themeMode = loadThemeMode();
  window.addEventListener("smartisax:resume", scheduleStatusRefresh);
  window.addEventListener("pointermove", move, { passive: false });
  window.addEventListener("pointerup", finish);
  window.addEventListener("pointercancel", finish);
  window.addEventListener("touchmove", touchMove, { passive: false });
  window.addEventListener("touchend", touchFinish, { passive: false });
  window.addEventListener("touchcancel", touchFinish, { passive: false });
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) {
      stopStatusPolling();
      if (lifecycleRefreshTimer !== null) {
        window.clearTimeout(lifecycleRefreshTimer);
        lifecycleRefreshTimer = null;
      }
      return;
    }
    scheduleStatusRefresh();
    startStatusPolling();
  });
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
      scheduleStatusRefresh();
    }
  });
  function byId(id) {
    return document.getElementById(id);
  }
  function loadLocale() {
    try {
      const stored = localStorage.getItem("smartisax.shell.locale");
      if (stored === "zh" || stored === "en") {
        return stored;
      }
    } catch (_error) {}
    return navigator.language.toLowerCase().startsWith("en") ? "en" : "zh";
  }
  function loadThemeMode() {
    const systemMode = readSystemThemeMode();
    if (systemMode) {
      return systemMode;
    }
    return browserPreferredThemeMode();
  }
  function browserPreferredThemeMode() {
    try {
      return localStorage.getItem("smartisax.shell.theme") === "dark" ? "dark" : "light";
    } catch (_error) {
      return window.matchMedia?.("(prefers-color-scheme: dark)").matches ? "dark" : "light";
    }
  }
  function savePreference(key, value) {
    try {
      localStorage.setItem(key, value);
    } catch (_error) {}
  }
  function t(key) {
    return TRANSLATIONS[locale][key] ?? TRANSLATIONS.en[key] ?? key;
  }
  function parseJson(raw, fallback) {
    try {
      const parsed = JSON.parse(raw);
      return typeof parsed === "object" && parsed !== null ? parsed : fallback;
    } catch (error) {
      return {
        ...fallback,
        ok: false,
        error: error instanceof Error ? error.message : String(error)
      };
    }
  }
  function parseWirelessStatus(raw) {
    return parseJson(raw, { ok: false, error: "bad wireless adb status" });
  }
  function parsePortalStatus(raw) {
    return parseJson(raw, { ok: false, error: "bad portal status" });
  }
  function parseAgentStatus(raw) {
    const parsed = parseJson(raw, {
      ok: false,
      error: "bad agent status"
    });
    if (parsed.status && typeof parsed.status === "object") {
      return {
        ...parsed.status,
        ok: parsed.ok ?? parsed.status.ok,
        lastMessage: parsed.action || parsed.status.lastMessage
      };
    }
    return parsed;
  }
  function parseSystemThemeStatus(raw) {
    const parsed = parseJson(raw, { ok: false, error: "bad theme status" });
    if (parsed.mode === "light" || parsed.mode === "dark") {
      return parsed;
    }
    return {
      ...parsed,
      mode: "light"
    };
  }
  function parseQuickToggleStatus(raw) {
    const parsed = parseJson(raw, { ok: false, error: "bad quick toggle status" });
    return {
      ...parsed,
      toggles: Array.isArray(parsed.toggles) ? parsed.toggles : [],
      brightness: parsed.brightness ?? {}
    };
  }
  function parseHeadingStatus(raw) {
    const parsed = parseJson(raw, { ok: false, error: "bad heading status" });
    if (typeof parsed.heading === "number" && Number.isFinite(parsed.heading)) {
      return {
        ...parsed,
        heading: normalizeHeading(parsed.heading, 0)
      };
    }
    return {
      ...parsed,
      heading: null
    };
  }
  function readSystemThemeMode() {
    if (!hasNativeBridge) {
      return null;
    }
    try {
      const status = parseSystemThemeStatus(native.getSystemThemeStatus());
      return status.mode === "dark" ? "dark" : "light";
    } catch (_error) {
      return null;
    }
  }
  function writeThemeMode(mode) {
    if (!hasNativeBridge) {
      return { ok: true, mode, backend: "browser" };
    }
    return callNative(() => native.setSystemThemeMode(mode), parseSystemThemeStatus, { ok: false, mode });
  }
  function safeString(value, fallback = "-") {
    if (value === null || value === undefined || value === "") {
      return fallback;
    }
    if (typeof value === "boolean") {
      return value ? t("state.on") : t("state.off");
    }
    return String(value);
  }
  function formatBool(value) {
    return value === true ? t("state.on") : value === false ? t("state.off") : "-";
  }
  function formatTime(ms) {
    if (!ms) {
      return "-";
    }
    const date = new Date(ms);
    if (Number.isNaN(date.getTime())) {
      return "-";
    }
    return date.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  }
  function agentStateLabel(state) {
    const normalized = state || "idle";
    if (normalized === "idle" || normalized === "running" || normalized === "stopped" || normalized === "error" || normalized === "paused" || normalized === "stopping" || normalized === "complete") {
      return t(`state.${normalized}`);
    }
    return normalized;
  }
  function portalStatusLabel(status) {
    if (status.error || status.ok === false) {
      return t("state.error");
    }
    return status.running ? t("state.running") : t("state.stopped");
  }
  function wirelessStatusLabel(status) {
    if (status.error || status.ok === false) {
      return t("state.error");
    }
    if (status.active) {
      return t("state.active");
    }
    if (status.enabled) {
      return t("state.enabled");
    }
    return t("state.disabled");
  }
  function providerLabel(provider) {
    if (provider === "auto") {
      return t("provider.auto");
    }
    if (provider === "mimo_v25_vision") {
      return t("provider.mimo");
    }
    if (provider === "deepseek_text") {
      return t("provider.deepseek");
    }
    if (provider === "mock") {
      return t("provider.mock");
    }
    return safeString(provider);
  }
  function setText(element, value) {
    if (element) {
      element.textContent = value;
    }
  }
  function renderReadout(container, rows) {
    if (!container) {
      return;
    }
    container.replaceChildren(...rows.map((row) => {
      const line = document.createElement("div");
      line.className = "readout-row";
      if (row.control) {
        line.classList.add("has-control");
      }
      if (row.block) {
        line.classList.add("is-block");
      }
      const key = document.createElement("div");
      key.className = "readout-key";
      key.textContent = row.key;
      const value = document.createElement("div");
      value.className = "readout-value";
      if (typeof row.value === "string") {
        value.textContent = row.value;
      } else {
        value.append(row.value);
      }
      line.append(key, value);
      return line;
    }));
  }
  function renderPortal(status) {
    renderReadout(portalReadout, [
      { key: t("readout.status"), value: portalStatusLabel(status) },
      { key: t("readout.url"), value: safeString(status.url) },
      { key: t("readout.ip"), value: safeString(status.ip) },
      { key: t("readout.port"), value: safeString(status.port) },
      { key: t("readout.pairCode"), value: safeString(status.pairingCode) },
      { key: t("readout.pairs"), value: safeString(status.successfulPairs, "0") },
      { key: t("readout.autoStart"), value: formatBool(status.autoStartEnabled) },
      { key: t("readout.started"), value: formatTime(status.startedAtMs) },
      { key: t("readout.reason"), value: safeString(status.startReason) },
      { key: t("readout.lastAction"), value: safeString(status.action) },
      { key: t("readout.error"), value: safeString(status.error) }
    ]);
  }
  function wirelessAdbRows(status) {
    return [
      { key: t("readout.status"), value: wirelessStatusLabel(status) },
      { key: t("readout.connect"), value: safeString(status.connect) },
      { key: t("readout.ip"), value: safeString(status.ip) },
      { key: t("readout.port"), value: safeString(status.port) },
      { key: t("readout.bssid"), value: safeString(status.bssid) },
      { key: t("readout.backend"), value: safeString(status.backend) },
      { key: t("readout.enabled"), value: formatBool(status.enabled) },
      { key: t("readout.action"), value: safeString(status.action) },
      { key: t("readout.log"), value: safeString(status.log || status.error) }
    ];
  }
  function formatAction(action) {
    if (!action?.type) {
      return "action pending";
    }
    const confidence = typeof action.confidence === "number" ? ` ${(action.confidence * 100).toFixed(0)}%` : "";
    if (action.type === "tap") {
      return `tap(${action.x ?? "-"}, ${action.y ?? "-"})${confidence}`;
    }
    if (action.type === "swipe") {
      return `swipe(${action.x1 ?? "-"}, ${action.y1 ?? "-"} -> ${action.x2 ?? "-"}, ${action.y2 ?? "-"})${confidence}`;
    }
    if (action.type === "key") {
      return `key(${action.key || "-"})${confidence}`;
    }
    if (action.type === "wait") {
      return `wait(${action.durationMs ?? "-"}ms)${confidence}`;
    }
    if (action.type === "one_step") {
      return `one_step(${action.operation || "-"})${confidence}`;
    }
    if (action.type === "click_node") {
      return `click_node(${action.nodeId || "-"})${confidence}`;
    }
    return `${action.type}${confidence}`;
  }
  function formatResult(result) {
    if (result.type === "provider_planning") {
      const accessibility = result.accessibility;
      if (accessibility) {
        return `planning: ${accessibility.nodeCount ?? 0} nodes / ${accessibility.rootCount ?? 0} roots / ${accessibility.windowCount ?? 0} windows`;
      }
      return "planning";
    }
    if (result.guard) {
      return `${result.guard}: ${result.reason || result.message || "paused"}`;
    }
    if (result.finishGate && result.finishGate.accepted === false) {
      return `finish gate: ${result.finishGate.reason || "not accepted"}`;
    }
    if (result.actionFailure) {
      return `${result.actionFailure.guard || "action guard"}: ${result.actionFailure.reason || "not satisfied"}`;
    }
    if (result.oneStep) {
      const after = result.oneStep.after;
      const visible = after?.visible === true ? "visible" : after?.visible === false ? "hidden" : "unknown";
      const side = after?.side ? ` ${after.side}` : "";
      const failure = result.oneStep.failureReason ? ` ${result.oneStep.failureReason}` : "";
      return `one-step: ${result.oneStep.operation || "-"} ${visible}${side}${failure}`;
    }
    if (result.accessibility && typeof result.accessibility.ok === "boolean") {
      const ok = result.accessibility.ok ? "ok" : "failed";
      const ancestor = result.accessibility.clickedAncestor ? " ancestor" : "";
      const reason = result.accessibility.reason ? ` ${result.accessibility.reason}` : "";
      return `accessibility: ${ok}${ancestor}${reason}`;
    }
    if (result.postActionCheck) {
      const check = result.postActionCheck;
      const changed = check.screenChanged === true ? "changed" : check.screenChanged === false ? "no change" : "unknown";
      const fingerprints = check.beforeFingerprint && check.afterFingerprint ? ` ${check.beforeFingerprint}->${check.afterFingerprint}` : "";
      return `post-check: ${changed}${fingerprints}${check.reason ? ` ${check.reason}` : ""}`;
    }
    if (result.input) {
      const elapsed = typeof result.input.injectionElapsedMs === "number" ? ` ${result.input.injectionElapsedMs}ms` : "";
      return `input: ${result.input.type || result.type || "ok"} ${result.input.backend || ""}${elapsed}`.trim();
    }
    if (result.message) {
      return result.message;
    }
    return result.type || "result";
  }
  function renderAgent(status) {
    const state = status.state || (status.running ? "running" : "idle");
    const selectedProvider = status.config?.selectedProvider || status.provider || "";
    if (agentProvider && status.config?.provider) {
      agentProvider.value = status.config.provider;
    }
    renderReadout(agentReadout, [
      { key: t("readout.status"), value: agentStateLabel(state) },
      { key: t("readout.provider"), value: providerLabel(status.config?.provider) },
      { key: t("readout.selected"), value: selectedProvider ? providerLabel(selectedProvider) : t("state.notSelected") },
      {
        key: "MiMo",
        value: status.config?.mimoKeySet ? `${status.config.mimoModel || "mimo-v2.5"} ${t("state.keySaved")}` : t("state.keyNotSaved")
      },
      {
        key: "DeepSeek",
        value: status.config?.deepSeekKeySet ? `${status.config.deepSeekModel || "deepseek-v4-flash"} ${t("state.keySaved")}` : t("state.keyNotSaved")
      },
      { key: t("readout.step"), value: `${status.step ?? 0}/${status.maxSteps ?? 5}` },
      {
        key: t("readout.oneStep"),
        value: status.systemState?.oneStep?.visible ? `${t("state.visible")} ${status.systemState.oneStep.side || ""}`.trim() : t("state.hidden")
      },
      {
        key: t("readout.a11y"),
        value: status.accessibility?.connected ? `${status.accessibility.nodeCount ?? 0} ${t("unit.nodes")}` : status.accessibility?.enabledSetting ? t("state.waiting") : t("state.notConnected")
      },
      {
        key: t("readout.targets"),
        value: `${status.accessibilityTargets?.oneStepAppNodeCount ?? 0} ${t("unit.oneStepApps")} / ${status.accessibilityTargets?.settingsNodeCount ?? 0} ${t("unit.settings")}`
      },
      { key: t("readout.last"), value: safeString(status.lastMessage || status.error) }
    ]);
    const items = (status.transcript ?? []).slice(-5).map((entry) => {
      const item = document.createElement("li");
      item.className = entry.status?.startsWith("paused") ? "transcript-item transcript-warn" : "transcript-item";
      const header = document.createElement("div");
      header.className = "transcript-header";
      header.textContent = `#${entry.step ?? "-"} ${entry.provider || ""} ${entry.status || ""} ${entry.planMs ?? "-"}ms`.trim();
      const actionLine = document.createElement("div");
      actionLine.className = "transcript-action";
      actionLine.textContent = formatAction(entry.action);
      item.append(header, actionLine);
      const summary = entry.action?.summary || entry.action?.message || entry.action?.text || "";
      if (summary) {
        const summaryLine = document.createElement("div");
        summaryLine.className = "transcript-summary";
        summaryLine.textContent = summary;
        item.append(summaryLine);
      }
      if (entry.result) {
        const resultLine = document.createElement("div");
        resultLine.className = "transcript-result";
        resultLine.textContent = formatResult(entry.result);
        item.append(resultLine);
      }
      return item;
    });
    agentTranscript.replaceChildren(...items);
  }
  function renderQuickToggles(status) {
    const view = ensureQuickToggleView();
    if (!view) {
      return;
    }
    const brightness = status.brightness ?? {};
    const brightnessMin = brightness.min ?? 1;
    const brightnessMax = brightness.max ?? 255;
    const brightnessValue = clamp(Math.round(brightness.level ?? 115), brightnessMin, brightnessMax);
    view.brightnessLabel.textContent = t("quick.brightness");
    view.brightnessInput.min = String(brightnessMin);
    view.brightnessInput.max = String(brightnessMax);
    view.brightnessInput.value = String(brightnessValue);
    view.brightnessInput.disabled = isBusy;
    view.brightnessInput.setAttribute("aria-label", t("quick.brightness"));
    view.brightnessMode.textContent = brightness.auto ? t("quick.autoBrightness") : t("quick.manual");
    QUICK_TOGGLE_DEFS.forEach((definition) => {
      const item = status.toggles?.find((toggle) => toggle.key === definition.key) ?? { key: definition.key };
      const nodes = view.buttons.get(definition.key);
      if (!nodes) {
        return;
      }
      const button = nodes.button;
      button.classList.toggle("is-on", item.enabled === true && item.momentary !== true);
      button.classList.toggle("is-unavailable", item.available === false);
      button.classList.toggle("is-momentary", item.momentary === true);
      button.disabled = isBusy || quickTogglePendingKey === definition.key || item.available === false;
      button.setAttribute("aria-pressed", item.enabled === true ? "true" : "false");
      button.title = [t(definition.labelKey), item.detail, item.error].filter(Boolean).join(" · ");
      nodes.label.textContent = t(definition.labelKey);
      nodes.state.textContent = quickToggleStateLabel(item);
    });
    view.action.textContent = safeString(status.action || status.error, "");
    view.action.hidden = view.action.textContent.length === 0;
  }
  function ensureQuickToggleView() {
    if (!quickToggles) {
      return null;
    }
    if (quickToggleView) {
      return quickToggleView;
    }
    const brightness = document.createElement("div");
    brightness.className = "quick-brightness";
    const label = document.createElement("div");
    label.className = "quick-brightness-label";
    const input = document.createElement("input");
    input.className = "quick-brightness-slider";
    input.type = "range";
    input.addEventListener("change", () => runBrightnessAction(input.value));
    const badge = document.createElement("div");
    badge.className = "quick-brightness-mode";
    brightness.append(label, input, badge);
    const grid = document.createElement("div");
    grid.className = "quick-toggle-grid";
    const buttons = new Map;
    QUICK_TOGGLE_DEFS.forEach((definition) => {
      const button = document.createElement("button");
      button.className = "quick-toggle-button";
      button.type = "button";
      button.dataset.quickToggle = definition.key;
      const symbol = document.createElement("span");
      symbol.className = "quick-toggle-symbol";
      symbol.textContent = definition.symbol;
      const buttonLabel = document.createElement("span");
      buttonLabel.className = "quick-toggle-label";
      const state = document.createElement("span");
      state.className = "quick-toggle-state";
      button.append(symbol, buttonLabel, state);
      button.addEventListener("click", () => runQuickToggleAction(definition.key));
      grid.append(button);
      buttons.set(definition.key, { button, label: buttonLabel, state });
    });
    const action = document.createElement("div");
    action.className = "quick-toggle-action";
    action.hidden = true;
    const view = {
      brightnessLabel: label,
      brightnessInput: input,
      brightnessMode: badge,
      buttons,
      action
    };
    quickToggles.append(brightness, grid, action);
    quickToggleView = view;
    return view;
  }
  function quickToggleStateLabel(item) {
    if (item.available === false) {
      return t("state.unavailable");
    }
    if (item.momentary) {
      return t("quick.status.momentary");
    }
    if (item.detail) {
      return item.detail;
    }
    return item.enabled ? t("state.on") : t("state.off");
  }
  function renderSettings() {
    renderReadout(settingsReadout, [
      { key: t("settings.readout.language"), value: createLanguageControl(), control: true },
      { key: t("settings.readout.theme"), value: createThemeControl(), control: true },
      { key: t("readout.adb"), value: createWirelessAdbSettingsBlock(), block: true },
      { key: t("settings.readout.version"), value: "0.7.20 / 71" }
    ]);
    updateSettingsControls();
  }
  function renderThemeStatus() {
    applyTheme();
  }
  function renderQuickToggleStatus() {
    renderQuickToggles(quickToggleStatus);
  }
  function renderWirelessStatus() {
    renderSettings();
  }
  function renderAll() {
    renderThemeStatus();
    renderQuickToggleStatus();
    renderPortal(portalStatus);
    renderAgent(agentStatus);
    renderWirelessStatus();
  }
  function callNative(call, parse, fallback) {
    try {
      return parse(call());
    } catch (error) {
      return {
        ...fallback,
        ok: false,
        error: error instanceof Error ? error.message : String(error)
      };
    }
  }
  function statusChanged(left, right) {
    return JSON.stringify(left) !== JSON.stringify(right);
  }
  function isDockDragging() {
    return appRoot?.classList.contains("is-dragging") === true;
  }
  function refreshThemeStatus() {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    const nextTheme = readSystemThemeMode() ?? themeMode;
    if (!statusChanged(themeMode, nextTheme))
      return;
    themeMode = nextTheme;
    renderThemeStatus();
  }
  function refreshQuickToggleStatus() {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    if (quickTogglePendingKey !== null) {
      return;
    }
    const nextQuick = callNative(native.getQuickToggleStatus.bind(native), parseQuickToggleStatus, {});
    if (!statusChanged(quickToggleStatus, nextQuick))
      return;
    quickToggleStatus = nextQuick;
    renderQuickToggleStatus();
  }
  function refreshPortalStatus() {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    portalLastPollAt = Date.now();
    const nextPortal = callNative(native.getPortalStatus.bind(native), parsePortalStatus, {});
    if (!statusChanged(portalStatus, nextPortal))
      return;
    portalStatus = nextPortal;
    renderPortal(portalStatus);
    if (agentStatus.running && Date.now() - agentLastPollAt >= AGENT_POLL_INTERVAL_MS) {
      refreshAgentStatus();
    }
    startStatusPolling();
  }
  function refreshAgentStatus() {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    agentLastPollAt = Date.now();
    const nextAgent = callNative(native.getAgentStatus.bind(native), parseAgentStatus, {});
    if (!statusChanged(agentStatus, nextAgent))
      return;
    agentStatus = nextAgent;
    renderAgent(agentStatus);
    if (portalStatus.running && Date.now() - portalLastPollAt >= PORTAL_POLL_INTERVAL_MS) {
      refreshPortalStatus();
    }
    startStatusPolling();
  }
  function refreshWirelessStatus() {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    const nextWireless = callNative(native.getWirelessAdbStatus.bind(native), parseWirelessStatus, {});
    if (!statusChanged(wirelessStatus, nextWireless))
      return;
    wirelessStatus = nextWireless;
    renderWirelessStatus();
  }
  function flushPendingStatusRefresh() {
    if (!pendingStatusRefresh) {
      return;
    }
    if (isBusy || isDockDragging()) {
      return;
    }
    pendingStatusRefresh = false;
    refreshThemeStatus();
    refreshQuickToggleStatus();
    refreshPortalStatus();
    refreshAgentStatus();
    refreshWirelessStatus();
    lastRefreshAt = Date.now();
  }
  function scheduleStatusRefresh() {
    pendingStatusRefresh = true;
    if (isBusy || isDockDragging()) {
      return;
    }
    if (document.hidden) {
      return;
    }
    if (lifecycleRefreshTimer !== null) {
      window.clearTimeout(lifecycleRefreshTimer);
    }
    lifecycleRefreshTimer = window.setTimeout(() => {
      lifecycleRefreshTimer = null;
      flushPendingStatusRefresh();
    }, LIFECYCLE_REFRESH_DEBOUNCE_MS);
  }
  function stopStatusPolling() {
    window.clearInterval(agentPollId);
    window.clearInterval(portalPollId);
    agentPollId = null;
    portalPollId = null;
  }
  function startStatusPolling() {
    stopStatusPolling();
    if (document.hidden) {
      return;
    }
    if (agentStatus.running) {
      agentPollId = window.setInterval(refreshAgentStatus, AGENT_POLL_INTERVAL_MS);
    }
    if (portalStatus.running) {
      portalPollId = window.setInterval(refreshPortalStatus, PORTAL_POLL_INTERVAL_MS);
    }
  }
  function refreshAll() {
    refreshThemeStatus();
    refreshQuickToggleStatus();
    refreshPortalStatus();
    refreshAgentStatus();
    refreshWirelessStatus();
  }
  function renderActionChanges(previousTheme, previousQuick, previousPortal, previousAgent, previousWireless) {
    if (statusChanged(previousTheme, themeMode)) {
      renderThemeStatus();
    }
    if (statusChanged(previousQuick, quickToggleStatus)) {
      renderQuickToggleStatus();
    }
    if (statusChanged(previousPortal, portalStatus)) {
      renderPortal(portalStatus);
    }
    if (statusChanged(previousAgent, agentStatus)) {
      renderAgent(agentStatus);
    }
    if (statusChanged(previousWireless, wirelessStatus)) {
      renderWirelessStatus();
    }
  }
  function runAction(action) {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    const previousTheme = themeMode;
    const previousQuick = quickToggleStatus;
    const previousPortal = portalStatus;
    const previousAgent = agentStatus;
    const previousWireless = wirelessStatus;
    isBusy = true;
    setBusy(true);
    try {
      action();
      lastRefreshAt = Date.now();
    } finally {
      isBusy = false;
      setBusy(false);
      renderActionChanges(previousTheme, previousQuick, previousPortal, previousAgent, previousWireless);
      pendingStatusRefresh = true;
      flushPendingStatusRefresh();
      startStatusPolling();
      scheduleStatusRefresh();
    }
  }
  function setBusy(value) {
    document.querySelectorAll("button").forEach((button) => {
      if (button.id === "dockHandle") {
        return;
      }
      if (value) {
        button.disabled = true;
        return;
      }
      const quickKey = button.dataset.quickToggle;
      const quickStatus = quickToggleStatus.toggles?.find((toggle) => toggle.key === quickKey);
      button.disabled = quickStatus?.available === false || quickTogglePendingKey === quickKey;
    });
  }
  function setPanel(panel) {
    activePanel = panel;
    document.querySelectorAll("[data-panel]").forEach((node) => node.classList.toggle("is-active", node.dataset.panel === panel));
    updateSettingsControls();
  }
  function setDockSnap(snap) {
    activeSnap = snap;
    if (appRoot) {
      appRoot.dataset.dockSnap = snap;
    }
    if (toolDock) {
      toolDock.style.height = "";
    }
  }
  function snapHeights() {
    const viewport = Math.max(520, window.innerHeight);
    const collapsed = 98;
    const max = Math.max(collapsed, viewport);
    return {
      collapsed,
      half: Math.min(Math.round(viewport * DOCK_HALF_VIEWPORT_RATIO), DOCK_HALF_MAX_PX),
      expanded: max
    };
  }
  function clamp(value, min, max) {
    return Math.min(max, Math.max(min, value));
  }
  function nearestSnap(height) {
    const heights = snapHeights();
    return Object.keys(heights).reduce((best, snap) => {
      const bestDistance = Math.abs(heights[best] - height);
      const nextDistance = Math.abs(heights[snap] - height);
      return nextDistance < bestDistance ? snap : best;
    }, activeSnap);
  }
  function setDockDragReveal(height) {
    if (!appRoot) {
      return;
    }
    const collapsedHeight = snapHeights().collapsed;
    appRoot.classList.toggle("is-revealing-dock", height > collapsedHeight + 18);
  }
  var dragStartY = 0;
  var dragStartHeight = 0;
  var activePointerId = null;
  var activeTouchId = null;
  var pendingDragClientY = 0;
  var dragAnimationFrame = null;
  function beginDrag(clientY) {
    if (!toolDock || !appRoot) {
      return;
    }
    dragStartY = clientY;
    dragStartHeight = toolDock.getBoundingClientRect().height;
    toolDock.style.height = `${dragStartHeight}px`;
    appRoot.classList.add("is-dragging");
    setDockDragReveal(dragStartHeight);
  }
  function updateDrag(clientY) {
    if (!toolDock) {
      return;
    }
    const heights = snapHeights();
    const nextHeight = clamp(dragStartHeight + dragStartY - clientY, heights.collapsed, heights.expanded);
    toolDock.style.height = `${nextHeight}px`;
    setDockDragReveal(nextHeight);
  }
  function scheduleDragUpdate(clientY) {
    pendingDragClientY = clientY;
    if (dragAnimationFrame !== null) {
      return;
    }
    dragAnimationFrame = window.requestAnimationFrame(() => {
      dragAnimationFrame = null;
      updateDrag(pendingDragClientY);
    });
  }
  function cancelPendingDragFrame() {
    if (dragAnimationFrame !== null) {
      cancelAnimationFrame(dragAnimationFrame);
      dragAnimationFrame = null;
    }
  }
  function finishDrag() {
    cancelPendingDragFrame();
    if (!toolDock || !appRoot) {
      return;
    }
    const height = toolDock.getBoundingClientRect().height;
    appRoot.classList.remove("is-dragging");
    appRoot.classList.remove("is-revealing-dock");
    setDockSnap(nearestSnap(height));
    flushPendingStatusRefresh();
  }
  function move(event) {
    if (!isDockDragging() || event.pointerId !== activePointerId) {
      return;
    }
    scheduleDragUpdate(event.clientY);
    event.preventDefault();
  }
  function finish(event) {
    if (!isDockDragging() || event.pointerId !== activePointerId) {
      return;
    }
    activePointerId = null;
    try {
      dockHandle?.releasePointerCapture(event.pointerId);
    } catch (_error) {}
    finishDrag();
  }
  function changedTouch(event) {
    if (activeTouchId === null) {
      return null;
    }
    for (let index = 0;index < event.changedTouches.length; index += 1) {
      const touch = event.changedTouches.item(index);
      if (touch?.identifier === activeTouchId) {
        return touch;
      }
    }
    return null;
  }
  function touchMove(event) {
    if (!isDockDragging()) {
      return;
    }
    const touch = changedTouch(event);
    if (!touch) {
      return;
    }
    scheduleDragUpdate(touch.clientY);
    event.preventDefault();
  }
  function touchFinish(event) {
    if (!isDockDragging() || !changedTouch(event)) {
      return;
    }
    activeTouchId = null;
    finishDrag();
    event.preventDefault();
  }
  function installDockDrag() {
    dockHandle?.addEventListener("pointerdown", (event) => {
      activePointerId = event.pointerId;
      beginDrag(event.clientY);
      try {
        dockHandle.setPointerCapture(event.pointerId);
      } catch (_error) {}
      event.preventDefault();
    });
    dockHandle?.addEventListener("touchstart", (event) => {
      if (activePointerId !== null || event.changedTouches.length === 0) {
        return;
      }
      const touch = event.changedTouches.item(0);
      if (!touch) {
        return;
      }
      activeTouchId = touch.identifier;
      beginDrag(touch.clientY);
      event.preventDefault();
    }, { passive: false });
  }
  async function initMap() {
    const maplibregl = window.maplibregl;
    if (!mapCanvas || !maplibregl) {
      showMapError("MapLibre vendor unavailable");
      return;
    }
    if (typeof maplibregl.supported === "function" && !maplibregl.supported()) {
      showMapError("WebGL is unavailable");
      return;
    }
    let location;
    try {
      location = await resolveMapLocation();
    } catch (error) {
      showMapError(error instanceof Error ? error.message : String(error));
      return;
    }
    currentMapLocation = location;
    const loadTimer = window.setTimeout(() => {
      if (!mapReady) {
        showMapError("Map loading timed out");
      }
    }, hasNativeBridge ? 6500 : 20000);
    try {
      mapFailed = false;
      mapFailureReason = "";
      mapCanvas.hidden = false;
      if (mapError) {
        mapError.hidden = true;
      }
      map = new maplibregl.Map({
        container: mapCanvas,
        style: OPENFREEMAP_STYLE,
        center: location.coordinate,
        zoom: DEFAULT_MAP_ZOOM,
        pitch: 0,
        bearing: 0,
        attributionControl: false,
        cooperativeGestures: false,
        renderWorldCopies: false
      });
      map.on("load", () => {
        window.clearTimeout(loadTimer);
        mapReady = true;
        mapFailed = false;
        mapFailureReason = "";
        mapCanvas.hidden = false;
        if (mapError) {
          mapError.hidden = true;
        }
        renderMapAttribution();
        addUserLocationOverlay(location);
        fitMapToCurrentLocation(false);
        map?.on("moveend", updateMapRecenterControl);
        renderSettings();
        updateMapRecenterControl();
      });
      map.on("error", () => {
        if (!mapReady && hasNativeBridge) {
          window.clearTimeout(loadTimer);
          showMapError("Map tiles failed to load");
        }
      });
    } catch (error) {
      window.clearTimeout(loadTimer);
      showMapError(error instanceof Error ? error.message : "Map initialization failed");
    }
  }
  function resolveMapLocation() {
    return new Promise((resolve, reject) => {
      if (!hasNativeBridge) {
        resolve(resolveLocalDevMapLocation());
        return;
      }
      if (!navigator.geolocation) {
        reject(new Error("GPS is unavailable in this WebView"));
        return;
      }
      navigator.geolocation.getCurrentPosition((position) => {
        resolve({
          coordinate: [position.coords.longitude, position.coords.latitude],
          heading: normalizeHeading(position.coords.heading, 0)
        });
      }, (error) => {
        reject(new Error(geolocationErrorMessage(error)));
      }, {
        enableHighAccuracy: true,
        maximumAge: 60000,
        timeout: 5000
      });
    });
  }
  function resolveLocalDevMapLocation() {
    const params = new URLSearchParams(window.location.search);
    const queryAnchor = parseCoordinate(params.get("devLng") ?? params.get("lng"), params.get("devLat") ?? params.get("lat"));
    const queryHeading = parseHeading(params.get("devHeading") ?? params.get("heading"));
    if (queryAnchor) {
      return {
        coordinate: queryAnchor,
        heading: queryHeading ?? LOCAL_DEV_MAP_HEADING
      };
    }
    try {
      const stored = localStorage.getItem("smartisax.shell.devMapAnchor");
      if (stored) {
        const [lng, lat] = stored.split(",").map((value) => value.trim());
        const storedAnchor = parseCoordinate(lng, lat);
        if (storedAnchor) {
          return {
            coordinate: storedAnchor,
            heading: parseHeading(localStorage.getItem("smartisax.shell.devMapHeading")) ?? LOCAL_DEV_MAP_HEADING
          };
        }
      }
    } catch (_error) {}
    return {
      coordinate: LOCAL_DEV_MAP_ANCHOR,
      heading: LOCAL_DEV_MAP_HEADING
    };
  }
  function parseCoordinate(lngValue, latValue) {
    const lng = Number(lngValue);
    const lat = Number(latValue);
    if (!Number.isFinite(lng) || !Number.isFinite(lat)) {
      return null;
    }
    if (lng < -180 || lng > 180 || lat < -85 || lat > 85) {
      return null;
    }
    return [lng, lat];
  }
  function parseHeading(value) {
    if (value === null || value === undefined || value === "") {
      return null;
    }
    const heading = Number(value);
    return Number.isFinite(heading) ? normalizeHeading(heading, 0) : null;
  }
  function normalizeHeading(value, fallback) {
    if (typeof value !== "number" || !Number.isFinite(value)) {
      return fallback;
    }
    return (value % 360 + 360) % 360;
  }
  function geolocationErrorMessage(error) {
    if (error.code === error.PERMISSION_DENIED) {
      return "GPS permission denied";
    }
    if (error.code === error.POSITION_UNAVAILABLE) {
      return "GPS signal unavailable";
    }
    if (error.code === error.TIMEOUT) {
      return "GPS lookup timed out";
    }
    return error.message || "GPS lookup failed";
  }
  function addUserLocationOverlay(location) {
    if (!map || userLocationElement) {
      return;
    }
    const element = document.createElement("div");
    element.className = "user-location-marker";
    element.setAttribute("aria-hidden", "true");
    const accuracy = document.createElement("span");
    accuracy.className = "user-location-accuracy";
    const bearing = document.createElement("span");
    bearing.className = "user-location-bearing";
    const puck = document.createElement("span");
    puck.className = "user-location-puck";
    element.append(accuracy, bearing, puck);
    userLocationElement = element;
    updateUserLocationHeading(location.heading);
    new window.maplibregl.Marker({ element, anchor: "center" }).setLngLat(location.coordinate).addTo(map);
    installHeadingListener();
  }
  function fitMapToCurrentLocation(animated = true) {
    if (!map || !mapReady || !currentMapLocation) {
      return;
    }
    map.flyTo({
      center: currentMapLocation.coordinate,
      zoom: DEFAULT_MAP_ZOOM,
      pitch: 0,
      bearing: 0,
      offset: [0, 0],
      duration: animated ? 620 : 0
    });
    window.setTimeout(updateMapRecenterControl, animated ? 660 : 0);
  }
  function mapNeedsRecenter() {
    if (!map || !mapReady || !currentMapLocation) {
      return false;
    }
    let locationInView = true;
    let zoomIsDefault = true;
    try {
      locationInView = map.getBounds().contains(currentMapLocation.coordinate);
      zoomIsDefault = Math.abs(map.getZoom() - DEFAULT_MAP_ZOOM) <= MAP_RECENTER_ZOOM_THRESHOLD;
    } catch (_error) {
      return false;
    }
    return !locationInView || !zoomIsDefault;
  }
  function updateMapRecenterControl() {
    if (!mapRecenterButton) {
      return;
    }
    const needsRecenter = mapNeedsRecenter();
    mapRecenterButton.classList.toggle("is-recenter-needed", needsRecenter);
    mapRecenterButton.dataset.state = needsRecenter ? "recenter" : "idle";
    mapRecenterButton.setAttribute("aria-pressed", needsRecenter ? "true" : "false");
  }
  function updateUserLocationHeading(heading) {
    const normalized = normalizeHeading(heading, currentMapLocation?.heading ?? 0);
    if (currentMapLocation) {
      currentMapLocation = {
        ...currentMapLocation,
        heading: normalized
      };
    }
    userLocationVisualHeading = visualHeadingFor(normalized);
    userLocationElement?.style.setProperty("--heading", `${userLocationVisualHeading}deg`);
  }
  function installHeadingListener() {
    if (!hasNativeBridge || headingPollId !== null) {
      return;
    }
    const poll = () => {
      try {
        const status = parseHeadingStatus(native.getHeadingStatus());
        if (status.ok === false || status.available === false || typeof status.heading !== "number") {
          return;
        }
        updateUserLocationHeading(status.heading);
      } catch (_error) {}
    };
    poll();
    headingPollId = window.setInterval(poll, 180);
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden) {
        poll();
      }
    });
  }
  function visualHeadingFor(targetHeading) {
    if (userLocationVisualHeading === null) {
      return targetHeading;
    }
    return userLocationVisualHeading + shortestHeadingDelta(userLocationVisualHeading, targetHeading);
  }
  function shortestHeadingDelta(from, to) {
    const delta = (to - from + 540) % 360 - 180;
    return delta === -180 ? 180 : delta;
  }
  function showMapError(reason) {
    mapReady = false;
    mapFailed = true;
    mapFailureReason = reason;
    if (mapCanvas) {
      mapCanvas.hidden = true;
    }
    if (mapError) {
      mapError.hidden = false;
    }
    setText(mapErrorDetail, reason);
    renderMapAttribution();
    renderSettings();
    updateMapRecenterControl();
  }
  function renderMapAttribution() {
    if (!mapAttribution) {
      return;
    }
    mapAttribution.textContent = mapFailed ? t("state.mapUnavailable") : "OpenFreeMap / OpenStreetMap · MapLibre";
  }
  function applyLocale() {
    document.documentElement.lang = locale === "zh" ? "zh-CN" : "en";
    document.querySelectorAll("[data-i18n]").forEach((element) => {
      const key = element.dataset.i18n;
      if (key) {
        element.textContent = t(key);
      }
    });
    document.querySelectorAll("[data-i18n-placeholder]").forEach((element) => {
      const key = element.dataset.i18nPlaceholder;
      if (key) {
        element.placeholder = t(key);
      }
    });
    document.querySelectorAll("[data-i18n-title]").forEach((element) => {
      const key = element.dataset.i18nTitle;
      if (key) {
        element.setAttribute("title", t(key));
      }
    });
    document.querySelectorAll("[data-i18n-label]").forEach((element) => {
      const key = element.dataset.i18nLabel;
      if (key) {
        element.setAttribute("aria-label", t(key));
      }
    });
    setPanel(activePanel);
    updateSettingsControls();
    renderDockSearchHint();
    renderMapAttribution();
  }
  function applyTheme() {
    document.documentElement.dataset.theme = themeMode;
    updateSettingsControls();
  }
  function updateSettingsControls() {
    document.querySelectorAll("[data-language-option]").forEach((button) => {
      const active = button.dataset.languageOption === locale;
      button.classList.toggle("is-active", active);
      button.setAttribute("aria-pressed", active ? "true" : "false");
    });
    document.querySelectorAll("[data-theme-option]").forEach((button) => {
      const active = button.dataset.themeOption === themeMode;
      button.classList.toggle("is-active", active);
      button.setAttribute("aria-pressed", active ? "true" : "false");
    });
    document.querySelectorAll("[data-search-panel]").forEach((button) => {
      const active = button.dataset.searchPanel === activePanel;
      button.classList.toggle("is-active", active);
      button.setAttribute("aria-pressed", active ? "true" : "false");
    });
  }
  function setLocale(nextLocale) {
    locale = nextLocale;
    savePreference("smartisax.shell.locale", locale);
    applyLocale();
    renderAll();
  }
  function setThemeMode(nextTheme) {
    const status = writeThemeMode(nextTheme);
    themeMode = status.ok === false ? status.mode ?? themeMode : nextTheme;
    if (!hasNativeBridge) {
      savePreference("smartisax.shell.theme", themeMode);
    }
    applyTheme();
    renderSettings();
  }
  function createLanguageControl() {
    const control = document.createElement("div");
    control.className = "segmented-control compact";
    control.setAttribute("role", "group");
    control.setAttribute("aria-label", t("settings.language.title"));
    ["zh", "en"].forEach((option) => {
      const button = document.createElement("button");
      button.className = "segment-button";
      button.type = "button";
      button.dataset.languageOption = option;
      button.textContent = option === "zh" ? "中文" : "English";
      button.addEventListener("click", () => setLocale(option));
      control.append(button);
    });
    return control;
  }
  function createThemeControl() {
    const control = document.createElement("div");
    control.className = "segmented-control compact";
    control.setAttribute("role", "group");
    control.setAttribute("aria-label", t("settings.theme.title"));
    ["light", "dark"].forEach((option) => {
      const button = document.createElement("button");
      button.className = "segment-button";
      button.type = "button";
      button.dataset.themeOption = option;
      button.textContent = t(`settings.theme.${option}`);
      button.addEventListener("click", () => setThemeMode(option));
      control.append(button);
    });
    return control;
  }
  function createWirelessAdbSettingsBlock() {
    const block = document.createElement("div");
    block.className = "settings-region-block wireless-adb-settings";
    const nestedReadout = document.createElement("div");
    nestedReadout.className = "readout-list compact nested-readout";
    renderReadout(nestedReadout, wirelessAdbRows(wirelessStatus));
    const actions = document.createElement("div");
    actions.className = "action-row embedded-actions";
    const enable = document.createElement("button");
    enable.className = "command-button primary";
    enable.type = "button";
    enable.textContent = t("action.enable");
    enable.addEventListener("click", () => runWirelessAction("enable"));
    const disable = document.createElement("button");
    disable.className = "command-button";
    disable.type = "button";
    disable.textContent = t("action.disable");
    disable.addEventListener("click", () => runWirelessAction("disable"));
    actions.append(enable, disable);
    block.append(nestedReadout, actions);
    return block;
  }
  function normalizeSearch(value) {
    return value.trim().toLocaleLowerCase();
  }
  function dockSearchItems() {
    return [
      {
        target: "settings",
        label: t(PANEL_TITLE_KEYS.settings),
        keywords: [
          "settings",
          "setting",
          "config",
          "preference",
          "language",
          "theme",
          "appearance",
          "quick",
          "toggle",
          "brightness",
          "bluetooth",
          "location",
          "hotspot",
          "flashlight",
          "airplane",
          "screenshot",
          "lock",
          "rotate",
          "vibrate",
          "mute",
          "power",
          "adb",
          "wifi",
          "wi-fi",
          "wireless",
          "debug",
          "connect",
          "portal",
          "device",
          "pair",
          "pairing",
          "endpoint",
          "port",
          "agent",
          "ai",
          "goal",
          "mimo",
          "deepseek",
          "model",
          "provider",
          "设置",
          "配置",
          "偏好",
          "语言",
          "明暗",
          "外观",
          "主题",
          "快捷",
          "开关",
          "亮度",
          "蓝牙",
          "定位",
          "热点",
          "手电筒",
          "飞行",
          "截图",
          "锁屏",
          "旋转",
          "振动",
          "静音",
          "护眼",
          "阅读",
          "省电",
          "无线",
          "调试",
          "连接",
          "局域网",
          "设备",
          "端口",
          "配对",
          "入口",
          "自启",
          "智能体",
          "代理",
          "目标",
          "模型",
          "服务商",
          "密钥"
        ]
      }
    ];
  }
  function getDockSearchMatches(query) {
    const normalized = normalizeSearch(query);
    if (!normalized) {
      return [];
    }
    return dockSearchItems().filter((item) => {
      const haystack = [item.label, ...item.keywords].map(normalizeSearch);
      return haystack.some((value) => value.includes(normalized) || normalized.includes(value));
    });
  }
  function executeDockSearchTarget(target) {
    setPanel(target);
  }
  function renderDockSearchHint() {
    if (!dockSearchHint || !dockSearchInput) {
      return;
    }
    const query = dockSearchInput.value;
    if (!query.trim()) {
      dockSearchHint.hidden = true;
      dockSearchHint.textContent = "";
      return;
    }
    const matches = getDockSearchMatches(query);
    dockSearchHint.hidden = false;
    if (!matches.length) {
      dockSearchHint.textContent = t("search.noResults");
      return;
    }
    dockSearchHint.textContent = t("search.hint").replace("{target}", matches[0].label);
  }
  function submitDockSearch() {
    if (!dockSearchInput) {
      return;
    }
    const matches = getDockSearchMatches(dockSearchInput.value);
    if (matches[0]) {
      executeDockSearchTarget(matches[0].target);
    }
    renderDockSearchHint();
  }
  function runPortalAction(action) {
    runAction(() => {
      if (action === "enable") {
        portalStatus = callNative(native.enablePortal.bind(native), parsePortalStatus, {});
      } else if (action === "disable") {
        portalStatus = callNative(native.disablePortal.bind(native), parsePortalStatus, {});
      } else if (action === "auto-on") {
        portalStatus = callNative(native.enablePortalAutoStart.bind(native), parsePortalStatus, {});
      } else if (action === "auto-off") {
        portalStatus = callNative(native.disablePortalAutoStart.bind(native), parsePortalStatus, {});
      } else {
        portalStatus = callNative(native.getPortalStatus.bind(native), parsePortalStatus, {});
      }
    });
  }
  function runWirelessAction(action) {
    runAction(() => {
      if (action === "enable") {
        wirelessStatus = callNative(native.enableWirelessAdb.bind(native), parseWirelessStatus, {});
      } else if (action === "disable") {
        wirelessStatus = callNative(native.disableWirelessAdb.bind(native), parseWirelessStatus, {});
      } else {
        wirelessStatus = callNative(native.getWirelessAdbStatus.bind(native), parseWirelessStatus, {});
      }
    });
  }
  function runQuickToggleAction(key) {
    if (isBusy || isDockDragging()) {
      pendingStatusRefresh = true;
      return;
    }
    const previousItem = quickToggleStatus.toggles?.find((toggle) => toggle.key === key);
    const expectedEnabled = previousItem?.momentary !== true && typeof previousItem?.enabled === "boolean" ? !previousItem.enabled : null;
    clearQuickToggleSettleTimer();
    quickTogglePendingKey = key;
    renderQuickToggleStatus();
    runAction(() => {
      quickToggleStatus = callNative(() => native.toggleQuickControl(key), parseQuickToggleStatus, {});
    });
    if (expectedEnabled === null) {
      quickTogglePendingKey = null;
      renderQuickToggleStatus();
      return;
    }
    scheduleQuickToggleSettleRefresh(key, expectedEnabled);
  }
  function clearQuickToggleSettleTimer() {
    if (quickToggleSettleTimer !== null) {
      window.clearTimeout(quickToggleSettleTimer);
      quickToggleSettleTimer = null;
    }
  }
  function scheduleQuickToggleSettleRefresh(key, expectedEnabled, attempt = 0) {
    clearQuickToggleSettleTimer();
    quickToggleSettleTimer = window.setTimeout(() => {
      quickToggleSettleTimer = null;
      if (document.hidden) {
        quickTogglePendingKey = null;
        pendingStatusRefresh = true;
        renderQuickToggleStatus();
        return;
      }
      if (isBusy || isDockDragging()) {
        scheduleQuickToggleSettleRefresh(key, expectedEnabled, attempt);
        return;
      }
      const nextQuick = callNative(native.getQuickToggleStatus.bind(native), parseQuickToggleStatus, {});
      if (statusChanged(quickToggleStatus, nextQuick)) {
        quickToggleStatus = nextQuick;
        renderQuickToggleStatus();
      }
      const settledItem = nextQuick.toggles?.find((toggle) => toggle.key === key);
      if (settledItem?.enabled === expectedEnabled || attempt + 1 >= QUICK_TOGGLE_SETTLE_MAX_ATTEMPTS) {
        quickTogglePendingKey = null;
        renderQuickToggleStatus();
        scheduleStatusRefresh();
        return;
      }
      scheduleQuickToggleSettleRefresh(key, expectedEnabled, attempt + 1);
    }, QUICK_TOGGLE_SETTLE_DELAY_MS);
  }
  function runBrightnessAction(value) {
    runAction(() => {
      quickToggleStatus = callNative(() => native.setQuickBrightness(value), parseQuickToggleStatus, {});
    });
  }
  function runAgentAction(action) {
    runAction(() => {
      if (action === "save") {
        agentStatus = callNative(() => native.saveAgentConfig(agentConfigPayload()), parseAgentStatus, {});
        clearAgentSecrets();
      } else if (action === "start") {
        native.saveAgentConfig(agentConfigPayload());
        clearAgentSecrets();
        agentStatus = callNative(() => native.startAgent(agentGoal?.value ?? ""), parseAgentStatus, {});
      } else if (action === "stop") {
        agentStatus = callNative(native.stopAgent.bind(native), parseAgentStatus, {});
      } else {
        agentStatus = callNative(native.getAgentStatus.bind(native), parseAgentStatus, {});
      }
    });
  }
  function agentConfigPayload() {
    return JSON.stringify({
      provider: agentProvider?.value ?? "auto",
      mimoApiKey: mimoKeyInput?.value ?? "",
      deepSeekApiKey: deepSeekKeyInput?.value ?? ""
    });
  }
  function clearAgentSecrets() {
    if (mimoKeyInput) {
      mimoKeyInput.value = "";
    }
    if (deepSeekKeyInput) {
      deepSeekKeyInput.value = "";
    }
  }
  function expandCollapsedDock() {
    if (activeSnap === "collapsed") {
      setDockSnap("half");
    }
  }
  function installEvents() {
    dockSearchForm?.addEventListener("submit", (event) => {
      event.preventDefault();
      submitDockSearch();
    });
    dockSearchInput?.addEventListener("input", renderDockSearchHint);
    dockSearchInput?.addEventListener("focus", expandCollapsedDock);
    dockSearchInput?.addEventListener("click", expandCollapsedDock);
    dockSearchInput?.addEventListener("pointerdown", expandCollapsedDock);
    mapRecenterButton?.addEventListener("click", () => fitMapToCurrentLocation(true));
    document.querySelectorAll("[data-search-panel]").forEach((button) => {
      button.addEventListener("click", () => {
        const panel = button.dataset.searchPanel;
        if (panel && PANEL_TITLE_KEYS[panel]) {
          setPanel(panel);
          renderDockSearchHint();
        }
      });
    });
    document.querySelectorAll("[data-language-option]").forEach((button) => {
      button.addEventListener("click", () => {
        const nextLocale = button.dataset.languageOption;
        if (nextLocale === "zh" || nextLocale === "en") {
          setLocale(nextLocale);
        }
      });
    });
    document.querySelectorAll("[data-theme-option]").forEach((button) => {
      button.addEventListener("click", () => {
        const nextTheme = button.dataset.themeOption;
        if (nextTheme === "light" || nextTheme === "dark") {
          setThemeMode(nextTheme);
        }
      });
    });
    document.querySelectorAll("[data-portal-action]").forEach((button) => {
      button.addEventListener("click", () => runPortalAction(button.dataset.portalAction ?? ""));
    });
    document.querySelectorAll("[data-agent-action]").forEach((button) => {
      button.addEventListener("click", () => runAgentAction(button.dataset.agentAction ?? ""));
    });
    settingsRefreshButton?.addEventListener("click", () => runAction(refreshAll));
    window.addEventListener("resize", () => {
      if (mapReady) {
        map?.resize();
        fitMapToCurrentLocation(false);
      }
    });
    installDockDrag();
  }
  function createMockNative() {
    const state = {
      wireless: {
        ok: true,
        backend: "mock",
        enabled: true,
        active: true,
        ip: "192.168.8.12",
        bssid: "9a:7c:30:12:a4:01",
        port: 5555,
        connect: "192.168.8.12:5555",
        rawPort: "mock",
        statusExit: 0,
        actionExit: null,
        actionBackend: "",
        action: "",
        log: "mock wireless adb ready"
      },
      portal: {
        ok: true,
        action: "",
        running: true,
        ip: "192.168.8.12",
        port: 9786,
        url: "http://192.168.8.12:9786",
        pairingCode: "428901",
        successfulPairs: 2,
        startedAtMs: Date.now() - 920000,
        lastPairAtMs: Date.now() - 240000,
        startReason: "mock_session",
        autoStartEnabled: true,
        error: ""
      },
      agent: {
        ok: true,
        state: "idle",
        running: false,
        provider: "mock",
        goal: "",
        step: 0,
        maxSteps: 5,
        lastMessage: "Ready",
        error: "",
        config: {
          provider: "auto",
          selectedProvider: "mock",
          mimoKeySet: false,
          deepSeekKeySet: true,
          mimoModel: "mimo-v2.5",
          deepSeekModel: "deepseek-v4-flash"
        },
        systemState: {
          oneStep: {
            visible: true,
            side: "right"
          }
        },
        accessibility: {
          connected: true,
          enabledSetting: true,
          nodeCount: 128,
          rootCount: 1,
          windowCount: 3
        },
        accessibilityTargets: {
          oneStepAppNodeCount: 9,
          settingsNodeCount: 4
        },
        transcript: []
      },
      theme: {
        ok: true,
        mode: browserPreferredThemeMode(),
        backend: "browser"
      },
      heading: {
        ok: true,
        available: true,
        active: true,
        heading: LOCAL_DEV_MAP_HEADING,
        rawHeading: LOCAL_DEV_MAP_HEADING,
        accuracy: 3,
        samples: 1,
        source: "browser_mock",
        updatedAtMs: Date.now()
      },
      quick: {
        ok: true,
        backend: "mock",
        action: "",
        brightness: {
          level: 82,
          min: 1,
          max: 255,
          auto: true
        },
        toggles: QUICK_TOGGLE_DEFS.map((definition, index) => ({
          key: definition.key,
          enabled: index === 0 || index === 3 || index === 4,
          available: true,
          momentary: definition.key === "screenshot" || definition.key === "lockScreen",
          detail: definition.key === "wifi" ? "5R" : "",
          error: ""
        }))
      }
    };
    const stringify = (value) => JSON.stringify(value);
    const updateWirelessConnect = () => {
      state.wireless.connect = state.wireless.active && state.wireless.ip && state.wireless.port ? `${state.wireless.ip}:${state.wireless.port}` : "";
    };
    return {
      getWirelessAdbStatus: () => stringify(state.wireless),
      enableWirelessAdb: () => {
        state.wireless.enabled = true;
        state.wireless.active = true;
        state.wireless.port = 5555;
        state.wireless.action = "mock enabled";
        updateWirelessConnect();
        return stringify(state.wireless);
      },
      disableWirelessAdb: () => {
        state.wireless.enabled = false;
        state.wireless.active = false;
        state.wireless.port = 0;
        state.wireless.action = "mock disabled";
        updateWirelessConnect();
        return stringify(state.wireless);
      },
      getPortalStatus: () => stringify(state.portal),
      enablePortal: () => {
        state.portal.running = true;
        state.portal.action = "start_requested";
        state.portal.startedAtMs = Date.now();
        return stringify(state.portal);
      },
      disablePortal: () => {
        state.portal.running = false;
        state.portal.action = "stop_requested";
        return stringify(state.portal);
      },
      enablePortalAutoStart: () => {
        state.portal.autoStartEnabled = true;
        state.portal.running = true;
        state.portal.action = "autostart_enabled";
        return stringify(state.portal);
      },
      disablePortalAutoStart: () => {
        state.portal.autoStartEnabled = false;
        state.portal.action = "autostart_disabled";
        return stringify(state.portal);
      },
      getAgentStatus: () => stringify(state.agent),
      saveAgentConfig: (rawConfig) => {
        const config = parseJson(rawConfig, {});
        state.agent.config = {
          ...state.agent.config,
          provider: config.provider || "auto",
          selectedProvider: config.provider === "mock" ? "mock" : state.agent.config?.selectedProvider || "mock",
          mimoKeySet: Boolean(config.mimoApiKey) || Boolean(state.agent.config?.mimoKeySet),
          deepSeekKeySet: Boolean(config.deepSeekApiKey) || Boolean(state.agent.config?.deepSeekKeySet)
        };
        state.agent.lastMessage = "agent_config_saved";
        return stringify({ ok: true, action: "agent_config_saved", status: state.agent });
      },
      startAgent: (goal) => {
        const cleanGoal = goal.trim();
        if (!cleanGoal) {
          state.agent.state = "paused";
          state.agent.running = false;
          state.agent.error = "missing_goal";
        } else {
          state.agent.state = "running";
          state.agent.running = true;
          state.agent.goal = cleanGoal;
          state.agent.step = 1;
          state.agent.error = "";
          state.agent.lastMessage = "planning";
          state.agent.transcript = [{
            step: 1,
            provider: state.agent.config?.selectedProvider || "mock",
            status: "planning",
            planMs: 84,
            action: { type: "observe", summary: cleanGoal }
          }];
        }
        return stringify(state.agent);
      },
      stopAgent: () => {
        state.agent.running = false;
        state.agent.state = "stopped";
        state.agent.lastMessage = "stop_requested";
        return stringify(state.agent);
      },
      getSystemThemeStatus: () => stringify(state.theme),
      getHeadingStatus: () => {
        state.heading.updatedAtMs = Date.now();
        return stringify(state.heading);
      },
      setSystemThemeMode: (mode) => {
        state.theme.mode = mode === "dark" ? "dark" : "light";
        state.theme.ok = true;
        state.theme.backend = "browser";
        return stringify(state.theme);
      },
      getQuickToggleStatus: () => stringify(state.quick),
      toggleQuickControl: (key) => {
        const item = state.quick.toggles?.find((toggle) => toggle.key === key);
        if (!item) {
          state.quick.ok = false;
          state.quick.action = `unknown_quick_toggle=${key}`;
          return stringify(state.quick);
        }
        state.quick.ok = true;
        state.quick.actionKey = key;
        state.quick.action = `${key}=mock`;
        if (!item.momentary) {
          item.enabled = !item.enabled;
        }
        return stringify(state.quick);
      },
      setQuickBrightness: (value) => {
        const parsed = Number(value);
        state.quick.brightness = {
          ...state.quick.brightness,
          level: Number.isFinite(parsed) ? clamp(Math.round(parsed), 1, 255) : state.quick.brightness?.level ?? 82
        };
        state.quick.ok = true;
        state.quick.action = `brightness=${state.quick.brightness.level}`;
        return stringify(state.quick);
      }
    };
  }
  function init() {
    applyTheme();
    applyLocale();
    setPanel("settings");
    setDockSnap("half");
    installEvents();
    initMap();
    refreshAll();
  }
  init();
})();
