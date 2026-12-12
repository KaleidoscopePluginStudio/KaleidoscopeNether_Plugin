package ict.minesunshineone.nether.item;

import ict.minesunshineone.nether.recipe.BootUpgradeRecipes;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.PrepareAnvilEvent;

public final class BootAnvilListener implements Listener {
    private final BootUpgradeRecipes recipes;
    public BootAnvilListener(BootUpgradeRecipes recipes){this.recipes=recipes;}
    // CE's earlier HIGHEST listener rejects mixed custom IDs before this explicit source upgrade is supplied.
    @EventHandler(priority=EventPriority.HIGHEST) public void prepare(PrepareAnvilEvent event){
        if(!(event.getView().getPlayer() instanceof Player player)||!Bukkit.isOwnedByCurrentRegion(player))return;
        var left=event.getInventory().getItem(0);var right=event.getInventory().getItem(1);
        if(left==null||left.isEmpty()||!left.getType().name().endsWith("_BOOTS"))return;
        var recipe=recipes.find(Items.id(right));if(recipe==null||right.getAmount()<recipe.materials()||left.getEnchantmentLevel(recipe.enchantment())>0)return;
        for (Enchantment existing : left.getEnchantments().keySet()) {
            if (existing.conflictsWith(recipe.enchantment())) {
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
        event.getView().setRepairItemCountCost(recipe.materials());event.getView().setRepairCost(recipe.experience());event.setResult(output);
    }
}
