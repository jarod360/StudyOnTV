package com.studyontv.tv

/** Presentation only: never changes gate ownership or foreground detection. */
internal data class ForegroundDisplay(val state: String, val name: String = "")

internal fun foregroundDisplay(
    serviceRunning: Boolean,
    screenOn: Boolean?,
    locked: Boolean,
    gateVisible: Boolean,
    allowed: Boolean,
    packageName: String?,
    ownPackage: String,
    isHome: Boolean,
    appLabel: String?
): ForegroundDisplay = when {
    !serviceRunning -> ForegroundDisplay("service_off")
    screenOn == false -> ForegroundDisplay("screen_off")
    screenOn == null -> ForegroundDisplay("unavailable")
    locked -> ForegroundDisplay("locked")
    gateVisible -> ForegroundDisplay("study")
    packageName == ownPackage -> ForegroundDisplay("own", "题了个题")
    !allowed || packageName.isNullOrBlank() -> ForegroundDisplay("unavailable")
    isHome -> ForegroundDisplay("home", "系统桌面")
    else -> appLabel?.trim()?.filterNot { it.isISOControl() }?.take(80)
        ?.takeIf { it.isNotEmpty() }?.let { ForegroundDisplay("app", it) }
        ?: ForegroundDisplay("unavailable")
}
