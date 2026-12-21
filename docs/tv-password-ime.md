# 电视原生密码输入

密码字段仍用 TYPE_CLASS_TEXT|TYPE_TEXT_VARIATION_PASSWORD，保持一分钟掩码和 IME_FLAG_NO_EXTRACT_UI。仅在 TV 密码输入框被点击或遥控器确定键松开时，请求 Android 当前默认输入法显示软键盘。输入框失焦、离开页面或键被取消时不请求，不切换全局 IME，不打开手机输入应用。

当前默认输入法仍可由电视/系统自行选择手机遥控输入界面；标准 showSoftInput 不能强制 OEM 本地键盘。未进行 Sony 真机/IME 验证，源码检查不等于解决系统侧选择。
