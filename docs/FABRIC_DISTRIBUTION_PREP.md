# CurseForge / Modrinth 发布准备

## 固定元数据

- 项目名：simMC 旅行猎手饰品工具
- 环境：仅客户端
- Minecraft：1.21.8
- 加载器：Fabric
- Java：21
- Fabric Loader：0.17.3 或更高
- Fabric API：0.136.1+1.21.8 或更高的 1.21.8 兼容版本
- License：MIT（不覆盖 Minecraft、simMC 或其他第三方内容）
- 源码：https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool
- 问题反馈：https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/issues

## 发布说明要点

- 非官方玩家工具，与 simMC、Mojang、Microsoft 无官方关联。
- 直接读取客户端已经可见的 tooltip，不使用 OCR，不要求服务端安装。
- 不包含网络请求、遥测或更新检查；Issues 按钮只会在玩家点击后打开系统浏览器。
- 不保存完整 tooltip、NBT、服务器地址、玩家名或 UUID；可选容器坐标只保存在本地，服务器范围使用本机加盐哈希。
- 默认按键为主键盘数字行 `0`，可在 Minecraft 原生按键设置中修改。

## 正式上传前检查

1. 红米/Windows 版本不作为 MOD 平台附件；只上传无 `-rc` 后缀的 Fabric JAR。
2. 在真实 simMC 中完成背包、普通箱子、饰品页、ModernUI、返回高亮和重复打开验证。
3. 校验 JAR SHA-256、客户端入口、无联网符号、无服务端入口及唯一只读 Accessor Mixin。
4. 准备 512x512 项目图标、至少三张真实界面截图和简短中英文说明；不得使用未经许可的服务器或玩家素材。
5. Modrinth 依赖项将 Fabric API 标为 required；Fabric Loader 由平台版本元数据约束。
6. CurseForge 文件类型先使用 Beta；实机通过后正式 JAR 使用 Release。
7. 两个平台的版本号、更新日志、依赖范围、源提交和 SHA-256 保持一致。

## 当前候选版转正策略

- RC7 仅作为 GitHub Prerelease 供较大规模内部测试，不标记 Latest；RC1-RC6 继续作为独立开发证据保留。
- 玩家确认当前候选版实机通过后，从同一已验证源码重新生成无 `-rc` 后缀的正式 JAR，使用 `v5-fabric-mc1.21.8` 标签发布；不直接改名复用候选文件。
- 正式 MOD 发布后，仓库和工具组 README 将 Fabric MOD 调整为推荐入口；Windows/Android 网页版 v5 保留为稳定存档和兼容下载，不删除历史 Release。
- 后续功能开发以 MOD 为主。网页版仅处理必要的安全或兼容问题，任何变更仍使用独立新版本号并保留旧版本。
