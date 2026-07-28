# 旅行猎手饰品工具 v5 Fabric 1.21.8 RC4

这是一个仅客户端运行的 Minecraft Fabric 模组候选版。它直接读取客户端当前能够显示的 `ItemStack` tooltip 文本，不使用截图、OCR、浏览器或 WebView，也不向 simMC 服务端或外部服务器发送自定义请求。

## 运行要求

- Minecraft `1.21.8`
- Java `21`
- Fabric Loader `0.17.3` 或更高版本
- Fabric API `0.136.1+1.21.8`

RC4 保留 RC3 的 Loader 兼容范围和背景渲染修复，并新增原容器恢复、推荐槽位高亮、动态词条评分、低暴击高爆伤风险分析以及手动打开的简易说明。

RC3 产物命名为：

```text
travel-hunter-accessory-tool-v5-fabric-mc1.21.8-rc4.jar
```

将 JAR 放入客户端 `.minecraft/mods/`。本候选在真实 simMC 环境完成解析和来源槽位验证前不得公开发布。

## 使用流程

1. 进入世界后按主键盘数字行 `0` 打开工具。默认不绑定小键盘 `0`。
2. 可在 Minecraft 原生“选项 -> 控制 -> 按键绑定”中修改、清除或重置按键。
3. 从背包打开时会扫描物品栏；从箱子或 simMC 饰品页面打开时，会扫描当前客户端可见的非玩家槽位。鼠标正拿着物品时会阻止打开工具。
4. 打开工具不会主动关闭服务端容器。点击“返回原页面”或按 `Esc` 后，若原处理器仍有效，会恢复原界面并高亮当前预览方案在该页匹配到的槽位。
5. 完整合法结果自动入库；异常结果显示在默认选中的“需要复核”页。
6. 复核时可修改名称、品质、部位、强化等级、词条类型和值，也可增删词条。
7. 点击“计算并替换”，再在“方案预览”切换剑套和弓套。待选库和方案页可查看基于当前最优组合的动态评分。
8. 若最高期望方案触发低暴击高爆伤风险，界面显示十次零暴击概率和 80% 稳定下限；只有存在合格替代时才显示“稳定输出”。
9. 顶部“使用说明”提供四步简易教程，不会自动弹出。

备用客户端命令：

```text
/travelhunteraccessories
```

## 数据与隐私

数据文件：

```text
.minecraft/config/simmc-travel-hunter-accessory-tool/accessories-v5-fabric.json
```

只保存已解析的饰品字段、物品注册 ID、通用来源类型/槽位提示和 `alwaysReview` 设置。不保存完整 tooltip、`ItemStack`、NBT、Data Components、截图、服务器地址、玩家名或 UUID。自定义容器的原始标题只在当前游戏会话中用于辨认，写入 JSON 时固定替换为 `容器界面`。

写入使用同目录临时文件和原子替换。若 JSON 损坏，模组保持原文件不变并锁定自动写入；只有玩家在界面明确确认后，才会先备份损坏文件并建立空库。

## 从源码构建

在仓库根目录运行：

```text
npm run test:fabric:mc1.21.8
npm run package:fabric:mc1.21.8:rc
```

或在本目录使用 Gradle Wrapper 9.5.0：

```text
gradlew.bat clean test build --no-daemon
```

固定构建链见 `gradle.properties`。JUnit 直接读取根目录 `fixtures/fabric-mc1.21.8/`，与 Vitest 使用同一套伤害和解析基准。

## RC 边界

- 仅包含 `client` 入口，无服务端入口、自定义网络包、HTTP 客户端、遥测或更新检查。
- 唯一 Mixin 是只读 `HandledScreen` 坐标 Accessor，仅用于绘制槽位边框；没有 `Inject`、`Redirect` 或自动点击/移动物品行为。
- 当前自动化验证不启动 Minecraft，也不能替代真实 simMC、ModernUI、自定义 GUI 和按键冲突实测。
- RC4 只生成本地产物，不推送 GitHub、不创建标签、不修改现有 v5 Release。
