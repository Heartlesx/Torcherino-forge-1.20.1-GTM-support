# Torcherino — GregTech 特供版（Forge 1.20.1）

[Torcherino](https://github.com/LukeGrahamLandry/Torcherino) 的非官方修改版，由 **Extra_RawStyle** 维护。
支持 GregTech 机器（GTCEu / GregTech Modern）加速。普通加工配方保持原有耗电，算力配方按额外推进的步数扣电。

> **非官方版本（unofficial fork）**：本仓库与原作者无隶属关系，也未经其背书。
> 本项目按 **GNU Lesser General Public License v3（LGPL-3.0）** 发布，许可证全文见 [LICENSE](LICENSE)。
> 原作者的版权与许可证声明全部保留。

## 修改声明

| 项目 | 内容 |
|---|---|
| 修改者 | Extra_RawStyle |
| 基于 | [LukeGrahamLandry/Torcherino](https://github.com/LukeGrahamLandry/Torcherino) 1.20.1 分支 |
| 首次修改 | 2026-08-11 |
| 最近更新 | 2026-12-31（20.2.5） |

主要改动：

1. **GT 兼容层**（`torcherino/compat/GTCEuCompat.java`）：加速 GT 普通加工机器时只推进配方进度，EU 消耗保持 1x；发电机燃料消耗保持 1x；流体钻机退还额外 EU。
2. **范围自定义**（20.1.x）：设置界面可独立调整速度与 X / Z / Y 范围；潜行右键显示范围框 5 秒。
3. **定向加速**（20.2.x）：新增三档定向火把与「加速目标选择工具」，只加速手动选中的方块。
4. **GT 大单优化与线框透视修复**（20.2.3-test.1～test.8）：大型组装厂、大型固化阵列、大型转底炉在单次配方搜索内跳过同一配方对象的重复失败匹配；修复选择工具按住 Shift 与潜行范围框线框不能稳定隔墙显示的问题。

完整改动见本仓库的提交记录。

## 功能

### GT 兼容（可选）

| 对象 | 行为 |
|---|---|
| GT 普通加工机器（耗电） | 配方进度按速度倍率推进，EU 消耗保持 1x |
| 算力配方（GTCEu 7.4.1，totalCWU） | 达到最低算力要求后，按实际获得的算力加速。额外进度耗电，不额外消耗算力 |
| GT 发电机 | 燃料消耗保持 1x，发电按速度倍率提升 |
| 大型流体钻机 | 保留自身行为，额外 tick 多扣的 EU 退还 → 净消耗 1x |
| 锅炉 / 研究站等自定义逻辑机器 | 保持原版加速行为（完整 tick 加速） |
| 非 GT 方块 | 不受影响 |
| 未安装 GTCEu / GTM | 完全退回原版行为（软依赖） |

### 加速火把

- 三档：加速火把、压缩加速火把、二重压缩加速火把，沿用原版配方
- 右键打开设置界面：速度、X / Z / Y 范围、红石模式
- 潜行右键：显示当前范围框，5 秒后消失

### 定向加速火把

**[定向火把使用说明（1.20.1 与 1.12.2）](DIRECTED.md)** · [1.12.2 源码与构建说明](https://github.com/Heartlesx/Torcherino-forge-1.20.1-GTM-support/tree/1.12.2-gtce)

快速上手：主手拿选择工具，潜行右键关联火把 → 潜行右键选目标 → 松开潜行键和批量键，右键原火把推送 → 空手右键调高速度并关闭界面。

- 三档：定向 / 压缩定向 / 二重压缩定向，速度上限 400% / 3600% / 32400%
- 只加速选中的方块，同维度、每轴半径 64 格
- 初始速度 0%，用「加速目标选择工具」绑定目标
- 选择工具：潜行右键单选；批量键（默认左 Ctrl）一次最多选 64 个六面相邻、同种方块；按住 Shift 时目标线框可隔墙透视
- 管理界面：查看 / 搜索 / 翻页 / 移除 / 清空
- 定向火把与选择工具**无配方**，仅创造模式获取

## 安装

1. Minecraft 1.20.1 + Forge 47.x
2. 把 `dist/Torcherino-forge-1.20.1-20.2.5.jar` 放进 `mods/`，启动游戏前确认只保留这一个 Torcherino 版本。
3. **不要**和原版 Torcherino 同时安装（modid 相同，均为 `torcherino`）
4. GTCEu / GTM 为可选依赖；客户端与服务端都要安装本模组

## 下载

见 [`dist/`](dist/) 目录。

## 构建

需要 JDK 17：

```bash
./gradlew :Forge:build
```

产物在 `Forge/build/libs/`。

## 配置

Edit `minecraft/config/sci4me/Torcherino.cfg`. Defaults will be generated on first load. Settings are applied to all worlds.
Settings should be the same on the client and server as they are not synced.

- `random_tick_rate` (int): additional multiplier on random block tick rate caused by torcherinos
- `log_placement` (bool): whether to log when torcherinos are placed in the world. useful for server admins tracking down lag
- `blacklisted_blocks` (list): identifiers of blocks that should not be sped up
- `blacklisted_blockentities` (list): identifiers of block entities that should not be sped up
- `online_mode` (string): When set to ONLINE, Torcherinos only run its owner is currently online. If set to RESTART then Torcherinos will run for anyone who has logged in since the server started. Any value allows them to run whenever their chunk is loaded.
- `tiers` (list): additional tiers of torcherino to register.
- `config/torcherino-recipe.toml`（可选 GT 配方重复匹配优化）：默认 `enableGTRecipeOptimization = true`；改为 `false` 并完全重启即可关闭，用于回退对照。

## 环境

- 在 ATM9、Monifactory、Sky of Grind 上实测可用
- GT 兼容层在 GTCEu / GregTech Modern 7.4.1 上验证

## 已知限制

- 只维护 Forge；仓库里的 Fabric 模块保留，但**不含 GT 兼容**（GTCEu / GTM 只有 Forge 版）
- 定向火把的目标列表保存在方块实体中，火把被挖掉后不保留
- 新界面沿用 Minecraft 原版控件风格，未做美化

## 协议与致谢

- 原版 Torcherino：Moze_Intel、sci4me、NinjaPhenix、LukeGrahamLandry
- 本修改版：Extra_RawStyle
- 原版与修改版均按 **LGPL-3.0** 发布
- 分发本模组时须同时提供源码（本仓库），并保留 LICENSE 与原作者署名
