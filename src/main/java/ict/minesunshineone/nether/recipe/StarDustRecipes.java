package ict.minesunshineone.nether.recipe;

import net.momirealms.craftengine.core.pack.Pack;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.plugin.config.*;
import net.momirealms.craftengine.core.plugin.config.lifecycle.*;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

public final class StarDustRecipes extends IdSectionConfigParser {
    public record Upgrade(Set<String> inputs, String result, int count) { }
    private final LoadingStage stage = new LoadingStage("nether star dust recipes");
    private final Map<Key, Upgrade> pending = new LinkedHashMap<>();
    private volatile Map<Key,Upgrade> recipes = Map.of();
    private boolean failed;
    @Override public Key type() { return Key.of("kaleidoscope_nether:star_dust"); }
    @Override public String[] sectionId() { return new String[]{type().asString()}; }
    @Override public LoadingStage loadingStage() { return stage; }
    @Override public List<LoadingStage> dependencies() { return List.of(LoadingStages.ITEM); }
    @Override public int count() { return pending.size(); }
    @Override public void preProcess() { pending.clear(); clearIdToPath(); failed = false; }
    @Override public void setErrorHandler(Consumer<ResourceException> handler) { super.setErrorHandler(error -> { failed = true; handler.accept(error); }); }
    @Override protected void parseSection(Pack pack, Path path, Key id, ConfigSection section) {
        var selectors = section.getStringList("ingredients");
        if (selectors.isEmpty()) throw new IllegalArgumentException("Star-dust upgrade has no ingredients");
        var fallback = section.getStringList("missing-tag-fallback");
        if (!fallback.isEmpty() && (selectors.size() != 1 || !selectors.getFirst().startsWith("#")))
            throw new IllegalArgumentException("Star-dust fallback requires exactly one tag selector");
        Set<String> inputs = new LinkedHashSet<>();
        var manager = CraftEngine.instance().itemManager();
        for (String selector : selectors) {
            if (!selector.startsWith("#")) {
                inputs.add(Key.of(selector).asString());
                continue;
            }
            var tag = Key.of(selector.substring(1));
            // Resolve native datapacks independently of CraftEngine's cached vanilla membership.
            var nativeTag = Bukkit.getTag(Tag.REGISTRY_ITEMS, NamespacedKey.fromString(tag.asString()), Material.class);
            if (nativeTag != null) nativeTag.getValues().forEach(material -> inputs.add(material.getKey().toString()));
            var custom = manager.customItemIdsByTag(tag);
            custom.forEach(item -> inputs.add(item.key().asString()));
            if (nativeTag == null && custom.isEmpty())
                fallback.forEach(item -> inputs.add(Key.of(item).asString()));
        }
        int count = section.getInt("count", 1);
        if (count < 1 || count > 64 || pending.values().stream().anyMatch(recipe -> recipe.inputs.stream().anyMatch(inputs::contains)))
            throw new IllegalArgumentException("Invalid or overlapping star-dust upgrade");
        pending.put(id, new Upgrade(Set.copyOf(inputs), section.getNonNullIdentifier("result").asString(), count));
    }
    @Override public void postProcess() { if (!failed) recipes = Map.copyOf(pending); }
    public Upgrade find(String input) { return recipes.values().stream().filter(recipe -> recipe.inputs.contains(input)).findFirst().orElse(null); }
    public Map<Key,Upgrade> recipes(){return recipes;}
}
