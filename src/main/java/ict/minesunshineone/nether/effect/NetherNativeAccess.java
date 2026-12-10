package ict.minesunshineone.nether.effect;

import ict.minesunshineone.addons.util.RangedActors;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Block;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.damage.CraftDamageSourceProxy;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

/** Only methods confirmed in the supplied 26.3 server are used; all world reads stay on owned loaded positions. */
public final class NetherNativeAccess {
    private static net.minecraft.world.entity.LivingEntity nativeEntity(LivingEntity actor) {
        return (net.minecraft.world.entity.LivingEntity) BukkitAdaptor.adapt(actor).minecraftEntity();
    }

    /** Keep the source float amount and native health/regain transaction on the player's region. */
    public void tickStarBlessingHealing(Player player) {
        if (!Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()) {
            return;
        }
        net.minecraft.world.entity.LivingEntity actor = nativeEntity(player);
        // Bukkit getTicksLived is persisted totalEntityAge, not the source's per-instance tickCount.
        if (actor.tickCount % 10 != 0) {
            return;
        }
        actor.heal(NetherEffectRules.starBlessingHeal(actor.getMaxHealth()));
    }

    /** Native per-instance clock used by source effects, distinct from Bukkit's persisted entity age. */
    public int nativeTickCount(LivingEntity actor) {
        return nativeEntity(actor).tickCount;
    }

    public int armor(Object actor) {
        return ((net.minecraft.world.entity.LivingEntity) actor).getArmorValue();
    }

    public LivingEntity attacker(Object source) {
        net.minecraft.world.damagesource.DamageSource nativeSource = (net.minecraft.world.damagesource.DamageSource) source;
        Entity actor = nativeSource.getEntity();
        if (actor != null && EntityProxy.INSTANCE.getBukkitEntity(actor) instanceof LivingEntity living) {
            return living;
        }
        Entity projectile = nativeSource.getDirectEntity();
        if (projectile == null || (actor != null && actor != projectile)
                || !(EntityProxy.INSTANCE.getBukkitEntity(projectile) instanceof Projectile arrow)) {
            return null;
        }
        return RangedActors.foreignOwner(arrow);
    }

    public boolean horizontal(LivingEntity actor) {
        return nativeEntity(actor).horizontalCollision;
    }

    public boolean suppressSliding(LivingEntity actor) {
        return nativeEntity(actor).isSuppressingSlidingDownLadder();
    }

    public boolean fire(DamageSource source) {
        return ((net.minecraft.world.damagesource.DamageSource) CraftDamageSourceProxy.INSTANCE.getHandle(source)).is(DamageTypeTags.IS_FIRE);
    }

    public org.bukkit.block.Block below(LivingEntity actor, boolean affectsMovement) {
        net.minecraft.world.entity.LivingEntity nativeActor = nativeEntity(actor);
        BlockPos pos = affectsMovement ? nativeActor.getBlockPosBelowThatAffectsMyMovement() : nativeActor.getOnPos();
        Location location = new Location(actor.getWorld(), pos.getX(), pos.getY(), pos.getZ());
        return Bukkit.isOwnedByCurrentRegion(location) && actor.getWorld().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                ? location.getBlock()
                : null;
    }

    public float friction(org.bukkit.block.Block block) {
        return ((Block) BlockStateUtils.getBlockOwner(BlockStateUtils.blockDataToBlockState(block.getBlockData()))).getFriction();
    }

    public void stopTargeting(Mob mob) {
        mob.setTarget(null);
        net.minecraft.world.entity.Mob nativeMob = (net.minecraft.world.entity.Mob) nativeEntity(mob);
        for (WrappedGoal goal : nativeMob.targetSelector.getAvailableGoals()) {
            goal.stop();
        }
        nativeMob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }
}
