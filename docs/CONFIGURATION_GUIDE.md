# 📘 森罗物语 · 下界 配置与开发手册

> **服主入口**：[配置字段表、默认值、范围与重载方式](SETTINGS.md) · [本模块作物 ID 与产量设置](SETTINGS.md#planting)。下文保留 CE 行为与配方的详细写法。

> 返回主说明文档：[README.md](../README.md) · 前置核心文档：[森罗厨房配置手册](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin/blob/main/docs/CONFIGURATION_GUIDE.md)

## 基本标识与前置

| 项目 | 说明 |
| --- | --- |
| **包名** | `ict.minesunshineone.nether` |
| **主类** | `ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin` |
| **引导类（Bootstrap）** | `ict.minesunshineone.nether.bootstrap.NetherBootstrap`（负责 `kaleidoscope-lib` ABI 校验与内置数据包注册） |
| **命名空间** | `kaleidoscope_nether:` |
| **纯展示模型命名空间** | `show:kaleidoscope_nether/...` |
| **必需前置** | **CraftEngine `26.11`** + **同版本 `KaleidoscopeCookeryPlugin`**（提供共享库 `net.kaleidoscope:kaleidoscope-lib`，API 等级 `>= 14`） |
| **服务端平台** | Paper / Folia，Minecraft `1.21.1–26.3`，Java 21+ |

> ⚠️ 修改物品 / 方块 / 行为 Key 的命名空间时，CraftEngine 端 `.yml` 与资源包内的模型、贴图、语言 Key 必须同步修改，否则运行时将无法解析对应条目。

### 📦 安装方式与多包联装提示

- **完整版（开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) 下载 `KaleidoscopeNetherPlugin-<版本>.jar`，放入 `plugins/` 重启即可，插件会自动释放并托管 CraftEngine 内容包至 `plugins/CraftEngine/resources/kaleidoscope_nether/`。
- **精简版 + 外置资源包（拆包部署）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/releases) 下载 `KaleidoscopeNetherPlugin-<版本>-slim.jar` 与 `KaleidoscopeNetherPlugin-<版本>-resourcepack.zip`（或取用 [`external-pack`](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin/tree/external-pack) 分支）。`-slim.jar` 仅内置 `configuration/` 与 `compat/` 配置，不含贴图/模型/音频；需将 `*-resourcepack.zip`（内含 `kaleidoscope_nether/resourcepack/` 前缀）直接解压合并至 `plugins/CraftEngine/resources/` 后执行 `/ce reload all`。
- **多包联装方块配额**：同时安装多款森罗系列插件时，建议停服备份后将 `plugins/CraftEngine/config.yml` 中的 `block.serverside-blocks` 调至 `16000` 及以上（已有更高值请勿下调），再冷启动。
- **关键方块自检**：每次 CraftEngine 加载完成后，插件会自动检查 `nether_stove`、`soul_lamb_chop`、`poisonous_fruit`、`twisting_cave_vines` 四个核心方块是否成功注册，缺失时会在控制台输出告警。

---

## ⚙️ `config.yml`、指令与权限

插件主配置文件位于 `plugins/KaleidoscopeNetherPlugin/config.yml`，仅保存少量运行期开关与数值参数，全部物品/方块/配方/战利品与食物效果均托管于 CraftEngine 内容包：

如已自定义过 `loot/source_materials.yml`，请合并 `.new` 中的 `feature_enabled` 条件，否则旧的掉落表不会检查 `chest-loot`。

`features` 是运行时玩法开关，旧配置缺项保持开启，不会改写已有配置文件。修改后执行 `/ce reload all` 或仅重载本插件 `/kn reload`。

```yaml
features:
  ghast-pendant-protection: true  # 佩戴恶魂吊坠时阻止恶魂锁定玩家，不移除已有装备。
  food-effects: true  # 下界食物效果表与灵魂辣椒食用伤害；不改独立药水和原版物品组件。
  farmer-suit-protection: true  # 农夫套装对特殊植物中毒的防护。
  chest-loot: true  # 向堡垒遗迹的疣猪兽棚和藏宝箱追加下界战利品。
  special-plant-worldgen: true  # 新区域生成下界特色植物，不删除已有作物。

star-dust:
  repair-enabled: true      # 是否允许在背包中用星尘右键修复受损装备
  repair-percentage: 25     # 每次修复按最大耐久比例回复的百分比（1~100，向下取整）
  repair-flat: 150          # 在比例回复之外额外叠加的固定耐久值（1~1000，总修复量 = 比例部分 + 固定值）

everlasting-flame-steak:
  enabled: true             # 是否启用不灭烈焰牛排食用与返还机制
  cooldown: 300             # 食用后的冷却时间（单位 tick，合法范围 0..1200）

# 玩偶系列（含 CE 分类、方块、实体和配方）。修改后须完整重启服务器。
# 旧存档已有玩偶时建议先备份并设为 true；关闭不会主动清理存档。
dolls:
  enabled: false
```

> ⚠️ `everlasting-flame-steak.cooldown` 超出 `0..1200` 时重载会抛出校验异常并保留上一份可用配置；`dolls.enabled` 属于启动期快照，修改后必须**完整重启**服务器才会生效（`/kn reload` 不会热切换玩偶注册状态）。

### 指令一览

| 指令 | 权限节点 | 说明 |
| --- | --- | --- |
| `/kn recipes [设备] [页码]` | `kaleidoscope_nether.recipe.browse` | 玩家打开森罗下界配方中心 GUI（或直达指定工坊）；控制台分页输出文本列表 |
| `/knrecipe [设备]` | `kaleidoscope_nether.recipe.browse` | 玩家快捷打开森罗下界配方指南，支持 Tab 补全工坊 ID |
| `/kn status` | 无需特殊权限 | 查看已加载的 `kaleidoscope_nether:` 物品数及 `food_effects` 中尚无提供者的效果列表 |
| `/kn give <玩家> <物品ID> [数量]` | `kaleidoscope_nether.admin` | 向在线玩家发放下界自定义物品（可省略 `kaleidoscope_nether:` 前缀，数量 `1~64`） |
| `/kn reload` | `kaleidoscope_nether.admin` | 重载 `config.yml`（CraftEngine 配方与效果配置请执行 `/ce reload all`） |

