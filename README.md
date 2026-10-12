# 我爱图书馆（WoAiTuShuGuan）

Android 原生个人工具。工程根目录：`[local path redacted]`。

## 当前受检版本

- 稳定正式版：v1.2.1 (VersionCode 121)；授权二维码候选测试版：v1.2.2 (VersionCode 122)，包名 `com.venue.companion`
- Kotlin + Jetpack Compose + Material 3；minSdk 26 / targetSdk 35 / compileSdk 37
- 可由用户本人配置授权并手动发起一次到馆验证，也可检查授权状态和诊断连接
- 不提供定时签到、自动选座或后台常驻
- One UI 风格大卡片、动态极光、斜向可选水印、四种明暗模式与八色主题
- 水印默认文字为“我爱图书馆”，默认关闭；软件内没有用户预置姓名、学号或账号

## 安全边界

- 真机上的敏感凭证使用 Android Keystore AES-GCM 加密。密钥是否具有专用安全硬件保护由具体设备决定，不承诺所有设备均为 StrongBox/TEE。
- Android Keystore 失效时真机拒绝不安全降级；测试中的 Robolectric 使用专用模拟环境分支。
- 从设置中清除授权时，同时清空本机凭据存储并删除对应 Keystore 密钥。
- Release 签名密钥和口令不得放在 Git 源码目录。构建读取本机用户级 `~/.gradle/gradle.properties`，其中的 `venueKeystore` 等参数引用工程外部签名密钥。
- `outputs/historical_backup` 含历史测试版和旧包，不要公开分发。

## 编译与测试

Windows 开发环境 Android SDK：`[local path redacted]`。

```powershell
$env:ANDROID_HOME = '[local path redacted]'
.\gradlew.bat testDebugUnitTest lintDebug assembleRelease
```

v1.2.1 本地执行共 38 项测试全部通过，并通过 Lint 与 Release 签名验证。自动测试含 Robolectric 和 Mock 网络，不能替代真机网络及实际授权场景的人工验收。

## 发布交付

- 本地：`outputs/WoAiTuShuGuan_v1.2.1_release.apk`
- Google Drive 挂载：`[local path redacted]`
- 测试与哈希：`outputs/RELEASE_AUDIT_v1.2.1.md`
- 云盘挂载文件哈希与源 APK 一致，不等价于独立验证云端同步完成；须在 Google Drive 网页或客户端确认。

## 工程管理

所有源码、发布过程和设计更改仅在本项目目录中进行，禁止修改参考工程：`[local path redacted]`。

## v1.2.2 微信扫码授权候选版（2026-10-13）

- 来源项目：复制 WegoLibrary-main/frontend/public/qr-original.png 官方 OAuth 二维码到本项目 drawable-nodpi/auth_qr.png，原参考源码不变。
- 未配置时展示扫码二维码、四步教程、剪贴板粘贴入口；成功核验后自动隐藏二维码。
- 同机操作：截图二维码，在微信扫一扫选择相册图片识别；复制扫码后页面的完整链接，不是页面文字。
- 微信 code 一次性使用。需要重试时，必须用同一个微信重新扫码获取新链接。
- WeChatAuthorization.kt 在本机调用原服务端 HTTPS 授权端点换取 Session，不传给任何开发者网站。
- 兼容原始 Cookie/Session 手动导入；已授权可主动选择重新显示二维码。
- 候选版 release 产物：outputs/WoAiTuShuGuan_v1.2.2_candidate.apk；云盘：手机电脑远程传输/我爱图书馆app/候选测试版。
- 尚未使用真机、真实微信账号与原服务端做端到端验证，暂不取代稳定版 v1.2.1。
