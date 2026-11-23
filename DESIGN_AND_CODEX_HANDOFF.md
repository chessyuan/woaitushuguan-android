# 我爱图书馆：公共版本设计与工程交接规范（2026-10-13）

## 当前正式基线：v1.2.1

- 最新发布包：`outputs/WoAiTuShuGuan_v1.2.1_release.apk`（versionCode 121）。
- 自动测试 38/38 全部通过，Lint 和 assembleRelease 成功；Release v2 签名校验通过。
- 发行密钥已迁离项目源码目录，真机 Android Keystore 失败不再回退到可导出 AES 密钥。
- 最新资料请优先阅读 `README.md` 和 `outputs/RELEASE_AUDIT_v1.2.1.md`。
- 下文为 **v1.2.0 历史基线**，其中测试数量和发布包名称已过时，不能当作当前版本结论。

## 一、v1.2.0 历史基线
- 本地工程目录：`the local project directory`
- Android applicationId / Java package: `com.venue.companion`。
- 产品中文名称：**我爱图书馆**。
- 当前版本：v1.2.0 (versionCode: 120)，Debug 与 Release 构建全部通过。
- 交付产物存放于 `outputs/`：
  - `outputs/WoAiTuShuGuan_v1.2.0_release.apk`（APK Signature Scheme v2 正式签名包）
  - `outputs/WoAiTuShuGuan_v1.2.0_debug.apk`（测试 Debug 包）
  - `outputs/screenshots/`（9 张 Robolectric Native 渲染真实 UI 截图）
  - `outputs/historical_backup/`（历史旧包隔离区）
- 界面和文案均已彻底脱敏，绝不出现学校名称与开发者个人身份。
- 首次安装必须未授权；绝不可内置开发者的 Session、Cookie、UID、学号、姓名或昵称。
- 已使用 Android Keystore AES-256-GCM 硬件加密存储当前用户凭证；禁用了系统数据备份及明文流量。
- 自动化单元测试全量通过：33 项自动化测试（涵盖凭证加密、防注入、Mock 网络、主题色与 UI 渲染）全部 PASS。

## 二、设计总目标与审美规范
**Samsung One UI 7/8 的单手友好与自然排版 + Material 3 的语义状态色彩。**
产品气质：极简、通透、克制、可信；严禁卡片堆砌、无意义动画或 Emoji 图标。

### 核心视觉资产（复刻自视觉参考）
1. **动态极光背景**：24s / 18s 双正弦无限循环，3 处径向光斑呼吸，2 条贝塞尔波纹光带；自适应系统省电与无障碍禁用动画模式。
2. **斜向重复水印**：-30° 倾斜角、12sp Medium 字体、错位密铺，默认“我爱图书馆”，支持自定义文字与开关。
3. **8 组 One UI 配色**：One UI 蓝、翡翠绿、薰衣草紫、珊瑚粉、琥珀橙、青绿色、石墨灰、绯红色。
4. **4 种显示模式**：跟随系统、浅色模式、深色模式、AMOLED 纯黑 (`#000000`)。
5. **布局与尺寸**：内容边距 20dp，卡片圆角 22dp，主要按钮高度 58dp、圆角 15dp，交互热区均 >= 48dp。