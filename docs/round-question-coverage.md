# 家庭版轮内抽题覆盖

针对上游 [v0.7.0 RuntimeLearningPolicy.pickNextQuestion](https://github.com/chadyi/StudyOnTV/blob/v0.7.0/app/native/runtime/src/main/java/com/studyontv/runtime/RuntimeLearningPolicy.kt) 的轮内去重策略做窄移植，不引入热更新运行组件。

## 行为
- 每个进行中的 round 在本地持久化 presentedIds；已出题全部排除后，仍按现有随机或间隔复习优先顺序选下一题。
- 可用题全部出过才重开覆盖周期；有两题以上时不紧接着重复上一题。题库只有一题时允许继续出同题，不把解锁目标改小，也不锁死流程。
- 覆盖历史只保留当前启用题库内的 ID，不随无限练习或删换题库积累。选题扫描轻量 ID，不受列表 API 的 5000 上限或 SQLite 参数数量限制。选中题目 ID 用绑定参数读取，不拼接外部 ID 到 SQL。
- 原目标题数、连续答对、通过率、错题加练、奖励时长与重试 nonce/idempotency 逻辑未改；练习/加练也遵循覆盖周期。
- 轮次数据重载保留已出题覆盖；新一轮独立开始。旧版本已进行一半的 round 没记录历史，升级不能还原之前答过哪些题，只能从当前题继续记录，不重置用户进度。
- presentedIds 不返回给答题浏览器。题库 API 和题目内容共用原有 Cursor 解析。

## 测试
`bash scripts/test-round-question-picker.sh` 执行生产 Java 选题器 18 项行为测试及 6 项源码接线约束（需要 JDK 9+、Node）。
行为覆盖正常轮次、题少循环、单题、旧 round、持久化重载、新 round、已删/停用题、增加题库、6000 题、特殊字符 ID、历史清理、输入不可变和重复请求。

这些测试不是电视 WebView、Android SQLite 或全链路实机验收。合并版仍需 Android 编译与既有家长模式/更新器回归；现有判分结算未在这一组 Java 测试中执行。
