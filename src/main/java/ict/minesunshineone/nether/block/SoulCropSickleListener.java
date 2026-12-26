package ict.minesunshineone.nether.block;
import ict.minesunshineone.nether.block.behavior.SoulCropBehavior;

import net.kaleidoscope.cookery.api.event.SickleHarvestEvent;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import org.bukkit.Bukkit;
import org.bukkit.event.*;
import org.bukkit.inventory.EquipmentSlot;

/** Loaded only with Kitchen; the source sickle supplies an empty tool for this crop's loot. */
public final class SoulCropSickleListener implements Listener {
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void harvest(SickleHarvestEvent event){
        var at=event.block().getLocation();if(!Bukkit.isOwnedByCurrentRegion(at)||!Bukkit.isOwnedByCurrentRegion(event.player()))return;
        var behavior=SoulCropBehavior.from(CraftEngineBlocks.getCustomBlockState(event.block()));if(behavior==null)return;
        var sickle=event.sickle();
        EquipmentSlot hand=sickle!=null&&!sickle.equals(event.player().getInventory().getItemInMainHand())
                &&sickle.equals(event.player().getInventory().getItemInOffHand())
                ?EquipmentSlot.OFF_HAND:EquipmentSlot.HAND;
        event.setCancelled(true);event.setCostDurability(behavior.harvest(event.player(),at,true,hand));
    }
}
