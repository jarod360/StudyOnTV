// Source integration contracts supplement the executed native Java state tests.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
const root = resolve(fileURLToPath(new URL('..', import.meta.url)));
const read=p=>readFileSync(resolve(root,p),'utf8');
const d='app/native/app/src/main/java/com/studyontv/tv/';
const keys=read(d+'ParentGestureKeys.kt'), store=read(d+'ParentGesture.kt');
const main=read(d+'MainActivity.kt'), overlay=read(d+'GateOverlay.kt'), parent=read(d+'ParentModeActivity.kt');
let passed=0; function test(name,f){f();passed++;console.log('PASS '+name);}
test('default off and password-only enrollment',()=>{
 assert.match(store,/p.contains\("hash"\)/); assert.match(store,/Context.MODE_PRIVATE/);
 assert.match(parent,/private fun showGestureSettings\(error: String\? = null\) \{\s*if \(!verified\) return/);
 assert.match(parent,/private fun startGestureEntry\(\) \{\s*if \(!verified\) return/);
 assert.match(parent,/firstGesture != gestureInput.toString\(\)/);
 assert.match(read(d+'AdminAuth.kt'),/ParentGesture.clear\(context\)/);
});
test('only hashed/salted credential is persisted',()=>{
 assert.match(store,/PBKDF2WithHmacSHA1/); assert.match(store,/SecureRandom/);
 assert.match(store,/MessageDigest.isEqual/); assert.doesNotMatch(store,/putString\([^,]+,\s*sequence\s*\)/);
 assert.doesNotMatch(store+keys,/Log\.|@JavascriptInterface/);
});
test('eight hours is not an added public LAN duration',()=>{
 const mode=read(d+'ParentMode.kt');
 assert.match(mode,/require\(minutes in listOf\(0, 60, 120, 240\)\)/);
 assert.match(mode,/internal fun enableFromGesture/);
 assert.match(keys,/ParentMode.enableFromGesture/);
 assert.doesNotMatch(read(d+'DeviceBridge.kt'),/ParentGesture/);
});
test('activity intercepts before original quiz submit',()=>{
 assert.ok(main.indexOf('gesture.handle(event)')<main.indexOf('if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0)'));
 assert.match(main,/onShortOk = \{[\s\S]*TV.select\(\)/);
 assert.match(main,/override fun onWindowFocusChanged[\s\S]*if \(!hasFocus\) gesture.reset\(\)/);
 assert.match(main,/override fun onPause\(\) \{\s*gesture.reset\(\)/);
});
test('overlay intercepts before original WebView dispatch',()=>{
 assert.ok(overlay.indexOf('gesture.handle(event)')<overlay.indexOf('if (event.action != KeyEvent.ACTION_DOWN)'));
 assert.match(overlay,/addOnWindowFocusChangeListener[\s\S]*gesture.reset\(\)/);
 assert.match(overlay,/fun suspend\(\) \{\s*gesture.reset\(\)/);
});
test('wrapper cancels timers, ignores canceled events and releases click once',()=>{
 assert.match(keys,/event.isCanceled/); assert.match(keys,/removeCallbacks\(arm\)/);
 assert.match(keys,/removeCallbacks\(expire\)/); assert.match(keys,/SHORT_OK != 0\) onShortOk\(\)/);
 assert.match(keys,/if \(n == 0\) \{ reset\(\); return false \}/);
});
test('cue is normal sonification, never forces playback or unmutes',()=>{
 assert.match(keys,/playSoundEffect\(AudioManager.FX_KEY_CLICK\)/);
 assert.doesNotMatch(keys,/requestAudioFocus|adjustStreamVolume|setStreamVolume|dispatchMediaKeyEvent|startActivity/);
});
test('cooldown is checked before arm and credential comparison',()=>{
 assert.match(keys,/if \(!ParentGesture.canAttempt\(context\)\)/);
 assert.match(store,/if \(!canAttempt\(context\) \|\| n == 0/);
 assert.match(store,/putInt\("failures", next.failures\).putLong\("blocked_until", next.blockedUntil\).commit\(\)/);
});
test('grant only after live-generation check on main handler',()=>{
 const grant=keys.indexOf('ParentMode.enableFromGesture');
 assert.ok(keys.indexOf('if (ticket != generation) return@post')<grant);
 assert.ok(keys.indexOf('handler.post {')<grant);
 assert.doesNotMatch(store,/ParentMode.enableFromGesture/);
 assert.ok(keys.indexOf('if (n == 0)')<keys.indexOf('if (event.isCanceled)'));
 assert.match(main,/page == "quiz" \|\| page.startsWith\("lock\?"\)/);
});
console.log(passed+'/9 source integration checks passed; Android/player acceptance still required.');
