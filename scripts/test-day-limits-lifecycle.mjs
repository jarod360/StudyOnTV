import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

class Element {
  constructor(tag) { this.tag=tag; this.parentNode=null;this.listeners={};this.children=[];this.value='';this.checked=false;this.disabled=false;this.textContent=''; }
  setAttribute() {}
  appendChild(node){this.children.push(node);node.parentNode=this;return node;}
  remove(){if(this.parentNode){this.parentNode.children=this.parentNode.children.filter(x=>x!==this);this.parentNode=null;}}
  addEventListener(name, fn){this.listeners[name]=fn;}
  set innerHTML(value){this.html=value;this.fields={enabled:new Element('input'),minutes:new Element('input'),dates:new Element('textarea')};this.button=new Element('button');this.note=new Element('p');this.today=new Element('p');}
  querySelector(q) {
    const field=/data-day-field="([^"]+)"/.exec(q);
    if(field)return this.fields[field[1]];
    if(q==='button')return this.button;
    if(q==='[role=status]')return this.note;
    if(q==='[data-day-today]')return this.today;
    return null;
  }
}
const events={},head=new Element('head');let host=new Element('tabpanel'),observer;
const document={head,documentElement:new Element('html'),createElement:tag=>new Element(tag),
  querySelector:q=>q.includes('content-rules')?host:null};
const window={document,addEventListener:(name,fn)=>{events[name]=fn;}};
const pending=[];
window.SOTV_FAMILY_RULES_API={save:patch=>new Promise(resolve=>pending.push({patch,resolve}))};
vm.runInNewContext(fs.readFileSync('admin/assets/day-limits.js','utf8'),{
  window,MutationObserver:class {constructor(fn){observer=fn;}observe(){}},console
});
const state=(minutes=60)=>events['sotv-state']({detail:{config:{weekendDailyEnabled:false,weekendDailyMinutes:minutes,holidayDates:[]},learning:{todayLimitMinutes:40,todayLimitDate:'2026-12-22'}}});
state();
let card=host.children[0];assert(card,'authenticated state mounts panel');
assert(card.today.textContent.includes('2026-12-22'));
card.fields.minutes.value='90';card.listeners.input();state(70);
assert.equal(card.fields.minutes.value,'90','refresh must not overwrite unsaved input');
const firstSave=card.button.listeners.click();assert.equal(pending.length,1);assert(card.button.disabled);
host=new Element('tabpanel');observer();
let replacement=host.children[0];assert.notEqual(replacement,card);
assert.equal(replacement.fields.minutes.value,'90','remount preserves draft');
const secondSave=replacement.button.listeners.click();assert.equal(pending.length,2,'remount must not remain busy');
pending[0].resolve({config:{weekendDailyEnabled:true,weekendDailyMinutes:120,holidayDates:[]}});
await firstSave;assert.equal(replacement.fields.minutes.value,'90','stale response cannot replace new draft');
pending[1].resolve({config:{weekendDailyEnabled:false,weekendDailyMinutes:90,holidayDates:[]}});
await secondSave;assert.equal(replacement.button.disabled,false);
assert(replacement.note.textContent.includes('已保存'));
replacement.fields.minutes.value='80';replacement.listeners.input();
const logoutSave=replacement.button.listeners.click();assert.equal(pending.length,3);
events['sotv-session-end']();assert.equal(host.children.length,0,'logout removes authenticated panel');
pending[2].resolve({config:{weekendDailyEnabled:true,weekendDailyMinutes:80,holidayDates:[]}});
await logoutSave;assert.equal(host.children.length,0,'late response must not recreate panel');
console.log('8 production-addon lifecycle assertions passed');
