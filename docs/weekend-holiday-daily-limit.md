# 周末和手动节假日每日上限

## 上游来源和选择
参考 chadyi/StudyOnTV v0.7.1 的 RuntimeLearningPolicy.resolveDailyLimitMinutes：weekendDailyEnabled 开启时，周六/周日及识别到的节假日共用 weekendDailyMinutes；工作日沿用 dailyMinutes。上游不是“周末、节假日各一个不同上限”。

家庭版 .22 没有上游的 HolidayService。此次不引入网络日历、地区推测、热更新运行组件或额外权限；假日由家长显式填写 holidayDates。本功能默认关闭，保存旧规则不自动启用。最大 366 个手动日期，格式 YYYY-MM-DD，2000–2100 年；日期严格按真实日历校验并去重。

## 使用
家长登录管理后台，在规则页底部“周末和手动节假日时长”开启和单独保存。
周六、周日和输入的假日共用 1–480 分钟上限；其他日期仍使用原来的每日上限。
留空日期表示只处理周末。不会自动推测中国或其他地区放假，不自动维护下一年度日期；周末调休上班日仍按周末计算。

## 一致性
- 状态判定、实际扣时、答题奖励预算三个入口共用 DailyLimitConfig.minutes。
- 使用电视当前系统时区的本地日期，不使用手机时区，不做固定 UTC+8 换算。
- 午夜仍沿用原有 LocalStore.startOfToday / LearningEngine.day 日切。新功能不新增重置、不给双份奖励，不改已有已用时长与余额。
- 当日修改上限只改变剩余可用预算；已经用掉的时间不清零。
- 不改每轮奖励、每日答题次数、可用时段、家长密码和 8 小时免答题行为。
- 管理页面独立可读脚本通过现有认证桥使用已存在的五秒状态刷新，不增加轮询，不接触或持久化口令、令牌。普通规则保存不覆盖这三个新增字段。

## 测试
- node scripts/test-day-limits.mjs：日期输入、窄化提交、原生额度三处接线和默认兼容源码检查。
- Gradle :app:testTvDebugUnitTest --tests com.studyontv.tv.DailyLimitPolicyTest：生产 Java 日历策略 12 项行为测试，含旧配置、周末/工作日/手动假日、日切、本地时区与夏令时。
- 由整合分支执行 TV 编译/签名和原有家长功能回归；这里不表示已在索尼电视验收。