### 权限节点

| 权限节点 | 默认值 | 用途 |
| --- | --- | --- |
| `kaleidoscope_nether.recipe.browse` | `op` | 浏览 `/kn recipes` 与 `/knrecipe` 配方界面 |
| `kaleidoscope_nether.admin` | `op` | 执行 `/kn give` 与 `/kn reload` |

---

## 📁 配置目录结构

内容包释放于 `plugins/CraftEngine/resources/kaleidoscope_nether/`，包根的 `pack.yml` 声明固定命名空间 `namespace: kaleidoscope_nether`：

```text
kaleidoscope_nether/
├── pack.yml                                固定 namespace 与版本声明
├── .kaleidoscope-managed.properties        托管文件 SHA-256 索引（升级时自动保留本地改动）
├── configuration/                          ← CraftEngine 实际加载的全部 YAML 配置
│   ├── block/
│   │   ├── dish_blocks.yml                 5 道下界摆盘菜方块定义（联装时由 compat/dish-blocks.yml 替换）
│   │   └── kitchen_blocks.yml              下界炉灶与魂椒方块定义（联装时由 compat/kitchen-blocks.yml 替换）
│   ├── compat/
│   │   └── cookery.yml                     联装厨房时自动安装：标签、砧板/石磨/炒锅/高汤锅与条件配方
│   ├── crop/
│   │   ├── fruit_vines.yml                 缠怨/垂泪洞穴果藤（头/体方块 + 展示物品 + 战利品）
│   │   ├── poisonous_fruit.yml             毒果作物方块（age 0..7 + 展示物品 + 战利品）
│   │   └── soul_pepper.yml                 魂椒各生长阶段展示物品（show:kaleidoscope_nether/soul_pepper/0..7）
│   ├── decoration/
│   │   └── dolls.yml                       13 款下界玩偶方块（doll_0..doll_12，仅 dolls.enabled=true 时安装）
│   ├── effect/
│   │   └── food_effects.yml                全量菜肴/食材自定义效果表（kaleidoscope_nether:food_effects）
│   ├── font/
│   │   └── effect_icons.yml                6 种下界效果的 12px 状态栏字体图标（kaleidoscope_nether:effects）
│   ├── gui/
│   │   └── categories.yml                  CraftEngine 物品浏览器分类目录（foods / others / dolls）
│   ├── item/
│   │   ├── items.yml                       全部 121 项下界物品（联装时由 compat/kitchen-items.yml 替换）
│   │   ├── dish_models.yml                 5 道摆盘菜各口数展示模型（show:kaleidoscope_nether/dish/...）
│   │   ├── kitchen_models.yml              下界炉灶熄灭/点燃展示模型
│   │   └── source_chopping_models.yml      砧板切配火腿展示模型（show:kaleidoscope_nether/chopping_board/ham）
│   ├── loot/
│   │   └── source_materials.yml            猪灵堡垒宝箱、猪灵以物易物与 8 种下界生物死亡掉落表
│   ├── recipe/
│   │   ├── boot_upgrades.yml               铁砧靴子熔岩行者升级表（kaleidoscope_nether:boot_anvil_upgrades）
│   │   ├── conditional_crafting.yml        跨包联动条件合成配方（kaleidoscope_nether:conditional_crafting）
│   │   ├── crafting.yml                    合成、熔炉、烟熏炉、营火、神秘毒药酿造与实体玩偶转换配方
│   │   └── star_dust.yml                   星尘背包右键转换表（kaleidoscope_nether:star_dust）
│   ├── tag/
│   │   └── source_raw_meats.yml            原版/通用生肉物品标签（c:raw_meats）
│   └── worldgen/
│       └── source_plants.yml               下界毒果、缠怨/垂泪洞穴果藤的群系世界生成配置
├── compat/                                 包内联装变体源文件（不直接被 CE 加载，由安装器按环境分发）
│   ├── cookery.yml
│   ├── dish-blocks.yml
│   ├── kitchen-blocks.yml
│   └── kitchen-items.yml
└── resourcepack/                           模型、贴图、音效与语言文件（slim 版需外置解压至此）
    └── assets/kaleidoscope_nether/
        ├── lang/                           en_us.json / zh_cn.json
        ├── models/                         item / block 模型
        ├── sounds/                         自定义音效（lava_roasted_chicken_eat / star_dust_repair）
        └── textures/                       物品、方块、玩偶与 mob_effect 贴图
```

### 🔄 `pack/compat/` 联装替换与升级托管机制

插件通过 `kaleidoscope-lib` 的 `ContentInstaller` 托管释放内容包。检测到 `KaleidoscopeCookeryPlugin` 已安装时（本插件的必需前置），安装器会自动执行以下联装映射：

| 源变体文件（包内） | 写入目标路径 | 联装增补内容 |
| --- | --- | --- |
| `compat/cookery.yml` | `configuration/compat/cookery.yml` | 注入 `item_tags`、`chopping_board_raws`、`accurate_foods`（石磨）、`pot_exact_foods`、`stock_exact_foods`、`conditional_exact_foods` 与 `<1.21.2` 的 `dish_carrier` |
| `compat/kitchen-items.yml` | `configuration/item/items.yml` | 为 5 道摆盘菜挂接 `kaleidoscopecookery:source_dish_item` 放置行为与可摆放 Lore 提示 |
| `compat/kitchen-blocks.yml` | `configuration/block/kitchen_blocks.yml` | 为下界炉灶启用 `kaleidoscopecookery:stove` 行为并加入 `kaleidoscope_nether:soul_pepper` 灵魂椒方块定义 |
| `compat/dish-blocks.yml` | `configuration/block/dish_blocks.yml` | 为 5 道摆盘菜挂载 `kaleidoscopecookery:source_dish` 行为与 `kaleidoscopecookery:source_dish_quality` 品质战利品函数 |

