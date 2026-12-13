# Torcherino 1.12.2 - GTCE 支持版

加速火把的 GregTech Community Edition 支持分支：可以加速 GTCE 机器，但**不会因为额外 tick 导致机器跳电**；
并额外提供**可自定义的加速范围 + 设置界面 + 世界内范围方框**。

- 原版加速火把：额外 tick 会让机器以 ×(1+速度) 的倍率消耗 EU，电网瞬间被抽干（跳电）
- 本版本：加工机器 EU 消耗保持 1x，发电机燃料消耗保持 1x，真正做到"只加速、不多耗"

## 8.0.0 新增定向加速

**[定向火把使用说明（1.12.2 与 1.20.1）](DIRECTED.md)** · [1.20.1 分支](https://github.com/Heartlesx/Torcherino-forge-1.20.1-GTM-support/tree/main)

三档定向火把只加速你提交的坐标。旧火把保持原样，不会自动转换。下方范围设置说明针对普通火把。

## 特性

### 1. GTCE 兼容（不额外耗电）

| 对象 | 行为 |
|---|---|
| GTCE 加工机器（耗电） | 配方进度 ×(1+速度倍率)，EU 消耗保持 1x |
| GTCE 发电机 | 燃料消耗保持 1x，发电 ×(1+速度倍率)，额外电力立即送入电网 |
| 大型流体钻机（`FluidDrillLogic`） | 保留其自身行为，额外 tick 多扣的 EU 退还 → 净消耗 1x |
| 锅炉 / 研究站等自定义逻辑机器 | 保持原版加速火把行为（完整 tick 加速） |
| 非 GTCE 方块 | 完全不受影响 |
| 未安装 GTCE | 完全退回原版行为（GTCE 为可选依赖） |

### 2. 自定义范围 / 设置界面 / 范围方框

- **普通右键**火把 → 打开设置界面（原版菜单风格）：X / Z / Y 三轴独立（边长恒为奇数）+ 速度档（0 = 停止）
- **潜行右键** → 世界内显示该火把范围：绿色线框 + 最底层淡绿半透明面，**穿透方块可见**，5 秒后消失
- 原版做不到的形状现在可以设：例如 `9x1x5`、`5x3x7`（原版 X/Z 恒为正方形、Y 恒 3 层）
- 只有**被调整过**的火把才写独立存档数据（`WorldSavedData`，每维度一份）；
  未调整过的旧存档火把完全走原版逻辑 → 升级不影响已有存档，装回旧 jar 也不会读到异常值
- 新放置或切到停止档的火把，界面初值取最小形状 1x1x1；重新放置会作废该坐标的旧设置（拆掉即忘）
- 上限默认 = 原版上限，可在 `config/sci4me/Torcherino.cfg` 的 `[ranges]` 放开：
  `rangeLimitXZ`（默认 4 → 9x3x9）、`rangeLimitY`（默认 1 → 3 层）；服务端按同一上限校验客户端提交
- 注意：速度档入口从 `Shift+右键` 移到界面里；"停止"仍可用速度档 0

## 安装 8.0.0

使用 Minecraft 1.12.2 + Forge 14.23.5.2860。先备份世界并退出游戏，将旧版 Torcherino 的 `.jar` 改为 `.jar.disabled`，再把构建得到的 `Torcherino-1.12.2-8.0.0-directed-GT特供.jar` 放入 `mods/`。联机时客户端和服务端使用同一版本。

**此分支的 `dist/` 中 7.6-gt1 是历史验收基准，不含定向功能。** `patch/` 仅供旧版回退参考。8.0.0 的源码、资源、离线测试和构建脚本位于 [source/](source/)。

## 从源码构建

Windows PowerShell 5.1，JDK 17（`JAVA_HOME` 指向 JDK 根目录），Python 3.9+（命令 `python`）。在仓库根目录新建 `libs/`，自行准备以下依赖：

- `forge-1.12.2-14.23.5.2860-srg.jar`（含 Minecraft 和 Forge 的 SRG 映射类，不是安装器）
- `netty-buffer-4.1.82.Final.jar`、`netty-common-4.1.82.Final.jar`
- `guava-21.0.jar`、`lwjgl-2.9.4-nightly-20150209.jar`、`gson-2.8.0.jar`、`log4j-api-2.8.1.jar`

在仓库根目录执行：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\source\build.ps1
```

`javac --release 8` 编译完整源码，不再注入字节码。脚本运行 GTCE、范围、旧档和定向测试，再用 `dist/` 中原有的 7.6-gt1 包验证兼容性。看到 `BUILD OK` 后在 `out/` 取包。离线检查不替代游戏实测。

## 已验证环境

- GT Lite 整合包（gtlitecore 用 Mixin 覆盖了发电机逻辑，已兼容）
- GTCE `gregtech-1.12.2-master-#2901`
- 离线测试：GTCE 兼容 50 项、范围 30 项、旧档读写、定向坐标与网络分片

## 已知限制

- 设置界面目前是原版控件风格（未做美化）
- 范围方框的线宽依赖显卡驱动（部分驱动会强制成 1px）；颜色与显示时长目前写死
- 速度档只能在界面里调（不再占用 Shift+右键）

## 修改声明与协议

- 本项目是 Torcherino 的修改版（GTCE 特供），由 **Extra_RawStyle** 维护，基于 Moze_Intel、sci4me、NinjaPhenix1 的原版。
- 原版与修改版均按 GNU Lesser General Public License v3（LGPL-3.0）发布，许可证全文见 `LICENSE`。
- 分发本 jar 时须同时提供本仓库源码（`source/` 目录及构建脚本），并保留原作者署名。

## 致谢

- 原版 Torcherino 作者：Moze_Intel、sci4me、NinjaPhenix1
- 8.0.0 基于原版 7.6 的反编译源码及本项目的 GTCE、范围与定向功能修改。
