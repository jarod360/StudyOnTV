package com.studyontv.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Native TV parent shortcut, using the same form and controls as ParentActivity. */
class ParentModeActivity : Activity() {
    private lateinit var content: LinearLayout
    private var verified = false
    private var screen = ParentScreen.PASSWORD
    private var gestureSetup = false
    private var firstGesture: String? = null
    private val gestureInput = StringBuilder()
    private var gesturePrompt: TextView? = null
    private var gesturePreview: TextView? = null
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun label(value: String, size: Float, padded: Boolean = true) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(0xFF303B31.toInt())
        if (padded) setPadding(0, dp(10), 0, dp(10))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!DeviceBridge.isTv(this)) { finish(); return }
        DeviceRuntime.ensure(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
            setBackgroundColor(0xFFF8F9F6.toInt())
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(content) })
        showPassword()
    }

    private fun showPassword() {
        verified = false
        screen = ParentScreen.PASSWORD
        resetGestureEntry()
        content.removeAllViews()
        content.addView(label("家长验证", 28f))
        content.addView(label("请输入管理密码", 16f))
        val password = EditText(this).apply {
            id = View.generateViewId()
            hint = "管理密码"
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            learningField()
            tvPasswordMask()
        }
        content.addView(password, LinearLayout.LayoutParams(-1, dp(51)))
        val error = label("", 14f).apply { setTextColor(0xFFFFB020.toInt()) }
        content.addView(error)
        val verify = Button(this).apply {
            id = View.generateViewId()
            text = "验证并进入免答题设置"
            parentActionStyle(primary = true)
        }
        verify.setOnClickListener {
            val candidate = password.text.toString()
            if (candidate.isEmpty()) {
                error.text = "请输入管理密码"
                return@setOnClickListener
            }
            verify.isEnabled = false
            password.isEnabled = false
            Thread {
                val valid = AdminAuth.verify(this, candidate)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (valid) { verified = true; showOptions() }
                    else {
                        verify.isEnabled = true
                        password.isEnabled = true
                        error.text = "密码错误，连续错误 5 次后需等待一分钟"
                        password.requestFocus()
                    }
                }
            }.start()
        }
        password.nextFocusUpId = password.id
        password.nextFocusDownId = verify.id
        verify.nextFocusUpId = password.id
        verify.nextFocusDownId = verify.id
        content.addView(verify, LinearLayout.LayoutParams(-1, dp(54)))
        password.requestFocus()
    }

    private fun showOptions() {
        screen = ParentScreen.OPTIONS
        resetGestureEntry()
        content.removeAllViews()
        content.addView(label("家长免答题", 28f))
        content.addView(label("开启后暂停答题、不扣孩子观看余额，到期自动恢复。", 16f))
        val state = ParentMode.status(DeviceRuntime.store)
        val status = if (state.optBoolean("active"))
            "当前：已开启，剩余约 ${(state.optLong("remainingSeconds") + 59) / 60} 分钟"
            else "当前：正常答题管控"
        content.addView(label(status, 15f, false).apply { setTextColor(0xFF65735D.toInt()) })
        val actions = mutableListOf<Button>()
        fun action(title: String, onClick: () -> Unit) {
            val button = Button(this).apply {
                id = View.generateViewId()
                text = title
                parentActionStyle(primary = false)
                setOnClickListener { if (verified) onClick() }
            }
            content.addView(button, LinearLayout.LayoutParams(-1, dp(54)).apply {
                topMargin = dp(if (actions.isEmpty()) 16 else 10)
            })
            actions.add(button)
        }
        listOf(60 to "免答题 1 小时", 120 to "免答题 2 小时", 240 to "免答题 4 小时",
            0 to "立即恢复管控").forEach { (minutes, title) ->
            if (minutes == 0) {
                action(if (ParentGesture.configured(this)) "快捷验证 · 8小时" else "设置快捷验证") {
                    if (verified) showGestureSettings()
                }
            }
            action(title) {
                ParentMode.set(DeviceRuntime.store, minutes)
                GateService.hideGates()
                if (minutes == 0) startActivity(Intent(this, MainActivity::class.java))
                // The shortcut owns a transient task. Finishing it reveals the
                // previous player/task without relaunching it or forcing playback.
                finish()
            }
        }
        action("返回答题") {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
        actions.forEachIndexed { index, button ->
            button.nextFocusUpId = actions[(index - 1).coerceAtLeast(0)].id
            button.nextFocusDownId = actions[(index + 1).coerceAtMost(actions.lastIndex)].id
        }
        actions.first().requestFocus()
    }


    private fun resetGestureEntry() {
        gestureSetup = false
        firstGesture = null
        gestureInput.setLength(0)
        gesturePrompt = null
        gesturePreview = null
    }

    private fun showGestureSettings(error: String? = null) {
        if (!verified) return
        screen = ParentScreen.GESTURE_SETTINGS
        resetGestureEntry()
        content.removeAllViews()
        content.addView(label("隐藏家长按键", 28f))
        if (error != null) content.addView(label(error, 16f))
        content.addView(label("默认关闭。答题界面长按确定约2秒，听到一声按键音后松开，再输入你设置的方向序列。验证成功免答题8小时，不弹页面。静音或系统关闭按键音时可能听不到。", 16f))
        content.addView(label("短按确定在松开时仍选择答案；长按进入验证不会提交答案。序列错误5次暂停验证5分钟。不要让孩子看到设置过程。", 15f))
        fun button(title: String, action: () -> Unit): Button = Button(this).apply {
            text = title
            parentActionStyle(primary = false)
            setOnClickListener { if (verified) action() }
            content.addView(this, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(10) })
        }
        val configure = button(if (ParentGesture.configured(this)) "重新设置方向序列" else "设置并开启") { startGestureEntry() }
        button("关闭并清除隐藏按键") { ParentGesture.clear(this); showGestureSettings() }
        button("返回免答题设置") { showOptions() }
        configure.requestFocus()
    }

    private fun startGestureEntry() {
        if (!verified) return
        screen = ParentScreen.GESTURE_ENTRY
        resetGestureEntry()
        gestureSetup = true
        content.removeAllViews()
        content.addView(label("设置隐藏方向序列", 28f))
        gesturePrompt = label("输入8–16个方向键，再按确定；随后需要重复一次。返回键取消。", 16f)
        gesturePreview = label("", 22f)
        content.addView(gesturePrompt)
        content.addView(gesturePreview)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!gestureSetup || !verified) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) return true
        val symbol = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> '1'
            KeyEvent.KEYCODE_DPAD_DOWN -> '2'
            KeyEvent.KEYCODE_DPAD_LEFT -> '3'
            KeyEvent.KEYCODE_DPAD_RIGHT -> '4'
            else -> null
        }
        if (symbol != null) {
            if (gestureInput.length < 16) gestureInput.append(symbol)
            gesturePreview?.text = gestureInput.map { when (it) { '1' -> "↑"; '2' -> "↓"; '3' -> "←"; else -> "→" } }.joinToString(" ")
            return true
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_BACK -> showGestureSettings()
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (gestureInput.length < 8) {
                    gesturePrompt?.text = "至少输入8个方向键，再按确定。"
                } else if (firstGesture == null) {
                    firstGesture = gestureInput.toString()
                    gestureInput.setLength(0)
                    gesturePreview?.text = ""
                    gesturePrompt?.text = "请再输入相同序列，按确定保存。返回键取消。"
                } else if (firstGesture != gestureInput.toString()) {
                    firstGesture = null
                    gestureInput.setLength(0)
                    gesturePreview?.text = ""
                    gesturePrompt?.text = "两次不同，请重新输入8–16个方向键。"
                } else {
                    try {
                        ParentGesture.enroll(this, gestureInput.toString())
                        showGestureSettings()
                    } catch (_: Exception) {
                        resetGestureEntry()
                        showGestureSettings("保存失败，请重试。")
                    }
                }
            }
        }
        return true
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when (parentBackTarget(screen, verified)) {
            ParentScreen.OPTIONS -> showOptions()
            ParentScreen.GESTURE_SETTINGS -> showGestureSettings()
            else -> super.onBackPressed()
        }
    }

    override fun onStop() {
        super.onStop()
        if (verified && !isFinishing) showPassword()
    }
}
