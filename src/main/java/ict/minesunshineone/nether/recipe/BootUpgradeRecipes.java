package ict.minesunshineone.nether.recipe;

import net.kaleidoscope.lib.plugin.RetainingSectionParser;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import java.nio.file.Path;
import java.util.*;

/** CE owns recipe data; the native anvil owns slots, experience, material payment and cancellation. */
public final class BootUpgradeRecipes extends RetainingSectionParser implements net.kaleidoscope.lib.recipe.GameplayCatalog.Recipes {
    private final boolean lavaWalkerEnabled;

    public BootUpgradeRecipes() { this(true); }
    public BootUpgradeRecipes(boolean lavaWalkerEnabled) { this.lavaWalkerEnabled = lavaWalkerEnabled; }

    public record Upgrade(Enchantment enchantment, int level, int experience, int materials, String recipeId) {
        public Upgrade(Enchantment enchantment, int level, int experience, int materials) {
            this(enchantment, level, experience, materials, null);
        }
    }
    private final Map<String,Upgrade> pending=new LinkedHashMap<>();private volatile Map<String,Upgrade> recipes=Map.of();
    private final LoadingStage stage=new LoadingStage("nether boot anvil upgrades");
    @Override public Key type(){return Key.of("kaleidoscope_nether:boot_anvil_upgrades");}
    @Override public String[] sectionId(){return new String[]{type().asString()};}
    @Override public LoadingStage loadingStage(){return stage;}
    @Override public List<LoadingStage> dependencies(){return List.of(LoadingStages.ITEM);}
    @Override public int count(){return pending.size();}
    @Override public void preProcess(){pending.clear();clearIdToPath();}
    @Override protected void parseSection(Pack pack,Path path,Key id,ConfigSection section){
        Key ingredient=section.getNonNullIdentifier("ingredient");var stack=Item.byId(ingredient);if(stack==null||stack.isEmpty())throw new IllegalArgumentException("Unknown boot-upgrade ingredient: "+ingredient);
        Key enchantment=section.getNonNullIdentifier("enchantment");
        if (!lavaWalkerEnabled && enchantment.asString().equals("kaleidoscope_nether:lava_walker")) return;
        var enchant=Registry.ENCHANTMENT.get(NamespacedKey.fromString(enchantment.asString()));
        if (enchant == null) {
            Bukkit.getLogger().warning("Cannot load boot upgrade " + id + " from " + path
                    + ": missing enchantment " + enchantment + "; check the native datapack and restart.");
            return;
        }
        int level=section.getInt("level",1),experience=section.getInt("experience_cost",1),materials=section.getInt("material_cost",1);
        if(level<1||level>enchant.getMaxLevel()||experience<1||experience>39||materials<1||materials>64)throw new IllegalArgumentException("Invalid boot anvil upgrade");
        if(pending.putIfAbsent(ingredient.asString(),new Upgrade(enchant,level,experience,materials,id.asString()))!=null)throw new IllegalArgumentException("Overlapping boot-upgrade ingredient");
    }
    @Override public void postProcess(){if(!loadFailed())recipes=Collections.unmodifiableMap(new LinkedHashMap<>(pending));}
    public Upgrade find(String ingredient){return recipes.get(ingredient);}
    public Map<String,Upgrade> recipes(){return recipes;}
}
