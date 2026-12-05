package ict.minesunshineone.nether.item;

import ict.minesunshineone.addons.recipe.SourceRules;
import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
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
                || event.getSlotType() == InventoryType.SlotType.RESULT || event.getSlotType() == InventoryType.SlotType.OUTSIDE) return;
        ItemStack cursor = event.getCursor(), slot = event.getCurrentItem();
        boolean cursorDust = SourceItems.id(cursor).equals("kaleidoscope_nether:star_dust");
        boolean slotDust = SourceItems.id(slot).equals("kaleidoscope_nether:star_dust");
        if (cursorDust == slotDust || cursor == null || cursor.isEmpty() || slot == null || slot.isEmpty()) return;
        ItemStack dust = (cursorDust ? cursor : slot).clone(), target = (cursorDust ? slot : cursor).clone();
        ItemStack replacement = null, extra = null;
        var upgrade = plugin.stars().find(SourceItems.id(target));
        if (upgrade != null) {
            ItemStack result = SourceItems.create(upgrade.result(), upgrade.count());
            if (result == null || result.getAmount() > result.getMaxStackSize()) { event.setCancelled(true); return; }
            target.subtract(1);
            if (target.isEmpty()) replacement = result;
            else { replacement = target; extra = result; }
        } else if (plugin.getConfig().getBoolean("star-dust.repair-enabled", true) && target.getItemMeta() instanceof Damageable damage && damage.hasDamage()) {
            int maximum = ItemStackUtils.wrap(target).maxDamage();
            if (maximum <= 0) return;
            int percentage = plugin.getConfig().getInt("star-dust.repair-percentage", 25), flat = plugin.getConfig().getInt("star-dust.repair-flat", 150);
            try { damage.setDamage(SourceRules.repairedDamage(maximum, damage.getDamage(), percentage, flat)); }
            catch (IllegalArgumentException invalid) { event.setCancelled(true); player.sendMessage("星尘修复配置无效，未消耗物品"); return; }
            target.setItemMeta(damage); replacement = target;
        }
        if (replacement == null) return;
        event.setCancelled(true); dust.subtract(1);
        event.setCurrentItem(cursorDust ? replacement : dust);
        event.getView().setCursor(cursorDust ? dust : replacement);
        if (extra != null) player.getInventory().addItem(extra).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.getWorld().playSound(player.getLocation(), "kaleidoscope_nether:star_dust_repair", .8f, 1);
    }
}
