package com.studyontv.tv

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fresh emulator only. Uses the real password form; never inputs or logs a direction sequence. */
@RunWith(AndroidJUnit4::class)
class ParentModeBackInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    @Before fun setupPasswordOnFreshEmulator() {
        AdminAuth.setPassword(instrumentation.targetContext, "navigation-fixture-only")
    }
    private fun descendants(view: View): List<View> = listOf(view) + if (view is ViewGroup)
        (0 until view.childCount).flatMap { descendants(view.getChildAt(it)) } else emptyList()
    private fun views(activity: ParentModeActivity) = descendants(activity.findViewById(android.R.id.content))
    private fun await(scenario: ActivityScenario<ParentModeActivity>, predicate: (List<View>) -> Boolean) {
        repeat(60) {
            var ready = false; scenario.onActivity { activity -> ready = predicate(views(activity)) }
            if (ready) return
            Thread.sleep(100)
        }
        fail("Expected native page did not appear")
    }
    private fun hasText(list: List<View>, value: String) = list.filterIsInstance<TextView>().any { it.text.toString() == value }
    private fun click(scenario: ActivityScenario<ParentModeActivity>, startsWith: String) {
        scenario.onActivity { activity ->
            val button = views(activity).filterIsInstance<Button>().first { it.text.toString().startsWith(startsWith) }
            button.performClick()
        }
        instrumentation.waitForIdleSync()
    }
    private fun login(scenario: ActivityScenario<ParentModeActivity>) {
        await(scenario) { hasText(it, "请输入管理密码") }
        scenario.onActivity { activity -> views(activity).filterIsInstance<EditText>().first().setText("navigation-fixture-only") }
        click(scenario, "验证并进入免答题设置")
        await(scenario) { hasText(it, "家长免答题") }
    }
    private fun openSettings(scenario: ActivityScenario<ParentModeActivity>) {
        click(scenario, "设置家长快捷验证")
        await(scenario) { hasText(it, "隐藏家长按键") }
    }
    private fun back() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
    }
    @Test fun verifiedSettingsBackReturnsMenuThenMenuBackExits() {
        ActivityScenario.launch(ParentModeActivity::class.java).use { scenario ->
            login(scenario); openSettings(scenario); back()
            await(scenario) { hasText(it, "家长免答题") }
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            back(); assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }
    @Test fun entryBackReturnsSettingsThenMenuWithoutAnyInput() {
        ActivityScenario.launch(ParentModeActivity::class.java).use { scenario ->
            login(scenario); openSettings(scenario); click(scenario, "设置并开启")
            await(scenario) { hasText(it, "设置隐藏方向序列") }
            back(); await(scenario) { hasText(it, "隐藏家长按键") }
            back(); await(scenario) { hasText(it, "家长免答题") }
        }
    }
    @Test fun leavingRecreatingAndReopeningRequirePasswordAgain() {
        ActivityScenario.launch(ParentModeActivity::class.java).use { scenario ->
            login(scenario); openSettings(scenario)
            scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
            await(scenario) { hasText(it, "请输入管理密码") }
            login(scenario); openSettings(scenario); scenario.recreate()
            await(scenario) { hasText(it, "请输入管理密码") }
            back(); assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
        ActivityScenario.launch(ParentModeActivity::class.java).use { scenario ->
            await(scenario) { hasText(it, "请输入管理密码") }
            back(); assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }
}
