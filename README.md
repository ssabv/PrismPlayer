# 棱镜 · PrismPlayer

原生 Android 视频播放器，使用 Kotlin 和 Jetpack Compose 构建。支持 Emby、Jellyfin、双内核播放、弹幕、字幕、剧集日历、离线下载及本地视频。不附带媒体、账号或在线服务密钥。

## 构建与验证

使用 JDK 17、Android SDK 36 和仓库内的 Gradle Wrapper。最低 Android 8.0（API 26），当前仅支持 arm64-v8a。设置 ANDROID_HOME 或通过 Android Studio 配置本机 SDK。

Windows 使用以下命令。

    .\gradlew.bat testDebugUnitTest lintDebug assembleDebug --no-daemon

Linux 和 macOS 使用以下命令。

    sh gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon

调试 APK 输出到 app/build/outputs/apk/debug/。首次启动后，在媒体库添加自有服务器，或从文件管理器打开授权读取的视频。

## 配置

- 标准构建无需私有配置。需要飞牛接入时，仅使用有权限分发到客户端的参数 FEINIU_API_KEY 和 FEINIU_SIGN_SECRET，通过环境变量或本机 prism-private.properties 提供。客户端能被读取，不能承载服务端机密。不要上传含私有配置的构建产物。
- Release 默认不签名。独立发布时通过受保护的环境提供 PRISM_STORE_FILE、PRISM_STORE_PASSWORD、PRISM_KEY_ALIAS、PRISM_KEY_PASSWORD。签名文件留在仓库外。不要用调试证书分发正式版本。
- 系统媒体控制绑定播放器生命周期，未提供独立常驻播放服务。投屏入口打开系统无线显示。
- “优先 HDR10”依赖兼容基础层。P5 保留杜比处理，P8 的实际传递特性以片源为准。
- 徽章与评分：开源版内置「棱镜默认 / 极简磨砂」文字与磨砂徽章以及纯文字评分胶囊（不含第三方品牌商标图）；如需自定义图片徽章，可在「设置 → 徽章」导入本地 `.zip` 或 URL 徽章包。
- 豆瓣评分：默认使用免 Cookie 移动端公共接口查询，如遇限流可在设置中选填个人浏览器 Cookie。

## 安全与贡献

服务器列表使用 Android Keystore 保护，其他偏好和历史仍保存在应用私有目录。建议使用 HTTPS。默认导出只含部分偏好。完整备份是明文文件，含账号授权，请妥善保管。

提交修改前请说明复现步骤、设备型号、Android 版本和所用内核，附上脱敏后的日志与测试结果。请勿提交凭据、真实服务器地址、私人截图或无权分发的素材。

## 许可

SPDX-License-Identifier: GPL-3.0-or-later

项目原创代码依照 GNU 通用公共许可证第 3 版或任何后续版本发布，不提供任何担保。参见 [LICENSE](LICENSE) 和 [第三方说明](THIRD_PARTY_NOTICES.md)。第三方组件遵循各自许可。