- **本地修改保护**：若服主修改过受托管的 YAML 文件，升级时不会覆盖原文件，而是将新版写入同目录的 `<原文件名>.new`，方便对比合并；已退役的旧默认配置会被备份到 `.retired/` 目录。
- **修改生效方式**：编辑 `configuration/` 下任意 `.yml` 后，在游戏内执行 `/ce reload all` 即可热生效（新增贴图/模型/语言需同步下发资源包）。

---

## 📛 命名规范、🧩 模板与工厂、🏷️ 物品与方块标签

### 命名规范

所有配置 ID 严格遵循 `<命名空间>:<路径>` 格式，仅允许小写字母、数字、下划线、连字符、点与斜杠（`[a-z0-9_.-/]`）：

| 前缀 / 写法 | 用途 | 示例 |
| --- | --- | --- |
| `kaleidoscope_nether:` | 本插件的物品、方块、行为、自定义解析段、附魔与效果 | `kaleidoscope_nether:nether_stove` |
| `show:kaleidoscope_nether/...` | 仅用于实体展示渲染的模型物品（不可被玩家获取） | `show:kaleidoscope_nether/dish/soul_lamb_chop/0` |
| `kaleidoscopecookery:` | 森罗厨房前置提供的行为、物品与效果 | `kaleidoscopecookery:source_dish` |
| `minecraft:` | 原版物品、方块、状态效果、音效与附魔 | `minecraft:soul_soil` |
| `craftengine:<ns>:<id>` | 在 `item_tags` 中引用 CraftEngine 自定义物品 | `craftengine:kaleidoscope_nether:primitive_machete` |
| `#<ns>:<tag>` | 引用物品标签或方块标签 | `#c:raw_meats`、`#minecraft:pickaxes` |

### 🧩 CraftEngine 模板与工厂复用

本插件默认导出的 YAML 以平铺直观结构为主，方便服主直接查找修改；若你需要批量扩写多套菜肴、玩偶或同类方块，完全可以在 `configuration/` 内使用 CraftEngine 原生的 `templates:`（`template:` / `arguments:` / `merges:` / `overrides:` 与 `${__ID__}`）和 `config_factory#<名称>:`（`instances:` + `blueprint:`），与森罗厨房手册中的模板/工厂语法完全通用。

### 🏷️ 物品与方块标签一览

**物品标签（`item_tags`）**：

| 标签 ID | 声明位置 | 成员与用途 |
| --- | --- | --- |
| `c:raw_meats` | `configuration/tag/source_raw_meats.yml` | `ham`、`ham_slice`、`raw_piglin_meat`、`raw_strider_meat`、`minecraft:tropical_fish`；供肉夹馍、麻辣香锅等配方匹配生肉 |
| `kaleidoscopecookery:kitchen_knife` | `configuration/compat/cookery.yml` | 将 `kaleidoscope_nether:primitive_machete` 注册为森罗厨房菜刀，使其可直接用于砧板切菜 |
| `c:raw_pork` / `c:foods/raw_pork` | `configuration/compat/cookery.yml` | 包含 `ham`、`ham_slice`、`raw_piglin_meat`（`c:foods/raw_pork` 嵌套引用 `#c:raw_pork`） |
| `c:foods/cooked_rice` | `configuration/compat/cookery.yml` | `kaleidoscopecookery:cooked_rice`、`farmersdelight:cooked_rice`；用于盖饭类菜肴载体校验 |
| `kaleidoscopecookery:caterpillars` | `configuration/compat/cookery.yml` | 包含 `kaleidoscope_nether:nether_caterpillar` |

**方块标签（方块 `settings.tags`）**：

| 标签 | 适用方块 |
| --- | --- |
| `minecraft:mineable/pickaxe` | `kaleidoscope_nether:nether_stove`（配合 `require_correct_tools: true` 与 `#minecraft:pickaxes`） |
| `minecraft:climbable` | `twisting_cave_vines` / `twisting_cave_vines_plant` / `weeping_cave_vines` / `weeping_cave_vines_plant` |

---

## 🎛️ 方块、作物与行为（behaviors）配置参考

### 🔥 下界炉灶 `kaleidoscope_nether:nether_stove`

位于 `configuration/block/kitchen_blocks.yml`（联装变体），复用森罗厨房炉灶行为，可直接作为炒锅、高汤锅、蒸笼等厨具的热源：

```yaml
blocks:
  kaleidoscope_nether:nether_stove:
    settings:
      item: kaleidoscope_nether:nether_stove
      hardness: 1.5
      resistance: 6
      is_randomly_ticking: true
      require_correct_tools: true
      correct_tools:
        - '#minecraft:pickaxes'
      tags:
        - minecraft:mineable/pickaxe
    behavior:
      type: kaleidoscopecookery:stove
      particle_interval: 20
      particle_count: 1
    states:
      properties:
        facing: { type: 4-direction, default: south }
        lit: { type: boolean, default: false }
```

- `lit=false` 亮度为 `0`，`lit=true` 亮度为 `13`，支持打火石点火与铲子/降雨熄火。

### 🌿 绯红 / 诡异洞穴果藤（`fruit_vines.yml`）

由 `NetherVineBehavior`（继承 `net.kaleidoscope.lib.block.FruitVineBehavior`）驱动，包含两组头/体方块与对应果实放置物品：

| 植物 | 顶部（生长尖端）方块与行为 | 茎体方块与行为 | 生长方向 | 产出与种植果实 | 碰撞箱（16 分制） |
| --- | --- | --- | --- | --- | --- |
| 诡异缠怨果藤 | `kaleidoscope_nether:twisting_cave_vines` | `kaleidoscope_nether:twisting_cave_vines_plant` | 向上（`UP`） | `kaleidoscope_nether:warped_fruit` | `[4, 0, 4, 12, 16, 12]`（无碰撞） |
| 绯红垂泪果藤 | `kaleidoscope_nether:weeping_cave_vines` | `kaleidoscope_nether:weeping_cave_vines_plant` | 向下（`DOWN`） | `kaleidoscope_nether:crimson_fruit` | `[0, 0, 0, 16, 16, 16]`（无碰撞） |

