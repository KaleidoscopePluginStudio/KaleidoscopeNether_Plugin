package ict.minesunshineone.nether.item;

import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import ict.minesunshineone.nether.effect.NetherEffectRules;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;
import java.lang.invoke.*;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;

public final class PoisonPotions implements Listener,AutoCloseable {
    public static final String EFFECT="kaleidoscope_nether:mysterious_poison",MARK="ict_kaleidoscope_nether_mysterious_poison";
    private static final NamespacedKey CLOUD=new NamespacedKey("kaleidoscope_nether","poison_cloud");
    private static final NamespacedKey CLOUD_PLAYER=new NamespacedKey("kaleidoscope_nether","poison_cloud_player");
    private final KaleidoscopeNetherPlugin plugin;
    private PoisonCloudHooks hooks;
    private static final MethodHandle AFFECTED,CAN_RECEIVE,CLOUD_OWNER;
    private static final Class<?> LIVING;
    static{try{LIVING=Class.forName("net.minecraft.world.entity.LivingEntity");AFFECTED=MethodHandles.publicLookup().findVirtual(LIVING,"isAffectedByPotions",MethodType.methodType(boolean.class)).asType(MethodType.methodType(boolean.class,Object.class));CAN_RECEIVE=MethodHandles.publicLookup().findVirtual(LIVING,"canBeAffected",MethodType.methodType(boolean.class,Class.forName("net.minecraft.world.effect.MobEffectInstance"))).asType(MethodType.methodType(boolean.class,Object.class,Object.class));CLOUD_OWNER=MethodHandles.publicLookup().findVirtual(Class.forName("net.minecraft.world.entity.AreaEffectCloud"),"setOwner",MethodType.methodType(void.class,LIVING)).asType(MethodType.methodType(void.class,Object.class,Object.class));}catch(ReflectiveOperationException error){throw new IllegalStateException("Native potion eligibility/ownership changed",error);}}
    private volatile boolean closed;
    public PoisonPotions(KaleidoscopeNetherPlugin plugin){this.plugin=plugin;}
    public void start(){if(!closed&&hooks==null)hooks=new PoisonCloudHooks(getClass().getClassLoader(), this::marked, this::customTarget, this::validateRecipient, this::applyCloud);}
    private static boolean eligible(LivingEntity target){if(!Bukkit.isOwnedByCurrentRegion(target)||target.isDead()||target instanceof Player player&&player.getGameMode()==GameMode.SPECTATOR)return false;try{return (boolean)AFFECTED.invokeExact(CraftEntityProxy.INSTANCE.getEntity(target));}catch(Throwable error){throw new IllegalStateException("Cannot evaluate native potion target",error);}}
    public static boolean isPoison(ItemStack stack){return stack!=null&&stack.getItemMeta() instanceof PotionMeta meta&&MARK.equals(meta.getCustomPotionName());}
    public void consumed(LivingEntity actor,ItemStack stack){if(stack.getType()==Material.POTION&&isPoison(stack))plugin.effects().apply(actor,EFFECT,1500,0);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void arrow(EntityDamageByEntityEvent event){if(event.getDamager() instanceof AbstractArrow arrow&&Bukkit.isOwnedByCurrentRegion(arrow)&&isPoison(arrow.getItem())&&event.getEntity() instanceof LivingEntity target)plugin.effects().arrowPoison(target);}
    private static boolean markedSplash(PotionSplashEvent event) {
        // 26.3 emits the water-impact subclass before making a lingering cloud (also for an empty marked potion).
        // Do not write potion intensity into that damage map or apply a full-strength dose on impact.
        var item = event.getPotion().getItem();
        return !(event instanceof io.papermc.paper.event.entity.WaterBottleSplashEvent)
                && item.getType() == Material.SPLASH_POTION && isPoison(item);
    }
    @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true) public void prepareSplash(PotionSplashEvent event) {
        if (!markedSplash(event)) return;
        var potion=event.getPotion();
        if (!Bukkit.isOwnedByCurrentRegion(potion)) return;
        var origin=potion.getLocation();
        var wanted=new HashMap<LivingEntity,Double>();
        // 1.21.1 builds an expanded projectile AABB, then tests center distance. The 26.3 event's
        // hitbox-distance recipients include a fringe beyond four blocks; don't leave these entries in the event.
        var bounds=potion.getBoundingBox().expand(4,2,4);
        for (var entity : origin.getWorld().getNearbyEntities(bounds,e->e instanceof LivingEntity)) {
            if (!(entity instanceof LivingEntity target) || !eligible(target)) continue;
            double intensity=NetherEffectRules.poisonSplashIntensity(target.getLocation().distanceSquared(origin),target.equals(event.getHitEntity()));
            if (intensity>0) wanted.put(target,intensity);
        }
        for (var offered : List.copyOf(event.getAffectedEntities())) if (!wanted.containsKey(offered)) event.setIntensity(offered,0);
        wanted.forEach(event::setIntensity);
    }
    private boolean pvp(LivingEntity target,Object source){return !(target instanceof Player)||!(source instanceof Player player)||player.getUniqueId().equals(target.getUniqueId())||target.getWorld().getPVP();}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void splash(PotionSplashEvent event) {
        if (!markedSplash(event)) return;
        var potion=event.getPotion();
        if (!Bukkit.isOwnedByCurrentRegion(potion)) return;
        var source=ict.minesunshineone.addons.util.RangedActors.owner(potion);
        for (var target : event.getAffectedEntities()) {
            if (!eligible(target) || target.getWorld()!=potion.getWorld() || !pvp(target,source)) continue;
            int ticks=NetherEffectRules.poisonSplashTicks(event.getIntensity(target));
            if (ticks>0) plugin.effects().apply(target,EFFECT,ticks,0);
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void rememberCloudShooter(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof ThrownPotion potion) || potion.getItem().getType()!=Material.LINGERING_POTION || !isPoison(potion.getItem())) return;
        if (potion.getShooter() instanceof Player player) {
            potion.getPersistentDataContainer().set(CLOUD_PLAYER,PersistentDataType.STRING,player.getUniqueId().toString());
        }
    }
    @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true) public void lingering(LingeringPotionSplashEvent event) {
        var potion=event.getEntity();
        if (!isPoison(potion.getItem())) return;
        var cloud=event.getAreaEffectCloud();
        Object owner=ict.minesunshineone.addons.util.RangedActors.nativeOwner(potion);
        if (owner!=null && LIVING.isInstance(owner) && cloud.getSource()==null) try {
            CLOUD_OWNER.invokeExact(CraftEntityProxy.INSTANCE.getEntity(cloud),owner);
        } catch (Throwable error) { throw new IllegalStateException("Cannot restore poison cloud shooter identity",error); }
        event.allowsEmptyCreation(true);
        cloud.getPersistentDataContainer().set(CLOUD,PersistentDataType.BYTE,(byte)1);
        // EntityReference may only retain a UUID after the player disconnects. Carry the known player type across saves, too.
        var source=cloud.getSource();
        if (source==null && owner!=null && EntityProxy.INSTANCE.getBukkitEntity(owner) instanceof LivingEntity actor) source=actor;
        String playerId=source instanceof Player player ? player.getUniqueId().toString() : source==null
                ? potion.getPersistentDataContainer().get(CLOUD_PLAYER,PersistentDataType.STRING) : null;
        if (playerId!=null) cloud.getPersistentDataContainer().set(CLOUD_PLAYER,PersistentDataType.STRING,playerId);
        cloud.setColor(Color.fromRGB(9055202));
    }
    private boolean cloudPvp(LivingEntity target, AreaEffectCloud cloud) {
        if (!(target instanceof Player player) || target.getWorld().getPVP()) return true;
        var source=cloud.getSource();
        if (source instanceof Player owner) return owner.getUniqueId().equals(player.getUniqueId());
        if (source!=null) return true;
        // No remote player state, name lookup or load: compare only a local entity's persistent identity.
        var savedOwner=cloud.getPersistentDataContainer().get(CLOUD_PLAYER,PersistentDataType.STRING);
        return savedOwner==null || player.getUniqueId().toString().equals(savedOwner);
    }
    private boolean marked(Object raw) {
        return !closed && EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof AreaEffectCloud cloud
                && cloud.getPersistentDataContainer().has(CLOUD, PersistentDataType.BYTE);
    }
    private boolean customTarget(Object rawCloud, Object rawTarget) {
        if (!(EntityProxy.INSTANCE.getBukkitEntity(rawCloud) instanceof AreaEffectCloud cloud)
                || !(EntityProxy.INSTANCE.getBukkitEntity(rawTarget) instanceof LivingEntity target)) return false;
        return cloud.isValid() && Bukkit.isOwnedByCurrentRegion(cloud) && eligible(target)
                && target.getWorld() == cloud.getWorld() && cloudPvp(target, cloud);
    }
    private boolean validateRecipient(Object[] args) {
        Object rawCloud = args[0], rawTarget = args[1];
        if (!(EntityProxy.INSTANCE.getBukkitEntity(rawCloud) instanceof AreaEffectCloud cloud)
                || !(EntityProxy.INSTANCE.getBukkitEntity(rawTarget) instanceof LivingEntity target)
                || !cloud.isValid() || !Bukkit.isOwnedByCurrentRegion(cloud) || !eligible(target) || target.getWorld()!=cloud.getWorld()) return false;
        if (cloudPvp(target, cloud)) return true;
        // PvP denial applies to custom poison, not to otherwise valid ordinary effects carried by a mixed potion.
        try {
            for (Object effect : (List<?>) args[2]) if ((boolean) CAN_RECEIVE.invokeExact(rawTarget, effect)) return true;
            return false;
        } catch (Throwable error) { throw new IllegalStateException("Cannot revalidate cloud recipient", error); }
    }
    private void applyCloud(Object rawCloud, Object rawTarget) {
        if (customTarget(rawCloud, rawTarget)) plugin.effects().apply((LivingEntity) EntityProxy.INSTANCE.getBukkitEntity(rawTarget), EFFECT, 375, 0);
    }
    @Override public void close(){closed=true;try{if(hooks!=null)hooks.close();}finally{HandlerList.unregisterAll(this);}}
}
