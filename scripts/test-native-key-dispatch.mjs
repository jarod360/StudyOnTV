import assert from 'node:assert/strict';
import fs from 'node:fs';
import {execFileSync} from 'node:child_process';
const d='app/native/app/src/main/java/com/studyontv/tv/',read=p=>fs.readFileSync(p,'utf8');
const base=p=>execFileSync('git',['show','27ddf499ec210869622c1519492afda33e553cc8:'+p],{encoding:'utf8'});
const overlay=read(d+'GateOverlay.kt'),main=read(d+'MainActivity.kt'),frame=read(d+'GateInputFrame.kt');
let n=0;function test(name,f){f();n++;console.log('PASS '+name);}
test('outer Android frame intercepts before provider; TV no longer depends on OnKeyListener',()=>{
 assert.ok(frame.indexOf('dispatchNative(event)')<frame.indexOf('super.dispatchKeyEvent(event)'));
 assert.match(overlay,/GateInputFrame\(context\) \{ event ->\s*DeviceBridge.isTv\(context\) && dispatchGateKey\(event\)/);
 assert.match(overlay,/if \(!DeviceBridge.isTv\(context\)\) created.setOnKeyListener/);
 assert.match(overlay,/manager.addView\(root, params\)/);assert.match(overlay,/manager.removeViewImmediate\(root\)/);
 assert.match(overlay,/frame\?\.removeAllViews\(\)[\s\S]*frame = null[\s\S]*view.destroy\(\)/);
});
test('existing native handler, matching and password sources unchanged',()=>{
 for(const f of ['ParentGestureKeys.kt','ParentGestureState.java','ParentGestureThrottle.java','ParentGesture.kt','AdminAuth.kt','ParentModeActivity.kt','GateService.kt','WatchAccessibilityService.kt','Foreground.kt'])assert.equal(read(d+f),base(d+f),f);
});
test('Main and TV overlay share ordinary confirm rule after existing native handling',()=>{
 for(const text of [main,overlay])assert.ok(text.indexOf('gesture.handle(event)')<text.indexOf('confirmPress.consume(event)'));
 assert.match(main,/DeviceBridge.isTv\(this\) && confirmPress.consume\(event\)/);
 assert.match(overlay,/DeviceBridge.isTv\(context\) && confirmPress.consume\(event\)/);
 const wrapper=read(d+'TvConfirmPress.kt');assert.deepEqual([...wrapper.matchAll(/KeyEvent\.(KEYCODE_\w+)/g)].map(m=>m[1]),['KEYCODE_DPAD_CENTER','KEYCODE_ENTER','KEYCODE_NUMPAD_ENTER']);
 assert.match(main,/if \(!DeviceBridge.isTv\(this\) && event.keyCode == KeyEvent.KEYCODE_ENTER\) return super.dispatchKeyEvent\(event\)/);
});
test('focus/suspend clear ordinary press latch, layout and actual permission paths unchanged',()=>{
 assert.match(main,/if \(!hasFocus\) confirmPress.reset\(\)/);assert.match(overlay,/if \(!hasFocus\) confirmPress.reset\(\)/);
 assert.match(overlay,/fun suspend\(\)[\s\S]*confirmPress.reset\(\)/);
 assert.match(overlay,/WindowManager.LayoutParams\(-1, -1, windowType,/);
 assert.match(overlay,/it.addView\(view, android.widget.FrameLayout.LayoutParams\(-1, -1\)\)/);
 assert.equal(read('app/native/app/src/main/AndroidManifest.xml'),base('app/native/app/src/main/AndroidManifest.xml'));
});
console.log(n+'/4 native dispatch source contracts passed; Android emulator instrumented tests are separate.');