- **方块状态**：头端具 `berries`（boolean）与 `age`（`0..25`），茎体具 `berries`（boolean）；外观使用 `auto_state`（`twisting_vines` / `weeping_vines` 隐藏态）叠加 `entity_renderer`。
- **物品行为**：`warped_fruit` 绑定 `kaleidoscope_nether:twisting_cave_vines`，`crimson_fruit` 绑定 `kaleidoscope_nether:weeping_cave_vines`（均为 `GuardedBlockItemBehavior`）。
- **世界生成**：`worldgen/source_plants.yml` 在 `minecraft:warped_forest` 生成缠怨果藤（每区块尝试 `count: 10`）、在 `minecraft:crimson_forest` 的下界疣块底面生成垂泪果藤（`count: 50`），由 `SourceFeatureDecoration` 自动注入 `VEGETAL_DECORATION` 阶段。

### 🌱 灵魂土作物：毒果 `poisonous_fruit` 与魂椒 `soul_pepper`

由 `SoulCropBehavior` 驱动，均须种植在 `minecraft:soul_soil` 或 `minecraft:soul_sand` 上（通过 CraftEngine `bush_block` 约束底板）：

| 作物方块 ID | 种植种子 / 物品 | 配置文件 | 成熟右键产出 | 特殊交互 |
| --- | --- | --- | --- | --- |
| `kaleidoscope_nether:poisonous_fruit` | `kaleidoscope_nether:poisonous_fruit` | `crop/poisonous_fruit.yml` | 毒果（破坏享时运 `extra: 3`） | 玩家进入方块触发 `mysterious_poison`（持续 180 tick 并叠层；穿全套厨房农夫胸甲+护腿+靴子免疫）；在全下界 5 群系自然生成 |
| `kaleidoscope_nether:soul_pepper` | `kaleidoscopecookery:chili_seed`（厨房辣椒种子种在灵魂沙/土） | `block/kitchen_blocks.yml`（联装） | 魂椒（破坏享时运 `extra: 3`） | 生吃魂椒时通过 `ConsumptionService` 造成 `4.0` 魔法伤害 |

**行为参数与通用规则**：

```yaml
behaviors:
  - type: liquid_flowable_block
  - type: bush_block
    bottom_blocks:
      - minecraft:soul_soil
      - minecraft:soul_sand
  - type: kaleidoscope_nether:poisonous_fruit   # 或 kaleidoscope_nether:soul_pepper
    is_bone_meal_target: true
    bone_meal_age_bonus:
      type: uniform
      min: 2
      max: 5
```

- 生长阶段 `age: 0..7`，碰撞箱高度随阶段变化 `(age + 1) * 2` 像素，原版随机刻每次有 `1/10` 概率生长 1 阶（无光照/湿润开销）。
- 成熟（`age=7`）后空手右键收割：掉落果实并将作物重置至 `age=5`（魂椒右键不会额外掉落辣椒种子）；使用森罗厨房镰刀范围收割（`SoulCropSickleListener` 监听 `SickleHarvestEvent`）会连同种子一并结算并重置至 `age=0`。
- 劫掠兽经过时会遵循 `mobGriefing` 游戏规则破坏作物。

### 🧸 13 款下界主题玩偶（`dolls.yml`）

共 13 款可摆放玩偶方块（`kaleidoscope_nether:doll_0` 至 `doll_12`）与 13 款对应实体玩偶物品（`entity_doll_0` 至 `entity_doll_12`），由 `src/main/resources/dolls.yml` 声明清单并受 `config.yml` 中 `dolls.enabled` 控制：

- **默认关闭**：`dolls.enabled: false` 时，`DollPackFilter` 会在启动释放内容包阶段过滤掉全部玩偶方块、物品、分类与转换配方；设为 `true` 并重启后启用 `DollContent` 完整功能。
- **方块行为与含水状态**：绑定 `kaleidoscope_nether:doll`，状态包含 `facing`（4 方向）与 `waterlogged`（boolean，借 `minecraft:barrier` / `minecraft:barrier[waterlogged=true]` 并配置 `fluid_state: water`），`entity_renderer` 使用 `display_transform: none`。
- **穿戴与转换**：MC `>=1.21.2` 下方块玩偶带有 `minecraft:equippable`（`slot: head`）可戴在头上；与黏液球或黏土球无序合成可转为可投掷/摆放的实体玩偶 `entity_doll_<n>`（绑定 `kaleidoscope_nether:entity_doll`）。

### 🍽️ 5 道下界摆盘菜（NBT 品质持久化）

联装森罗厨房后，`configuration/block/dish_blocks.yml` 为 5 道可摆放盘菜绑定 `kaleidoscopecookery:source_dish` 行为（对应物品绑定 `kaleidoscopecookery:source_dish_item`）：

| 菜肴 ID | 总口数（`bites`） | 每口营养 / 饱食系数 | 满饱可食 | 附带效果（时长 tick） | 非满口破坏退还容器 |
| --- | --- | --- | --- | --- | --- |
| `kaleidoscope_nether:soul_lamb_chop` | `3` | `3` / `0.611` | `false` | `kaleidoscope_nether:ghost`（`4800`） | `minecraft:bowl` |
| `kaleidoscope_nether:braised_pork_rice` | `4` | `5` / `0.611` | `true` | `kaleidoscopecookery:satiated_shield`（`3600`） | `minecraft:bowl` |
| `kaleidoscope_nether:braised_lion_head` | `5` | `4` / `0.8` | `true` | `kaleidoscopecookery:warmth`（`1600`） | `minecraft:bowl` |
| `kaleidoscope_nether:corn_carrot_pork_rib_soup` | `3` | `6` / `0.55` | `true` | `kaleidoscopecookery:satiated_shield`（`3600`） | `minecraft:flower_pot` |
| `kaleidoscope_nether:nether_caterpillar_sashimi` | `3` | `6` / `0.65` | `true` | `kaleidoscopecookery:mustard`（`6000`） | `minecraft:bowl` |

