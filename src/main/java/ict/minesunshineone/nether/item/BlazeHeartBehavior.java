package ict.minesunshineone.nether.item;

import ict.minesunshineone.addons.util.SourceItems;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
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
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ThreadLocalRandom;

/** Vanilla collision/drag/tracking plus source-only gravity and hit behavior. */
public final class BlazeHeartBehavior extends ItemBehavior {
    public static final String ID = "kaleidoscope_nether:blaze_heart";
    private static final NamespacedKey MARK = new NamespacedKey("kaleidoscope_nether", "blaze_heart_projectile");
    private static final MethodHandle SUPER_HIT = superHit();
    private static final MethodHandle HIT_CANCELLED = cancelled();

    private static MethodHandle superHit() {
        try {
            Class<net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball> snowball =
                    net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball.class;
            return MethodHandles.privateLookupIn(snowball, MethodHandles.lookup())
                    .findSpecial(Projectile.class, "onHit", MethodType.methodType(void.class, HitResult.class), snowball)
                    .asType(MethodType.methodType(void.class, Object.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static MethodHandle cancelled() {
        try {
            return MethodHandles.privateLookupIn(Projectile.class, MethodHandles.lookup())
                    .findGetter(Projectile.class, "hitCancelled", boolean.class)
                    .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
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
        if (!SourceItems.id(held).equals(ID) || !ready(actor, before, slot, held)) {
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
            ((Projectile) BukkitAdaptor.adapt(entity).minecraftEntity()).shootFromRotation(
                    (net.minecraft.world.entity.Entity) player.minecraftPlayer(),
                    before.getPitch(),
                    before.getYaw(),
                    0f,
                    1.5f,
                    1f
            );
        });
        if (!projectile.isValid() || !ready(actor, before, slot, held)) {
            if (Bukkit.isOwnedByCurrentRegion(projectile) && projectile.isValid()) {
                projectile.remove();
            }
            return InteractionResult.FAIL;
        }
        if (actor.getGameMode() != GameMode.CREATIVE) {
            player.getItemInHand(hand).shrink(1);
        }
        before.getWorld().playSound(before, Sound.ENTITY_SNOWBALL_THROW, SoundCategory.NEUTRAL, 0.5f, 0.4f / (ThreadLocalRandom.current().nextFloat() * 0.4f + 0.8f));
        // shortcut: native clients have no Mod item-use statistic; track the CE paper carrier until custom statistics exist.
        actor.incrementStatistic(Statistic.USE_ITEM, Material.PAPER);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private static Snowball marked(Object raw) {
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

    public boolean hit(Object raw, Object result) {
        Snowball projectile = marked(raw);
        if (projectile == null) {
            return false;
        }
        try {
            SUPER_HIT.invokeExact(raw, result);
            if ((boolean) HIT_CANCELLED.invokeExact(raw) || !projectile.isValid()) {
                return true;
            }
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot dispatch source projectile hit", error);
        }
        Location at = projectile.getLocation();
        try {
            // shortcut: impacts outside the loaded owning-region explosion envelope are refused; validate a cross-region explosion path before relaxing this guard.
            if (!explosionRegion(at)) {
                return true;
            }
            Entity source = projectile;
            if (projectile.getShooter() instanceof LivingEntity owner
                    && Bukkit.isOwnedByCurrentRegion(owner)
                    && owner.getWorld() == at.getWorld()
                    && owner.isValid()) {
                source = owner;
            }
            at.getWorld().createExplosion(at.getX(), at.getY(), at.getZ(), 3f, false, false, source);
        } finally {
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
}
