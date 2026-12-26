package ict.minesunshineone.nether.item;

import net.kaleidoscope.lib.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

/**
 * Prevents enchanting or combining kaleidoscope_nether:blowgun (whose carrier is minecraft:bow)
 * via enchanting tables or anvils while still allowing pure renames.
 */
public final class BlowgunAnvilListener implements Listener {
    public static final String BLOWGUN_ID = "kaleidoscope_nether:blowgun";

    private static boolean isBlowgun(ItemStack stack) {
        return stack != null && stack.getType() == Material.BOW && BLOWGUN_ID.equals(Items.id(stack));
    }

    private static boolean blockedAnvil(AnvilInventory anvil) {
        ItemStack left = anvil.getItem(0);
        ItemStack right = anvil.getItem(1);
        if (right == null || right.isEmpty()) {
            return false;
        }
        return isBlowgun(left) || isBlowgun(right);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void prepareEnchant(PrepareItemEnchantEvent event) {
        if (isBlowgun(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void enchant(EnchantItemEvent event) {
        if (isBlowgun(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepareAnvil(PrepareAnvilEvent event) {
        if (event.getView().getPlayer() instanceof Player player && !Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        if (blockedAnvil(event.getInventory())) {
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void takeAnvil(InventoryClickEvent event) {
        if (event.getRawSlot() == 2 && event.getInventory() instanceof AnvilInventory anvil && blockedAnvil(anvil)) {
            event.setCancelled(true);
        }
    }
}
