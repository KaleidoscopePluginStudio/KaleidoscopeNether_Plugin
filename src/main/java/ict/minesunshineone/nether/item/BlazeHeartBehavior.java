package ict.minesunshineone.nether.item;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.behavior.ItemBehavior;
import net.momirealms.craftengine.core.world.World;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Vanilla collision/drag/tracking plus source-only gravity and hit behavior. */
public final class BlazeHeartBehavior extends ItemBehavior implements Listener, AutoCloseable {
    public static final String ID = "kaleidoscope_nether:blaze_heart";
    private static final NamespacedKey MARK = new NamespacedKey("kaleidoscope_nether", "blaze_heart_projectile");
    private static final NamespacedKey SHOOTER_PLAYER = new NamespacedKey("kaleidoscope_nether", "blaze_heart_player");

    private final NetherPlatform platform;
    private final Set<UUID> activeProjectiles = ConcurrentHashMap.newKeySet();
    private volatile Runnable activeSync;

    public BlazeHeartBehavior(NetherPlatform platform) {
        this.platform = platform;
    }

    public boolean hasActiveProjectiles() {
        return !this.activeProjectiles.isEmpty();
    }

    public void onActiveChanged(Runnable sync) {
        this.activeSync = sync;
        if (sync != null) {
            sync.run();
        }
    }

    private void syncHook() {
        Runnable sync = this.activeSync;
        if (sync != null) {
            sync.run();
        }
    }

    private void track(UUID id) {
        if (this.activeProjectiles.add(id)) {
            syncHook();
        }
    }

    private void untrack(UUID id) {
        if (!this.activeProjectiles.isEmpty() && this.activeProjectiles.remove(id)) {
            syncHook();
        }
    }

