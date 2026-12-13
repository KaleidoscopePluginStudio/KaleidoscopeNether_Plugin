<div align="center">

<img src="docs/assets/banner.jpg" width="780" alt="森罗物语 · 下界 展示图" />

# 🌋 森罗物语 · 下界（Kaleidoscope Nether）

**基于 [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) 的 Minecraft Java 服务端移植插件**

[![CI & Release](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/actions/workflows/ci-release.yml/badge.svg)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/actions/workflows/ci-release.yml)
[![Release](https://img.shields.io/github/v/release/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin?style=flat-square&label=Release)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1--26.3-4CAF50?style=flat-square)
![Platform](https://img.shields.io/badge/Paper%20%7C%20Folia-Java%2021-EF6C00?style=flat-square)
![CraftEngine](https://img.shields.io/badge/CraftEngine-26.11-4C8BF5?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

[📦 下载发布版](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) · [🎨 外置资源包 (`external-pack`)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/tree/external-pack) · [📖 MC百科](https://www.mcmod.cn/class/23825.html) · [🌐 Modrinth](https://modrinth.com/mod/kaleidoscope-nether)

</div>

---

## 简介

本项目将《森罗物语：下界（Kaleidoscope Nether）》的下界特色食材、异界料理、主题厨具与趣味机制完整迁移至 **Paper / Folia + CraftEngine** 服务端。原版客户端通过服务端资源包即可直接游玩，无需强制安装客户端 Mod；如需原版风格状态效果 HUD、方块注视卡片与熔岩畅游/热带疾行等客户端预测表现，可选安装统一客户端增强模组。

## 核心特性

- **下界特色食材与作物**：引入绯红/诡异藤蔓果、毒果、灵魂椒与下界生物生肉等食材，拓展下界探索与采集体验。
- **下界主题厨具与摆盘**：内置下界风味炉灶、专用砧板与摆盘料理方块，无缝接入森罗厨房的切配、炒制与炖煮体系。
- **炽烈料理与风味效果**：完整还原多道下界菜肴与星尘合成配方，附带热带动效、熔岩互动等专属美食状态效果。
- **靴子强化与趣味收藏**：支持特色靴子升级联动，并保留原作主题下界玩偶与装饰方块，丰富下界生存玩法。
- **纯服务端开箱即玩**：模型、贴图与交互机制均由服务端资源包统一分发，原版客户端零门槛直连即可畅玩。

## 依赖与安装

| 依赖项 | 类型 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) | **必需前置** | `26.11` | 自定义方块、物品与资源包核心框架 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | **必需前置** | **与本插件同版本** | 森罗物语厨房核心插件，提供共享库 `kaleidoscope-lib` 与厨房基础体系 |
| [KaleidoscopeClientEnhanced_Mod](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) | 可选增强 | MC `1.21–26.3` | 统一 Fabric 客户端增强模组（状态效果 HUD、方块注视卡片与专属动效预测，无需 Fabric API） |

**安装方式（二选一）**：

1. **完整版（推荐，开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) 下载 `KaleidoscopeNetherPlugin-<版本>.jar`（内置 CraftEngine 资源包），放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：下载 `KaleidoscopeNetherPlugin-<版本>-slim.jar`，并从 [`external-pack`](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/tree/external-pack) 分支获取对应版本资源包合入 CraftEngine 资源目录。

> 多款森罗插件联装时，建议在 `plugins/CraftEngine/config.yml` 中将 `block.serverside-blocks` 调至 `16000` 及以上并冷启动（已有更高值请勿下调）。

## 版本与构建

- **运行要求**：Minecraft **`1.21.1–26.3`**（Paper / Folia）、Java **21+**（构建使用 **JDK 25**，统一输出 Java 21 字节码）。
- **对标上游版本**：`Kaleidoscope Nether` **`1.1.4`**（`1.1.4-neoforge+mc1.21.1` 官方正式版）。
- **本地构建**：
  ```sh
  ./gradlew build -PserverDir=/path/to/initialized-26.3-server
  ```
  - Windows 请使用 `gradlew.bat`，构建产物位于 `build/libs/`；传入 `-PincludeResourcePack=false` 可构建不含资源包的精简版 JAR。
  - 独立构建前需在本地 Maven 仓库安装同版本 `net.kaleidoscope:kaleidoscope-lib` 与 `net.kaleidoscope:kaleidoscope-cookery`。

## 版权、许可与致谢

- **服务端移植维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **原版模组与版权归属**：[**森罗物语：下界 (Kaleidoscope Nether)**](https://modrinth.com/mod/kaleidoscope-nether) · 作者：`BmtUltra` · [MC百科](https://www.mcmod.cn/class/23825.html)
- **许可协议**：上游模组声明 **`MIT`** 协议，原版美术与设定归原作者 `BmtUltra` 所有，移植与许可声明见 [`pack/licenses/PORT-NOTICE.txt`](pack/licenses/PORT-NOTICE.txt)。