- **NBT 品质保留**：盘菜状态仅保留 `facing` 与 `bites`（无冗余品质方块状态），菜品星级通过方块实体 NBT 存储；当 `bites=0`（未动筷）被破坏时，战利品函数 `kaleidoscopecookery:source_dish_quality` 会将原品质标签完整写回掉落物品的 `kaleidoscopecookery:dish_quality` 字段。

---

## 🔥 装备、武器、机制与食物效果参考

### ⚔️ 核心装备与特殊物品

| 物品 ID | 关键属性与行为机制 |
| --- | --- |
| `kaleidoscope_nether:primitive_machete`（原始砍刀） | `diamond_sword` 基底、耐久 `2031`、基础攻击 `+11.0`、攻速 `-2.4`、附魔值 `15`；内置 `knife.yml` 注册使用 `kaleidoscope_nether:hoglin_tusk` 在铁砧修复；列入 `#kaleidoscopecookery:kitchen_knife` 可切菜并在击杀下界生物时触发额外食材掉落 |
| `kaleidoscope_nether:strider_rock_shell`（炽足岩壳） | 具备防火属性（`>=1.21.2` 用 `damage_resistant: #minecraft:is_fire`，`<1.21.2` 用 `fire_resistant`）；可通过 `recipe/boot_upgrades.yml` 在铁砧为任意不冲突靴子附加 **`kaleidoscope_nether:lava_walker` I（熔岩行者）**，消耗 `1` 个岩壳与 `1` 级经验，行走熔岩面时由 `WalkerEnchantments.Mode.LAVA` 凝结临时落脚点 |
| `kaleidoscope_nether:blowgun`（吹箭筒） | `bow` 基底、耐久 `384`、不可附魔/不可修复；`BlowgunCompat` 挂钩原版 `BowItem`，将满蓄力时间大幅缩短至 **5 tick**（`min(ticks, 5) / 5f`），适合连射毒箭 |
| `kaleidoscope_nether:blaze_heart`（烈焰之心） | 堆叠 `16`、可作 `3000` tick 炉料（`>=26.3` 使用 `minecraft:cooking_fuel`，`<26.3` 使用 `fuel_time`）；绑定物品行为 `kaleidoscope_nether:blaze_heart`（`BlazeHeartBehavior` + `BlazeHeartCompat`），右键投掷带额外重力的抛射物，命中后触发威力 `3.0`、不破坏方块且不点火的爆炸 |
| `kaleidoscope_nether:ghast_pendant`（恶魂吊坠） | `leather_chestplate` 基底（移除耐久与附魔，不可染色）；`GhastPendantListener` 监听胸甲槽变更，穿戴期间恶魂不会锁定该玩家 |
| `kaleidoscope_nether:star_dust`（星尘） | `StarDustListener` 监听背包存储/快捷栏右键（星尘在光标或槽位均可）：优先匹配 `kaleidoscope_nether:star_dust` 转换表（如金苹果→附魔金苹果、骷髅头→凋灵骷髅头、蛋类→嗅探兽蛋、锻造纹饰→下界合金升级模板）；若目标为受损耐久物品且开启 `star-dust.repair-enabled`，则消耗 1 份星尘修复耐久并播放 `kaleidoscope_nether:star_dust_repair` 音效 |
| `kaleidoscope_nether:everlasting_flame_steak`（不灭烈焰牛排） | 绑定物品行为 `kaleidoscope_nether:everlasting_food`（`NetherFoodListener`）；食用后保留物品本身并进入冷却（默认 `300` tick / 15 秒） |
| `kaleidoscope_nether:soul_return_rice`（魂归米）与 `forgetfulness_soup`（忘忧汤） | 由 `NetherFoodListener` 在食用提交后异步传送（兼容 Folia 跨区域）：魂归米传送至玩家**上次死亡位置**；忘忧汤通过 `RespawnCompat` 解析并传送至玩家**重生点**（床/重生锚，无有效重生点时回退至主世界出生点） |
| `kaleidoscope_nether:lava_roasted_chicken`（熔岩烤鸡） | 食用提交后播放 `kaleidoscope_nether:lava_roasted_chicken_eat` 并点燃玩家 `29` 秒 |

### 🧪 神秘毒药与毒雾云（`PoisonPotions` / `PoisonCloudHooks`）

4 件神秘毒药系列物品均通过 `minecraft:potion_contents.custom_name: ict_kaleidoscope_nether_mysterious_poison`（颜色 `9055202`）标识，并在 `recipe/crafting.yml` 注册酿造配方（使用自定义数据组件谓词 `kaleidoscope_nether:base_potion` 精确匹配 `minecraft:awkward` 粗制药水）：

| 物品 ID | 获取途径 | 施加 `kaleidoscope_nether:mysterious_poison` 规则 |
| --- | --- | --- |
| `mysterious_poison_potion` | 粗制药水 + 毒果酿造 | 饮用获得 `1500` tick（75 秒）I 级 |
| `mysterious_poison_splash_potion` | 粗制喷溅 + 毒果，或普通毒药 + 火药 | 半径 4 格内按距离衰减：`ticks = round(1500 * intensity)`（`<=20` tick 忽略），尊重世界 PVP 开关 |
| `mysterious_poison_lingering_potion` | 粗制滞留 + 毒果，或喷溅毒药 + 龙息 | 落地生成紫色滞留毒雾云，`PoisonCloudHooks` 每次作用赋予 `375` tick I 级（尊重 PVP） |
| `mysterious_poison_arrow` | 8 支箭 + 1 瓶滞留毒药合成（产出 8 支） | 命中未中毒目标赋予 `1500` tick I 级；命中已中毒目标则刷新为 `187` tick 并使效果等级 **+1**（上限 255） |

### ✨ 6 种下界自定义状态效果（`NetherEffects` / `NetherEffectRules`）