    @EventHandler
    public void added(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Snowball snowball
                && Bukkit.isOwnedByCurrentRegion(snowball)
                && snowball.getPersistentDataContainer().has(MARK, PersistentDataType.BYTE)) {
            track(snowball.getUniqueId());
        }
    }

    @EventHandler
    public void loaded(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Snowball snowball
                    && Bukkit.isOwnedByCurrentRegion(snowball)
                    && snowball.getPersistentDataContainer().has(MARK, PersistentDataType.BYTE)) {
                track(snowball.getUniqueId());
            }
        }
    }

    @EventHandler
    public void removed(EntityRemoveFromWorldEvent event) {
        if (event.getEntity() instanceof Snowball) {
            untrack(event.getEntity().getUniqueId());
        }
    }

    private static boolean known(Location at) {
        return at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4) && Bukkit.isOwnedByCurrentRegion(at);
    }

    private static boolean ready(Player actor, Location before, EquipmentSlot slot, ItemStack held) {
        return Bukkit.isOwnedByCurrentRegion(actor)
                && actor.isValid()
                && !actor.isDead()
                && actor.getGameMode() != GameMode.SPECTATOR
                && actor.getWorld() == before.getWorld()
                && actor.getLocation().distanceSquared(before) == 0
                && held.equals(actor.getInventory().getItem(slot));
    }

    @Override
    public InteractionResult use(World level, net.momirealms.craftengine.core.entity.player.Player player, InteractionHand hand) {
        if (player == null || !(player.platformPlayer() instanceof Player actor) || !Bukkit.isOwnedByCurrentRegion(actor)) {
            return InteractionResult.FAIL;
        }
        EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        ItemStack held = actor.getInventory().getItem(slot).clone();
        Location before = actor.getLocation();
        if (!ItemPolicy.special(ID) || !Items.id(held).equals(ID) || !ready(actor, before, slot, held)) {
            return InteractionResult.FAIL;
        }
        Location spawn = actor.getEyeLocation().subtract(0, 0.1, 0);
        if (!known(spawn) || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, spawn) || !ready(actor, before, slot, held)) {
            return InteractionResult.FAIL;
        }
        Snowball projectile = spawn.getWorld().spawn(spawn, Snowball.class, entity -> {
            entity.setShooter(actor);
            entity.setItem(held.asOne());
            entity.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
            entity.getPersistentDataContainer().set(SHOOTER_PLAYER, PersistentDataType.STRING, actor.getUniqueId().toString());
            this.platform.shootFromRotation(entity, player.minecraftPlayer(), before.getPitch(), before.getYaw(), 0f, 1.5f, 1f);
            track(entity.getUniqueId());
        });
        if (!projectile.isValid() || !ready(actor, before, slot, held)) {
            untrack(projectile.getUniqueId());
            if (Bukkit.isOwnedByCurrentRegion(projectile) && projectile.isValid()) {
                projectile.remove();
            }
            return InteractionResult.FAIL;
        }
        if (actor.getGameMode() != GameMode.CREATIVE) {
            player.getItemInHand(hand).shrink(1);
        }
        before.getWorld().playSound(before, Sound.ENTITY_SNOWBALL_THROW, SoundCategory.NEUTRAL, 0.5f, 0.4f / (ThreadLocalRandom.current().nextFloat() * 0.4f + 0.8f));
        actor.incrementStatistic(Statistic.USE_ITEM, Material.PAPER);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private Snowball marked(Object raw) {
        if (this.activeProjectiles.isEmpty() || !this.activeProjectiles.contains(EntityProxy.INSTANCE.getUUID(raw))) {
            return null;
        }
        Entity entity = EntityProxy.INSTANCE.getBukkitEntity(raw);
        return entity instanceof Snowball snowball
                && Bukkit.isOwnedByCurrentRegion(snowball)
                && snowball.getPersistentDataContainer().has(MARK, PersistentDataType.BYTE)
                ? snowball
                : null;
    }

    public void tick(Object raw) {
        Snowball projectile = marked(raw);
        if (projectile != null && projectile.isValid() && projectile.hasGravity()) {
            EntityProxy.INSTANCE.setDeltaMovement(raw, Vec3Proxy.INSTANCE.add(EntityProxy.INSTANCE.getDeltaMovement(raw), 0, -0.03, 0));
        }
    }

    public boolean skipEntityHit(Object raw) {
        return marked(raw) != null;
    }

    private static boolean impactAllowed(Player shooter, Location at) {
        double[][] offsets = {{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (double[] offset : offsets) {
            Location sample = at.clone().add(offset[0], 0, offset[1]);
            if (!known(sample)
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(shooter, Flag.INTERACT, sample)
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(shooter, Flag.BREAK, sample)) {
                return false;
            }
        }
        return true;
    }

    public boolean hit(Object raw, Object result) {
        Snowball projectile = marked(raw);
        if (projectile == null) {
            return false;
        }
        boolean cancelled = this.platform.dispatchBlazeSuperHit(raw, result);
        if (cancelled || !projectile.isValid()) {
            untrack(projectile.getUniqueId());
            if (projectile.isValid()) {
                projectile.remove();
            }
            return true;
        }
        Location at = projectile.getLocation();
        try {
            if (!explosionRegion(at)) {
                return true;
            }
            Entity source = projectile;
            boolean playerThrown = projectile.getPersistentDataContainer().has(SHOOTER_PLAYER, PersistentDataType.STRING);
            if (projectile.getShooter() instanceof LivingEntity owner
                    && Bukkit.isOwnedByCurrentRegion(owner)
                    && owner.getWorld() == at.getWorld()
                    && owner.isValid()) {
                if (owner instanceof Player shooter && !impactAllowed(shooter, at)) {
                    return true;
                }
                source = owner;
            } else if (playerThrown && !at.getWorld().getPVP()) {
                // Shooter left the region/world or disconnected: never emit an unattributed explosion in a non-PvP world.
                return true;
            }
            at.getWorld().createExplosion(at.getX(), at.getY(), at.getZ(), 3f, false, false, source);
        } finally {
            untrack(projectile.getUniqueId());
            projectile.remove();
        }
        return true;
    }

    private static boolean explosionRegion(Location at) {
        org.bukkit.World world = at.getWorld();
        for (int x = (at.getBlockX() - 12) >> 4; x <= (at.getBlockX() + 12) >> 4; x++) {
            for (int z = (at.getBlockZ() - 12) >> 4; z <= (at.getBlockZ() + 12) >> 4; z++) {
                if (!world.isChunkLoaded(x, z) || !Bukkit.isOwnedByCurrentRegion(world, x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public void close() {
        this.activeSync = null;
        this.activeProjectiles.clear();
        HandlerList.unregisterAll(this);
    }
}
