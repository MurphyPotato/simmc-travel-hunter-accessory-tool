# Fabric 1.21.8 RC2 兼容性状态

## 版本隔离

- 本地分支：`fabric-mc1.21.8-rc2`
- 模组版本：`5.0.0-fabric-rc2`
- RC1 分支、源码提交和本地候选包保持不变。
- Web、Windows、Android v1-v5 以及 GitHub v5 Release 均未修改。

## Loader 兼容性调整

- 构建依赖从 Fabric Loader `0.19.3` 调整为 `0.17.3`。
- `fabric.mod.json` 运行下限调整为 `fabricloader >=0.17.3`。
- 模组只直接使用长期存在的 `FabricLoader.getInstance().getConfigDir()` Loader API。
- `>=0.17.3` 的依赖范围允许在 `0.17.3`、`0.19.3` 及后续兼容版本上加载。
- Fabric API `0.136.1+1.21.8` 自身声明的 Loader 下限为 `0.16.13`，不会把 RC2 的实际下限重新提高。

## 自动验证

- 使用 Fabric Loader `0.17.3` 完成 `clean test build`，25 项 JUnit 测试全部通过。
- 使用 Fabric Loader `0.19.3` 完成 `clean test build`，25 项 JUnit 测试全部通过。
- remap JAR 审计通过：仅客户端入口、主键盘数字行 `0` 默认键存在、未发现网络或遥测符号。
- RC2 SHA-256：`8d6e742d88b89ab74f19e744df0943ca34d765f8745e1b7fcb1eec5835987ca8`。

## 未改变的依赖

- Minecraft `1.21.8`
- Java `21`
- Fabric API `0.136.1+1.21.8` 或更高的 1.21.8 兼容版本

RC2 在真实 simMC 客户端完成启动、扫描和计算验证前仍为本地候选版，不推送 GitHub，也不修改现有 v5 Release。
