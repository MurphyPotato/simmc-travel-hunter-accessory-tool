# Privacy and Offline Operation

旅行猎手饰品对比工具是 MurphyPotato 制作的非官方玩家工具。

玩家发行包运行时不收集、上传或向作者传输个人信息、截图、配装数据或设备标识，也不主动连接非本地服务器。

## Windows

- 页面和 OCR 资源由只监听 `127.0.0.1` 的包内本地服务提供。
- 本地服务校验 Host 和同源写请求，不提供 CORS。
- v5 使用 CSP 限制脚本、图片、Worker、WASM 和网络连接来源，并返回 `nosniff`、`no-referrer` 和 Permissions-Policy 等安全响应头。
- 已确认饰品只写入工具目录的 `data/accessories-v5.json`，不读取或迁移 v4 数据。
- 只接受标记为 `tooltip-crop` 的 `data:image/png;base64,...` 图片；外部 URL 和其他图片类型会被拒绝或移除。

## Android

- v5 不申请联网、相机、麦克风、位置或媒体读取权限。
- 页面、OCR Worker、WASM、语言数据和计算逻辑均随 APK 分发并在设备本地运行。
- 已确认饰品保存到应用私有数据目录的 `accessories-v5.json`，使用与 Windows v5 相同的 schema 和图片校验规则。
- WebView 调试在正式 APK 中关闭。
- Android Manifest 的备份设置继承 v4，不由本项目修改。操作系统及用户自行启用的系统备份行为由用户设备设置决定，不属于工具主动通信。

## Screenshot Handling in v5

- 上传的完整截图仅用于当前 OCR 复核，并临时保留在页面内存。
- 持久化图片从饰品名称和强化等级开始，到最后一条词条结束。
- 背包、角色、聊天、坐标和其他游戏画面不会写入饰品库。
- 无法找到可靠裁剪边界时，工具会标明失败；玩家可以重新截图或选择仅保存已复核词条，不会静默保存完整原图。
- 清空全部饰品需要二次确认，并立即把对应平台的 v5 数据文件写为空库。

## Fabric RC7

- 模组不包含网络请求、遥测、更新检查、服务端入口或自定义网络包。
- 只读取客户端当前已经可见的 `ItemStack` 与 tooltip；完整物品对象只保留在当前游戏会话内。
- 持久化图标仅包含基础物品 ID、`item_model`、`custom_model_data`、染色和附魔光效覆盖，单件限制为 16 KiB。
- 图标快照明确不保存完整 NBT、`custom_data`、名称、Lore、玩家资料、容器内容或未知组件。
- 容器位置记录默认开启，可在“关于/设置”中关闭或清除；此操作不删除饰品库。
- 位置数据包含维度和方块坐标。原始服务器地址、玩家名和 UUID 不落盘，服务器范围只保存本机随机盐生成的 SHA-256 哈希。

## Source Builds

源码构建过程可能联网下载 npm 包、Android/Gradle 工具和 Tesseract 语言数据等公开依赖。玩家发行包包含运行所需资源，正常使用不需要联网。

本项目与 simMC、Mojang Studios、Microsoft 或 ModernUI 项目无官方关联。
