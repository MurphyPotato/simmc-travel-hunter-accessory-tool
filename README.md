# 旅行猎手饰品对比工具

[![CI](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/actions/workflows/ci.yml/badge.svg)](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/MurphyPotato/simmc-travel-hunter-accessory-tool?label=latest)](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

面向 simMC 旅行猎手玩法的离线饰品 OCR、仓库管理与剑/弓最优配装计算工具。推荐使用 **v5**，Windows 与 Android 位于同一个正式 Release。

## 下载与安装

| 平台 | 最新版本 | 直接下载 |
| --- | --- | --- |
| Windows | v5 | [travel-hunter-accessory-tool-v5-win.zip](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v5/travel-hunter-accessory-tool-v5-win.zip) |
| Android | v5 | [travel-hunter-accessory-tool-v5-android.apk](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v5/travel-hunter-accessory-tool-v5-android.apk) |

[查看 v5 Release 与全部附件](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/tag/v5)

### Windows

1. 下载并完整解压 Windows ZIP，不要直接在压缩软件中运行。
2. 双击 `启动工具.bat`。
3. 保持黑色启动窗口打开；关闭该窗口即停止本地工具。

### Android

1. 下载 APK；红米 K50 / 澎湃 OS 安装时，按系统提示允许当前文件来源“安装未知应用”。
2. v5 使用新的长期生产签名。已安装 v2/v4 debug 版的玩家必须先卸载旧版，再安装 v5。
3. 卸载旧版会由 Android 删除旧版应用私有数据；v4 饰品库不会迁移到 v5。
4. v5 之后的正式 Android 版本将继续使用同一生产签名，可以覆盖升级。
5. APK 不申请联网、相机、麦克风、位置或媒体读取权限。

玩家不需要安装 Node.js、npm 或开发环境，OCR 和配装计算均在本机离线运行。

```mermaid
flowchart LR
  A[上传或粘贴饰品截图] --> B[本地 OCR]
  B --> C[人工复核标红字段]
  C --> D[确认进入待选饰品库]
  D --> E[计算并替换]
  E --> F[切换剑套或弓套预览]
```

## 使用方法

1. 上传一张或多张饰品 tooltip 截图，或在页面前台按 `Ctrl+V` 粘贴截图。
2. 对照截图核查 OCR 结果，重点检查黄色或红色字段。
3. 点击“确认饰品”，将饰品放入待选库。
4. 至少确认一件饰品后点击“计算并替换”；缺少的部位使用空白饰品占位。
5. 在方案预览中切换剑套和弓套，并根据截图和完整词条找到游戏内饰品。

Windows v5 将已确认饰品保存到工具目录的 `data/accessories-v5.json`；Android v5 保存到应用私有数据目录的 `accessories-v5.json`。v5 不读取或迁移 v4 数据。

## 版本

| 版本 | 状态 | 说明 |
| --- | --- | --- |
| v5 | 推荐，Windows/Android | 仅保存原色 tooltip 裁剪；强化本地安全、离线校验和 OCR Worker 回收；Android 使用生产签名 |
| v4 | 历史兼容版，Windows/Android debug | 双字体 OCR、字段级置信度和持久化饰品库 |
| v3 | 历史稳定版 | 仓库式流程和目录持久化，使用旧 OCR 内核 |
| v3-old | 历史版 | 仓库式流程，不保存已确认饰品 |
| v2 | 历史版，Windows/Android debug | 四件套编辑器和首次教程 |
| v1 | 历史版 | 基础饰品对比计算器 |

旧版本可在 [全部 Releases](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases) 下载。详细变更见 [版本历史](docs/VERSION_HISTORY.md)。

## OCR 说明

- 自动区分 Minecraft 1.21.8 原版像素字体和 ModernUI 思源黑体。
- 资源包字体、截图压缩、裁剪或游戏 UI 变化可能降低准确率。
- OCR 用于减少录入量，人工复核后的内容才是最终真值。
- v5 复核期间完整截图只保留在页面内存；确认入库后只保存饰品名称至最后一条词条的原色 PNG tooltip 裁剪。

## 从源码构建

要求 Node.js 20 或更高版本。Android 正式构建还需要 JDK 21、Android SDK 36 和仓库外的生产签名配置。

```bash
npm ci
npm test
npm run build:v5
npm run package:win:v5
npm run build:android:v5
npm run package:android:v5:release
```

首次源码构建可能联网下载公开依赖和 Tesseract 语言数据；生成的玩家发行包仍完全离线。Android 详细说明见 [Android 构建与签名](docs/ANDROID.md)。

Fabric 1.21.8 原生客户端模组已在隔离分支实现本地 RC1，见 [设计方案](docs/FABRIC_MC_1_21_8_PLAN.md) 与 [RC1 实现状态](docs/FABRIC_MC_1_21_8_RC1.md)。真实 simMC 实测通过前不会上传 GitHub，也不会加入现有 v5 Release。

## 隐私与校验

- MurphyPotato 制作的非官方玩家工具。玩家发行包运行时不收集、上传或向作者传输个人信息、截图、配装数据或设备标识，也不主动连接非本地服务器。
- Windows 仅使用 `127.0.0.1` 本机服务；Android 不申请联网权限。
- 操作系统、浏览器及用户自行启用的系统备份行为由用户设备设置决定，不属于工具主动通信。
- Windows ZIP 与 Android APK 的校验值见 [SHA256SUMS](checksums/SHA256SUMS.txt)。
- Android 正式签名证书指纹见 [ANDROID_SIGNING_CERT_SHA256](checksums/ANDROID_SIGNING_CERT_SHA256.txt)。

详细边界见 [隐私与离线说明](docs/PRIVACY_AND_OFFLINE.md)，正式发布验证见 [v5 Release 状态](docs/V5_RELEASE_STATUS.md)。

## License

原创代码使用 [MIT License](LICENSE)。第三方组件、OCR 数据和字体兼容数据仍受各自许可约束，见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

本项目与 simMC、Mojang Studios、Microsoft 或 ModernUI 项目无官方关联。
