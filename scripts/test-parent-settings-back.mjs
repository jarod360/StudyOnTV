import assert from 'node:assert/strict';
import fs from 'node:fs';
import {execFileSync} from 'node:child_process';
const d='app/native/app/src/main/java/com/studyontv/tv/';
const read=p=>fs.readFileSync(p,'utf8');
const base=p=>execFileSync('git',['show','5120a0a6e8fc6868c025a3c41df81208c8c720c9:'+p],{encoding:'utf8'});
let expected=base(d+'ParentModeActivity.kt')
 .replace('    private var verified = false','    private var verified = false\n    private var screen = ParentScreen.PASSWORD')
 .replace('    private fun showPassword() {\n        verified = false','    private fun showPassword() {\n        verified = false\n        screen = ParentScreen.PASSWORD')
 .replace('    private fun showOptions() {\n        resetGestureEntry()','    private fun showOptions() {\n        screen = ParentScreen.OPTIONS\n        resetGestureEntry()')
 .replace('    private fun showGestureSettings(error: String? = null) {\n        if (!verified) return\n        resetGestureEntry()','    private fun showGestureSettings(error: String? = null) {\n        if (!verified) return\n        screen = ParentScreen.GESTURE_SETTINGS\n        resetGestureEntry()')
 .replace('    private fun startGestureEntry() {\n        if (!verified) return\n        resetGestureEntry()','    private fun startGestureEntry() {\n        if (!verified) return\n        screen = ParentScreen.GESTURE_ENTRY\n        resetGestureEntry()')
 .replace('    override fun onStop() {',`    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when (parentBackTarget(screen, verified)) {
            ParentScreen.OPTIONS -> showOptions()
            ParentScreen.GESTURE_SETTINGS -> showGestureSettings()
            else -> super.onBackPressed()
        }
    }

    override fun onStop() {`);
expected=expected.replace('action(if (ParentGesture.configured(this)) "隐藏按键 · 8小时（已开启）" else "设置隐藏按键 · 8小时")',
 'action(if (ParentGesture.configured(this)) "快捷验证 · 8小时" else "设置快捷验证")');
const start=expected.indexOf('        action(if (ParentGesture.configured(this))');
const end=expected.indexOf('        action("返回答题")',start);
const shortcut=expected.slice(start,end);
expected=expected.slice(0,start)+expected.slice(end);
const anchor='            0 to "立即恢复管控").forEach { (minutes, title) ->\n';
expected=expected.replace(anchor,anchor+'            if (minutes == 0) {\n'+shortcut.split('\n').filter(Boolean).map(line=>'        '+line+'\n').join('')+'            }\n');
assert.equal(read(d+'ParentModeActivity.kt'),expected,'only Back navigation, two approved labels and shortcut placement may change');
for(const f of ['AdminAuth.kt','ParentGesture.kt','ParentGestureKeys.kt','ParentGestureState.java','ParentGestureThrottle.java','ParentMode.kt','GateService.kt','MainActivity.kt','GateOverlay.kt'])assert.equal(read(d+f),base(d+f),f+' must remain unchanged');
assert.match(read(d+'ParentBackNavigation.kt'),/if \(!verified\) return null/);
assert.doesNotMatch(read(d+'ParentBackNavigation.kt'),/SharedPreferences|LocalStore|Intent|Log\.|setPassword|verify\(|putString/);
console.log('Parent Back contracts passed: navigation-only diff; auth, duration, input, release and reentry behavior unchanged.');
