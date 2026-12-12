package ict.minesunshineone.nether.ui;

import ict.minesunshineone.nether.recipe.BootUpgradeRecipes;
import ict.minesunshineone.nether.recipe.StarDustRecipes;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.RecipeEntry;
import net.kaleidoscope.lib.recipe.RecipeGuide;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.momirealms.craftengine.core.item.recipe.CustomBrewingRecipe;
import net.momirealms.craftengine.core.item.recipe.CustomCookingRecipe;
import net.momirealms.craftengine.core.item.recipe.CustomShapedRecipe;
import net.momirealms.craftengine.core.item.recipe.CustomShapelessRecipe;
import net.momirealms.craftengine.core.item.recipe.Ingredient;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.item.recipe.RecipeManager;
import net.momirealms.craftengine.core.item.recipe.RecipeType;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.util.UniqueKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NetherRecipeGuide {
    private static final String NAMESPACE = "kaleidoscope_nether";
    private static final List<String> VANILLA_BOOTS = List.of(
            "minecraft:netherite_boots",
            "minecraft:diamond_boots",
            "minecraft:iron_boots",
            "minecraft:golden_boots",
            "minecraft:chainmail_boots",
            "minecraft:leather_boots"
    );

    private NetherRecipeGuide() { }

    public static List<RecipeHub.Station> stations(StarDustRecipes stars, BootUpgradeRecipes bootUpgrades) {
        return List.of(
                RecipeHub.Station.of(
                        "star_dust",
                        "星尘转换",
                        "kaleidoscope_nether:star_dust",
                        List.of("背包中用星尘右键转换或修复装备", "星尘置于光标或物品槽均可触发"),
                        () -> starDustEntries(stars)
                ),
                RecipeHub.Station.of(
                        "boot_anvil",
                        "铁砧靴子升级",
                        "minecraft:anvil",
                        List.of("在铁砧中为靴子附魔熔岩行者", "需消耗对应材料与经验等级"),
                        () -> bootUpgradeEntries(bootUpgrades)
                ),
                RecipeHub.Station.of(
                        "brewing",
                        "下界酿造",
                        "minecraft:brewing_stand",
                        List.of("在酿造台酿造神秘毒药系列药水", "包含基础酿造及喷溅/滞留强化"),
                        NetherRecipeGuide::brewingEntries
                ),
                RecipeHub.Station.of(
                        "conditional_crafting",
                        "联动条件合成",
                        "minecraft:knowledge_book",
                        List.of("跨包联动条件合成配方", "需安装对应联动包后自动激活"),
                        () -> craftingEntries(true)
                ),
                RecipeHub.Station.of(
                        "crafting",
                        "下界工作台合成",
                        "minecraft:crafting_table",
                        List.of("下界专属物品、工具与玩偶合成"),
                        () -> craftingEntries(false)
                ),
                RecipeHub.Station.of(
                        "cooking",
                        "下界熔炼与炙烤",
                        "minecraft:smoker",
                        List.of("熔炉、烟熏炉与营火加工下界食材"),
                        NetherRecipeGuide::cookingEntries
                )
        );
    }

    public static Set<String> stationIds() {
        return Set.of("star_dust", "boot_anvil", "brewing", "conditional_crafting", "crafting", "cooking");
    }

    public static List<String> describe(String station, StarDustRecipes stars, BootUpgradeRecipes bootUpgrades) {
        List<String> lines = new ArrayList<>();
        for (RecipeHub.Station entry : stations(stars, bootUpgrades)) {
            if (!"all".equalsIgnoreCase(station) && !entry.id().equalsIgnoreCase(station)) {
                continue;
            }
            for (RecipeEntry recipe : entry.snapshot()) {
                String inputs = recipe.inputs().stream()
                        .map(slot -> String.join("/", slot.choices()) + (slot.count() > 1 ? " ×" + slot.count() : ""))
                        .collect(Collectors.joining(" + "));
                lines.add(entry.title() + ": " + inputs + " → " + recipe.result().itemId() + " ×" + recipe.result().count());
            }
        }
        return lines;
    }

    public static List<RecipeGuide.Entry> entries(StarDustRecipes recipes) {
        List<RecipeGuide.Entry> views = new ArrayList<>();
        recipes.recipes().forEach((id, recipe) -> {
            Set<String> inputs = recipe.inputs().stream()
                    .filter(key -> Items.create(key, 1) != null)
                    .collect(Collectors.toSet());
            if (!inputs.isEmpty()) {
                views.add(new RecipeGuide.Entry(
                        id.asString(),
                        "星尘转换",
                        List.of(
                                new RecipeGuide.Ingredient(Set.of("kaleidoscope_nether:star_dust"), 1),
                                new RecipeGuide.Ingredient(inputs, 1)
                        ),
                        recipe.result(),
                        recipe.count(),
                        List.of(
                                "背包中右键：星尘放在光标或物品栏均可",
                                "每次消耗1份星尘和1份原料",
                                "成品数量：" + recipe.count()
                        )
                ));
            }
        });
        return List.copyOf(views);
    }

    private static List<RecipeEntry> starDustEntries(StarDustRecipes stars) {
        if (stars == null) {
            return List.of();
        }
        List<RecipeEntry> list = new ArrayList<>();
        stars.recipes().forEach((id, recipe) -> {
            List<String> inputs = recipe.inputs().stream()
                    .filter(key -> Items.create(key, 1) != null)
                    .sorted()
                    .toList();
            if (inputs.isEmpty()) {
                return;
            }
            list.add(RecipeEntry.builder(id.asString(), recipe.result(), recipe.count())
                    .input("kaleidoscope_nether:star_dust", 1)
                    .input(inputs, 1)
                    .note("背包存储槽中右键：星尘放在光标或物品槽均可")
                    .note("每次消耗 1 份星尘与 1 份原料")
                    .note("成品数量：" + recipe.count())
                    .note("对受损装备右键可消耗 1 份星尘修复耐久")
                    .searchTerm("星尘转换")
                    .searchTerm("star_dust")
                    .build());
        });
        return list;
    }

    private static List<RecipeEntry> bootUpgradeEntries(BootUpgradeRecipes bootUpgrades) {
        if (bootUpgrades == null) {
            return List.of();
        }
        List<RecipeEntry> list = new ArrayList<>();
        bootUpgrades.recipes().forEach((ingredientId, upgrade) -> {
            String enchantKey = upgrade.enchantment().getKey().toString();
            String enchantLabel = "kaleidoscope_nether:lava_walker".equals(enchantKey)
                    ? "熔岩行者 " + roman(upgrade.level())
                    : enchantKey + " " + roman(upgrade.level());
            RecipeEntry.InputSlot bootsSlot = new RecipeEntry.InputSlot(
                    VANILLA_BOOTS,
                    1,
                    false,
                    "任意靴子（未含冲突附魔）",
                    List.of("放在铁砧左槽", "不可与互斥附魔共存")
            );
            RecipeEntry.InputSlot materialSlot = new RecipeEntry.InputSlot(
                    List.of(ingredientId),
                    upgrade.materials(),
                    false,
                    null,
                    List.of("放在铁砧右槽", "每次消耗 " + upgrade.materials() + " 个")
            );
            list.add(RecipeEntry.builder(NAMESPACE + ":boot_anvil/" + stripNamespace(ingredientId), "minecraft:netherite_boots", 1)
                    .resultName("附魔靴子（" + enchantLabel + "）")
                    .resultLore("保留原靴子材质、现有不冲突附魔与重命名", "附魔效果：" + enchantLabel)
                    .input(bootsSlot)
                    .input(materialSlot)
                    .ordered(true)
                    .note("铁砧升级：左槽放任意靴子，右槽放升级材料")
                    .note("附加附魔：" + enchantLabel)
                    .note("消耗材料：" + upgrade.materials() + " 个 · 经验消耗：" + upgrade.experience() + " 级")
                    .note("允许同时在铁砧中重命名靴子")
                    .searchTerm("熔岩行者")
                    .searchTerm("lava_walker")
                    .searchTerm("铁砧")
                    .searchTerm(enchantKey)
                    .build());
        });
        return list;
    }

    private static List<RecipeEntry> brewingEntries() {
        RecipeManager manager = CraftEngine.instance().recipeManager();
        List<RecipeEntry> list = new ArrayList<>();
        for (Recipe recipe : manager.recipesByType(RecipeType.BREWING)) {
            if (!NAMESPACE.equals(recipe.id().namespace()) || !(recipe instanceof CustomBrewingRecipe brewing)) {
                continue;
            }
            List<String> containerIds = ingredientIds(brewing.container());
            List<String> reagentIds = ingredientIds(brewing.ingredient());
            if (containerIds.isEmpty() || reagentIds.isEmpty()) {
                continue;
            }
            boolean requiresAwkward = brewing.container().predicate() != null;
            String baseLabel = requiresAwkward
                    ? "粗制药水（Awkward Potion）"
                    : "对应前置药水";
            RecipeEntry.InputSlot containerSlot = new RecipeEntry.InputSlot(
                    containerIds,
                    Math.max(1, brewing.container().count()),
                    false,
                    requiresAwkward ? baseLabel : null,
                    requiresAwkward
                            ? List.of("放在酿造台底部药水槽", "需先用地狱疣酿造为粗制药水")
                            : List.of("放在酿造台底部药水槽")
            );
            RecipeEntry.InputSlot reagentSlot = new RecipeEntry.InputSlot(
                    reagentIds,
                    Math.max(1, brewing.ingredient().count()),
                    false,
                    null,
                    List.of("放在酿造台顶部材料槽")
            );
            RecipeEntry.Builder builder = RecipeEntry.builder(
                            brewing.id().asString(),
                            brewing.result().item().id().asString(),
                            clampCount(brewing.result().count())
                    )
                    .input(containerSlot)
                    .input(reagentSlot)
                    .ordered(true)
                    .note("在酿造台酿造（消耗烈焰粉燃料）")
                    .note("底槽基液：" + baseLabel)
                    .searchTerm("酿造")
                    .searchTerm("药水")
                    .searchTerm("brewing");
            if (requiresAwkward) {
                builder.liquid(containerIds.get(0), baseLabel, 0);
            }
            list.add(builder.build());
        }
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }

    private static List<RecipeEntry> craftingEntries(boolean conditionalOnly) {
        RecipeManager manager = CraftEngine.instance().recipeManager();
        List<RecipeEntry> list = new ArrayList<>();
        for (Recipe recipe : manager.recipesByType(RecipeType.CRAFTING)) {
            Key id = recipe.id();
            if (!NAMESPACE.equals(id.namespace())) {
                continue;
            }
            boolean isOptional = id.value().startsWith("optional/");
            if (conditionalOnly != isOptional) {
                continue;
            }
            if (recipe instanceof CustomShapedRecipe shaped) {
                RecipeEntry entry = buildShapedEntry(shaped, isOptional);
                if (entry != null) {
                    list.add(entry);
                }
            } else if (recipe instanceof CustomShapelessRecipe shapeless) {
                RecipeEntry entry = buildShapelessEntry(shapeless, isOptional);
                if (entry != null) {
                    list.add(entry);
                }
            }
        }
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }

    private static List<RecipeEntry> cookingEntries() {
        RecipeManager manager = CraftEngine.instance().recipeManager();
        List<RecipeEntry> list = new ArrayList<>();
        collectCooking(manager, RecipeType.SMELTING, "熔炉烧炼", list);
        collectCooking(manager, RecipeType.SMOKING, "烟熏炉熏制", list);
        collectCooking(manager, RecipeType.CAMPFIRE_COOKING, "营火炙烤", list);
        collectCooking(manager, RecipeType.BLASTING, "高炉熔炼", list);
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }

    private static void collectCooking(RecipeManager manager, RecipeType type, String label, List<RecipeEntry> out) {
        for (Recipe recipe : manager.recipesByType(type)) {
            if (!NAMESPACE.equals(recipe.id().namespace()) || !(recipe instanceof CustomCookingRecipe cooking)) {
                continue;
            }
            List<String> choices = ingredientIds(cooking.ingredient());
            if (choices.isEmpty()) {
                continue;
            }
            RecipeEntry.Builder builder = RecipeEntry.builder(
                            cooking.id().asString(),
                            cooking.result().item().id().asString(),
                            clampCount(cooking.result().count())
                    )
                    .input(choices, clampCount(cooking.ingredient().count()))
                    .note("加工设备：" + label)
                    .note("耗时：" + formatSeconds(cooking.cookingTime()) + "（" + cooking.cookingTime() + " tick）")
                    .searchTerm(label)
                    .searchTerm(type.id());
            if (cooking.experience() > 0f) {
                builder.note("经验产出：" + cooking.experience());
            }
            out.add(builder.build());
        }
    }

    private static RecipeEntry buildShapedEntry(CustomShapedRecipe shaped, boolean isOptional) {
        String[] rows = shaped.pattern().pattern();
        Map<Character, Ingredient> map = shaped.pattern().ingredients();
        Map<List<String>, Integer> aggregated = new LinkedHashMap<>();
        for (String row : rows) {
            for (int i = 0; i < row.length(); i++) {
                char symbol = row.charAt(i);
                if (symbol == ' ') {
                    continue;
                }
                Ingredient ingredient = map.get(symbol);
                if (ingredient == null) {
                    continue;
                }
                List<String> choices = ingredientIds(ingredient);
                if (choices.isEmpty()) {
                    return null;
                }
                aggregated.merge(choices, Math.max(1, ingredient.count()), Integer::sum);
            }
        }
        if (aggregated.isEmpty()) {
            return null;
        }
        RecipeEntry.Builder builder = RecipeEntry.builder(
                shaped.id().asString(),
                shaped.result().item().id().asString(),
                clampCount(shaped.result().count())
        );
        int slots = 0;
        for (Map.Entry<List<String>, Integer> entry : aggregated.entrySet()) {
            if (slots >= RecipeEntry.MAX_INPUTS) {
                break;
            }
            builder.input(entry.getKey(), clampCount(entry.getValue()));
            slots++;
        }
        builder.note(isOptional ? "条件有序合成（工作台）" : "有序合成（工作台）");
        builder.note("排布格式：" + String.join(" / ", rows));
        builder.searchTerm(isOptional ? "条件合成" : "工作台");
        return builder.build();
    }

    private static RecipeEntry buildShapelessEntry(CustomShapelessRecipe shapeless, boolean isOptional) {
        Map<List<String>, Integer> aggregated = new LinkedHashMap<>();
        for (Ingredient ingredient : shapeless.ingredientsInUse()) {
            List<String> choices = ingredientIds(ingredient);
            if (choices.isEmpty()) {
                return null;
            }
            aggregated.merge(choices, Math.max(1, ingredient.count()), Integer::sum);
        }
        if (aggregated.isEmpty()) {
            return null;
        }
        RecipeEntry.Builder builder = RecipeEntry.builder(
                shapeless.id().asString(),
                shapeless.result().item().id().asString(),
                clampCount(shapeless.result().count())
        );
        int slots = 0;
        for (Map.Entry<List<String>, Integer> entry : aggregated.entrySet()) {
            if (slots >= RecipeEntry.MAX_INPUTS) {
                break;
            }
            builder.input(entry.getKey(), clampCount(entry.getValue()));
            slots++;
        }
        builder.note(isOptional ? "条件无序合成（工作台）" : "无序合成（工作台）");
        builder.searchTerm(isOptional ? "条件合成" : "工作台");
        return builder.build();
    }

    private static List<String> ingredientIds(Ingredient ingredient) {
        if (ingredient == null) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        for (UniqueKey uniqueKey : ingredient.items()) {
            String key = uniqueKey.key().asString();
            if (!ids.contains(key)) {
                ids.add(key);
            }
        }
        ids.sort(String::compareTo);
        return ids;
    }

    private static int clampCount(int count) {
        return Math.max(1, Math.min(64, count));
    }

    private static String stripNamespace(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    private static String formatSeconds(int ticks) {
        if (ticks % 20 == 0) {
            return (ticks / 20) + " 秒";
        }
        return (ticks / 20.0) + " 秒";
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> Integer.toString(level);
        };
    }
}