| 效果 ID | 类别 | 颜色 RGB | 核心机制 |
| --- | --- | --- | --- |
| `kaleidoscope_nether:crimson`（猩红） | 有益 | `#FF0000`（`16711680`） | 攻击伤害倍率 `1.5 + 0.5 × amplifier`；攻击时通过 `DamageArmorHooks`（优先级 `10`）削减目标护甲：`effective = max(0, armor - (armor × 0.3 + 10))` |
| `kaleidoscope_nether:warped`（诡异） | 有益 | `#00FFA2`（`65442`） | 首次获得时清除周围 40 格内所有生物对自己的仇恨，期间生物无法主动锁定玩家；玩家一旦主动伤害任意生物则立即移除此效果 |
| `kaleidoscope_nether:star_blessing`（星辰祝福） | 有益 | `#87CEEB`（`8900331`） | 获得时清除并全程免疫一切原版与自定义有害效果（`EffectCategory.HARMFUL`）；免疫击退；默认保留 `20%` 伤害，与其他已接入的百分比减伤默认取最强一项；每 10 tick 恢复 `2%` 最大生命（减伤、回血、免疫均可调）；获得时授予成就 `kaleidoscope_nether/star_blessing_buff` |
| `kaleidoscope_nether:ghost`（幽灵） | 有益 | `#4A90E2`（`4886754`） | 贴墙（水平碰撞）时归零摔落距离并向上攀升（潜行可悬停不下滑），每 10 tick 伴随灵魂粒子；增强客户端同步通道 `ghost_prediction/self_v1` |
| `kaleidoscope_nether:tropical_strider`（热带疾行） | 有益 | `#CC3300`（`13382400`） | 全程免疫火焰伤害并熄灭着火；在下界维度中按脚下方块摩擦系数通过 `NetherSpeedHook` 获得移速加成（`base = 1 + max(1 - friction, 0) × 0.2`），每 20 tick 站在岩浆块上自动灭火；增强客户端同步通道 `tropical_prediction/tracked_v1` |
| `kaleidoscope_nether:mysterious_poison`（神秘毒素） | 有害 | `#8A2BE2`（`9055202`） | 间隔 `max(20 - amplifier × 3, 5)` tick 造成一次魔法伤害，单次伤害 `max(maxHealth × 0.01 + amplifier × 0.5, 1)` |

### 🍲 食物效果配置 `kaleidoscope_nether:food_effects`（`SourceFoodEffectProfiles`）

所有下界菜肴的食用效果统一配置在 `configuration/effect/food_effects.yml`，使用顶层段 `kaleidoscope_nether:food_effects:`：

```yaml
kaleidoscope_nether:food_effects:
  kaleidoscope_nether:star_stew:
    effects:
      - id: kaleidoscope_nether:star_blessing
        duration: 600        # 单位 tick；原版效果在 source_quality=true 时支持 -1（永久）
        amplifier: 0         # 0..255（0 代表 I 级）
        probability: 1.0     # 0.0..1.0
    declared_effects:        # 供「保鲜」等食物声明查询使用的效果 ID 列表（省略时默认取 effects 中的 id）
      - kaleidoscope_nether:star_blessing
    source_quality: true     # 开启后读取菜肴 NBT 中的 kaleidoscopecookery:dish_quality.quality 缩放时长
```

- **品质倍率**：当 `source_quality: true` 且食物带有 `kaleidoscopecookery:dish_quality`（`quality` 为 `0..3`）时，效果持续时间依次乘以 **`1.2` / `0.9` / `0.6` / `0.3`**（向上/四舍五入且至少保留 1 tick）。
- **热重载安全**：若修改后语法或范围校验失败，解析器会自动保留上一份有效快照并在控制台告警；执行 `/kn status` 可检查是否有引用到未注册的效果提供者。

### 📜 内置附魔与成就数据包（`enchantment-data.zip`）

`NetherBootstrap` 在 Paper 引导阶段自动注册内置数据包 `enchantment-data.zip`，包含：
- **自定义附魔**：`kaleidoscope_nether:lava_walker`（熔岩行者，最大等级 1，仅限靴子 `#minecraft:enchantable/foot_armor`，权重 2，铁砧代价 1）。
- **17 项原版进度成就**（`minecraft:kaleidoscope_nether/*`）：`root`、`eight_cuisines`、`gilded_barbaric_roast`、`gilded_fragment`、`hoglin_tusk`、`hoglin_tusk_braised_meat`、`lava_roasted_chicken`、`nether_agriculturist`、`nether_caterpillar`、`nether_caterpillar_feast`、`soul_return_rice`、`star_blessing_buff`、`star_diet`、`star_dust`、`tusk_knife`、`wither_bone_soup`、`wither_rib`。

### 📖 内嵌菜谱指南（`NetherRecipeGuide`）

通过 `/knrecipe` 或 `/kn recipes` 可打开森罗下界配方中心，自动聚合以下 5 个工坊（也同步接入森罗厨房总食谱中心）：

| 工坊 ID | 显示名称 | 数据来源 |
| --- | --- | --- |
| `star_dust` | 星尘转换 | `configuration/recipe/star_dust.yml`（`kaleidoscope_nether:star_dust`） |
| `boot_anvil` | 铁砧靴子升级 | `configuration/recipe/boot_upgrades.yml`（`kaleidoscope_nether:boot_anvil_upgrades`） |
| `brewing` | 下界酿造 | `configuration/recipe/crafting.yml` 中 `kaleidoscope_nether:` 命名空间的 `brewing` 配方 |
| `conditional_crafting` | 联动条件合成 | `configuration/recipe/conditional_crafting.yml` 中已激活的 `optional/*` 合成配方 |
| `cooking` | 下界熔炼与炙烤 | `configuration/recipe/crafting.yml` 中的熔炉、烟熏炉与营火配方 |

---

## 🛠️ 常见改动怎么做

### 1. 启用 13 款下界玩偶或调整星尘修复 / 不灭牛排冷却

