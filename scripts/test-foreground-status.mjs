import assert from "node:assert/strict";
import fs from "node:fs";
import vm from "node:vm";
import { execFileSync } from "node:child_process";
import { applyFamilyAdminBridge, removeFamilyAdminBridge, BASE_BUNDLE, BASE_REF } from "./lib/family-admin-bridge.mjs";

const base = execFileSync("git", ["show", BASE_REF + ":" + BASE_BUNDLE], { encoding: "utf8", maxBuffer: 2000000 });
const patched = fs.readFileSync(BASE_BUNDLE, "utf8").replace(/\r\n/g, "\n");
assert.equal(patched, applyFamilyAdminBridge(base), "generated bundle changed outside the exact bridge");
assert.equal(removeFamilyAdminBridge(patched), base);
const source = fs.readFileSync("admin/assets/foreground-status.js", "utf8");
const ctx = { module: { exports: {} } };
vm.runInNewContext(source, ctx);
const ui = ctx.module.exports;
let tests = 0;
function check(name, fn) { fn(); tests++; console.log("ok", tests, name); }
const app = { foregroundState: "app", foregroundAppName: "AfuseKTV", usageAccess: true };
check("current label", () => assert.equal(ui.textFor(app), "正在使用 · AfuseKTV"));
check("home label", () => assert.equal(ui.textFor({ foregroundState: "home" }), "系统桌面"));
check("screen-off not last app", () => assert.equal(ui.textFor({ ...app, foregroundState: "screen_off" }), "已息屏"));
check("permission denied hides old name", () => assert.equal(ui.textFor({ ...app, usageAccess: false }), "无法识别"));
check("missing or unknown state not package fallback", () => {
  assert.equal(ui.textFor(null), "无法识别");
  assert.equal(ui.textFor({ foregroundPackage: "private.package" }), "无法识别");
  assert.equal(ui.textFor({ ...app, foregroundAppName: "" }), "无法识别");
});
check("control characters bounded", () => {
  assert.equal(ui.textFor({ ...app, foregroundAppName: "Vi\nde\u0000o" }), "正在使用 · Video");
  assert.equal(ui.textFor({ ...app, foregroundAppName: "x".repeat(200) }).length, 87);
});
check("priority status texts", () => {
  assert.equal(ui.textFor({ ...app, foregroundState: "locked" }), "屏幕已锁定");
  assert.equal(ui.textFor({ ...app, foregroundState: "service_off" }), "守护未运行");
  assert.equal(ui.textFor({ ...app, foregroundState: "study" }), "答题中");
});

