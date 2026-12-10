package ict.minesunshineone.nether.plugin;

import com.google.gson.JsonObject;
import ict.minesunshineone.nether.NetherPlatform;
import ict.minesunshineone.nether.block.SoulCropSickleListener;
import ict.minesunshineone.nether.block.behavior.NetherVineBehavior;
import ict.minesunshineone.nether.block.behavior.SoulCropBehavior;
import ict.minesunshineone.nether.effect.NetherEffects;
import ict.minesunshineone.nether.effect.NetherFoodProfiles;
import ict.minesunshineone.nether.item.BlazeHeartBehavior;
import ict.minesunshineone.nether.item.BootAnvilListener;
import ict.minesunshineone.nether.item.GhastPendantListener;
import ict.minesunshineone.nether.item.NetherFoodListener;
import ict.minesunshineone.nether.item.PoisonPotions;
import ict.minesunshineone.nether.item.StarDustListener;
import ict.minesunshineone.nether.recipe.BootUpgradeRecipes;
import ict.minesunshineone.nether.recipe.StarDustRecipes;
import ict.minesunshineone.nether.ui.NetherRecipeGuide;
import net.kaleidoscope.lib.block.GuardedBlockItemBehavior;
import net.kaleidoscope.lib.block.StateBlockShape;
import net.kaleidoscope.lib.combat.DamageArmorHooks;
import net.kaleidoscope.lib.compat.DataComponentCompat;
import net.kaleidoscope.lib.consumption.ConsumptionService;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.item.WalkerEnchantments;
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
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class KaleidoscopeNetherPlugin extends AddonPlugin {
    private NetherPlatform platform;
    private NetherFoodProfiles foodProfiles;
    private StarDustRecipes stars;
    private SourceFeatureDecoration plantDecoration;
    private ConditionalCraftingRecipes conditionalCrafting;
    private NetherFoodListener foods;
    private WalkerEnchantments walker;
    private AutoCloseable blowgunHooks;
    private PoisonPotions potions;
    private NetherEffects effects;
    private NetherPlatform.ActiveHook speedHook;
    private StateBlockShape poisonShape;
    private StateBlockShape pepperShape;
    private GhastPendantListener pendant;
    private BlazeHeartBehavior heart;
    private NetherPlatform.ActiveHook heartHooks;
    private final List<StateBlockShape> vineShapes = new ArrayList<>();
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
    protected void additionalStatus(CommandSender sender) {
        if (this.foodProfiles != null) {
            Set<String> unresolved = this.foodProfiles.unresolved();
            if (!unresolved.isEmpty()) {
                sender.sendMessage("尚无效果提供者：" + String.join(", ", unresolved));
            }
        }
    }

    @Override
    public void reloadConfig() {
        super.reloadConfig();
        if (this.foods != null) {
            this.foods.reload();
        }
    }

    private void consumed(LivingEntity actor, ItemStack food) {
        if (this.foodProfiles != null) {
            this.foodProfiles.apply(actor, food);
        }
        if (this.potions != null) {
            this.potions.consumed(actor, food);
        }
    }

    private void afterConsumed(LivingEntity actor, ItemStack food) {
        if (this.foodProfiles != null) {
            this.foodProfiles.finish(actor, food);
        }
        if (this.foods != null) {
            this.foods.committed(actor, food);
        }
    }

    private AutoCloseable blowgunScope(Object rawStack) {
        ArrayDeque<Boolean> values = this.blowgunScopes.get();
        if (values == null) {
            values = new ArrayDeque<>();
            this.blowgunScopes.set(values);
        }
        boolean isBlowgun = Items.id(net.momirealms.craftengine.bukkit.util.ItemStackUtils.asCraftMirror(rawStack))
                .equals("kaleidoscope_nether:blowgun");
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
        this.platform = NetherPlatform.load();
        this.foodProfiles = new NetherFoodProfiles(this);
        registerManagedParser(this.foodProfiles);

        this.plantDecoration = new SourceFeatureDecoration(getClassLoader(), List.of(
                new Profile("kaleidoscope_nether:poisonous_fruit", "UNDERGROUND_DECORATION", 0),
                new Profile("kaleidoscope_nether:twisting_cave_vines", "VEGETAL_DECORATION", 0),
                new Profile("kaleidoscope_nether:weeping_cave_vines", "VEGETAL_DECORATION", 1)
        ));
        getServer().getPluginManager().registerEvents(this.plantDecoration, this);

        this.effects = new NetherEffects(this, this.platform);
        DataComponentPredicates.register(Key.of("kaleidoscope_nether:base_potion"),
                section -> createBasePotionPredicate(section.getNonNullIdentifier("potion")));

        this.walker = new WalkerEnchantments(this, new NamespacedKey("kaleidoscope_nether", "lava_walker"), WalkerEnchantments.Mode.LAVA);
        getServer().getPluginManager().registerEvents(this.walker, this);

        this.blowgunHooks = this.platform.installBlowgunHooks(this::blowgunScope, this::blowgunPower);

        this.potions = new PoisonPotions(this, this.platform);
        getServer().getPluginManager().registerEvents(this.potions, this);
        this.potions.start();

        this.heart = new BlazeHeartBehavior(this.platform);
        getServer().getPluginManager().registerEvents(this.heart, this);
        ItemBehaviors.register(Key.of(BlazeHeartBehavior.ID), (pack, path, id, section) -> this.heart);
        this.heartHooks = this.platform.installBlazeHeartHooks(
                this.heart::tick, this.heart::hit, this.heart::skipEntityHit, this.heart::hasActiveProjectiles);
        this.heart.onActiveChanged(this.heartHooks::syncActive);

        for (NetherVineBehavior.Profile profile : List.of(NetherVineBehavior.TWISTING, NetherVineBehavior.WEEPING)) {
            for (String id : List.of(profile.head(), profile.body())) {
                BlockBehaviors.register(Key.of(id), (block, section) -> new NetherVineBehavior(block, id.equals(profile.head()), profile));
                StateBlockShape shape = new StateBlockShape(id,
                        state -> profile == NetherVineBehavior.TWISTING ? new double[][]{{4, 0, 4, 12, 16, 12}} : new double[][]{{0, 0, 0, 16, 16, 16}},
                        false);
                this.vineShapes.add(shape);
                getServer().getPluginManager().registerEvents(shape, this);
                shape.bind();
            }
            ItemBehaviors.register(Key.of(profile.head()), (pack, path, id, section) ->
                    new GuardedBlockItemBehavior(Key.of(profile.fruit()), Key.of(profile.head())));
        }

        this.pendant = new GhastPendantListener(this);
        getServer().getPluginManager().registerEvents(this.pendant, this);
        this.pendant.start();

        for (String id : List.of(SoulCropBehavior.POISON, SoulCropBehavior.PEPPER)) {
            BlockBehaviors.register(Key.of(id), (block, config) -> new SoulCropBehavior(block, config, this));
        }
        this.poisonShape = new StateBlockShape(SoulCropBehavior.POISON,
                state -> new double[][]{{0, 0, 0, 16, (state.get(state.<Integer>getProperty("age")) + 1) * 2, 16}}, false);
        this.pepperShape = new StateBlockShape(SoulCropBehavior.PEPPER,
                state -> new double[][]{{0, 0, 0, 16, (state.get(state.<Integer>getProperty("age")) + 1) * 2, 16}}, false);
        getServer().getPluginManager().registerEvents(this.poisonShape, this);
        getServer().getPluginManager().registerEvents(this.pepperShape, this);

        getServer().getPluginManager().registerEvents(new SoulCropSickleListener(), this);

        // Soul pepper burn merged into unified ConsumptionService (eliminates SoulPepperHook ByteBuddy transformer).
        ConsumptionService.instance().registerBefore(this, (actor, food) -> {
            if (Items.id(food).equals(SoulCropBehavior.PEPPER)
                    && Bukkit.isOwnedByCurrentRegion(actor)
                    && actor.isValid()
                    && !actor.isDead()) {
                actor.damage(4.0, DamageSource.builder(DamageType.MAGIC).build());
            }
        });
        registerConsumption(this::consumed, (actor, food) -> {
            consumed(actor, food);
            afterConsumed(actor, food);
        });
        ConsumptionService.instance().registerAfter(this, this::afterConsumed);

        // Crimson armor reduction registered at priority 10 (ahead of End Void armor bypass at priority 20).
        DamageArmorHooks.instance().register(this, DamageArmorHooks.Stage.ARMOR, 10, this.effects::armor);
        DamageArmorHooks.instance().setActive(this, DamageArmorHooks.Stage.ARMOR, false);
        this.speedHook = this.platform.installSpeedHook(this.effects::nativeSpeed, this.effects::speedNeeded);
        this.effects.onSpeedUsersChanged(this.speedHook::syncActive);
        this.effects.start();

        this.stars = new StarDustRecipes();
        registerManagedParser(this.stars);
        this.conditionalCrafting = new ConditionalCraftingRecipes(Key.of("kaleidoscope_nether:conditional_crafting"), "nether conditional crafting");
        registerManagedParser(this.conditionalCrafting);
        getServer().getPluginManager().registerEvents(this.conditionalCrafting, this);
        registerRecipeGuide(() -> NetherRecipeGuide.entries(this.stars));

        BootUpgradeRecipes bootUpgrades = new BootUpgradeRecipes();
        registerManagedParser(bootUpgrades);
        getServer().getPluginManager().registerEvents(new BootAnvilListener(bootUpgrades), this);
        getServer().getPluginManager().registerEvents(new StarDustListener(this), this);

        this.foods = new NetherFoodListener(this, this.platform);
        getServer().getPluginManager().registerEvents(this.foods, this);
        ItemBehaviors.register(Key.of("kaleidoscope_nether:everlasting_food"), (pack, path, item, section) -> this.foods);
    }

    @Override
    public void onDisable() {
        try {
            if (this.plantDecoration != null) {
                this.plantDecoration.close();
            }
        } finally {
            try {
                if (this.conditionalCrafting != null) {
                    this.conditionalCrafting.close();
                }
            } finally {
                closeHooks();
            }
        }
    }

    private void closeHooks() {
        try {
            if (this.walker != null) {
                this.walker.close();
            }
        } finally {
            try {
                if (this.potions != null) {
                    this.potions.close();
                }
            } finally {
                try {
                    closeQuietly(this.blowgunHooks);
                    this.blowgunScopes.remove();
                } finally {
                    closeProjectiles();
                }
            }
        }
    }

    private void closeProjectiles() {
        try {
            closeQuietly(this.heartHooks);
        } finally {
            try {
                if (this.heart != null) {
                    this.heart.close();
                }
            } finally {
                try {
                    this.vineShapes.forEach(StateBlockShape::close);
                    this.vineShapes.clear();
                } finally {
                    closeItems();
                }
            }
        }
    }

    private void closeItems() {
        try {
            if (this.pendant != null) {
                this.pendant.close();
            }
        } finally {
            try {
                if (this.pepperShape != null) {
                    this.pepperShape.close();
                }
            } finally {
                try {
                    if (this.poisonShape != null) {
                        this.poisonShape.close();
                    }
                } finally {
                    try {
                        closeQuietly(this.speedHook);
                    } finally {
                        try {
                            if (this.effects != null) {
                                this.effects.close();
                            }
                        } finally {
                            super.onDisable();
                        }
                    }
                }
            }
        }
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception error) {
            throw new IllegalStateException("Failed to close native hook", error);
        }
    }
}