编辑 `plugins/KaleidoscopeNetherPlugin/config.yml`：

```yaml
star-dust:
  repair-enabled: true
  repair-percentage: 35    # 提高至 35% 最大耐久
  repair-flat: 200
everlasting-flame-steak:
  enabled: true
  cooldown: 600            # 调整冷却为 30 秒（600 tick）
dolls:
  enabled: true            # 启用玩偶后需完整重启服务器
```

仅修改星尘与牛排参数时执行 `/kn reload` 即可生效；修改 `dolls.enabled` 后必须完整重启服务器。

### 2. 调整菜肴效果与品质倍率

编辑 `plugins/CraftEngine/resources/kaleidoscope_nether/configuration/effect/food_effects.yml`，找到目标菜肴条目修改 `duration`、`amplifier`、`probability` 或关闭 `source_quality`：

```yaml
kaleidoscope_nether:food_effects:
  kaleidoscope_nether:blaze_soup:
    effects:
      - id: kaleidoscope_nether:tropical_strider
        duration: 6000       # 从 3600 tick（3 分钟）改为 6000 tick（5 分钟）
        amplifier: 0
        probability: 1.0
    declared_effects:
      - kaleidoscope_nether:tropical_strider
    source_quality: true     # 改为 false 则不再按菜品星级缩放时长
```

若该菜肴同时属于 5 道摆盘菜之一，请同步调整 `configuration/block/dish_blocks.yml` 中该方块 `behavior.effects`（控制摆在桌上逐口吃时的效果），然后执行 `/ce reload all`。

### 3. 新增一条星尘背包右键转换配方

编辑 `configuration/recipe/star_dust.yml`（支持直接写物品 ID，或写 `#标签` 搭配单标签时的 `missing-tag-fallback`）：

```yaml
kaleidoscope_nether:star_dust:
  kaleidoscope_nether:custom/blaze_rod_to_heart:
    ingredients:
      - minecraft:blaze_rod
    result: kaleidoscope_nether:blaze_heart
    count: 1
```

保存后执行 `/ce reload all`，新配方将自动生效并出现在 `/knrecipe star_dust` 中（注意同一输入物品不能在两条星尘配方中重复）。

### 4. 调整毒果 / 魂椒掉落或生物战利品

- **毒果 / 魂椒收获掉落**：分别编辑 `configuration/crop/poisonous_fruit.yml` 与 `configuration/block/kitchen_blocks.yml`（联装后魂椒方块所在文件）下的 `loot.pools`，可修改 `apply_bonus` 的 `extra` 或增加额外掉落池。
- **生物与宝箱战利品**：编辑 `configuration/loot/source_materials.yml`，该文件基于 `kaleidoscope_nether:source_loot` 条件/函数，支持按击杀武器（`kind: equipment`）、着火自动烤熟（`operation: smelt`）与抢夺等级（`min_looting` / `operation: looting`）控制掉落，改完执行 `/ce reload all` 生效。

### 5. 调整或新增厨房联装配方（炒锅 / 高汤锅 / 砧板 / 石磨）

联装配方全部位于 `configuration/compat/cookery.yml`：
- 炒锅精确配方写在 `pot_exact_foods:`，高汤锅精确配方写在 `stock_exact_foods:`，依赖其他可选包的配方写在 `conditional_exact_foods:`（可设 `require_available_items: true` 或由标签条件控制）。
- 砧板配方写在 `chopping_board_raws:`，石磨配方写在 `accurate_foods:`（`cook: millstone`）。
- 如需让其他自定义武器也被下界生物掉落池识别为「厨刀」，可同时将其加入 `configuration/compat/cookery.yml` 的 `kaleidoscopecookery:kitchen_knife` 标签与 `configuration/loot/source_materials.yml` 的 `equipment` 列表。

### 6. 新增铁砧靴子升级配方

编辑 `configuration/recipe/boot_upgrades.yml`：

```yaml
kaleidoscope_nether:boot_anvil_upgrades:
  kaleidoscope_nether:custom_boot_upgrade:
    ingredient: kaleidoscope_nether:strider_rock_shell   # 每条配方的 ingredient 必须唯一
    enchantment: kaleidoscope_nether:lava_walker
    level: 1                 # 1..enchant.getMaxLevel()
    experience_cost: 3       # 1..39
    material_cost: 2         # 1..64
```

---

## 🌐 多语言、MC 1.21.1–26.3 版本组件门控与客户端增强

### 🌐 多语言与状态栏图标

- 语言文件位于 `resourcepack/assets/kaleidoscope_nether/lang/`，内置 **`zh_cn.json`** 与 **`en_us.json`**，物品名称与提示通过 CraftEngine `<lang:...>` 动态渲染，随玩家客户端语言自动切换。
- 6 种自定义效果的图标映射位于 `configuration/font/effect_icons.yml`（字体 `kaleidoscope_nether:effects`，高度 `12`，`ascent: 10`，对应贴图 `textures/mob_effect/*.png`）。

### 🧩 MC 1.21.1–26.3 版本组件门控

为了用同一套配置跨版本兼容 `1.21.1` 至 `26.3`，本插件在 YAML 中使用了 CraftEngine 版本条件段：

| 版本守卫 | 作用与注意事项 |
| --- | --- |
| `$$>=26.3` / `$$<26.3` | MC 26.3 起新增 `minecraft:cooking_fuel`（替代旧版 `settings.fuel_time`）与 `minecraft:compostable`（普通食物需显式 `remove_components: [minecraft:compostable]` 避免以苹果为基底误可堆肥）；世界生成 `configured_features` / `placed_features` 与烟熏炉默认时长（200 vs 100）同样按 26.3 分支 |
| `$$>=1.21.5` / `$$<1.21.5` | `1.21.5+` 使用 `minecraft:weapon` 与 `minecraft:tooltip_display.hidden_components`；`<1.21.5` 回退为 `minecraft:hide_additional_tooltip` |
| `$$>=1.21.2` / `$$<1.21.2` | `1.21.2+` 使用 `minecraft:damage_resistant`、`minecraft:enchantable`、`minecraft:equippable` 与 `use_remainder`；`1.21.1` 回退为 `minecraft:fire_resistant` 及 `compat/cookery.yml` 中的 `dish_carrier` 容器退还表 |

