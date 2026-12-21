/* Adapted from upstream runtime-v1.4.7 TodayDeviceStatusRow.
 * Only observes the parent's existing authenticated /api/state stream.
 * No app history, media details, requests, storage or analytics are added.
 */
(function (root, factory) {
  "use strict";
  var api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  if (root && root.document) api.mount(root);
})(typeof window !== "undefined" ? window : null, function () {
  "use strict";
  var STALE_MS = 15000;
  function textFor(monitoring) {
    if (!monitoring || typeof monitoring !== "object") return "无法识别";
    switch (monitoring.foregroundState) {
      case "service_off": return "守护未运行";
      case "screen_off": return "已息屏";
      case "locked": return "屏幕已锁定";
      case "study": return "答题中";
      case "own": return "题了个题";
      case "home": return "系统桌面";
      case "app":
        if (monitoring.usageAccess !== true && monitoring.accessibilityConnected !== true) return "无法识别";
        var name = String(monitoring.foregroundAppName || "").replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, 80);
        return name ? "正在使用 · " + name : "无法识别";
      default: return "无法识别";
    }
  }
  function mount(w) {
    var doc = w.document, latest = null, stale = false, timer = null, card = null;
    function clear() {
      latest = null; stale = false;
      if (timer !== null) w.clearTimeout(timer);
      timer = null;
      if (card) card.remove();
      card = null;
    }
    function render() {
      var dashboard = doc.querySelector(".dashboard");
      var header = dashboard && dashboard.querySelector(".dashboard-header");
      if (!header || !latest) {
        if (card) card.remove();
        card = null;
        return;
      }
      if (!card || !card.isConnected) {
        card = doc.createElement("section");
        card.id = "sotv-foreground-status";
        card.className = "summary-card";
        card.setAttribute("aria-label", "电视当前状态");
        card.setAttribute("data-clarity-mask", "true");
        card.style.cssText = "margin:0 0 16px;padding:12px 16px;display:flex;align-items:center;gap:16px;justify-content:space-between";
        var title = doc.createElement("span");
        title.textContent = "当前应用";
        var value = doc.createElement("span");
        value.setAttribute("data-foreground-value", "");
        value.style.cssText = "min-width:0;overflow-wrap:anywhere;text-align:right;font-size:14px";
        card.appendChild(title); card.appendChild(value);
        header.insertAdjacentElement("afterend", card);
      }
      var next = stale ? "状态待刷新" : textFor(latest);
      var value = card.querySelector("[data-foreground-value]");
      if (value.textContent !== next) value.textContent = next;
    }
    w.addEventListener("sotv-state", function (event) {
      var data = event.detail;
      if (!data || !data.monitoring) return;
      latest = data.monitoring;
      stale = false;
      if (timer !== null) w.clearTimeout(timer);
      timer = w.setTimeout(function () { stale = true; render(); }, STALE_MS);
      render();
    });
    w.addEventListener("sotv-session-end", clear);
    w.addEventListener("session-expired", clear);
    // React may mount the dashboard after its first state response or replace its header.
    var observer = new w.MutationObserver(function () {
      if (!doc.querySelector(".dashboard")) { clear(); return; }
      render();
    });
    observer.observe(doc.getElementById("root") || doc.body, { childList: true, subtree: true });
    w.addEventListener("pagehide", function () { clear(); observer.disconnect(); });
    return { clear: clear };
  }
  return { textFor: textFor, mount: mount, STALE_MS: STALE_MS };
});
