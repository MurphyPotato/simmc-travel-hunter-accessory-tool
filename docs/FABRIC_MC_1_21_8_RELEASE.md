# Fabric v6 for Minecraft 1.21.8

正式版本：`6.0.0-fabric`

发布文件：

```text
travel-hunter-accessory-tool-v6-fabric-mc1.21.8.jar
```

## 安装

1. 使用 Minecraft 1.21.8、Java 21、Fabric Loader 0.17.3 或更高版本。
2. 安装 Fabric API 0.136.1+1.21.8 或兼容的 1.21.8 版本。
3. 将正式 JAR 放入对应游戏实例的 `mods` 文件夹。
4. 进入世界后打开背包或饰品容器，按主键盘数字行 `0` 打开工具；可在原生按键设置中改绑。

## 功能

- 同时扫描当前可见容器和玩家物品栏，异常结果进入人工复核。
- 计算剑套与弓套的最高期望方案，并在波动风险出现时提供稳定输出比较。
- 显示单件及套装动态评分、有效伤害词条、伤害拆分和方案变化。
- 返回容器后高亮推荐饰品，并可跨背包、普通容器和服务器预设继续配装指引。
- 支持百分号属性、白名单图标快照、最近确认来源和可选的本地容器坐标。

## 数据与隐私

- 模组仅运行于客户端，不要求服务端安装，不包含网络请求、遥测或自定义网络包。
- 不保存完整 tooltip、NBT、服务器地址、玩家名或 UUID。
- 容器坐标默认记录在本地，可随时关闭或清除；服务器范围只保存本机随机盐生成的哈希。
- 完整数据边界见 [隐私与离线说明](PRIVACY_AND_OFFLINE.md)。

## 验证

- Fabric JUnit：71/71 通过。
- Fabric Loader 0.17.3 与 0.19.3：干净测试和构建通过。
- 网页回归：68/68 通过；TypeScript 检查通过。
- JAR 审计：仅客户端入口，1 个只读 Accessor Mixin，无禁止的联网或遥测符号。
- 正式 JAR 大小：246352 字节。
- SHA-256：`377ba1bfb878bc61ae8b68847f9912d461b66aaf4492965b21a3483bd2253cb0`。

问题反馈：[GitHub Issues](https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/issues)
