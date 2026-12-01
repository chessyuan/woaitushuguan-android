# 我爱图书馆

在 Android 上配置微信授权、检查连接，并手动发起一次到馆验证。支持 Android 8.0 及以上。

[下载 APK](https://github.com/chessyuan/woaitushuguan-android/releases/latest) · [版本记录](https://github.com/chessyuan/woaitushuguan-android/releases)

v1.2.4 固定显示身份水印，优先使用学号，其次使用昵称，缺失时显示「我爱图书馆」。分享截图前请留意水印。旧版用户可能需要重新扫码才能取得身份信息。

授权信息在设备上使用 Android Keystore 加密。清除授权会同时删除本地凭据和对应密钥。

## 本地构建

配置 Android SDK 后，在 Windows 项目目录运行以下命令。发行包需要另行配置签名。

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```
