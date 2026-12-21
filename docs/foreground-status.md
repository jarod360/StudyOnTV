# 家长首页当前应用显示

选择性适配上游 [runtime-v1.4.7 / 00665f0](https://github.com/chadyi/StudyOnTV/commit/00665f0) 的设备状态展示，不复制运行组件或应用枚举接口。

- 只显示当前前台应用名称或状态，不记录打开历史，不读取播放内容。
- 使用既有 `/api/state` 5 秒刷新；没有额外网络请求或高频轮询。15 秒没有新成功状态则显示“状态待刷新”。
- 新名称/显示字段只给经管理密码会话/管理密钥认证的调用；单独的 lesson WebView device token 只保留 .22 已有 monitoring 字段。`/api/hello` 不变。
- 显示桌面、答题、息屏、锁定、守护停止与无法识别。未授权或无法解析名称时不会将旧包名当成当前应用；不新增任何权限或 package query。
- Android 11+ 限制可见应用标签时可能显示“无法识别”，不扩大包查询范围；已知 YouTube/Netflix 包名有固定友好名称兜底。
- 登录状态改变/失效立即清掉旧设备状态，异步旧请求不能将名称带入新会话。名称使用 textContent，状态区域对既有 Clarity 录屏屏蔽。
- 无 UI 源工程的 .22 bundle 仅插入可逆 API 事件桥和受限保存桥；`scripts/lib/family-admin-bridge.mjs` 定义精确锚点，测试比对 .22 原文件确保没有其余变化。

测试：
```sh
git fetch origin 858c8b42870b067aebcdddeab44d3c12eca5a0ca
node scripts/test-foreground-status.mjs
# Gradle :app:testTvDebugUnitTest --tests com.studyontv.tv.ForegroundDisplayPolicyTest
```

浏览器 DOM/fetch 行为通过 mock 执行，不等于索尼电视上真实应用切换验收。Kotlin 设备字段需和整合分支一起编译、签名并测试。