class Element {
  constructor(tag) { this.tag = tag; this.children = []; this.attrs = {}; this.style = {}; this.isConnected = false; this.textContent = ""; }
  setAttribute(k, v) { this.attrs[k] = v; }
  appendChild(c) { this.children.push(c); c.isConnected = this.isConnected; }
  insertAdjacentElement(_, c) { c.isConnected = true; documentMock.card = c; }
  querySelector(selector) { return selector === "[data-foreground-value]" ? this.children[1] : null; }
  remove() { this.isConnected = false; if (documentMock.card === this) documentMock.card = null; }
}
let dashboard = true, mutation, timeout, clearCount = 0, eventMap = {};
const header = new Element("header");
const dashboardEl = { querySelector: () => header };
const documentMock = {
  card: null, body: {},
  querySelector: s => s === ".dashboard" && dashboard ? dashboardEl : null,
  createElement: t => new Element(t),
  getElementById: () => ({})
};
const browser = {
  document: documentMock,
  addEventListener: (name, cb) => { eventMap[name] = cb; },
  clearTimeout: () => { clearCount++; },
  setTimeout: (cb, ms) => { assert.equal(ms, 15000); timeout = cb; return 1; },
  MutationObserver: class { constructor(cb) { mutation = cb; } observe() {} disconnect() {} }
};
ui.mount(browser);
const emit = monitoring => eventMap["sotv-state"]({ detail: { monitoring } });
const value = () => documentMock.card?.querySelector("[data-foreground-value]").textContent;
check("mount uses existing state and safe text node", () => {
  emit({ ...app, foregroundAppName: "<img onerror=x>" });
  assert.equal(value(), "正在使用 · <img onerror=x>");
  assert.equal(documentMock.card.attrs["data-clarity-mask"], "true");
});
check("stale stream clears app after 15sec without polling", () => { timeout(); assert.equal(value(), "状态待刷新"); });
check("fresh stream restores name", () => { emit(app); assert.equal(value(), "正在使用 · AfuseKTV"); });
check("session end clears cached status", () => {
  eventMap["sotv-session-end"](); assert.equal(documentMock.card, null);
  mutation(); assert.equal(documentMock.card, null);
});
check("session-expired clears", () => { emit(app); eventMap["session-expired"](); assert.equal(documentMock.card, null); });
check("logout DOM removal drops old device", () => { emit(app); dashboard = false; mutation(); dashboard = true; mutation(); assert.equal(documentMock.card, null); });
check("no new requests/timers/storage or html parsing in status renderer", () => {
  assert.doesNotMatch(source, /\bfetch\s*\(|setInterval|localStorage|sessionStorage|innerHTML|insertAdjacentHTML/);
});

const events = [], requests = [];
let pending;
const bridgeContext = {
  Zh: "token-a", mm: "device",
  AbortController, setTimeout, clearTimeout,
  Event: class { constructor(type) { this.type = type; } },
  CustomEvent: class { constructor(type, opts) { this.type = type; this.detail = opts.detail; } },
  window: { dispatchEvent: e => { events.push(e); } },
  fetch: async (url, opts) => {
    requests.push([url, opts]);
    if (pending) return pending;
    return { ok: true, status: 200, json: async () => ({ monitoring: app, config: { weekendDailyEnabled: false },
      learning: { todayLimitMinutes: 40, todayLimitDate: "2026-12-25", reason: "private" } }) };
  }
};
const bridgeStart = patched.indexOf("var SOTV_ADMIN_EPOCH");
const bridgeEnd = patched.indexOf("var Co=", bridgeStart);
assert(bridgeStart >= 0 && bridgeEnd > bridgeStart);
vm.createContext(bridgeContext);
vm.runInContext(patched.slice(bridgeStart, bridgeEnd), bridgeContext);
await bridgeContext.Yn("/api/state");
check("successful authenticated state emitted only with selected fields", () => {
  assert.equal(events.at(-1).type, "sotv-state");
  assert.deepEqual(Object.keys(events.at(-1).detail), ["monitoring", "config", "learning"]);
  assert.deepEqual(Object.keys(events.at(-1).detail.learning), ["todayLimitMinutes", "todayLimitDate"]);
  assert.equal(events.at(-1).detail.learning.todayLimitMinutes, 40);
  assert.equal(events.at(-1).detail.learning.todayLimitDate, "2026-12-25");
});
let release;
pending = new Promise(resolve => { release = resolve; });
const old = bridgeContext.Yn("/api/state");
bridgeContext.ux("");
bridgeContext.ux("token-b");
const lastClear = events.length;
release({ ok: true, status: 200, json: async () => ({ monitoring: app }) });
await old;
check("pre-logout response cannot populate new session", () => assert.equal(events.length, lastClear));
pending = null;
const oldCount = events.length;
await bridgeContext.Yn("/api/history");
check("history endpoint does not emit", () => assert.equal(events.length, oldCount));
bridgeContext.ux("");
const noAuthCount = events.length;
await bridgeContext.Yn("/api/state");
check("no token cannot emit status", () => assert.equal(events.length, noAuthCount));
bridgeContext.ux("token-c");
await assert.rejects(bridgeContext.window.SOTV_FAMILY_RULES_API.save({ adminPassword: "no" }));
await bridgeContext.window.SOTV_FAMILY_RULES_API.save({ weekendDailyEnabled: false, weekendDailyMinutes: 60, holidayDates: [] });
check("save bridge restricts fields and uses existing authenticated API", () => {
  const request = requests.at(-1);
  assert.equal(request[0], "http://device/api/config");
  assert.equal(request[1].headers.Authorization, "Bearer token-c");
  assert.equal(request[1].method, "PUT");
});
const native = fs.readFileSync("app/native/app/src/main/java/com/studyontv/tv/LanServer.kt", "utf8");
const info = fs.readFileSync("app/native/app/src/main/java/com/studyontv/tv/ForegroundInfo.kt", "utf8");
check("friendly fields remain admin-only after existing API gate", () => {
  assert(native.indexOf("val authorized = deviceAccess || adminAccess") < native.indexOf('path == "/api/state"'));
  assert(native.includes("ForegroundInfo.monitoring(context, adminAccess)"));
  assert(!native.slice(native.indexOf('path == "/api/hello"'), native.indexOf('path == "/api/state"')).includes("foreground"));
  assert(info.indexOf("if (!adminAuthorized) return baseline") < info.indexOf('.put("foregroundState"'));
});
console.log(tests + " foreground/bridge checks passed; native display policy additionally covered by JUnit.");
