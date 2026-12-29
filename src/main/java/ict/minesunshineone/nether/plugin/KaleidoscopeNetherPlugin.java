package ict.minesunshineone.nether.plugin;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import net.kaleidoscope.lib.recipe.GameplaySettings;

import com.google.gson.JsonObject;
import ict.minesunshineone.nether.NetherPlatform;
import ict.minesunshineone.nether.block.SoulCropSickleListener;
import ict.minesunshineone.nether.block.behavior.NetherVineBehavior;
import ict.minesunshineone.nether.block.behavior.SoulCropBehavior;
import ict.minesunshineone.nether.effect.NetherEffects;
import ict.minesunshineone.nether.item.BlazeHeartBehavior;
import ict.minesunshineone.nether.item.BlowgunAnvilListener;
import ict.minesunshineone.nether.item.BootAnvilListener;
import ict.minesunshineone.nether.item.GhastPendantListener;
import ict.minesunshineone.nether.item.NetherFoodListener;
import ict.minesunshineone.nether.item.PoisonPotions;
import ict.minesunshineone.nether.item.StarDustListener;
import ict.minesunshineone.nether.recipe.BootUpgradeRecipes;
import ict.minesunshineone.nether.recipe.StarDustRecipes;
import ict.minesunshineone.nether.ui.NetherRecipeGuide;
import net.kaleidoscope.cookery.api.CookeryExtensionRegistry;
import net.kaleidoscope.lib.block.ClientShapes;
import net.kaleidoscope.lib.block.GuardedBlockItemBehavior;
import net.kaleidoscope.lib.combat.DamageArmorHooks;
import net.kaleidoscope.lib.compat.DataComponentCompat;
import net.kaleidoscope.lib.consumption.ConsumptionService;
import net.kaleidoscope.lib.effect.SourceFoodEffectProfiles;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.item.WalkerEnchantments;
import net.kaleidoscope.lib.block.CropRegistry;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.ConditionalCraftingRecipes;
import net.kaleidoscope.lib.world.SourceFeatureDecoration;
import net.kaleidoscope.lib.world.SourceFeatureDecoration.Profile;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviors;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.item.behavior.ItemBehaviors;
import net.momirealms.craftengine.core.item.component.DataComponentKeys;
import net.momirealms.craftengine.core.item.recipe.predicate.DataComponentPredicate;
import net.momirealms.craftengine.core.item.recipe.predicate.DataComponentPredicates;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.util.VersionHelper;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class KaleidoscopeNetherPlugin extends AddonPlugin {
    private volatile NetherParameters parameters = NetherParameters.DEFAULTS;

    public NetherParameters parameters() { return parameters; }

    private NetherPlatform platform;
    private StarDustRecipes stars;
    private BootUpgradeRecipes bootUpgrades;
    private NetherFoodListener foods;
    private PoisonPotions potions;
    private NetherEffects effects;
    private final ThreadLocal<ArrayDeque<Boolean>> blowgunScopes = new ThreadLocal<>();

    @Override
    public String namespace() {
        return "kaleidoscope_nether";
    }

    @Override
    public String commandName() {
        return "kn";
    }

    @Override
    public NetherEffects effects() {
        return this.effects;
    }

    public StarDustRecipes stars() {
        return this.stars;
    }

    @Override
    protected boolean useManagedContentInstaller() {
        return true;
    }

    @Override
    protected boolean registerWorkstationSystem() {
        return false;
    }

    @Override
    protected boolean registerSourceLootSystem() {
        return true;
    }

    @Override
    protected boolean registerNativeItemUses() {
        return true;
    }

    @Override
    protected java.util.List<String> requiredBlockPaths() {
        return java.util.List.of("nether_stove", "soul_lamb_chop", "poisonous_fruit", "twisting_cave_vines");
    }

    @Override
    protected int requiredLibApiLevel() {
        return 14;
    }

    @Override
    protected int bstatsPluginId() {
        return 36052;
    }

    @Override
    protected net.kaleidoscope.lib.plugin.KaleidoscopeUpdateChecker.ReleaseTarget updateCheckTarget() {
        return new net.kaleidoscope.lib.plugin.KaleidoscopeUpdateChecker.ReleaseTarget(
                "森罗物语 · 下界",
                "KaleidoscopePluginStudio/KaleidoscopeNether_Plugin",
                "https://www.minebbs.com/resources/kaleidoscope-nether.19365/");
    }

    @Override
    protected Set<String> additionalStations() {
        return NetherRecipeGuide.stationIds();
    }

    @Override
    protected List<String> additionalRecipeDescriptions(String station) {
        return NetherRecipeGuide.describe(station, this.stars, this.bootUpgrades);
    }

    @Override
    public void reloadConfig() {
        super.reloadConfig();
        reloadFoodParameters();
    }

    public void reloadFoodParameters() {
        parameters = parameters.reload(getConfig(), getLogger());
    }

    private AutoCloseable blowgunScope(Object rawStack) {
        boolean isBlowgun = Items.id(net.momirealms.craftengine.bukkit.util.ItemStackUtils.asCraftMirror(rawStack))
                .equals("kaleidoscope_nether:blowgun");
        ArrayDeque<Boolean> values = this.blowgunScopes.get();
        if (!isBlowgun && values == null) {
            return null;
        }
        if (values == null) {
            values = new ArrayDeque<>();
            this.blowgunScopes.set(values);
        }
        values.push(isBlowgun);
        return () -> {
            ArrayDeque<Boolean> active = this.blowgunScopes.get();
            if (active != null && !active.isEmpty()) {
                active.pop();
                if (active.isEmpty()) {
                    this.blowgunScopes.remove();
                }
            }
        };
    }

    private Float blowgunPower(int ticks) {
        ArrayDeque<Boolean> active = this.blowgunScopes.get();
        return active != null && !active.isEmpty() && active.peek() ? Math.max(0, Math.min(ticks, 5)) / 5f : null;
    }

    private static DataComponentPredicate createBasePotionPredicate(Key targetKey) {
        if (VersionHelper.isOrAbove26_3) {
            JsonObject predicate = new JsonObject();
            predicate.addProperty("potions", targetKey.asString());
            return CraftEngine.instance().recipeManager().parsePotionContentsPredicate(predicate);
        }
        return new DataComponentPredicate() {
            @Override
            public boolean test(Item item) {
                Object value = item.getComponentAsJava(DataComponentKeys.POTION_CONTENTS);
                if (value instanceof String text) {
                    return Key.of(text).equals(targetKey);
                }
                if (value instanceof Map<?, ?> map && map.get("potion") instanceof String text) {
                    return Key.of(text).equals(targetKey);
                }
                if (item.platformItem() instanceof ItemStack stack) {
                    Key id = DataComponentCompat.potionId(stack);
                    return id != null && id.equals(targetKey);
                }
                return false;
            }

            @Override
            public void apply(Item item) {
                item.setJavaComponent(DataComponentKeys.POTION_CONTENTS, Map.of("potion", targetKey.asString()));
            }
        };
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (!isEnabled()) return;
        manage(ClientShapes.instance().register(this, SoulCropBehavior.class, NetherVineBehavior.class));
        this.platform = NetherPlatform.load();
        registerWorldContent();
        registerCombatAndEffects();
        registerRecipesAndFoods();
    }

    private void registerWorldContent() {
        SourceFeatureDecoration plantDecoration = manage(new SourceFeatureDecoration(getClassLoader(), List.of(
                new Profile("kaleidoscope_nether:poisonous_fruit", "UNDERGROUND_DECORATION", 0),
                new Profile("kaleidoscope_nether:twisting_cave_vines", "VEGETAL_DECORATION", 0),
                new Profile("kaleidoscope_nether:weeping_cave_vines", "VEGETAL_DECORATION", 1)
        ), features().bind("special-plant-worldgen")));
        getServer().getPluginManager().registerEvents(plantDecoration, this);

        for (NetherVineBehavior.Profile profile : List.of(NetherVineBehavior.TWISTING, NetherVineBehavior.WEEPING)) {
            for (String id : List.of(profile.head(), profile.body())) {
                boolean head = id.equals(profile.head());
                BlockBehaviors.register(Key.of(id), (block, section) -> new NetherVineBehavior(block, head, profile));
                registerBlockShape(id, state -> NetherVineBehavior.outline(profile, head, state), false);
            }
            ItemBehaviors.register(Key.of(profile.head()), (pack, path, id, section) ->
                    new GuardedBlockItemBehavior(Key.of(profile.fruit()), Key.of(profile.head())));
        }

        var extensions = CookeryExtensionRegistry.instance();
        extensions.registerSoilSeedOverride(this, Key.of(SoulCropBehavior.SEED),
                Set.of(Material.SOUL_SOIL, Material.SOUL_SAND), Key.of(SoulCropBehavior.PEPPER));
        manage(() -> extensions.unregisterAll(this));
        for (String id : List.of(SoulCropBehavior.POISON, SoulCropBehavior.PEPPER)) {
            CropRegistry.registerAge(this, id, 7, true, true,
                    net.kaleidoscope.lib.hud.BlockHudSnapshot.tr("item." + id.replace(':', '.'),
                            id.equals(SoulCropBehavior.PEPPER) ? "灵魂辣椒" : "迷毒果"));
            BlockBehaviors.register(Key.of(id), (block, config) -> new SoulCropBehavior(block, config, this));
            // Opaque height of the cross texture for each age, including reused growth stages.
            int[] heights = id.equals(SoulCropBehavior.PEPPER)
                    ? new int[]{7, 7, 11, 13, 14, 16, 16, 16}
                    : new int[]{9, 9, 9, 16, 16, 16, 16, 16};
            registerBlockShape(id, state -> new double[][]{
                    {0, 0, 0, 16, heights[state.get(state.<Integer>getProperty("age"))], 16}}, false);
        }
        getServer().getPluginManager().registerEvents(new SoulCropSickleListener(), this);
    }

    private void registerCombatAndEffects() {
        this.effects = manage(new NetherEffects(this, this.platform));
        DataComponentPredicates.register(Key.of("kaleidoscope_nether:base_potion"),
                section -> createBasePotionPredicate(section.getNonNullIdentifier("potion")));

        if (features().enabled("enchantment:kaleidoscope_nether:lava_walker")) {
            WalkerEnchantments walker = manage(new WalkerEnchantments(
                    this, new NamespacedKey("kaleidoscope_nether", "lava_walker"), WalkerEnchantments.Mode.LAVA));
            getServer().getPluginManager().registerEvents(walker, this);
        }

        manage(this.blowgunScopes::remove);
        manage(this.platform.installBlowgunHooks(this::blowgunScope, this::blowgunPower));
        getServer().getPluginManager().registerEvents(new BlowgunAnvilListener(), this);

        this.potions = manage(new PoisonPotions(this, this.platform));
        getServer().getPluginManager().registerEvents(this.potions, this);
        this.potions.start();

        BlazeHeartBehavior heart = manage(new BlazeHeartBehavior(this.platform));
        getServer().getPluginManager().registerEvents(heart, this);
        ItemBehaviors.register(Key.of(BlazeHeartBehavior.ID), (pack, path, id, section) -> heart);
        NetherPlatform.ActiveHook heartHooks = manage(this.platform.installBlazeHeartHooks(
                heart::tick, heart::hit, heart::skipEntityHit, heart::hasActiveProjectiles));
        heart.onActiveChanged(heartHooks::syncActive);

        GhastPendantListener pendant = manage(new GhastPendantListener(this));
        getServer().getPluginManager().registerEvents(pendant, this);
        pendant.start();

        // Partial penetration runs only if no full armor bypass already handled this hit.
        DamageArmorHooks.instance().register(this, DamageArmorHooks.Stage.ARMOR, 10, this.effects::armor);
        DamageArmorHooks.instance().setActive(this, DamageArmorHooks.Stage.ARMOR, false);
        NetherPlatform.ActiveHook speedHook = manage(this.platform.installSpeedHook(this.effects::nativeSpeed, this.effects::speedNeeded));
        this.effects.onSpeedUsersChanged(speedHook::syncActive);
        this.effects.start();
    }

    private void registerRecipesAndFoods() {
        // Soul pepper burn merged into unified ConsumptionService (eliminates SoulPepperHook ByteBuddy transformer).
        ConsumptionService.instance().registerBefore(this, (actor, food) -> {
            if (features().enabled("food-effects") && Items.id(food).equals(SoulCropBehavior.PEPPER)
                    && ItemPolicy.special(SoulCropBehavior.PEPPER) && GameplaySettings.foodEnabled(SoulCropBehavior.PEPPER)
                    && Bukkit.isOwnedByCurrentRegion(actor)
                    && actor.isValid()
                    && !actor.isDead()) {
                double damage = parameters.pepperDamage();
                if (damage > 0) actor.damage(damage, DamageSource.builder(DamageType.MAGIC).build());
            }
        });
        registerSourceFoods(new SourceFoodEffectProfiles(this), (actor, food) -> {
            if (this.potions != null) this.potions.consumed(actor, food);
        }, (actor, food) -> {
            if (this.foods != null) this.foods.committed(actor, food);
        });

        this.stars = new StarDustRecipes(this);
        registerManagedParser(this.stars);
        ConditionalCraftingRecipes conditionalCrafting = manage(
                new ConditionalCraftingRecipes(Key.of("kaleidoscope_nether:conditional_crafting"), "nether conditional crafting"));
        registerManagedParser(conditionalCrafting);
        net.kaleidoscope.lib.plugin.IntegrationStatus.register(this, "条件合成", () -> "已激活 " + conditionalCrafting.activeIds().size());
        getServer().getPluginManager().registerEvents(conditionalCrafting, this);

        this.bootUpgrades = new BootUpgradeRecipes(features().enabled("enchantment:kaleidoscope_nether:lava_walker"));
        registerManagedParser(this.bootUpgrades);
        getServer().getPluginManager().registerEvents(new BootAnvilListener(this.bootUpgrades), this);
        getServer().getPluginManager().registerEvents(new StarDustListener(this), this);

        registerRecipeHub(
                "森罗下界",
                "kaleidoscope_nether:star_dust",
                List.of("下界星尘转换、铁砧靴子升级、神秘毒药酿造、条件合成与熔炼"),
                NetherRecipeGuide.stations(this.stars, this.bootUpgrades)
        );
        registerRecipeBrowser();

        this.foods = new NetherFoodListener(this, this.platform);
        getServer().getPluginManager().registerEvents(this.foods, this);
        ItemBehaviors.register(Key.of("kaleidoscope_nether:everlasting_food"), (pack, path, item, section) -> this.foods);
    }
}
