package ict.minesunshineone.nether.item;

import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.behavior.ItemBehavior;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.item.ItemStackProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import java.lang.invoke.*;
import java.util.function.UnaryOperator;

/** Successful native completion owns food settlement; Bukkit events only gate cancelled consumption. */
public final class NetherFoodListener extends ItemBehavior implements Listener {
    public static final String STEAK="kaleidoscope_nether:everlasting_flame_steak";
    private record Settings(boolean enabled,int cooldown){}
    private final KaleidoscopeNetherPlugin plugin;
    private volatile Settings settings;
    private static final MethodHandle IGNITE,RESPAWN;
    static {try{var lookup=MethodHandles.publicLookup();IGNITE=lookup.unreflect(Class.forName("net.minecraft.world.entity.Entity").getMethod("igniteForSeconds",float.class));RESPAWN=lookup.unreflect(Class.forName("net.minecraft.server.level.ServerPlayer").getMethod("getRespawnConfig"));}
        catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}}
    public NetherFoodListener(KaleidoscopeNetherPlugin plugin) { this.plugin = plugin;reload(); }
    public void reload(){boolean enabled=plugin.getConfig().getBoolean("everlasting-flame-steak.enabled",true);int cooldown=plugin.getConfig().getInt("everlasting-flame-steak.cooldown",300);if(cooldown<0||cooldown>1200)throw new IllegalArgumentException("不灭牛排冷却应为0..1200 tick；保留上一份可用设置");settings=new Settings(enabled,cooldown);}
    @Override public InteractionResult use(net.momirealms.craftengine.core.world.World world,net.momirealms.craftengine.core.entity.player.Player player,InteractionHand hand){if(player==null)return InteractionResult.PASS;var actor=(Player)player.platformPlayer();var stack=(ItemStack)player.getItemInHand(hand).platformItem();return !settings.enabled||actor.hasCooldown(stack)?InteractionResult.FAIL:InteractionResult.PASS;}
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void finish(PlayerItemConsumeEvent event) {
        ItemStack item=event.getItem();
        if(!SourceItems.id(item).equals(STEAK))return;
        if(!settings.enabled||event.getPlayer().hasCooldown(item)){
            event.setCancelled(true);
            return;
        }
        // The native client predicts removing food. Returning the same NMS reference does not
        // dirty the authoritative hand slot, so use the native consume-replacement resync path.
        // Keep the separate native restoration for direct stack completion and honor an earlier replacement.
        if(event.getReplacement()==null)event.setReplacement(item.clone());
    }
    public UnaryOperator<Object> restore(Object nativeStack){if(!SourceItems.id(ItemStackUtils.asCraftMirror(nativeStack)).equals(STEAK))return null;int count=ItemStackProxy.INSTANCE.getCount(nativeStack);return ignored->{ItemStackProxy.INSTANCE.setCount(nativeStack,count);return nativeStack;};}
    public void committed(LivingEntity actor,ItemStack food) {
        if(!(actor instanceof Player player)||!Bukkit.isOwnedByCurrentRegion(player))return;String id=SourceItems.id(food);
        if (id.equals("kaleidoscope_nether:everlasting_flame_steak")) {
            player.setCooldown(food,settings.cooldown);
        } else if (id.equals("kaleidoscope_nether:lava_roasted_chicken")) {
            player.getWorld().playSound(player.getLocation(),"kaleidoscope_nether:lava_roasted_chicken_eat",SoundCategory.PLAYERS,1,1);
            try{IGNITE.invoke(CraftEntityProxy.INSTANCE.getEntity(player),29f);}catch(Throwable error){throw new IllegalStateException("Cannot apply source chicken ignition",error);}
        } else if (id.equals("kaleidoscope_nether:soul_return_rice")||id.equals("kaleidoscope_nether:forgetfulness_soup")) {
            Location target=teleportTarget(player,id);
            if(target!=null)teleport(player,target);
        }
    }
    private static Location teleportTarget(Player player,String id) {
        Location target;
        if(id.equals("kaleidoscope_nether:soul_return_rice"))target=player.getLastDeathLocation();
        else {
            target = player.getRespawnLocation(false);
            if (target == null) {
                try{if(RESPAWN.invoke(CraftEntityProxy.INSTANCE.getEntity(player))!=null)return null;}catch(Throwable error){throw new IllegalStateException("Cannot read source respawn position",error);}
                var world=Bukkit.getWorld(NamespacedKey.minecraft("overworld"));
                if(world==null)return null;
                target = world.getSpawnLocation();
            }
        }
        return target==null||target.getWorld()==null?null:new Location(target.getWorld(),target.getBlockX()+.5,target.getBlockY(),target.getBlockZ()+.5,player.getYaw(),player.getPitch());
    }
    private void teleport(org.bukkit.entity.Player player, Location target) {
        player.getScheduler().run(plugin,task->{
            if(!plugin.isEnabled()||!player.isValid()||player.isDead())return;
            // This 26.3 Folia async path does not emit the cancellable player teleport event.
            var event=new PlayerTeleportEvent(player,player.getLocation(),target.clone(),PlayerTeleportEvent.TeleportCause.PLUGIN);
            if(!event.callEvent()||!plugin.isEnabled()||!Bukkit.isOwnedByCurrentRegion(player)||!player.isValid()||player.isDead())return;
            Location approved=event.getTo();if(approved==null||approved.getWorld()==null)return;approved=approved.clone();
            try{approved.checkFinite();}catch(IllegalArgumentException invalid){plugin.getLogger().warning("Source food teleport listener supplied a non-finite destination; native food settlement retained");return;}
            player.teleportAsync(approved,PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(success->{
                if(success&&plugin.isEnabled())player.getScheduler().run(plugin,sound->{if(player.isValid()&&!player.isDead())player.getWorld().playSound(player.getLocation(),Sound.ENTITY_ENDERMAN_TELEPORT,SoundCategory.PLAYERS,1,1);},null);
            }).exceptionally(error->{plugin.getLogger().log(java.util.logging.Level.WARNING,"Source food teleport failed; native food settlement retained",error);return null;});
        },null);
    }
}
