# 我爱图书馆（WoAiTuShuGuan）

Android 原生个人工具。工程根目录：`the local project directory`。

## 当前受检版本

- 稳定正式版：v1.2.1 (VersionCode 121)；微信授权修复候选版：v1.2.3 (VersionCode 123)，包名 `com.venue.companion`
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
- 网络安全策略采用严格的 Network Security Config（禁止全局明文 HTTP，仅限 traceint 历史端点放行 HTTP，所有核心凭据交互均为本地 HTTPS）。
- `outputs/historical_backup` 含历史测试版和旧包，不要公开分发。

## 编译与测试

Windows 开发环境 Android SDK：`%ANDROID_HOME%`。

```powershell
$env:ANDROID_HOME = '%ANDROID_HOME%'
.\gradlew.bat testDebugUnitTest lintDebug assembleRelease
```

v1.2.3 本地执行共 58 项单元测试（含 Robolectric 与 Mock 网络）全部通过，并通过 Lint 与 Release 签名验证。自动测试含 Mock 网络，不能替代真机网络及实际授权场景的人工验收。

## 发布交付

- 候选版 APK：`outputs/WoAiTuShuGuan_v1.2.3_candidate.apk`
- Google Drive 挂载：`the configured Google Drive release folder`
- 云盘挂载文件哈希与源 APK 一致，不等价于独立验证云端同步完成；须在 Google Drive 网页或客户端确认。

## 工程管理

所有源码、发布过程和设计更改仅在本项目目录中进行，参考工程 `a local reference project` 与 `IGoLibrary-master` 严格保持只读，禁止改动任何参考文件。

## v1.2.3 微信授权系统彻底修复版（2026-10-13）

- 彻底修复 BUG 1：建立统一 `AuthorizationInputParser`，将微信 OAuth 回调 URL 与 Cookie/Token 严格解耦。支持剔除首尾附带文字与换行、HTML 实体 `&amp;` 转换、可信域名白名单校验；当链接缺少 `code` 时给出明确针对性提示，消除误判为“未能识别有效授权凭证”的顽疾。
- 彻底修复 BUG 2：完整移植源项目 `traceint_client.py` 核心 OAuth 换票协议。支持首包并发双端点兑换（auth.html 与 wechatAuth.html）、两阶段授权流程（第一阶段部分成功后安全转移至“还差最后一步”并等待第二条新链接）、拦截重复提交相同旧 code、错误 HTML 响应与 Set-Cookie 识别。通过 Network Security Config 严格限制明文范围，避免全局放行。
- 彻底修复 BUG 3：抽象统一 `SessionCredentials` 数据模型，杜绝多重嵌套 `wechatSESS_ID` 缺陷；规范 POST body 的 `t` 参数（严格使用 rawToken）与 Cookie 头；完善 `devices.html` 会话核验与网络异常区分逻辑，防止将临时断网误判为授权失效。
- 彻底修复 BUG 4：构建完整的 9 状态机（未配置、等待第一条、解析中、兑换中、等待第二条、核验中、有效、网络异常待确认、失效），严密驱动 Compose UI，成功后自动清空输入、隐藏二维码与指引，失败时清晰提示且不泄露凭据。
- 教程文案与界面规范：严格按照要求定制四步操作指引及二次授权提示，保持 Samsung One UI 7/8 视觉风格，自适应 360dp 小屏至 840dp 平板。

### v1.2.4 身份水印正式版
- 水印永久开启，移除手动开关和自定义文本，旧偏好值不再生效。
- 扫码授权时查询 currentUser.user_student_no 与 user_nick，优先学号，其次昵称，缺失时显示“我爱图书馆”。
- 身份仅保存在设备本地加密存储，安装包不包含个人资料；已使用旧版授权的用户可能需要重新扫码取得身份。
