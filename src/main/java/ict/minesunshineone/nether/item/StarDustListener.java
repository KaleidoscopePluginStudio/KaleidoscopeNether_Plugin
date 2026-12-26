package ict.minesunshineone.nether.item;

import net.kaleidoscope.lib.recipe.CraftingPolicy;

import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.SourceRules;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/** Both native secondary-click orientations: dust on the cursor or dust in the slot. */
public final class StarDustListener implements Listener {
    private final KaleidoscopeNetherPlugin plugin;
    public StarDustListener(KaleidoscopeNetherPlugin plugin) { this.plugin = plugin; }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void use(InventoryClickEvent event) {
        if (event.getClick() != ClickType.RIGHT || event.getClickedInventory() == null || !(event.getWhoClicked() instanceof Player player)
                || !Bukkit.isOwnedByCurrentRegion(player) || player.getGameMode() == GameMode.SPECTATOR
                || event.getClickedInventory() != player.getInventory()
                || (event.getSlotType() != InventoryType.SlotType.CONTAINER && event.getSlotType() != InventoryType.SlotType.QUICKBAR)
                || event.getSlot() < 0 || event.getSlot() >= 36) return;
        ItemStack cursor = event.getCursor(), slot = event.getCurrentItem();
        if (cursor == null || cursor.isEmpty() || slot == null || slot.isEmpty()) return;
        if (cursor.getType() != Material.PAPER && slot.getType() != Material.PAPER) return;
        String cursorId = Items.id(cursor), slotId = Items.id(slot);
        boolean cursorDust = cursorId.equals("kaleidoscope_nether:star_dust");
        if (cursorDust == slotId.equals("kaleidoscope_nether:star_dust")) return;
        ItemStack dust = (cursorDust ? cursor : slot).clone(), target = (cursorDust ? slot : cursor).clone();
        ItemStack replacement = null, extra = null;
        String targetId = cursorDust ? slotId : cursorId;
        var settings = plugin.parameters();
        var upgrade = plugin.stars().find(targetId);
        // A blocked conversion still owns this input. Never repurpose the click as a durability repair.
        if (upgrade != null) {
            if (!CraftingPolicy.allowed(upgrade.recipeId(), upgrade.result())) { event.setCancelled(true); return; }
            ItemStack result = Items.create(upgrade.result(), upgrade.count());
            if (result == null || result.getAmount() > result.getMaxStackSize()) { event.setCancelled(true); return; }
            target.subtract(1);
            if (target.isEmpty()) replacement = result;
            else { replacement = target; extra = result; }
        } else if (settings.repairEnabled() && target.getAmount() == 1
                && target.getItemMeta() instanceof Damageable damage
                && damage.hasDamage() && !damage.isUnbreakable()) {
            if (!CraftingPolicy.allowedResult(targetId)) { event.setCancelled(true); return; }
            int maximum = ItemStackUtils.wrap(target).maxDamage();
            if (maximum <= 0) return;
            int percentage = settings.repairPercentage(), flat = settings.repairFlat();
            try { damage.setDamage(SourceRules.repairedDamage(maximum, damage.getDamage(), percentage, flat)); }
            catch (IllegalArgumentException invalid) { event.setCancelled(true); player.sendMessage("星尘修复配置无效，未消耗物品"); return; }
            target.setItemMeta(damage); replacement = target;
        }
        if (replacement == null) return;
        event.setCancelled(true);
        if (!CraftingPolicy.allowed(upgrade == null ? null : upgrade.recipeId(), Items.id(extra == null ? replacement : extra))) return;
        dust.subtract(1);
        event.setCurrentItem(cursorDust ? replacement : dust);
        event.getView().setCursor(cursorDust ? dust : replacement);
        if (extra != null) player.getInventory().addItem(extra).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.getWorld().playSound(player.getLocation(), "kaleidoscope_nether:star_dust_repair", .8f, 1);
    }
}
