// Source-level regression contracts only; not Android task-stack or playback tests.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
const root = resolve(fileURLToPath(new URL('..', import.meta.url)));
const read = p => readFileSync(resolve(root, p), 'utf8');
const dir = 'app/native/app/src/main/java/com/studyontv/tv/';
const parent = read(dir + 'ParentModeActivity.kt');
const main = read(dir + 'MainActivity.kt');
const bridge = read(dir + 'DeviceBridge.kt');
const overlay = read(dir + 'GateOverlay.kt');
const manifest = read('app/native/app/src/main/AndroidManifest.xml');
const section = (text, start, end) => {
  assert.ok(text.includes(start), 'Missing entry: ' + start);
  const body = text.slice(text.indexOf(start), text.indexOf(end, text.indexOf(start)));
  assert.ok(body.length > start.length, 'Missing end: ' + end);
  return body;
};
let passed = 0;
function test(name, run) { run(); passed++; console.log('PASS ' + name); }
test('parent shortcut owns a separate non-recents task', () => {
  const declaration = manifest.match(/<activity\s+android:name="\.ParentModeActivity"[\s\S]*?\/>/)[0];
  for (const attr of ['android:launchMode="singleInstance"', 'android:excludeFromRecents="true"',
    'android:exported="false"', 'android:taskAffinity="com.studyontv.tv.parentmode"'])
    assert.ok(declaration.includes(attr), attr);
  assert.ok(!declaration.includes('android:noHistory="true"'), 'Password IME must not destroy the page');
});
test('enable 1/2/4 hours dismisses UI without launching Home/player or a play key', () => {
  const body = section(parent, 'listOf(60 to', 'action("返回答题")');
  assert.ok(body.includes('120 to') && body.includes('240 to'));
  assert.ok(body.includes('ParentMode.set(DeviceRuntime.store, minutes)'));
  assert.ok(body.includes('GateService.hideGates()'));
  assert.ok(body.includes('if (minutes == 0) startActivity(Intent(this, MainActivity::class.java))'));
  assert.ok(body.includes('finish()'));
  assert.ok(!/CATEGORY_HOME|ACTION_MAIN|MEDIA_PLAY|dispatchMedia|else startActivity/.test(body));
});
test('password check, action guard and stop invalidation remain', () => {
  assert.ok(parent.includes('AdminAuth.verify(this, candidate)'));
  assert.ok(parent.includes('setOnClickListener { if (verified) onClick() }'));
  assert.ok(parent.includes('if (verified && !isFinishing) showPassword()'));
});
test('native five-down shortcut finishes its study caller', () => {
  const body = section(main, 'if (downCount >= 5)', '} else downCount = 0');
  assert.ok(body.includes('startActivity(Intent(this, ParentModeActivity::class.java))'));
  assert.ok(body.includes('finish()'));
});
test('WebView shortcut also finishes its study caller', () => {
  const body = section(bridge, 'fun openParentMode()', '@JavascriptInterface\n    fun exitToLauncher');
  assert.ok(body.includes('ParentModeActivity::class.java'));
  assert.ok(body.includes('if (activity is MainActivity) activity.finish()'));
});
test('overlay shortcut hides the gate and opens parent UI as a task', () => {
  const body = section(overlay, 'fun openParentMode()', '@JavascriptInterface fun exitToLauncher');
  assert.ok(body.includes('GateService.hideGates()') && body.includes('hide()'));
  assert.ok(body.includes('Intent.FLAG_ACTIVITY_NEW_TASK'));
});
test('asynchronous parent-mode dismissal cannot force Home', () => {
  const body = section(main, 'private val parentCheck', 'override fun onCreate');
  assert.ok(body.includes('GateService.hideGates()'));
  assert.ok(body.includes('if (this@MainActivity is GateActivity) finish() else moveTaskToBack(true)'));
  assert.ok(!/CATEGORY_HOME|ACTION_MAIN/.test(body));
});
test('normal quiz exit is not rewritten by this targeted fix', () => {
  assert.ok(section(bridge, 'fun exitToLauncher()', 'fun backToQuiz()').includes('Intent.CATEGORY_HOME'));
  assert.ok(section(overlay, 'fun exitToLauncher()', 'companion object').includes('Intent.CATEGORY_HOME'));
});
console.log(passed + '/8 source-level regression contracts passed; Android/player acceptance still required.');
