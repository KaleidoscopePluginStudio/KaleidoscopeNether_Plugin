package ict.minesunshineone.nether;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/**
 * Strongly typed boundary between Paper-1.21.1-clean main code and multi-version NMS/ByteBuddy compat adapters.
 */
public interface NetherPlatform {
    interface RespawnSnapshot {
        /** Reports only a valid stand-up position. The destination region need not own the player. */
        void resolve(Plugin plugin, Consumer<Location> onFound);
    }

    interface ActiveHook extends AutoCloseable {
        void syncActive();

        @Override
        void close();
    }

    static NetherPlatform load() {
        try {
            return (NetherPlatform) Class.forName("ict.minesunshineone.nether.compat.NetherPlatformImpl")
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot load Nether multi-version compat adapter", error);
        }
    }

    boolean inNether(LivingEntity actor);

    void tickStarBlessingHealing(Player player);

    int nativeTickCount(LivingEntity actor);

    int armor(Object nativeLivingEntity);

    LivingEntity attacker(Object nativeDamageSource);

    boolean horizontal(LivingEntity actor);

    boolean suppressSliding(LivingEntity actor);

    boolean isFireDamage(DamageSource source);

    Block below(LivingEntity actor, boolean affectsMovement);

    float friction(Block block);

    void stopTargeting(Mob mob);

    void igniteForSeconds(Player player, float seconds);

    /** Read on the player thread. Only an absent configuration returns null, not a missing world or invalid bed. */
    RespawnSnapshot snapshotRespawn(Player player);

    boolean hasItemCooldown(Player player, ItemStack stack);

    void setItemCooldown(Player player, ItemStack stack, int ticks);

    boolean isAffectedByPotions(LivingEntity target);

    boolean canReceiveEffect(Object nativeLivingEntity, Object nativeMobEffectInstance);

    void setCloudOwner(AreaEffectCloud cloud, Object nativeOwner);

    void shootFromRotation(Snowball projectile, Object nativeShooter, float pitch, float yaw, float roll, float speed, float divergence);

    boolean dispatchBlazeSuperHit(Object rawProjectile, Object hitResult);

    ActiveHook installSpeedHook(Function<Object, Float> speedCallback, BooleanSupplier speedActive);

    ActiveHook installBlazeHeartHooks(Consumer<Object> tick, BiPredicate<Object, Object> hit,
                                      Predicate<Object> skipEntityHit, BooleanSupplier active);

    AutoCloseable installBlowgunHooks(Function<Object, AutoCloseable> scope, IntFunction<Float> power);

    ActiveHook installPoisonCloudHooks(ClassLoader loader, Predicate<Object> marked, BiPredicate<Object, Object> eligible,
                                       Predicate<Object[]> guard, BiConsumer<Object, Object> effect, BooleanSupplier active);
}
