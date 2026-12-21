import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import fs from 'node:fs';
const require = createRequire(import.meta.url);
const { parseHolidayDates, makePatch } = require('../admin/assets/day-limits.js');
let count=0;
function test(name, run){run();console.log('ok '+(++count)+' - '+name);}
test('empty holiday list is valid',()=>assert.deepEqual(parseHolidayDates(''),[]));
test('supports whitespace and Chinese separators',()=>assert.deepEqual(parseHolidayDates('2026-10-01，2026-10-02\n2026-10-03'),['2026-10-01','2026-10-02','2026-10-03']));
test('duplicates canonicalized',()=>assert.deepEqual(parseHolidayDates('2026-10-01 2026-10-01'),['2026-10-01']));
test('real leap date accepted',()=>assert.deepEqual(parseHolidayDates('2028-02-29'),['2028-02-29']));
test('invalid date rejected',()=>['2026-02-29','2026-04-31','2026-13-01','2026-01-00','1999-01-01','2101-01-01','2026-1-01'].forEach(x=>assert.throws(()=>parseHolidayDates(x))));
test('array bound enforced',()=>assert.throws(()=>parseHolidayDates(Array(367).fill('2026-10-01').join(' '))));
test('override accepts integer boundaries',()=>[1,480].forEach(x=>assert.equal(makePatch(true,String(x),'').weekendDailyMinutes,x)));
test('bad limits rejected',()=>[0,481,1.5,'','bad',Infinity].forEach(x=>assert.throws(()=>makePatch(true,x,''))));
test('patch is narrow and dates explicit',()=>assert.deepEqual(makePatch(false,60,'2026-10-01'),{weekendDailyEnabled:false,weekendDailyMinutes:60,holidayDates:['2026-10-01']}));
const engine=fs.readFileSync('app/native/app/src/main/java/com/studyontv/tv/LearningEngine.kt','utf8');
const store=fs.readFileSync('app/native/app/src/main/java/com/studyontv/tv/LocalStore.kt','utf8');
const addon=fs.readFileSync('admin/assets/day-limits.js','utf8');
test('all three native cap consumers use shared policy',()=>{
 assert.equal((engine.match(/DailyLimitConfig.minutes\(/g)||[]).length,3);
 assert(!engine.includes('getLong("dailyMinutes")'));
 assert(engine.includes('.put("todayLimitMinutes", todayLimit)'));
});
test('config defaults opt out and save merges holiday validation',()=>{
 assert(store.includes('.put("weekendDailyEnabled", false)'));
 assert(store.includes('"weekendDailyMinutes" to 1..480'));
 assert(store.includes('DailyLimitConfig.merge(input, next)'));
});
test('addon no polling and no direct network or token access',()=>{
 assert(!/fetch\(|setInterval\(|localStorage|Authorization|Bearer/.test(addon));
 assert(addon.includes("global.addEventListener('sotv-state'"));
 assert(addon.includes("global.addEventListener('sotv-session-end', clear)"));
 assert(addon.includes('if (ticket !== epoch || owner !== card) return;'));
});
console.log(count+' checks passed');
