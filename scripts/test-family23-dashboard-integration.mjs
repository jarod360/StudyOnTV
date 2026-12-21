// Executes both shipped add-ons with a parser-order and React-remount DOM fixture.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const html = fs.readFileSync('admin/index.html', 'utf8');
const rootPosition = html.indexOf('<div id="root"></div>');
const bodyEnd = html.indexOf('</body>');

class Element {
  constructor(tag) {
    this.tag = tag; this.attrs = {}; this.children = []; this.style = {};
    this.parentNode = null; this.handlers = {}; this.textContent = '';
    this.value = ''; this.checked = false; this.disabled = false;
  }
  setAttribute(key, value) { this.attrs[key] = value; }
  appendChild(child) { child.remove(); this.children.push(child); child.parentNode = this; }
  insertAdjacentElement(where, child) {
    assert.equal(where, 'afterend'); this.parentNode.appendChild(child);
  }
  remove() {
    if (!this.parentNode) return;
    this.parentNode.children = this.parentNode.children.filter(child => child !== this);
    this.parentNode = null;
  }
  get isConnected() { return this === documentRoot || !!this.parentNode?.isConnected; }
  addEventListener(name, callback) { this.handlers[name] = callback; }
  querySelector(selector) {
    const field = selector.match(/^\[data-day-field="(\w+)"\]$/);
    const child = this.children.find(e =>
      field ? e.attrs['data-day-field'] === field[1] :
      selector === '[data-day-today]' ? 'data-day-today' in e.attrs :
      selector === '[data-foreground-value]' ? 'data-foreground-value' in e.attrs :
      selector === '[role=status]' ? e.attrs.role === 'status' :
      selector === 'button' ? e.tag === 'button' :
      selector === '.dashboard-header' && e.attrs.class === 'dashboard-header');
    return child || null;
  }
  set innerHTML(value) {
    for (const m of value.matchAll(/<(input|textarea|button|p)\b([^>]*)>/g)) {
      const el = new Element(m[1]);
      const field = m[2].match(/data-day-field="(\w+)"/);
      if (field) el.attrs['data-day-field'] = field[1];
      if (/\bdata-day-today\b/.test(m[2])) el.attrs['data-day-today'] = '';
      if (m[2].includes('role="status"')) el.attrs.role = 'status';
      this.appendChild(el);
    }
  }
}

const documentRoot = new Element('html'), head = new Element('head'), body = new Element('body');
const root = new Element('div'), dashboard = new Element('div'), header = new Element('div');
const RULES = '.dashboard-content [role="tabpanel"][id$="-content-rules"]';
const events = new Map(), observers = [], writes = [];
documentRoot.appendChild(head);
header.setAttribute('class', 'dashboard-header');
dashboard.appendChild(header);
let parsedRoot = false, route = null, connected = false;
const document = {
  documentElement: documentRoot, head,
  get body() { return parsedRoot ? body : null; },
  getElementById(id) { return id === 'root' && parsedRoot ? root : null; },
  createElement: tag => new Element(tag),
  querySelector: s => s === RULES ? route : s === '.dashboard' && connected ? dashboard : null
};
const observe = class {
  constructor(cb) { observers.push(cb); }
  observe(target) { assert.ok(target, 'script mounted before its DOM target was parsed'); }
  disconnect() {}
};
const window = {
  document, MutationObserver: observe,
  addEventListener(type, callback) { if (!events.has(type)) events.set(type, []); events.get(type).push(callback); },
  setTimeout: () => 1, clearTimeout: () => {},
  SOTV_FAMILY_RULES_API: {
    save(patch) { return new Promise(resolve => writes.push({ patch, resolve })); }
  }
};
const sandbox = vm.createContext({ window, MutationObserver: observe });
const scripts = [...html.matchAll(/<script src="\.\/assets\/(foreground-status|day-limits)\.js"><\/script>/g)];
assert.deepEqual(scripts.map(s => s[1]), ['foreground-status', 'day-limits']);
for (const s of scripts) {
  assert.ok(rootPosition >= 0 && s.index > rootPosition && s.index < bodyEnd);
  if (!parsedRoot && s.index > rootPosition) {
    parsedRoot = true; documentRoot.appendChild(body); body.appendChild(root);
  }
  vm.runInContext(fs.readFileSync('admin/assets/' + s[1] + '.js', 'utf8'), sandbox);
}
assert.ok(observers.length >= 2, 'both add-ons subscribed to SPA mutations');

const emit = (type, detail) => { for (const listener of events.get(type) || []) listener({ detail }); };
const change = () => observers.forEach(observer => observer());
const switchToRules = () => {
  if (route) route.remove();
  route = new Element('tabpanel'); dashboard.appendChild(route); change(); return route;
};
const phase = (minutes, enabled = true) => ({
  config: { dailyMinutes: 40, weekendDailyEnabled: enabled, weekendDailyMinutes: minutes, holidayDates: ['2026-12-25'] },
  learning: { todayLimitMinutes: enabled ? minutes : 40, todayLimitDate: '2026-12-25' },
  monitoring: { foregroundState: 'app', foregroundAppName: 'YouTube', usageAccess: true }
});
const field = (card, name) => card.querySelector('[data-day-field="' + name + '"]');
const mounted = switchToRules();
assert.equal(mounted.children.length, 0, 'nothing before authenticated state');
connected = true; root.appendChild(dashboard);
emit('sotv-state', phase(50, false));
const initial = mounted.children[0];
assert.equal(field(initial, 'enabled').checked, false, 'opt-out stays off');
assert.match(initial.querySelector('[data-day-today]').textContent, /2026-12-25.*40 分钟/);
assert.match(dashboard.children.find(x => x.id === 'sotv-foreground-status').querySelector('[data-foreground-value]').textContent, /YouTube/);

field(initial, 'minutes').value = '90';
emit('sotv-state', phase(55)); // An unedited mount follows native state.
assert.equal(field(initial, 'minutes').value, 55);
field(initial, 'minutes').value = '90'; initial.handlers.input();
emit('sotv-state', phase(58));
assert.equal(field(initial, 'minutes').value, '90', 'routine sample does not wipe in-progress edits');
const first = initial.querySelector('button').handlers.click();
assert.equal(writes.length, 1);
assert.equal(writes[0].patch.weekendDailyMinutes, 90);
assert.equal(initial.querySelector('button').disabled, true);

const remounted = switchToRules().children[0];
assert.notEqual(remounted, initial);
assert.equal(field(remounted, 'minutes').value, '90', 'pending draft survives route remount');
field(remounted, 'minutes').value = '70';
const second = remounted.querySelector('button').handlers.click();
assert.equal(writes.length, 2, 'previous route save must not block the new Rules pane');
writes[1].resolve(phase(70));
await second;
writes[0].resolve(phase(90));
await first;
assert.equal(field(remounted, 'minutes').value, 70, 'old route result must not overwrite the current form');
assert.equal(remounted.querySelector('button').disabled, false);

emit('sotv-session-end');
assert.equal(route.children.length, 0);
assert.equal(dashboard.children.some(x => x.id === 'sotv-foreground-status'), false);
console.log('Dashboard fixtures passed: parser order, default off, TV-native date/cap, no dirty reset, route remount, stale completion and logout.');
