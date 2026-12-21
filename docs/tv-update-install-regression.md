# 电视端在线安装权限与重试

借鉴上游 [6cfb875](https://github.com/chadyi/StudyOnTV/commit/6cfb875582a64c0df8a8f673e12fa3274bd91c07) 的安装授权提示和系统设置入口。此家庭版已有 `ACTION_VIEW` 系统安装器，不复制上游会话安装、结果广播或 `CONFIRM_INSTALL` 探测；上游 [#203](https://github.com/chadyi/StudyOnTV/commit/d0bf2941389e900314c594c97e30af8c7e202e57) 解决的是会话确认 Activity 缺失。

- 安装包先通过现有校验；若系统未授权，保留安装包，提示打开本应用的系统安装权限页。
- 支持系统权限页缺失时退回本应用的系统详情；两页都找不到时给出手动路径。不会自动打开设置，也不会自动授权。
- 返回后点「开始安装」即可，不重复下载。下载失败和安装器启动失败分开提示；取消安装可重试。
- 继续使用家庭版原有更新来源、签名及系统安装方式。不改变答题、家长密码或免答题时限。

运行 `gradle -p app/native :app:testTvDebugUnitTest --tests com.studyontv.tv.UpdateInstallPolicyTest` 可检查按钮和错误状态。权限跳转/实际覆盖安装仍需在电视上验证：先关闭本应用的安装权限，下载、打开权限、返回、安装；另测取消、网络中断和 OEM 缺权限页。关闭安装权限不会影响本地答题，也不需要卸载现有版。
