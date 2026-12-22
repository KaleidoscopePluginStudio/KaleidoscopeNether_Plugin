# 下界 · 服主配置字段表

[返回首页](../README.md) · [默认 config.yml](../src/main/resources/config.yml) · [CE 内容、配方、权限与开发手册](CONFIGURATION_GUIDE.md)

编辑 **`plugins/KaleidoscopeNetherPlugin/config.yml`**。表中点号表示 YAML 层级，例如 `features.food-effects` 是 `features:` 下的 `food-effects:`，不是带点号的键。布尔值写 `true` 或 `false`，不要加引号。20 tick 约为 1 秒。

这份说明对应共享库 **API 14** 的 `26.12.20` 同版本更新（本模块要求共享库 `API >= 14`）。首次升级请停服备份，配套更换核心和所用附属，完整重启。旧版同名文件不保证包含种植配置。日常修改执行 `/ce reload all` 并等待工作流完成；表中注明重启的设置除外。只改本模块一般玩法参数也可用 `/kn reload`，它不能重新编译 CE 内容或厨房的全局规则。旧配置不会自动补齐所有新键；缺项可对照上方默认文件手动合并。

**只想调产量？** 请改厨房目录的 [crops.yml](#planting)，不是本模块的 CE 模型或配方文件。

**全系列附魔开关**：厨房 `plugins/KaleidoscopeCookeryPlugin/config.yml` 中的 `features.custom-enchantments` 默认开启，需完整重启。关闭后停用熔岩行者的铁砧升级与行走能力。已有附魔数据保留。

如需只关这一项，在 `plugins/KaleidoscopeCookeryPlugin/enchantments.yml` 中设 `kaleidoscope_nether:lava_walker: false`（停止铁砧升级和行走能力，不影响原版靴子附魔），完整重启生效。

## config.yml 逐项说明

### 玩法开关

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `features.ghast-pendant-protection` | `true` | 布尔 | 佩戴恶魂吊坠时阻止恶魂锁定玩家，不移除已有装备。 |
| `features.food-effects` | `true` | 布尔 | 下界食物效果表与灵魂辣椒食用伤害；不改独立药水和原版物品组件。 |
| `features.farmer-suit-protection` | `true` | 布尔 | 农夫套装对特殊植物中毒的防护。 |
| `features.chest-loot` | `true` | 布尔 | 向堡垒遗迹的疣猪兽棚和藏宝箱追加下界战利品。 |
| `features.special-plant-worldgen` | `true` | 布尔 | 新区域生成下界特色植物，不删除已有作物。 |

### `star-dust`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `star-dust.repair-enabled` | `true` | 布尔 | 允许星尘修复有耐久损耗的物品。转换配方优先；关掉修复不删除转换表。 |
| `star-dust.repair-percentage` | `25` | 整数 1～100 | 按目标最大耐久计算的修复百分数，向下取整。 |
| `star-dust.repair-flat` | `150` | 整数 1～1000 | 在百分比修复之外再加的固定耐久，最多修至全满。 |

### `everlasting-flame-steak`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `everlasting-flame-steak.enabled` | `true` | 布尔 | 启用不灭烈焰牛排食用行为。 |
| `everlasting-flame-steak.cooldown` | `300` | 整数 0～1200 tick | 牛排再次使用前的冷却，300 约 15 秒。 |

### `dolls`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `dolls.enabled` | `false` | 布尔 | 注册玩偶相关分类、物品、方块和实体。旧世界先备份，保留原有启用状态；改后完整重启，关闭不会删除存档。 |

### 统计与版本提示

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `metrics.enabled` | `true` | 布尔 | 是否在启用插件时启动 bStats 匿名统计。改后重启。 |
| `update-checker.enabled` | `true` | 布尔 | 是否参加异步版本检查；厨房关闭时所有模块停止统一检查，不会自动下载或安装。改后重启。 |
| `update-checker.notify-op` | `true` | 布尔 | 是否向 OP 或拥有 `kaleidoscope.update.notify` 权限的玩家提示更新；同时受厨房通知开关约束。改后重启。 |

### `soul-pepper`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `soul-pepper.damage` | `4.0` | 数值 0～1000000 | 食用魂椒的伤害点数。还受 `features.food-effects` 限制。 |

### `lava-roasted-chicken`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `lava-roasted-chicken.fire-seconds` | `29` | 数值 0～3600 秒 | 熔岩烤鸡相关着火时长，不是 tick。 |

### `star-blessing`

| 字段路径 | 出厂值 | 类型或范围 | 作用与限制 |
|---|---|---|---|
| `star-blessing.damage-multiplier` | `0.2` | 数值 0～1 | 星之祝福生效时保留的伤害比例（`0.2` 即保留 20%、减免 80%）。 |
| `star-blessing.heal-interval-ticks` | `10` | 整数 1～72000 tick | 星之祝福周期回复间隔。 |
| `star-blessing.heal-fraction` | `0.02` | 数值 0～1 | 每次按最大生命回复的比例（`0.02` 即 2%，`0` 关闭回血）。 |
| `star-blessing.negative-immunity` | `true` | 布尔 | 是否持续清除并免疫有害状态（关闭不会补回已清除的状态）。 |
| `star-blessing.knockback-immunity` | `true` | 布尔 | 是否免疫受击击退。 |

## 命令与权限速查

| 命令 / 权限节点 | 默认归属 | 说明 |
|---|---|---|
| `/kn status` | 所有玩家 / 控制台 | 查看本模块物品数、未找到提供者的效果列表与下界作物状态。 |
| `/kn recipes [设备] [页码]` · `/knrecipe [设备]` | OP | 打开下界配方中心（需 `kaleidoscope_nether.recipe.browse` 或未显式拒绝时的 `kaleidoscopecookery.recipe.browse.all`）。 |
| `/kn reload` · `/kn give <玩家> <物品ID> [数量]` | OP | 重载 `config.yml` 或发放本模块物品。 |
| `kaleidoscope_nether.admin` | OP | 允许执行 `/kn reload`、`/kn give` 及查看缺失原料详情。 |
| `kaleidoscope_nether.recipe.browse` | OP | 允许浏览本模块配方界面。 |
| `kaleidoscope.update.notify` | OP | 登录时接收本模块更新提醒。 |

## 星尘修复与内置清单

星尘先匹配转换配方，否则尝试修复。修复量 = 向下取整（最大耐久 × `repair-percentage` ÷ 100）+ `repair-flat`，不超过当前损耗。例如最大耐久 1000 的物品，默认最多恢复 400 点。材料转换请改 CE 的 `recipe/star_dust.yml`。`knife.yml` 的 `knife-repair.item` / `ingredient` 与 `dolls.yml` 的 `blocks` / `extra-assets` 从 JAR 读取，放同名文件到插件目录不会覆盖它们。

## 逐件调整：三个自动生成的文件

首次加载 CraftEngine 后在本插件目录生成。顶层直接写完整 ID，不要加 `items:`、`recipes:` 或 `effects:`。改完执行 `/ce reload all`。新条目会补齐，原有值、注释和退役 ID 保留；本地存在旧结构 `recipes.yml` 时，开关表改用 `recipe-switches.yml`。不要重复声明同名键。

| 文件 / 字段 | 默认 | 改动范围 |
|---|---|---|
| `items.yml` → `enabled` | `true` | 单件总开关。关闭会限制制作、主动使用及表内效果，不清理库存、不注销物品。 |
| `craftable` | `true` | 是否允许新制作该产物，不改变管理员发放、既有库存或取回已完成的产物。 |
| `usable` | `true` | 右键使用的上级开关，关闭时也禁止食用、放置及已接入的主动能力。 |
| `consumable` | `true` | 只开关食用或饮用。 |
| `placeable` | `true` | 只开关放置方块、家具和已接入的摆盘。 |
| `food-effects` | `true` | 控制插件发放的食物效果，不移除基础营养、容器返还或原版物品组件。 |
| `special-effects` | `true` | 已接入的额外能力；没有此能力的物品不会因此新增能力。 |
| `recipes.yml` → `<配方ID>` | `true` | 布尔值。`false` 仅禁一条制作路线，不是禁整个产物。 |
| `effects.yml` → `<物品ID>` | `[]` | 效果覆盖列表；空列表沿用原表，并非禁用。 |

`effects.yml` 的每行覆盖写在目标物品下面：`effect` 是必填的已有状态 ID；`quality` 可选，仅分档表使用 1～6。`duration-ticks`（1～20000000）、`amplifier`（0～255，0 为 I 级）、`probability`（0～1）至少填一个。这里**不写** `item`。同一物品、效果和档位不要重复；精确档整条优先于无档项。修改已有表项不会新增状态机制。

```yaml
# items.yml：只禁制作，保留已有物品的使用；保留同 ID 下其他现有字段。
kaleidoscope_nether:soul_pepper:
  craftable: false
```

出现禁令时，模块、物品和全局中任一处的禁止都会生效，其他位置的 `true` 不能绕过。全局规则位于 `plugins/KaleidoscopeCookeryPlugin/gameplay.yml`，同一目标同一档位的全局效果覆盖优先。文件校验失败时保留该文件上次有效的规则，首次无历史时用默认值。

<a id="planting"></a>

## 种植与采收：厨房目录的 crops.yml

全服共用 `plugins/KaleidoscopeCookeryPlugin/crops.yml`。下表是本模块自动补齐的**方块 ID**。只需把已有行的 `{}` 替换为对应设置；不必复制整份默认值。详见[所有字段、计算顺序与数值范围](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin/blob/main/docs/CROPS.md)。

| 作物 | `crops` 下的键 | 成品 | 独立种子或返还物 | 可重置阶段 |
|---|---|---|---|---|
| 灵魂辣椒 | `kaleidoscope_nether:soul_pepper` | `kaleidoscope_nether:soul_pepper` | `kaleidoscopecookery:chili_seed` | 0～6 |
| 毒果 | `kaleidoscope_nether:poisonous_fruit` | `kaleidoscope_nether:poisonous_fruit` | — | 0～6 |
| 诡异果藤 | `kaleidoscope_nether:twisting_cave_vines`；同时管理 `kaleidoscope_nether:twisting_cave_vines_plant` | `kaleidoscope_nether:warped_fruit` | — | 不适用 |
| 绯红果藤 | `kaleidoscope_nether:weeping_cave_vines`；同时管理 `kaleidoscope_nether:weeping_cave_vines_plant` | `kaleidoscope_nether:crimson_fruit` | — | 不适用 |

魂椒的独立种子是厨房辣椒种子；手采默认过滤种子，镰刀保留。毒果兼作种植物，走成品倍率。两种果藤使用藤头 ID 控制整株，普通藤蔓材料不随果实翻倍。

`defaults` 提供全局初值，单个 ID 逐字段覆盖。`growth-multiplier` 控制自然生长；`yield-multiplier`、`seed-multiplier` 分别控制成品与独立种子。`right-click`、`break`、`sickle` 可再分途径乘一次，默认倍率均为 1。小数部分按概率补 1；将数量调为 0 仍会完成采收。要阻止采收，请关 `right-click-harvest` 或 `sickle-harvest`。

例如，只让灵魂辣椒自然生长速度降为 80%，不改变单次收获量：

```yaml
crops:
  kaleidoscope_nether:soul_pepper:
    growth-multiplier: 0.8
```

跨模块制作与效果控制请查看[厨房全局参数说明](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin/blob/main/docs/SETTINGS.md)。

## 修改原料、配方和资源

CE 内容目录：`plugins/CraftEngine/resources/kaleidoscope_nether/configuration/`。常用入口：`recipe/star_dust.yml`、`recipe/boot_upgrades.yml`、`crop/`、`block/kitchen_blocks.yml`。

原料、产物和耗时改对应 CE 原表；只禁路线改 `recipes.yml`。先备份，保留 `$$` 版本条件。升级留下 `.new` 时应手动合并，尤其是作物行为和掉落池；修改模型、字体或语言资源还需重新生成并下发资源包。注册和数据包变更按开发手册冷启动。重载后查看控制台并使用新物品、新批次或新植株验收。

## 星之祝福（config.yml）

`star-blessing.damage-multiplier` 为保留的伤害比例（0～1，默认 0.2）。`heal-interval-ticks` 为回血间隔（1～72000，默认 10），`heal-fraction` 为单次最大生命回复比例（0～1，默认 0.02，0 关闭）。`negative-immunity` 和 `knockback-immunity` 默认均为 `true`，分别控制有害状态净化/免疫及击退免疫。关闭免疫不会补回已清掉的效果。是否与其他已接入的百分比减伤连乘由厨房的 `effect-stacking.multiply-reductions` 决定。
