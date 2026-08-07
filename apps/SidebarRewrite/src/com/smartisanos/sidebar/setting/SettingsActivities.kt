package com.smartisanos.sidebar.setting

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.atomic.AtomicBoolean

open class SidebarSettingsActivity : Activity() {
    protected lateinit var contentRoot: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        contentRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
            setBackgroundColor(Color.rgb(245, 245, 245))
            addView(TextView(this@SidebarSettingsActivity).apply {
                text = titleForActivity()
                textSize = 24f
                setTextColor(Color.BLACK)
                setPadding(0, 0, 0, dp(18))
            })
        }
        setContentView(ScrollView(this).apply { addView(contentRoot) })
    }

    protected fun addNavigation(label: String, target: Class<out Activity>) {
        contentRoot.addView(Button(this).apply {
            text = label
            setOnClickListener { startActivity(Intent(this@SidebarSettingsActivity, target)) }
        }, fullWidth())
    }

    protected fun addSwitch(
        label: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit,
    ): Switch = Switch(this).apply {
        text = label
        isChecked = checked
        setOnCheckedChangeListener { _, value -> onChanged(value) }
        contentRoot.addView(this, fullWidth())
    }

    protected fun fullWidth(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    )

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun titleForActivity(): String = javaClass.simpleName
        .replace("Activity", "")
        .replace(Regex("([a-z])([A-Z])"), "$1 $2")
}

class SettingActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addSwitch(
            label = "启用一步",
            checked = Settings.Global.getInt(contentResolver, "side_bar_mode", 1) == 1,
        ) { enabled ->
            Settings.Global.putInt(contentResolver, "side_bar_mode", if (enabled) 1 else 0)
        }
        addSwitch(
            label = "拇指下滑触发",
            checked = Settings.Global.getString(contentResolver, "thumb_push_down").toBoolean(),
        ) { enabled ->
            Settings.Global.putString(contentResolver, "thumb_push_down", enabled.toString())
        }
        addSwitch(
            label = "侧键快捷启动",
            checked = Settings.Global.getInt(contentResolver, "squeeze_side_buttons_enabled", 1) == 1 &&
                Settings.Global.getString(contentResolver, "squeeze_side_buttons") == "side_bar",
        ) { enabled ->
            Settings.Global.putInt(contentResolver, "squeeze_side_buttons_enabled", if (enabled) 1 else 0)
            Settings.Global.putString(
                contentResolver,
                "squeeze_side_buttons",
                if (enabled) "side_bar" else "none",
            )
        }
        addNavigation("管理应用", AddApplicationActivity::class.java)
        addNavigation("工具开关", ToolsSwitchActivity::class.java)
        addNavigation("触发区域", ThumbTriggerAreaOptionsActivity::class.java)
        addNavigation("一步分享", RevOneSettingActivity::class.java)
    }
}

class RevOneSettingActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addNavigation("管理分享目标", AddResolveInfoGroupActivtiy::class.java)
    }
}

class AddContactActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        contentRoot.addView(TextView(this).apply {
            text = "联系人由系统联系人与原一步同步数据提供。"
            setTextColor(Color.DKGRAY)
        })
    }
}

class AddApplicationActivity : SidebarSettingsActivity() {
    private val loading = AtomicBoolean()
    private lateinit var repository: ApplicationPickerRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = ApplicationPickerRepository(this)
        reload()
    }

    private fun reload() {
        if (!loading.compareAndSet(false, true)) return
        Thread(
            {
                val apps = runCatching(repository::load).getOrDefault(emptyList())
                runOnUiThread {
                    loading.set(false)
                    render(apps)
                }
            },
            "SidebarApplicationPicker",
        ).start()
    }

    private fun render(apps: List<PickerApp>) {
        while (contentRoot.childCount > 1) contentRoot.removeViewAt(1)
        apps.forEach { app ->
            contentRoot.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                addView(ImageView(this@AddApplicationActivity).apply {
                    setImageDrawable(
                        runCatching {
                            packageManager.getActivityIcon(
                                ComponentName(app.identity.packageName, app.identity.componentName),
                            )
                        }.getOrNull(),
                    )
                }, LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(TextView(this@AddApplicationActivity).apply {
                    text = app.label
                    textSize = 16f
                    setTextColor(Color.BLACK)
                    setPadding(dp(12), 0, dp(8), 0)
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(CheckBox(this@AddApplicationActivity).apply {
                    isChecked = app.selected
                    setOnClickListener {
                        isEnabled = false
                        Thread(
                            {
                                val decision = runCatching { repository.toggle(app) }.getOrNull()
                                runOnUiThread {
                                    if (decision == PickerToggleDecision.REJECT_LIMIT) {
                                        Toast.makeText(
                                            this@AddApplicationActivity,
                                            "最多添加 20 个应用",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    reload()
                                }
                            },
                            "SidebarApplicationToggle",
                        ).start()
                    }
                })
            }, fullWidth())
        }
    }
}

class AddResolveInfoGroupActivtiy : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        contentRoot.addView(TextView(this).apply {
            text = "分享目标沿用 resolveinfo v4 同步表；系统分享面板仍可直接向一步投递。"
            setTextColor(Color.DKGRAY)
        })
    }
}

class ToolsSwitchActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addSystemSwitch("查词", "word_lookup_switch", defaultValue = 1)
        addSystemSwitch("字体识别", "font_lookup_switch", defaultValue = 1)
        addSystemSwitch("图钉", "bind_app_switch", defaultValue = 1)
    }

    private fun addSystemSwitch(label: String, key: String, defaultValue: Int) {
        addSwitch(
            label = label,
            checked = Settings.System.getInt(contentResolver, key, defaultValue) == 1,
        ) { enabled ->
            Settings.System.putInt(contentResolver, key, if (enabled) 1 else 0)
        }
    }
}

class SectorItemSettingActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addSwitch(
            "文字分享扇区",
            Settings.Global.getInt(contentResolver, "text_sector_view_enable", 1) == 1,
        ) { Settings.Global.putInt(contentResolver, "text_sector_view_enable", if (it) 1 else 0) }
        addSwitch(
            "图片分享扇区",
            Settings.Global.getInt(contentResolver, "image_sector_view_enable", 1) == 1,
        ) { Settings.Global.putInt(contentResolver, "image_sector_view_enable", if (it) 1 else 0) }
    }
}

class ThumbTriggerAreaOptionsActivity : SidebarSettingsActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val current = Settings.Global.getInt(contentResolver, "thumb_trigger_area", 2)
        TRIGGER_AREAS.forEachIndexed { value, label ->
            contentRoot.addView(Button(this).apply {
                text = if (value == current) "✓ $label" else label
                setOnClickListener {
                    Settings.Global.putInt(contentResolver, "thumb_trigger_area", value)
                    finish()
                }
            }, fullWidth())
        }
    }

    private companion object {
        val TRIGGER_AREAS = listOf("关闭", "左侧", "右侧", "双侧", "自动")
    }
}
