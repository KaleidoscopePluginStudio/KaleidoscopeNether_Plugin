package ict.minesunshineone.nether.effect;

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.util.*;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.damage.CraftDamageSourceProxy;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.damage.DamageSource;
import java.lang.reflect.*;
import java.lang.invoke.*;
import ict.minesunshineone.addons.util.RangedActors;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;

/** Only methods confirmed in the supplied 26.3 server are used; all world reads stay on owned loaded positions. */
public final class NetherNativeAccess {
    private final Field horizontal, targetSelector, attackTarget;
    private final Method suppressSliding, onPos, movementPos, friction, availableGoals, stopGoal, brain, eraseMemory, isTag;
    private final MethodHandle armor, causing, direct, tickCount, maxHealth, heal;
    private final Object fireTag;
    public NetherNativeAccess() {
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity"), living = Class.forName("net.minecraft.world.entity.LivingEntity"), mob = Class.forName("net.minecraft.world.entity.Mob");
            horizontal = entity.getField("horizontalCollision"); suppressSliding = living.getMethod("isSuppressingSlidingDownLadder");
            var lookup=MethodHandles.publicLookup();Class<?> damage=Class.forName("net.minecraft.world.damagesource.DamageSource");
            armor=lookup.findVirtual(living,"getArmorValue",MethodType.methodType(int.class)).asType(MethodType.methodType(int.class,Object.class));
            tickCount=lookup.findGetter(entity,"tickCount",int.class).asType(MethodType.methodType(int.class,Object.class));
            maxHealth=lookup.findVirtual(living,"getMaxHealth",MethodType.methodType(float.class)).asType(MethodType.methodType(float.class,Object.class));
            heal=lookup.findVirtual(living,"heal",MethodType.methodType(void.class,float.class)).asType(MethodType.methodType(void.class,Object.class,float.class));
            causing=lookup.findVirtual(damage,"getEntity",MethodType.methodType(entity)).asType(MethodType.methodType(Object.class,Object.class));direct=lookup.findVirtual(damage,"getDirectEntity",MethodType.methodType(entity)).asType(MethodType.methodType(Object.class,Object.class));
            onPos = entity.getMethod("getOnPos"); movementPos = entity.getMethod("getBlockPosBelowThatAffectsMyMovement");
            friction = Class.forName("net.minecraft.world.level.block.Block").getMethod("getFriction");
            targetSelector = mob.getField("targetSelector"); availableGoals = Class.forName("net.minecraft.world.entity.ai.goal.GoalSelector").getMethod("getAvailableGoals");
            stopGoal = Class.forName("net.minecraft.world.entity.ai.goal.WrappedGoal").getMethod("stop"); brain = living.getMethod("getBrain");
            Class<?> memory = Class.forName("net.minecraft.world.entity.ai.memory.MemoryModuleType"); attackTarget = memory.getField("ATTACK_TARGET");
            eraseMemory = Class.forName("net.minecraft.world.entity.ai.Brain").getMethod("eraseMemory", memory);
            fireTag = Class.forName("net.minecraft.tags.DamageTypeTags").getField("IS_FIRE").get(null);
            isTag = Class.forName("net.minecraft.world.damagesource.DamageSource").getMethod("is", Class.forName("net.minecraft.tags.TagKey"));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Nether native effect API is unavailable on this server", error); }
    }
    private Object nativeEntity(LivingEntity actor) { return BukkitAdaptor.adapt(actor).minecraftEntity(); }
    /** Keep the source float amount and native health/regain transaction on the player's region. */
    public void tickStarBlessingHealing(Player player) {
        if (!Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()) return;
        Object actor = nativeEntity(player);
        try {
            // Bukkit getTicksLived is persisted totalEntityAge, not the source's per-instance tickCount.
            if ((int) tickCount.invokeExact(actor) % 10 != 0) return;
            float maximum = (float) maxHealth.invokeExact(actor);
            heal.invokeExact(actor, NetherEffectRules.starBlessingHeal(maximum));
        } catch (Throwable error) { throw new IllegalStateException("Cannot apply native Star Blessing healing", error); }
    }
    /** Native per-instance clock used by source effects, distinct from Bukkit's persisted entity age. */
    public int nativeTickCount(LivingEntity actor) {
        try { return (int) tickCount.invokeExact(nativeEntity(actor)); }
        catch (Throwable error) { throw new IllegalStateException("Cannot read native effect tick", error); }
    }
    public int armor(Object actor) { try { return (int) armor.invokeExact(actor); } catch (Throwable error) { throw new IllegalStateException(error); } }
    public LivingEntity attacker(Object source){try{
        Object actor=(Object)causing.invokeExact(source);if(actor!=null&&EntityProxy.INSTANCE.getBukkitEntity(actor) instanceof LivingEntity living)return living;
        Object projectile=(Object)direct.invokeExact(source);if(projectile==null||actor!=null&&actor!=projectile||!(EntityProxy.INSTANCE.getBukkitEntity(projectile) instanceof Projectile arrow))return null;
        return RangedActors.foreignOwner(arrow);
    }catch(Throwable error){throw new IllegalStateException("Cannot resolve native crimson damage owner",error);}}
    public boolean horizontal(LivingEntity actor) { try { return horizontal.getBoolean(nativeEntity(actor)); } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); } }
    public boolean suppressSliding(LivingEntity actor) { try { return (boolean) suppressSliding.invoke(nativeEntity(actor)); } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); } }
    public boolean fire(DamageSource source) { try { return (boolean) isTag.invoke(CraftDamageSourceProxy.INSTANCE.getHandle(source), fireTag); } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); } }
    public org.bukkit.block.Block below(LivingEntity actor, boolean affectsMovement) {
        try {
            var pos = LocationUtils.fromBlockPos((affectsMovement ? movementPos : onPos).invoke(nativeEntity(actor)));
            Location location = new Location(actor.getWorld(), pos.x(), pos.y(), pos.z());
            return Bukkit.isOwnedByCurrentRegion(location) && actor.getWorld().isChunkLoaded(pos.x() >> 4, pos.z() >> 4) ? location.getBlock() : null;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    public float friction(org.bukkit.block.Block block) {
        try { return (float) friction.invoke(BlockStateUtils.getBlockOwner(BlockStateUtils.blockDataToBlockState(block.getBlockData()))); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    public void stopTargeting(Mob mob) {
        mob.setTarget(null);
        try {
            Object actor = nativeEntity(mob);
            for (Object goal : (Iterable<?>) availableGoals.invoke(targetSelector.get(actor))) stopGoal.invoke(goal);
            eraseMemory.invoke(brain.invoke(actor), attackTarget.get(null));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot stop warped target goals", error); }
    }
}
