import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
import {execFileSync} from 'node:child_process';
const base='27ddf499ec210869622c1519492afda33e553cc8';
const d='app/native/app/src/main/java/com/studyontv/tv/';
const read=p=>fs.readFileSync(p,'utf8');
const before=p=>execFileSync('git',['show',base+':'+p],{encoding:'utf8'});
let count=0;function test(name,f){f();count++;console.log('PASS '+name);}
test('credentials, matching, throttle, key state, parent menu and ordinary time choices byte-identical',()=>{
 for(const file of ['AdminAuth.kt','ParentGesture.kt','ParentGestureKeys.kt','ParentGestureState.java','ParentGestureThrottle.java','ParentModeActivity.kt','GateService.kt','Foreground.kt','WatchAccessibilityService.kt','LocalStore.kt','LearningEngine.kt']) assert.equal(read(d+file),before(d+file),file);
 assert.equal(read('app/native/app/src/main/AndroidManifest.xml'),before('app/native/app/src/main/AndroidManifest.xml'));
});
test('only already-verified expiry duration differs and defaults to eight hours',()=>{
 const expected=before(d+'ParentMode.kt').replace('System.currentTimeMillis() + 8 * 60 * 60 * 1000L','System.currentTimeMillis() + verifiedGestureDurationMs()').replace('    fun status(store: LocalStore): JSONObject {',`    // QA shortens only the already-verified grant; verification and expiry checks are unchanged.
    internal fun verifiedGestureDurationMs(): Long =
        if (BuildConfig.QA_PARENT_MODE_TEST) 2 * 60 * 1000L else 8 * 60 * 60 * 1000L

    fun status(store: LocalStore): JSONObject {`);
 assert.equal(read(d+'ParentMode.kt'),expected);
 const gradle=read('app/native/app/build.gradle.kts');
 assert.match(gradle,/versionCode = 27/);assert.match(gradle,/versionName = "0.3.0-family.23"/);
 assert.match(gradle,/providers.gradleProperty\("qaParentModeTest"\).orNull == "true"/);
});
test('diagnostic native output is build-gated and only confirmation events, not directions or text',()=>{
 const source=read(d+'QaInputProbe.kt');
 assert.equal((source.match(/if \(!BuildConfig.QA_PARENT_MODE_TEST/g)||[]).length,3);
 const keys=[...source.matchAll(/KeyEvent\.(KEYCODE_\w+)/g)].map(m=>m[1]);
 assert.deepEqual(keys,['KEYCODE_DPAD_CENTER','KEYCODE_ENTER','KEYCODE_NUMPAD_ENTER']);
 assert.doesNotMatch(source,/\.text|password|hash\(|Base64|SharedPreferences|attempt|candidate/);
 assert.match(source,/kind !in listOf\("down", "up", "selection"\)/);
});
test('shipped DOM confirms are observed without changing ordinary event behavior or logging input fields',()=>{
 const src=read('app/web/assets/js/app.js');
 const make=(type)=>{
  const token=`document.addEventListener('${type}', function (event) {`,start=src.indexOf(token),end=src.indexOf('\n    });',start);
  assert.ok(start>=0&&end>start);
  const records=[],actions=[];
  const sandbox={nativeCall:(name,args)=>records.push({name,args}),activate:()=>actions.push('select'),move:dir=>actions.push(dir),Date};
  vm.createContext(sandbox);
  const h=vm.runInContext(`(function(){var upTaps=0,lastUpTap=0,downTaps=0,lastDownTap=0;return function(event){${src.slice(start+token.length,end)}\n};})()`,sandbox);
  return {h,records,actions};
 };
 const ev=(key,tag='BODY',repeat=false)=>({keyCode:key,target:{tagName:tag},repeat,preventDefault(){}});
 const down=make('keydown'); down.h(ev(13));down.h(ev(13,'BODY',true));
 assert.deepEqual(down.actions,['select','select']); // observe only: deliberately no repeat/gesture fix in QA.
 assert.equal(down.records.length,2);assert.ok(down.records.every(r=>r.name==='qaConfirmEvent'&&r.args[0]==='down'));
 const direction=make('keydown');direction.h(ev(37));assert.equal(direction.records.length,0);assert.deepEqual(direction.actions,['left']);
 for(const tag of ['INPUT','TEXTAREA'])for(const type of ['keydown','keyup']){const x=make(type);x.h(ev(13,tag));assert.equal(x.records.length,0);assert.equal(x.actions.length,0);}
 const up=make('keyup');up.h(ev(13));assert.equal(up.records[0].args[0],'up');assert.equal(up.actions.length,0);
});
test('QA CI is isolated to explicit QA branch, read-only, no publishing or main trigger',()=>{
 const workflow=read('.github/workflows/build-personal-tv.yml');
 assert.match(workflow,/workflow_dispatch:/);assert.match(workflow,/contents: read/);
 assert.doesNotMatch(workflow,/gh release|contents: write|branches:.*main/m);
 assert.match(workflow,/branches: \[qa\/family23-overlay-native-dispatch\]/);
 assert.match(workflow,/-PqaParentModeTest=true/);
 assert.match(workflow,/StudyOnTV-TV-family23-QA-native-dispatch/);
});
console.log(count+'/5 QA scope/privacy checks passed. No TV or authentication acceptance claimed.');
