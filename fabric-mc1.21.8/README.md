# 旅行猎手饰品工具 v6 Fabric 1.21.8

仅客户端运行的 Minecraft Fabric 模组。它直接读取客户端当前可见的 `ItemStack` tooltip，不使用截图、OCR、浏览器或 WebView，也不向 simMC 服务端或外部服务器发送自定义请求。

## 运行要求

- Minecraft `1.21.8`
- Java `21`
- Fabric Loader `0.17.3` 或更高版本
- Fabric API `0.136.1+1.21.8` 或兼容的 1.21.8 版本

## 安装

1. 下载 [正式版 JAR](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/releases/download/v6-fabric-mc1.21.8/travel-hunter-accessory-tool-v6-fabric-mc1.21.8.jar)。
2. 将 JAR 放入对应游戏实例的 `.minecraft/mods/` 文件夹。
3. 启动游戏后，可在 Minecraft 原生“选项 -> 控制 -> 按键绑定”中修改打开工具的按键。

## 使用流程

1. 打开背包、普通容器或 simMC 饰品页面，按主键盘数字行 `0`。鼠标正拿着物品时，工具会提示先放下物品。
2. 工具会扫描当前可见容器和完整玩家物品栏；有缺失字段、异常数值或未知战斗词条的饰品进入“需要复核”。
3. 在待选库中检查或编辑饰品，然后点击“计算并替换”。
4. 切换剑套、弓套和可用的稳定输出方案，查看伤害拆分、评分及有效词条总览。
5. 点击“返回并开始配装指引”，工具会在当前页面框出匹配饰品；切换到其他容器后会继续按实时指纹匹配。

默认按键不包含小键盘 `0`。备用客户端命令：

```text
/travelhunteraccessories
```

## 数据与隐私

数据文件：

```text
.minecraft/config/simmc-travel-hunter-accessory-tool/accessories-v5-fabric.json
```

模组保存结构化饰品字段、物品注册 ID、白名单图标组件、来源提示、`alwaysReview` 设置和可选容器坐标。不保存完整 tooltip、完整 `ItemStack`、NBT、服务器地址、玩家名或 UUID。v6 继续读取既有 `accessories-v5-fabric.json`，升级不会建立空库或丢弃已保存饰品。

容器位置记录默认开启，可在“关于与反馈”中关闭或清除。服务器范围使用本机随机盐生成的哈希，不保存原始服务器地址。写入使用临时文件和原子替换；如果 JSON 损坏，玩家确认前不会覆盖原文件。

## 从源码构建

在仓库根目录运行：

```text
npm ci
npm run test:fabric:mc1.21.8
npm run package:fabric:mc1.21.8
```

或在本目录使用 Gradle Wrapper 9.5.0：

```text
gradlew.bat clean test build --no-daemon
```

构建需要 Java 21，并可能联网下载公开依赖。玩家运行正式 JAR 不需要联网。

## 技术边界

- 仅包含 `client` 入口，无服务端入口、自定义网络包、HTTP 客户端、遥测或更新检查。
- 唯一 Mixin 是只读 `HandledScreen` 坐标 Accessor，用于绘制槽位边框；不会自动点击或移动物品。
- 问题反馈：[GitHub Issues](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/issues)
