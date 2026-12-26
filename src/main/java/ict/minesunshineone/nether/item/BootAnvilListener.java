package ict.minesunshineone.nether.item;

import net.kaleidoscope.lib.recipe.CraftingPolicy;

import ict.minesunshineone.nether.recipe.BootUpgradeRecipes;
import net.kaleidoscope.lib.compat.DataComponentCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.component.DataComponentKeys;
import net.momirealms.craftengine.core.util.VersionHelper;
import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.AnvilInventory;

public final class BootAnvilListener implements Listener {
    private final BootUpgradeRecipes recipes;
    public BootAnvilListener(BootUpgradeRecipes recipes){this.recipes=recipes;}
    // CE's earlier HIGHEST listener rejects mixed custom IDs before this explicit source upgrade is supplied.
    @EventHandler(priority=EventPriority.HIGHEST) public void prepare(PrepareAnvilEvent event){
        if(!(event.getView().getPlayer() instanceof Player player)||!Bukkit.isOwnedByCurrentRegion(player))return;
        var left=event.getInventory().getItem(0);var right=event.getInventory().getItem(1);
        if(left==null||left.isEmpty()||right==null||right.isEmpty()||!left.getType().name().endsWith("_BOOTS"))return;
        var recipe = recipes.find(Items.id(right));
        if (recipe == null) return;
        if (!CraftingPolicy.allowed(recipe.recipeId(), Items.id(left))
                || left.getAmount() != 1
                || (VersionHelper.isOrAbove1_21_2 && !DataComponentCompat.hasComponent(left, DataComponentKeys.ENCHANTABLE))) {
            event.setResult(null);
            return;
        }
        if (right.getAmount() < recipe.materials() || left.getEnchantmentLevel(recipe.enchantment()) > 0) {
            event.setResult(null);
            return;
        }
        for (Enchantment existing : left.getEnchantments().keySet()) {
            if (existing.conflictsWith(recipe.enchantment())) {
                event.setResult(null);
                return;
            }
        }
        var result=ItemStackUtils.wrap(left.clone());result.removeTag("StriderShellCount");var output=ItemStackUtils.getBukkitStack(result);var meta=output.getItemMeta();
        meta.addEnchant(recipe.enchantment(),recipe.level(),true);
        String rename = event.getView().getRenameText();
        if (rename != null && !rename.isBlank()) {
            Component existingName = meta.displayName();
            String currentPlain = existingName == null ? "" : PlainTextComponentSerializer.plainText().serialize(existingName);
            if (!rename.equals(currentPlain)) {
                meta.displayName(Component.text(rename));
            }
        }
        output.setItemMeta(meta);
        if (!CraftingPolicy.allowed(recipe.recipeId(), Items.id(output))) { event.setResult(null); return; }
        event.getView().setRepairItemCountCost(recipe.materials());event.getView().setRepairCost(recipe.experience());event.setResult(output);
    }

    // A preview created before policy reload must not charge experience or consume the shell.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void take(InventoryClickEvent event) {
        if (event.getRawSlot() != 2 || !(event.getInventory() instanceof AnvilInventory anvil)) return;
        var left = anvil.getItem(0);
        var right = anvil.getItem(1);
        if (left == null || right == null || right.isEmpty() || !left.getType().name().endsWith("_BOOTS")) return;
        var recipe = recipes.find(Items.id(right));
        if (recipe != null && (!CraftingPolicy.allowed(recipe.recipeId(), Items.id(left))
                || !CraftingPolicy.allowedResult(Items.id(event.getCurrentItem())))) event.setCancelled(true);
    }
}
