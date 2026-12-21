package com.studyontv.tv

internal enum class UpdateFeedback { NONE, DOWNLOAD_FAILED, SETTINGS_UNAVAILABLE, INSTALL_FAILED, INSTALL_REQUESTED }

internal enum class UpdateInstallState(val button: String, val description: String, val enabled: Boolean = true) {
    UNAVAILABLE("没有下载地址", "此版本没有可用的电视安装包。", false),
    DOWNLOADING("下载中 0%", "正在下载电视安装包。", false),
    DOWNLOAD("立即更新", "下载后覆盖安装即可，题库和设置不会丢。"),
    DOWNLOAD_FAILED("下载失败，重试", "请检查电视网络连接，再重试下载。"),
    PERMISSION_PARENT_REQUIRED("请家长允许安装", "安装包已下载。请家长从管理页的「检查更新」打开安装权限，不用重新下载。", false),
    PERMISSION("去允许安装应用", "安装包已下载。请在系统设置允许「题了个题」安装应用，返回后点「开始安装」。"),
    PERMISSION_SETTINGS_UNAVAILABLE("重新打开安装权限", "无法打开权限页。请到电视的设置 → 应用，允许「题了个题」安装未知应用。"),
    INSTALL("开始安装", "安装包已下载，可覆盖安装。"),
    INSTALL_FAILED("重试安装", "安装包已下载，但没能打开系统安装器；可重试或手动安装。"),
    INSTALL_REQUESTED("重试安装", "请在系统安装窗口确认。未弹出或已取消，可重试。")
}

internal fun updateInstallState(
    hasUrl: Boolean, downloading: Boolean, apkReady: Boolean, canInstall: Boolean,
    settingsAllowed: Boolean, feedback: UpdateFeedback
): UpdateInstallState = when {
    !hasUrl -> UpdateInstallState.UNAVAILABLE
    downloading -> UpdateInstallState.DOWNLOADING
    !apkReady -> if (feedback == UpdateFeedback.DOWNLOAD_FAILED) UpdateInstallState.DOWNLOAD_FAILED else UpdateInstallState.DOWNLOAD
    !canInstall && !settingsAllowed -> UpdateInstallState.PERMISSION_PARENT_REQUIRED
    !canInstall -> if (feedback == UpdateFeedback.SETTINGS_UNAVAILABLE) UpdateInstallState.PERMISSION_SETTINGS_UNAVAILABLE else UpdateInstallState.PERMISSION
    feedback == UpdateFeedback.INSTALL_FAILED -> UpdateInstallState.INSTALL_FAILED
    feedback == UpdateFeedback.INSTALL_REQUESTED -> UpdateInstallState.INSTALL_REQUESTED
    else -> UpdateInstallState.INSTALL
}
