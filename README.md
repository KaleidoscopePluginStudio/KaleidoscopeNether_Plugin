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
[![QQ 交流群](https://img.shields.io/badge/QQ%E4%BA%A4%E6%B5%81%E7%BE%A4-713747443-12B7F5?style=flat-square&logo=tencentqq&logoColor=white)](https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info)
[![MineBBS](https://img.shields.io/badge/MineBBS-%E5%AE%98%E6%96%B9%E5%8F%91%E5%B8%83%E5%B8%96-FF8F00?style=flat-square)](https://www.minebbs.com/resources/kaleidoscope-nether.19365/)
[![bStats Servers](https://img.shields.io/bstats/servers/36052?style=flat-square&label=Servers&color=1565C0)](https://bstats.org/plugin/bukkit/KaleidoscopeNetherPlugin/36052)
[![bStats Players](https://img.shields.io/bstats/players/36052?style=flat-square&label=Players&color=2E7D32)](https://bstats.org/plugin/bukkit/KaleidoscopeNetherPlugin/36052)

[📦 下载发布版](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) · [🎨 外置资源包 (`external-pack`)](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/tree/external-pack) · [📘 配置与开发手册](docs/CONFIGURATION_GUIDE.md) · [📊 bStats 统计](https://bstats.org/plugin/bukkit/KaleidoscopeNetherPlugin/36052) · [🟠 MineBBS](https://www.minebbs.com/resources/kaleidoscope-nether.19365/) · [💬 QQ 交流群 (713747443)](https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info) · [📖 MC百科](https://www.mcmod.cn/class/23825.html) · [🌐 Modrinth](https://modrinth.com/mod/kaleidoscope-nether)

</div>

---

## 简介

本项目将《森罗物语：下界（Kaleidoscope Nether）》的下界特色食材、异界料理、主题厨具与趣味机制完整迁移至 **Paper / Folia + CraftEngine** 服务端。原版客户端通过服务端资源包即可直接游玩，无需强制安装客户端 Mod；如需原版风格状态效果 HUD、方块注视卡片与热带疾行/幽灵等客户端预测表现，可选安装统一客户端增强模组。

## 核心特性

- **下界特色食材与作物**：引入绯红/诡异洞穴果藤、毒果、灵魂椒与下界生物生肉等食材，拓展下界探索与采集体验。
- **下界主题厨具与摆盘**：内置下界风味炉灶、原始砍刀与 5 道 NBT 品质摆盘料理，无缝接入森罗厨房切配、炒制与炖煮体系。
- **炽烈料理与 6 种专属效果**：完整还原星尘转换、神秘毒药酿造/吹箭筒、烈焰之心抛射爆炸与猩红/诡异/星辰祝福/幽灵/热带疾行/神秘毒素效果。
- **熔岩行者升级与主题玩偶**：支持炽足岩壳铁砧靴子升级，并提供可开关的 13 款下界含水玩偶与实体玩偶。
- **纯服务端开箱即玩**：模型、贴图与交互机制均由服务端资源包统一分发，原版客户端零门槛直连即可畅玩。

## 依赖与安装

| 依赖项 | 类型 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) | **必需前置** | `26.11` | 自定义方块、物品与资源包核心框架 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | **必需前置** | **与本插件同版本** | 森罗物语厨房核心插件，提供共享库 `kaleidoscope-lib` 与厨房基础体系 |
| [KaleidoscopeClientEnhanced_Mod](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) | 可选增强 | MC `1.21–26.3` | 统一 Fabric 客户端增强模组（状态效果 HUD、方块注视卡片与专属动效预测，无需 Fabric API） |

**安装方式（二选一）**：

1. **完整版（推荐，开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) 下载 `KaleidoscopeNetherPlugin-<版本>.jar`（内置 CraftEngine 资源包），放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) 下载 `KaleidoscopeNetherPlugin-<版本>-slim.jar` 与 `KaleidoscopeNetherPlugin-<版本>-resourcepack.zip`，将精简版放入 `plugins/` 并把资源包解压合入 CraftEngine 资源目录。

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

## 进阶文档

- [配置与开发手册（`docs/CONFIGURATION_GUIDE.md`）](docs/CONFIGURATION_GUIDE.md) —— `config.yml`、`/kn` 与 `/knrecipe` 指令权限、目录结构与联装替换、作物/玩偶/摆盘菜行为、武器机制、6 种下界效果、星尘/靴子升级与常见改动指南

## 版权、许可与致谢

- **服务端移植维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **原版模组与版权归属**：[**森罗物语：下界 (Kaleidoscope Nether)**](https://modrinth.com/mod/kaleidoscope-nether) · 作者：`BmtUltra` · [MC百科](https://www.mcmod.cn/class/23825.html)
- **许可协议**：上游模组声明 **`MIT`** 协议，原版美术与设定归原作者 `BmtUltra` 所有，移植与许可声明见 [`pack/licenses/PORT-NOTICE.txt`](pack/licenses/PORT-NOTICE.txt)。