> 二次修改带有 `$$>=26.3` / `$$<26.3` 的条目时，请确保对应分支字段保持对称，以免升级或跨版本运行后出现解析报错。

### ✨ 可选客户端增强模组（`KaleidoscopeClientEnhanced_Mod`）

玩家无需安装任何客户端 Mod 即可直连游玩本插件全部功能；若安装可选的开源 Fabric 增强模组 [**KaleidoscopeClientEnhanced_Mod**](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod)（支持 MC `1.21–26.3`，无需 Fabric API），将自动解锁以下客户端原生表现：
- **原版右上角 24×24 状态效果 HUD 与物品栏效果面板**：实时展示全部 6 种下界自定义状态效果的图标与倒计时。
- **热带疾行与幽灵客户端预测**：服务端通过 `tropical_prediction/tracked_v1` 与 `ghost_prediction/self_v1` 频道向增强客户端同步状态，使下界移速加成与幽灵攀墙零拉回、手感更顺滑。

## 分模块物品、配方和效果开关

CE 加载后，本插件目录自动生成三份文件。**优先在本插件目录改，执行 `/ce reload all`**。单独重载本插件的 `config.yml` 不会重新编译 CE 配方或食物表。

| 文件 | 改法 |
| --- | --- |
| `items.yml` | 找到完整物品 ID，把 `craftable` 改为 `false` 禁止新制作；`food-effects: false` 禁用插件食用效果。不会创建原本不存在的配方，不回收库存。 |
| `recipes.yml` | 找到完整配方 ID，把 `true` 改为 `false`，仅限制这条路线。若已有旧版 `recipes:` 工作站配置，原文件保留，开关写入 `recipe-switches.yml`。 |
| `effects.yml` | 每个食品 ID 默认是 `[]`，沿用 CE。需要覆盖时替换成列表，字段为 `effect` 和 `duration-ticks`、`amplifier`、`probability` 中的至少一项；分档表可指定 `quality: 1..6`。支持的状态看条目前注释与原表。 |

本地文件顶层直接写完整 ID，不要加 `items:` 等外层节点。新增 ID 在 CE 重新加载后自动追加，不重排旧项，不清除退役 ID。`items.yml` 旧条目会补齐缺少的开关（默认 `true`），保留原有值和注释。重载遇到非法字段或值时，只保留出错文件上次有效的规则；首次启动没有有效历史时按默认规则处理。删除整份文件会恢复该文件的默认值。不要把旧的全局列表格式直接复制到模块文件。

### 单件物品的七个开关

以下为格式示例，实际使用时修改已生成的对应 ID，不要重复添加同名条目：

```yaml
example:food:
  enabled: true          # 整件物品的插件功能总开关
  craftable: true        # 新制作，不影响库存
  usable: true           # 手持右键使用，也控制下面的食用、放置、主动能力
  consumable: true       # 允许食用或饮用
  placeable: true        # 允许玩家放置方块、家具和已接入的摆盘
  food-effects: true     # 插件食用效果，不改原版食物组件
  special-effects: true  # 已接入的额外能力，不等同于食用效果表
```

所有字段默认 `true`。只禁制作时改 `craftable`；允许摆放但不准食用时只关 `consumable`；保留饮食和摆放、仅关闭额外能力时改 `special-effects`。`enabled: false` 同时关闭制作、右键、食用、摆放和插件效果，**不会**注销 CE 的 ID、清空库存、删除世界内已有方块或移除玩家已有状态。取回已有成品不属于新制作。通用开关不拦截第三方直接改世界、命令发放、原版装备属性、普通近战或全部自动化；没有对应能力的物品不会因为 `true` 得到新玩法。

`special-effects` 只对使用了共享判定的特殊机制生效，例如包子投掷、烤串特殊被动、酒品溅射、玩偶投掷。已放置的容器与设备继续按各自规则处理库存与取回。`usable: false` 不会自动禁止新制作；不需要两个功能时请同时关闭 `craftable` 或使用 `enabled: false`。全局 `gameplay.yml` 的 `items` 列表也支持相同七项，但仍使用 `- id: ...` 列表格式。修改后执行 `/ce reload all`。

厨房 `gameplay.yml` 中已有的全局配置不需要迁移。任一禁令都生效，`true` 不会重新开启另一个文件已禁止的功能。效果先匹配精确品质，再匹配无档位；完全相同的目标以全局覆盖为准。原料、产量、加工时间、原版食用组件和新增状态仍在 CE 修改。

## 单件物品能否制作、效果与本模块参数

在厨房插件的 `plugins/KaleidoscopeCookeryPlugin/gameplay.yml` 中，`items` 按完整物品 ID 设置 `craftable: false` 或 `food-effects: false`。只关某条路线用 `crafting.disabled-recipes`，按产物禁用用 `crafting.disabled-results`。`effects.overrides` 可按物品和已有状态覆盖时长、等级、概率，详见厨房配置手册。禁用制作不删除已有物品，也不限制管理员发放。修改后执行 `/ce reload all`。

以下是本插件 `config.yml` 中的默认参数。已有文件缺项时使用默认值；请合并到原有同名段，不要重复顶层键。一般修改后执行 `/ce reload all`。

```yaml
soul-pepper:
  damage: 4.0
lava-roasted-chicken:
  fire-seconds: 29
star-blessing:
  damage-multiplier: 0.2    # 0~1，保留的受击伤害比例
  heal-interval-ticks: 10   # 1~72000 tick
  heal-fraction: 0.02       # 0~1，单次按最大生命回复的比例
  negative-immunity: true
  knockback-immunity: true
```

灵魂辣椒的额外伤害、岩浆烤鸡的着火秒数以及星之祝福的减伤/回血/免疫开关均支持 `/kn reload` 或 `/ce reload all` 热更新。
