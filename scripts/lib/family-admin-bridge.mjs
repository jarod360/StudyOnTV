// Reproducible, fail-closed bridge for the shipped family.22 admin bundle.
// The readable feature UI stays outside generated assets.
export const BASE_BUNDLE = "admin/assets/index-CLC7TH3E.js";
export const BASE_REF = "858c8b42870b067aebcdddeab44d3c12eca5a0ca";
export const END_EVENT = "sotv-session-end";
const changes = [
  ['function ux(n){Zh=n}', 'var SOTV_ADMIN_EPOCH=0;function ux(n){if(Zh!==n){SOTV_ADMIN_EPOCH++;window.dispatchEvent(new Event("sotv-session-end"))}Zh=n}'],
  ['async function Yn(n,a="GET",r){const l=', 'async function Yn(n,a="GET",r){const _sotvEpoch=SOTV_ADMIN_EPOCH,_sotvToken=Zh;const l='],
  ['h}return f}catch(u){throw u.name==="AbortError"', 'h}if(n==="/api/state"&&_sotvToken&&_sotvToken===Zh&&_sotvEpoch===SOTV_ADMIN_EPOCH)window.dispatchEvent(new CustomEvent("sotv-state",{detail:{monitoring:f.monitoring,config:f.config,learning:f.learning?{todayLimitMinutes:f.learning.todayLimitMinutes,todayLimitDate:f.learning.todayLimitDate}:null}}));return f}catch(u){throw u.name==="AbortError"'],
  ['finally{clearTimeout(o)}}var Co=', 'finally{clearTimeout(o)}}window.SOTV_FAMILY_RULES_API=Object.freeze({save:function(p){if(!Zh)return Promise.reject(new Error("请先验证管理密码"));const keys=["weekendDailyEnabled","weekendDailyMinutes","holidayDates"];if(!p||Array.isArray(p)||Object.keys(p).some(k=>!keys.includes(k)))return Promise.reject(new Error("不支持的规则字段"));return Yn("/api/config","PUT",p)}});var Co=']
];
export function applyFamilyAdminBridge(input) {
  let out = input;
  for (const [from, to] of changes) {
    if (out.split(from).length !== 2) throw new Error("Admin bundle bridge anchor mismatch");
    out = out.replace(from, to);
  }
  return out;
}
export function removeFamilyAdminBridge(input) {
  let out = input;
  for (const [from, to] of [...changes].reverse()) {
    if (out.split(to).length !== 2) throw new Error("Admin bundle inverse anchor mismatch");
    out = out.replace(to, from);
  }
  return out;
}
