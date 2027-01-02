package ict.minesunshineone.nether;

import net.kaleidoscope.lib.compat.CompatLoader;
import net.kaleidoscope.lib.hook.ActiveHook;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/**
 * Strongly typed boundary between Paper-1.21.1-clean main code and multi-version NMS/ByteBuddy compat adapters.
 */
public interface NetherPlatform {
    static NetherPlatform load() {
        return CompatLoader.create("ict.minesunshineone.nether.compat.NetherPlatformImpl", NetherPlatform.class);
    }

    boolean inNether(LivingEntity actor);

    void healStarBlessing(Player player, float fraction);

    int nativeTickCount(LivingEntity actor);

    int armor(Object nativeLivingEntity);

    UUID causingEntityUuid(Object nativeDamageSource);

    LivingEntity attacker(Object nativeDamageSource);

    boolean horizontal(LivingEntity actor);

    boolean suppressSliding(LivingEntity actor);

    boolean isFireDamage(DamageSource source);

    Float belowFriction(LivingEntity actor);

    boolean isOnMagma(LivingEntity actor);

    void stopTargeting(Mob mob);

    void igniteForSeconds(Player player, float seconds);

    boolean isAffectedByPotions(LivingEntity target);

    void setCloudOwner(AreaEffectCloud cloud, Object nativeOwner);

    void shootFromRotation(Snowball projectile, Object nativeShooter, float pitch, float yaw, float roll, float speed, float divergence);

    boolean dispatchBlazeSuperHit(Object rawProjectile, Object hitResult);

    ActiveHook installSpeedHook(Function<Object, Float> speedCallback, boolean initiallyActive);

    ActiveHook installBlazeHeartHooks(Consumer<Object> tick, BiPredicate<Object, Object> hit,
                                      Predicate<Object> skipEntityHit, boolean initiallyActive);

    AutoCloseable installBlowgunHooks(Function<Object, AutoCloseable> scope, IntFunction<Float> power);

    ActiveHook installPoisonCloudHooks(Predicate<Object> marked, BiPredicate<Object, Object> eligible,
                                       BiFunction<Object, Object, Boolean> guard, BiConsumer<Object, Object> effect,
                                       boolean initiallyActive);
}
