# Fabric 1.21.8 RC5 实现状态

RC5 位于隔离分支 `fabric-mc1.21.8-rc5`。候选文件为：

```text
travel-hunter-accessory-tool-v5-fabric-mc1.21.8-rc5.jar
```

## 修复与新增

- 所有自绘文字使用完整 ARGB，修复教程、评分和方案文字透明。
- 原容器恢复后重新挂载数字 `0` 与推荐槽位高亮事件。
- 删除、清库和损坏数据重建使用工具自己的不透明确认界面。
- 解析标题后的三种属性格式，并将未知数值属性保留为 `OTHER`。
- 词条类型改为“伤害相关 / 非伤害”分组下拉选择器。
- 最高期望和稳定输出分别计算自身 Shapley 套装评分、饰品贡献及有效词条合计。
- 方案页显示风险触发所需概率，并提供独立说明页。
- 关于页声明非官方、离线、数据边界，并提供玩家主动打开的 GitHub Issues 链接。

## 发布边界

RC5 先作为 GitHub Prerelease 供实机验证，不替换 Windows/Android v5，不标记 Latest。玩家确认通过后，重新生成无 `-rc5` 后缀的正式 JAR，并使用 `v5-fabric-mc1.21.8` 正式标签。

## 自动验证

- Fabric Loader 0.17.3：41 项 JUnit 全部通过，`clean test build` 通过。
- Fabric Loader 0.19.3：41 项 JUnit 全部通过。
- 网页共享回归：68 项 Vitest 全部通过；TypeScript `--noEmit` 通过。
- JAR 审计：仅客户端入口、唯一只读 Accessor Mixin、无网络/遥测符号、默认主键盘数字 `0`。
- 候选 SHA-256：`48b05d5efeaacad006e965318fd5b61ea48f05cefc6e65c483058750222c5c53`。

教程、文字可见性、重复返回容器、下拉框和 simMC 自定义饰品页仍需玩家在真实客户端完成最终验证。
