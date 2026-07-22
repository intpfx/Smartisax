package com.smartisax.browser.controls

object ShellJsonAdapter {
    @JvmStatic
    fun wirelessAdb(state: WirelessAdbState): String = org.json.JSONObject()
        .put("ok", state.ok)
        .put("backend", state.backend)
        .put("enabled", state.enabled)
        .put("active", state.active)
        .put("ip", state.ip)
        .put("bssid", state.bssid)
        .put("port", state.port)
        .put("connect", if (state.active) "${state.ip}:${state.port}" else "")
        .put("rawPort", state.rawPort)
        .put("statusExit", state.statusExit)
        .put("actionExit", state.action?.exitCode ?: org.json.JSONObject.NULL)
        .put("actionBackend", state.action?.backend ?: "")
        .put("action", trimForUi(state.action?.output))
        .put("log", trimForUi(state.log))
        .toString()

    @JvmStatic
    fun quickControls(state: QuickControlsState): String {
        val toggles = org.json.JSONArray()
        state.toggles.forEach { toggle ->
            toggles.put(
                org.json.JSONObject()
                    .put("key", toggle.key)
                    .put("enabled", toggle.enabled)
                    .put("available", toggle.available)
                    .put("momentary", toggle.momentary)
                    .put("detail", toggle.detail)
                    .put("error", toggle.error),
            )
        }
        val brightness = org.json.JSONObject()
            .put("level", state.brightness.level)
            .put("min", state.brightness.min)
            .put("max", state.brightness.max)
            .put("auto", state.brightness.automatic)
        return org.json.JSONObject()
            .put("ok", state.action == null || state.action.exitCode == 0)
            .put("actionKey", state.actionKey)
            .put("backend", state.action?.backend ?: "native-settings")
            .put("actionExit", state.action?.exitCode ?: org.json.JSONObject.NULL)
            .put("action", trimForUi(state.action?.output))
            .put("brightness", brightness)
            .put("toggles", toggles)
            .toString()
    }

    @JvmStatic
    fun theme(state: ThemeState): String {
        val json = org.json.JSONObject()
            .put("ok", state.ok)
            .put("backend", "ui_mode_manager")
            .put("mode", state.mode)
            .put("nightMode", state.nightMode)
        if (state.ok) json.put("action", state.action) else json.put("error", state.error)
        return json.toString()
    }

    @JvmStatic
    fun heading(state: HeadingState): String {
        val json = org.json.JSONObject()
            .put("ok", state.ok)
            .put("available", state.available)
            .put("active", state.active)
            .put("source", state.source)
            .put("accuracy", state.accuracy)
            .put("samples", state.samples)
            .put("updatedAtMs", state.updatedAtMs)
            .put("heading", state.heading?.takeIf { it.isFinite() }?.toDouble() ?: org.json.JSONObject.NULL)
            .put("rawHeading", state.rawHeading?.takeIf { it.isFinite() }?.toDouble() ?: org.json.JSONObject.NULL)
        if (state.error.isNotEmpty()) json.put("error", state.error)
        return json.toString()
    }

    @JvmStatic
    fun trimForUi(value: String?): String {
        val source = value.orEmpty()
        var start = 0
        while (start < source.length && source[start].code <= 0x20) start += 1
        var end = source.length
        while (end > start && source[end - 1].code <= 0x20) end -= 1
        val trimmed = source.substring(start, end)
        return if (trimmed.length <= 1_200) trimmed else trimmed.substring(0, 1_200)
    }
}
