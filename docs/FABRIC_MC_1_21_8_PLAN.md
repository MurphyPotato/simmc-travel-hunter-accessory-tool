# Fabric 1.21.8 原生客户端模组移植方案

## 目标与边界

将旅行猎手饰品工具移植为 Minecraft 1.21.8 Fabric 客户端模组。模组直接读取客户端已经收到并能够显示的 `ItemStack` 名称与 tooltip 文本，不使用截图、OCR、Tesseract、React 或内嵌浏览器。

模组不要求 simMC 服务端安装，不发送自定义网络包，不尝试读取玩家当前界面不可见的服务端仓库，也不连接外部服务器。

## 固定工具链

| 组件 | 版本 |
| --- | --- |
| Minecraft | `1.21.8` |
| Java | `21` |
| Fabric Loader | `>=0.17.3`（兼容 `0.19.3`） |
| Yarn mappings | `1.21.8+build.1` |
| Fabric API | `0.136.1+1.21.8` |
| Fabric Loom | `1.17.17` |

模组 ID 使用 `simmc_travel_hunter_accessory_tool`，仅声明 `client` 环境。第一版不依赖 Cloth Config、Mod Menu、JCEF 或本地原生库。

## 玩家流程

1. 玩家按主键盘数字行 `0` 打开工具。
2. 点击“扫描当前物品栏”，或在箱子/自定义容器打开时点击“扫描当前容器”。
3. 工具从原生 tooltip 文本解析饰品名称、部位、品质、强化等级、词条和值。
4. 玩家检查未识别词条警告，将确认的饰品加入待选库。
5. 点击“计算并替换”，切换预览剑套和弓套。
6. 方案卡片显示物品图标、原生 tooltip、当前会话来源容器与槽位，便于玩家在游戏内找到实际饰品。

## 按键与备用入口

- 使用 Fabric `KeyBindingHelper` 注册“打开旅行猎手饰品工具”。
- 默认输入为 `InputUtil.Type.KEYSYM` 的 `GLFW_KEY_0`，即字母区上方数字行的 `0`。
- 不绑定 `GLFW_KEY_KP_0`，小键盘 `0` 默认不得触发。
- 按键位于 Minecraft 原生“选项 → 控制 → 按键绑定”的独立“旅行猎手饰品工具”分类。
- 玩家可以使用原生界面改绑、取消或重置；冲突由原生按键界面显示。
- 注册客户端命令 `/travelhunteraccessories` 作为备用入口，不发送到服务端。

## 数据提取

- 扫描玩家 inventory 和当前 `ScreenHandler` 已公开的 slots。
- 对每个非空 `ItemStack` 调用与客户端渲染一致的 tooltip 生成接口，保留 `Text` 的顺序、内容和样式信息。
- 标题末尾只接受 `+整数` 作为强化等级；属性行只接受 `+0123456789.` 数值格式。
- 部位只映射为主戒指、副戒指、主护符、副护符。
- 已知词条使用 v5 同一别名字典；重复词条按独立行保留。
- 未知行保留原文并标记“未识别”，不强制映射为战斗词条，不参与伤害计算。
- ModernUI 只改变渲染字体，不改变 `Text` 内容，因此不需要字体分流。

每件物品记录来源类型和槽位编号；原始容器标题只作当前会话提示，持久化时统一写为通用 `容器界面`。RC7 不保存完整 NBT 或完整 Data Components，只额外允许图标所需的 `item_model`、`custom_model_data`、染色与光效覆盖白名单。可选容器坐标保存在本地，服务器范围只保存本机加盐哈希。

## 计算与模型

Java 端定义 `AccessoryRecord`、`AffixRecord`、`DamageBreakdown` 和 `LoadoutResult`，字段与 v5 TypeScript 域模型一一对应。

- 基础伤害 `A = 10`。
- 剑和弓只计入各自专精、最终伤害和额外伤害词条。
- 暴击概率上限为 100%，排序使用期望伤害。
- 最终伤害加成在全部倍率与暴击期望后直接相加。
- 每套最多使用主戒指、副戒指、主护符、副护符各一件；缺失部位使用空白饰品。

同属性物品以“解析字段指纹 + 当前来源槽位”区分。共享 JSON fixture 同时由 TypeScript Vitest 和 Java JUnit 读取，确保两端伤害拆分及最优组合完全一致。

## 原生界面

- 顶部：扫描物品栏、扫描当前容器、重新计算、剑套/弓套切换。
- 左侧：待选饰品库，显示图标、名称、部位、等级、来源和选中状态。
- 右侧：四部位方案、期望伤害、非暴击、暴击、暴击率和公式拆分。
- 鼠标悬停物品时使用 Minecraft 原生 tooltip 渲染。
- 未识别词条以警告颜色列出；不提供静默猜测。
- 支持单件删除和带二次确认的清空全部。
- 低分辨率使用上下布局，避免 GUI Scale 较大时文字或按钮溢出。

## 持久化与隐私

文件位置：

```text
.minecraft/config/simmc-travel-hunter-accessory-tool/accessories-v5-fabric.json
```

schema 使用 `travel-hunter-accessory-tool:v5-fabric-mc1.21.8/accessories`。采用临时文件写入后原子替换，文件损坏时保留原文件并显示错误，不自动覆盖。

不保存截图、完整 NBT、原始服务器地址、玩家名称、UUID、聊天内容或设备标识。图标白名单不包含名称、Lore、玩家资料、容器内容或 `custom_data`。模组不包含 HTTP 客户端、分析 SDK、更新检查或遥测逻辑。

## 验证与发布

- JUnit 覆盖标题解析、数字格式、重复词条、未知词条、四部位约束和伤害公式。
- 验证主键盘 `0` 打开界面、小键盘 `0` 不触发、改绑/取消/重置均由原生控制设置生效。
- 在原版 UI 与 ModernUI 下分别扫描玩家物品栏、普通箱子和 simMC 自定义容器。
- 对比相同饰品输入下 Fabric 与 v5 网页的剑套、弓套和全部伤害拆分。
- 检查模组无服务端入口、无自定义网络包、无 HTTP 依赖。

通过实测后的文件名：

```text
travel-hunter-accessory-tool-v5-fabric-mc1.21.8.jar
```

该 JAR 可追加到 v5 Release，但必须新增 Release 说明与 SHA-256，不得替换已经发布的 Windows ZIP 或 Android APK。
