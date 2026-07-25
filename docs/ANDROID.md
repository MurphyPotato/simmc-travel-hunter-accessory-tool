# Android 构建与安装

## 玩家安装

- v5 正式 APK：[travel-hunter-accessory-tool-v5-android.apk](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v5/travel-hunter-accessory-tool-v5-android.apk)
- v4 历史 debug APK：[travel-hunter-accessory-tool-v4-android-debug.apk](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v4/travel-hunter-accessory-tool-v4-android-debug.apk)
- v2 历史 debug APK：[travel-hunter-accessory-tool-v2-android-debug.apk](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v2/travel-hunter-accessory-tool-v2-android-debug.apk)

红米 K50 / 澎湃 OS 需要为下载 APK 的浏览器或文件管理器允许一次“安装未知应用”。v5 不申请 `android.permission.INTERNET`，OCR 和配装计算均离线运行。

v2/v4 使用历史 debug 签名，v5 开始使用长期生产签名。Android 不允许生产签名 APK 覆盖 debug 签名 APK，因此旧用户必须先卸载 v2/v4，再安装 v5。卸载会删除旧应用私有数据，v4 饰品库不会迁移到 v5。

## 源码构建

要求 Node.js 20+、JDK 21 与 Android SDK 36。v5 仅提供生产 release 构建，不提供 `package:android:v5:debug` 命令。

```powershell
npm ci
npm run build:android:v5
npm run package:android:v5:release
```

输出：

```text
release/travel-hunter-accessory-tool-v5-android.apk
```

`android-capacitor-v5/` 是独立 v5 工程，不修改 `android-capacitor-v4/`。v5 使用 Capacitor Filesystem 将确认后的饰品库保存为应用私有目录中的 `accessories-v5.json`。

## 生产签名

默认签名配置位于源码仓库同级目录：

```text
.release-keys/travel-hunter-v5-signing.properties
```

也可通过 `TRAVEL_HUNTER_SIGNING_PROPERTIES` 指定属性文件的绝对路径。属性文件必须提供 `storeFile`、`storePassword`、`keyAlias` 和 `keyPassword`；`storeFile` 相对于属性文件所在目录解析，以兼容带中文或空格的工程路径。密钥与属性文件不得提交 GitHub；缺少任意字段时构建必须失败。

正式 APK 使用固定生产证书。后续 Android 正式版本必须继续使用同一 keystore，否则已安装用户无法覆盖升级。公开证书 SHA-256 指纹记录在 `checksums/ANDROID_SIGNING_CERT_SHA256.txt`。

生产签名与 Android 的应用数据备份设置无关。本项目保持 v4 的 `android:allowBackup="true"`，不修改或干预用户设备的系统备份设置。
