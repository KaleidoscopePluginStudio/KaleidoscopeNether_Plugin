package ict.minesunshineone.nether.item;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import ict.minesunshineone.nether.NetherPlatform;
import ict.minesunshineone.nether.effect.NetherEffectRules;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import net.kaleidoscope.lib.combat.RangedActors;
import net.kaleidoscope.lib.compat.DataComponentCompat;
import net.kaleidoscope.lib.effect.EffectEntities;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.core.item.component.DataComponentKeys;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.BoundingBox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PoisonPotions implements Listener, AutoCloseable {
    public static final String EFFECT = "kaleidoscope_nether:mysterious_poison";
    public static final String MARK = "ict_kaleidoscope_nether_mysterious_poison";
    private static final Set<String> POISON_IDS = Set.of(
            "kaleidoscope_nether:mysterious_poison_potion",
            "kaleidoscope_nether:mysterious_poison_splash_potion",
            "kaleidoscope_nether:mysterious_poison_lingering_potion",
            "kaleidoscope_nether:mysterious_poison_arrow"
    );
    private static final NamespacedKey CLOUD = new NamespacedKey("kaleidoscope_nether", "poison_cloud");
    private static final NamespacedKey CLOUD_PLAYER = new NamespacedKey("kaleidoscope_nether", "poison_cloud_player");

    private final KaleidoscopeNetherPlugin plugin;
    private final NetherPlatform platform;
    private final Set<UUID> activeClouds = ConcurrentHashMap.newKeySet();
    private NetherPlatform.ActiveHook hooks;
    private volatile boolean closed;

    public PoisonPotions(KaleidoscopeNetherPlugin plugin, NetherPlatform platform) {
        this.plugin = plugin;
        this.platform = platform;
    }

    public boolean hasActiveClouds() {
        return !this.activeClouds.isEmpty();
    }

    private void syncCloudHook() {
        NetherPlatform.ActiveHook active = this.hooks;
        if (active != null) {
            active.syncActive();
        }
    }

    private void trackCloud(UUID id) {
        if (this.activeClouds.add(id)) {
            syncCloudHook();
        }
    }

    private void untrackCloud(UUID id) {
        if (!this.activeClouds.isEmpty() && this.activeClouds.remove(id)) {
            syncCloudHook();
        }
    }

    public void start() {
        if (!this.closed && this.hooks == null) {
            this.hooks = this.platform.installPoisonCloudHooks(
                    getClass().getClassLoader(),
                    this::marked,
                    this::customTarget,
                    this::validateRecipient,
                    this::applyCloud,
                    this::hasActiveClouds
            );
        }
    }

    @EventHandler
    public void cloudAdded(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof AreaEffectCloud cloud
                && Bukkit.isOwnedByCurrentRegion(cloud)
                && cloud.getPersistentDataContainer().has(CLOUD, PersistentDataType.BYTE)) {
            trackCloud(cloud.getUniqueId());
        }
    }

    @EventHandler
    public void cloudsLoaded(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof AreaEffectCloud cloud
                    && Bukkit.isOwnedByCurrentRegion(cloud)
                    && cloud.getPersistentDataContainer().has(CLOUD, PersistentDataType.BYTE)) {
                trackCloud(cloud.getUniqueId());
            }
        }
    }

    @EventHandler
    public void cloudRemoved(EntityRemoveFromWorldEvent event) {
        if (!this.activeClouds.isEmpty() && event.getEntity() instanceof AreaEffectCloud) {
            untrackCloud(event.getEntity().getUniqueId());
        }
    }

    private boolean eligible(LivingEntity target) {
        if (!Bukkit.isOwnedByCurrentRegion(target) || !target.isValid() || target.isDead()
                || (target instanceof Player player && player.getGameMode() == GameMode.SPECTATOR)) {
            return false;
        }
        return this.platform.isAffectedByPotions(target);
    }

    public static boolean isPoison(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Material type = stack.getType();
        if (type != Material.POTION && type != Material.SPLASH_POTION
                && type != Material.LINGERING_POTION && type != Material.TIPPED_ARROW) {
            return false;
        }
        if (POISON_IDS.contains(Items.id(stack))) {
            return true;
        }
        Object contents = DataComponentCompat.getJavaComponent(stack, DataComponentKeys.POTION_CONTENTS);
        return contents instanceof Map<?, ?> map && MARK.equals(map.get("custom_name"));
    }

    public void consumed(LivingEntity actor, ItemStack stack) {
        if (stack.getType() == Material.POTION && isPoison(stack)) {
            this.plugin.effects().apply(actor, EFFECT, 1500, 0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void arrow(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof AbstractArrow arrow
                && Bukkit.isOwnedByCurrentRegion(arrow)
                && isPoison(arrow.getItemStack())
                && event.getEntity() instanceof LivingEntity target
                && eligible(target)) {
            this.plugin.effects().arrowPoison(target);
        }
    }

    private ThrownPotion markedSplash(PotionSplashEvent event) {
        // 26.3 emits WaterBottleSplashEvent subclass before making a lingering cloud; check by class name for 1.21.1 compat.
        if (this.closed || event.getClass().getName().endsWith(".WaterBottleSplashEvent")) {
            return null;
        }
        ThrownPotion potion = event.getPotion();
        if (!Bukkit.isOwnedByCurrentRegion(potion)) {
            return null;
        }
        ItemStack item = potion.getItem();
        return item.getType() == Material.SPLASH_POTION && isPoison(item) ? potion : null;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void prepareSplash(PotionSplashEvent event) {
        ThrownPotion potion = markedSplash(event);
        if (potion == null) {
            return;
        }
        Location origin = potion.getLocation();
        Map<LivingEntity, Double> wanted = new HashMap<>();
        BoundingBox bounds = potion.getBoundingBox().expand(4, 2, 4);
        for (LivingEntity target : EffectEntities.nearbyOwned(potion, bounds, LivingEntity.class)) {
            if (!eligible(target)) {
                continue;
            }
            double intensity = NetherEffectRules.poisonSplashIntensity(
                    target.getLocation().distanceSquared(origin), target.equals(event.getHitEntity()));
            if (intensity > 0) {
                wanted.put(target, intensity);
            }
        }
        for (LivingEntity offered : List.copyOf(event.getAffectedEntities())) {
            if (!wanted.containsKey(offered)) {
                event.setIntensity(offered, 0);
            }
        }
        wanted.forEach(event::setIntensity);
    }

    private static boolean pvp(LivingEntity target, Object source, ThrownPotion potion) {
        if (!(target instanceof Player) || target.getWorld().getPVP()) {
            return true;
        }
        if (source instanceof Player player) {
            return Bukkit.isOwnedByCurrentRegion(player) && player.getUniqueId().equals(target.getUniqueId());
        }
        if (source != null) {
            return true;
        }
        String savedOwner = potion.getPersistentDataContainer().get(CLOUD_PLAYER, PersistentDataType.STRING);
        return savedOwner == null || target.getUniqueId().toString().equals(savedOwner);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void splash(PotionSplashEvent event) {
        ThrownPotion potion = markedSplash(event);
        if (potion == null) {
            return;
        }
        LivingEntity source = RangedActors.owner(potion);
        for (LivingEntity target : event.getAffectedEntities()) {
            if (!eligible(target) || target.getWorld() != potion.getWorld() || !pvp(target, source, potion)) {
                continue;
            }
            int ticks = NetherEffectRules.poisonSplashTicks(event.getIntensity(target));
            if (ticks > 0) {
                this.plugin.effects().apply(target, EFFECT, ticks, 0);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void rememberCloudShooter(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof ThrownPotion potion)) {
            return;
        }
        Material type = potion.getItem().getType();
        if ((type != Material.LINGERING_POTION && type != Material.SPLASH_POTION) || !isPoison(potion.getItem())) {
            return;
        }
        if (potion.getShooter() instanceof Player player) {
            potion.getPersistentDataContainer().set(CLOUD_PLAYER, PersistentDataType.STRING, player.getUniqueId().toString());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void lingering(LingeringPotionSplashEvent event) {
        ThrownPotion potion = event.getEntity();
        if (!isPoison(potion.getItem())) {
            return;
        }
        AreaEffectCloud cloud = event.getAreaEffectCloud();
        Object owner = RangedActors.nativeOwner(potion);
        if (owner != null && cloud.getSource() == null) {
            this.platform.setCloudOwner(cloud, owner);
        }
        event.allowsEmptyCreation(true);
        cloud.getPersistentDataContainer().set(CLOUD, PersistentDataType.BYTE, (byte) 1);
        ProjectileSource source = cloud.getSource();
        if (source == null && owner != null && EntityProxy.INSTANCE.getBukkitEntity(owner) instanceof LivingEntity actor) {
            source = actor;
        }
        String playerId = source instanceof Player player
                ? player.getUniqueId().toString()
                : (source == null ? potion.getPersistentDataContainer().get(CLOUD_PLAYER, PersistentDataType.STRING) : null);
        if (playerId != null) {
            cloud.getPersistentDataContainer().set(CLOUD_PLAYER, PersistentDataType.STRING, playerId);
        }
        cloud.setColor(Color.fromRGB(9055202));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void trackLingering(LingeringPotionSplashEvent event) {
        ThrownPotion potion = event.getEntity();
        if (!this.closed && isPoison(potion.getItem())) {
            AreaEffectCloud cloud = event.getAreaEffectCloud();
            if (cloud.getPersistentDataContainer().has(CLOUD, PersistentDataType.BYTE)) {
                trackCloud(cloud.getUniqueId());
            }
        }
    }

    private static boolean cloudPvp(LivingEntity target, AreaEffectCloud cloud) {
        if (!(target instanceof Player player) || target.getWorld().getPVP()) {
            return true;
        }
        ProjectileSource source = cloud.getSource();
        if (source instanceof Player owner) {
            return Bukkit.isOwnedByCurrentRegion(owner) && owner.getUniqueId().equals(player.getUniqueId());
        }
        if (source != null) {
            return true;
        }
        String savedOwner = cloud.getPersistentDataContainer().get(CLOUD_PLAYER, PersistentDataType.STRING);
        return savedOwner == null || player.getUniqueId().toString().equals(savedOwner);
    }

    private boolean marked(Object raw) {
        return !this.closed
                && !this.activeClouds.isEmpty()
                && this.activeClouds.contains(EntityProxy.INSTANCE.getUUID(raw))
                && EntityProxy.INSTANCE.getBukkitEntity(raw) instanceof AreaEffectCloud cloud
                && Bukkit.isOwnedByCurrentRegion(cloud);
    }

    private boolean customTarget(Object rawCloud, Object rawTarget) {
        if (!(EntityProxy.INSTANCE.getBukkitEntity(rawCloud) instanceof AreaEffectCloud cloud)
                || !(EntityProxy.INSTANCE.getBukkitEntity(rawTarget) instanceof LivingEntity target)) {
            return false;
        }
        return Bukkit.isOwnedByCurrentRegion(cloud)
                && cloud.isValid()
                && eligible(target)
                && target.getWorld() == cloud.getWorld()
                && cloudPvp(target, cloud);
    }

    private boolean validateRecipient(Object[] args) {
        Object rawCloud = args[0];
        Object rawTarget = args[1];
        if (!(EntityProxy.INSTANCE.getBukkitEntity(rawCloud) instanceof AreaEffectCloud cloud)
                || !(EntityProxy.INSTANCE.getBukkitEntity(rawTarget) instanceof LivingEntity target)
                || !Bukkit.isOwnedByCurrentRegion(cloud)
                || !cloud.isValid()
                || !eligible(target)
                || target.getWorld() != cloud.getWorld()) {
            return false;
        }
        if (cloudPvp(target, cloud)) {
            return true;
        }
        for (Object effect : (List<?>) args[2]) {
            if (this.platform.canReceiveEffect(rawTarget, effect)) {
                return true;
            }
        }
        return false;
    }

    private void applyCloud(Object rawCloud, Object rawTarget) {
        if (customTarget(rawCloud, rawTarget)) {
            this.plugin.effects().apply((LivingEntity) EntityProxy.INSTANCE.getBukkitEntity(rawTarget), EFFECT, 375, 0);
        }
    }

    @Override
    public void close() {
        this.closed = true;
        this.activeClouds.clear();
        try {
            if (this.hooks != null) {
                this.hooks.close();
            }
        } catch (Exception error) {
            throw new IllegalStateException("Cannot close poison cloud hooks", error);
        } finally {
            HandlerList.unregisterAll(this);
        }
    }
}
