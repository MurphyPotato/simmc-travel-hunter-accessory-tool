# Fabric 1.21.8 RC7 内部测试状态

RC7 位于隔离分支 `fabric-mc1.21.8-rc7`，候选文件为：

```text
travel-hunter-accessory-tool-v5-fabric-mc1.21.8-rc7.jar
```

## 本轮变更

- 属性数值支持严格的 `+整数[.小数][%]`，百分号保存为结构化单位且不自动换算。
- 历史“百分比伤害减免”和“潜行速度”迁移为统一的“非伤害类词条”，原名称与数值保留。
- 图标只保存基础物品 ID、`item_model`、`custom_model_data`、染色和附魔光效覆盖；单件上限 16 KiB。
- 跨世界时丢弃完整临时 `ItemStack`，再从白名单快照重建；无法重建时显示“图标待刷新”占位。
- 容器坐标默认记录在本地，可关闭或单独清除。服务器地址不落盘，只使用本机随机盐生成范围哈希。
- 物理容器使用维度与规范坐标识别；双箱归一为同一位置，预设 1/2/3 继续使用虚拟来源。
- 来源改为每条饰品的最近确认位置。唯一同款会迁移来源，多副本不确定时要求玩家选择旧记录或新副本。
- 被动配装指引只做实时框选和可靠来源更新，不把服务器切页的中间空帧判定为饰品移动；旧位置失效由玩家按 `0` 的完整扫描确认。
- 配装指引主文字独立居中，结束按钮在宽屏紧邻文字，窄屏移到下一行。

## 存储兼容

- 根 schema 和 version 仍与 RC6 相同；RC6 会忽略 RC7 的可选 `extensions`。
- RC7 首次写入旧库前创建 `accessories-v5-fabric.json.pre-rc7.bak`；若玩家降级到 RC6 修改后再次升级，则另存带时间戳的迁移备份。
- 使用 RC6 打开并再次保存 RC7 数据会丢失 RC7 专属图标、单位和坐标扩展，但不会删除基础饰品词条。
- 坐标、图标、评分、计算和指引均不产生网络通信，也不保存完整 NBT、Lore、玩家名、UUID 或原始服务器地址。

## 验证范围

- Fabric JUnit、Loader 0.17.3 / 0.19.3 构建、网页回归、TypeScript 检查和离线 JAR 审计均纳入发布门禁。
- Codex 不自动启动 Minecraft。真实 simMC 的跨子服图标、木桶/双箱位置、预设来源和窄 GUI Scale 仍由玩家实测。
- RC7 作为独立 Prerelease，不替换 Windows/Android v5，不标记 Latest，不改动 RC1-RC6 资产。

## 当前自动验证结果

- Fabric JUnit：71/71 通过。
- Fabric Loader：0.17.3 与 0.19.3 均完成干净 `test build`。
- 网页回归：68/68 通过；`npx tsc --noEmit` 通过。
- JAR 审计：111 个条目、仅客户端入口、主键盘数字行 `0`、1 个只读 Accessor Mixin、0 个禁止联网/遥测符号。
- 本地候选大小：246364 字节。
- SHA-256：`5757842a71bfbcd0bc56b518959a5b0b5b4a857c4d5c7417ff0399117841ea60`。
- 玩家实测未发现重大问题，RC7 已作为正式 Fabric v5 的来源候选；RC7 自身仍以独立 Prerelease 留档。

反馈请提交到 [GitHub Issues](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/issues)。
