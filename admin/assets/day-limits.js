/* Readable family addon: uses the existing authenticated state/API bridge; no polling. */
(function (global) {
  'use strict';
  function parseHolidayDates(text) {
    var values = String(text || '').trim().split(/[\s,，;；]+/).filter(Boolean);
    if (values.length > 366) throw new Error('手动节假日最多 366 个日期');
    var unique = [];
    values.forEach(function (value) {
      if (!/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value)) throw new Error('节假日格式为 YYYY-MM-DD');
      var year = Number(value.slice(0, 4)), month = Number(value.slice(5, 7)), day = Number(value.slice(8, 10));
      var check = new Date(Date.UTC(year, month - 1, day));
      if (year < 2000 || year > 2100 || check.getUTCFullYear() !== year ||
          check.getUTCMonth() !== month - 1 || check.getUTCDate() !== day)
        throw new Error('请填写有效日期（2000–2100 年）');
      if (unique.indexOf(value) < 0) unique.push(value);
    });
    return unique;
  }
  function makePatch(enabled, minutes, text) {
    var value = Number(minutes);
    if (!Number.isInteger(value) || value < 1 || value > 480) throw new Error('时长需要为 1–480 整数分钟');
    return { weekendDailyEnabled: !!enabled, weekendDailyMinutes: value, holidayDates: parseHolidayDates(text) };
  }
  if (typeof module === 'object' && module.exports) {
    module.exports = { parseHolidayDates: parseHolidayDates, makePatch: makePatch };
    return;
  }
  if (!global.document) return;
  var doc = global.document, config = null, card = null, dirty = false, busy = false, epoch = 0, today = null;
  var style = doc.createElement('style');
  style.textContent = '#sotv-day-limits{margin-top:24px;padding:24px;border:1px solid var(--border,#d9ded4);border-radius:20px;background:var(--card,#fff);color:var(--foreground,#192d24)}#sotv-day-limits h2{font-size:19px;font-weight:700;margin:0 0 12px}#sotv-day-limits p{font-size:13px;line-height:1.7;margin:8px 0;color:var(--muted-foreground,#5d6d63)}#sotv-day-limits label{display:block;font-size:14px;margin:14px 0}#sotv-day-limits input[type=number],#sotv-day-limits textarea{display:block;width:100%;max-width:480px;padding:10px;margin-top:8px;border:1px solid var(--border,#cbd5ca);border-radius:10px;color:inherit;background:transparent}#sotv-day-limits button{padding:10px 18px;border-radius:12px;background:#d9edbb;color:#20311e;font-weight:600}#sotv-day-limits button:disabled{opacity:.5}#sotv-day-limits input[type=checkbox]{margin-right:8px}';
  doc.head.appendChild(style);
  function clear() {
    epoch++;
    config = null; dirty = false; busy = false; today = null;
    if (card) card.remove();
    card = null;
  }
  function field(name) { return card && card.querySelector('[data-day-field="' + name + '"]'); }
  function fill() {
    if (!card || !config || dirty) return;
    field('enabled').checked = config.weekendDailyEnabled === true;
    field('minutes').value = config.weekendDailyMinutes == null ? 60 : config.weekendDailyMinutes;
    field('dates').value = Array.isArray(config.holidayDates) ? config.holidayDates.join('\n') : '';
  }
  function showToday() {
    if (!card) return;
    var line = card.querySelector('[data-day-today]');
    line.textContent = today ? '电视本地日期 ' + today.date + '，今天生效的每日上限：' + today.minutes + ' 分钟。' : '今天生效的上限以电视本地日期为准。';
  }
  function mount() {
    if (!config) return;
    var host = doc.querySelector('.dashboard-content [role="tabpanel"][id$="-content-rules"]');
    if (!host) return;
    if (card && card.parentNode === host) return;
    var draft = card && dirty ? {enabled: field('enabled').checked, minutes: field('minutes').value, dates: field('dates').value} : null;
    // A React remount invalidates callbacks tied to the old card, but does not trap the new save button.
    if (card) { epoch++; busy = false; }
    card = doc.createElement('section');
    card.id = 'sotv-day-limits';
    card.setAttribute('aria-label', '周末和手动节假日时长');
    card.innerHTML = '<h2>周末和手动节假日时长</h2><p>开启后，周六、周日和下方手动填写的节假日共用这个每日上限；其他日期仍按原来的每日上限。不改变每轮奖励、答题次数和可用时段。</p><label><input type="checkbox" data-day-field="enabled">启用周末／手动节假日上限</label><label>每日上限（分钟，1–480）<input type="number" min="1" max="480" step="1" inputmode="numeric" data-day-field="minutes"></label><label>手动节假日日期（可留空）<textarea rows="4" maxlength="5000" placeholder="2026-10-01&#10;2026-10-02" data-day-field="dates"></textarea></label><p>每行一个 YYYY-MM-DD 日期，也可用逗号分隔，最多 366 个。按电视本地日期生效，不联网查询、不自动推测地区；周末调休上班日仍按周末计算。此处单独保存，不会改动原来的普通规则。</p><p data-day-today></p><button type="button">保存周末／节假日设置</button><p role="status" aria-live="polite"></p>';
    host.appendChild(card);
    card.addEventListener('input', function () { dirty = true; });
    card.addEventListener('change', function () { dirty = true; });
    card.querySelector('button').addEventListener('click', save);
    if (draft) {
      field('enabled').checked = draft.enabled; field('minutes').value = draft.minutes;
      field('dates').value = draft.dates;
    } else { dirty = false; fill(); }
    showToday();
  }
  async function save() {
    if (!card || busy) return;
    var owner = card, ticket = epoch, button = card.querySelector('button'), note = card.querySelector('[role=status]');
    try {
      var patch = makePatch(field('enabled').checked, field('minutes').value, field('dates').value);
      if (!global.SOTV_FAMILY_RULES_API) throw new Error('尚未连接设备，请稍后再试');
      busy = true; button.disabled = true; note.textContent = '正在保存…';
      var response = await global.SOTV_FAMILY_RULES_API.save(patch);
      if (ticket !== epoch || owner !== card) return;
      config = response.config; dirty = false; fill();
      note.textContent = '已保存。按电视本地日期生效，今天已用时长不会清零。';
    } catch (error) {
      if (ticket === epoch && owner === card) note.textContent = error.message || '保存失败，请重试';
    } finally {
      if (ticket === epoch && owner === card) { busy = false; button.disabled = false; }
    }
  }
  global.addEventListener('sotv-state', function (event) {
    if (!event.detail || !event.detail.config) return;
    var effective = event.detail.learning;
    today = effective && Number.isInteger(effective.todayLimitMinutes) &&
      effective.todayLimitMinutes >= 1 && effective.todayLimitMinutes <= 480 &&
      /^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(effective.todayLimitDate) ?
      {minutes: effective.todayLimitMinutes, date: effective.todayLimitDate} : null;
    config = event.detail.config; mount(); fill(); showToday();
  });
  global.addEventListener('sotv-session-end', clear);
  global.addEventListener('session-expired', clear);
  new MutationObserver(mount).observe(doc.documentElement, { childList: true, subtree: true });
})(typeof window !== 'undefined' ? window : globalThis);
