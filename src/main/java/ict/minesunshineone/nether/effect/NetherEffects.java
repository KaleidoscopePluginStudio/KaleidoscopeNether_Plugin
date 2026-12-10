package ict.minesunshineone.nether.effect;

import ict.minesunshineone.addons.effect.LivingEffects;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;

public final class NetherEffects extends LivingEffects {
    public void arrowPoison(LivingEntity actor){if(!Bukkit.isOwnedByCurrentRegion(actor))return;String id="kaleidoscope_nether:mysterious_poison";int level=amplifier(actor,id);apply(actor,id,level<0?1500:187,level<0?0:Math.min(255,level+1));}
    public void plantPoison(org.bukkit.entity.Player actor){
        if(!org.bukkit.Bukkit.isOwnedByCurrentRegion(actor))return;
        String id="kaleidoscope_nether:mysterious_poison";int level=amplifier(actor,id);
        if(level>=0&&remainingTicks(actor,id)>140)return;
        var inventory=actor.getInventory();
        if(ict.minesunshineone.addons.util.SourceItems.id(inventory.getBoots()).equals("kaleidoscopecookery:farmer_boots")
            &&ict.minesunshineone.addons.util.SourceItems.id(inventory.getLeggings()).equals("kaleidoscopecookery:farmer_leggings")
            &&ict.minesunshineone.addons.util.SourceItems.id(inventory.getChestplate()).equals("kaleidoscopecookery:farmer_chest_plate"))return;
        apply(actor,id,180,level<0?0:Math.min(255,level+1));
    }
    private static final String STAR_BLESSING = "kaleidoscope_nether:star_blessing";
    private static final String TROPICAL = "kaleidoscope_nether:tropical_strider";
    private static final Set<String> IDS = Set.of("kaleidoscope_nether:crimson", "kaleidoscope_nether:warped", STAR_BLESSING, "kaleidoscope_nether:ghost", TROPICAL, "kaleidoscope_nether:mysterious_poison");
    private final NetherNativeAccess access;
    private final TropicalProjection tropicalProjection;
    private final Set<UUID> crimsonUsers = java.util.concurrent.ConcurrentHashMap.newKeySet(), striderUsers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public NetherEffects(KaleidoscopeNetherPlugin plugin) { super(plugin, plugin.namespace()); access = new NetherNativeAccess(); tropicalProjection = new TropicalProjection(plugin); }
    @Override protected Set<String> supported() { return IDS; }
    @Override public String category(String id) { return !IDS.contains(id) ? "unknown" : id.equals("kaleidoscope_nether:mysterious_poison") ? "harmful" : "beneficial"; }
    @Override protected int effectColor(String id) { return switch (id) {
        case "kaleidoscope_nether:crimson" -> 16711680;
        case "kaleidoscope_nether:warped" -> 65442;
        case STAR_BLESSING -> 8900331;
        case "kaleidoscope_nether:ghost" -> 4886754;
        case TROPICAL -> 13382400;
        case "kaleidoscope_nether:mysterious_poison" -> 9055202;
        default -> -1;
    }; }
    @Override public void start() { tropicalProjection.start(); super.start(); }
    @Override public void close() { try { tropicalProjection.close(); } finally { super.close(); } }
    @Override protected void changed(LivingEntity actor) {
        if (has(actor, "kaleidoscope_nether:crimson")) crimsonUsers.add(actor.getUniqueId()); else crimsonUsers.remove(actor.getUniqueId());
        boolean tropical = has(actor, TROPICAL);
        if (tropical) striderUsers.add(actor.getUniqueId()); else striderUsers.remove(actor.getUniqueId());
        tropicalProjection.update(actor, tropical);
        if(actor instanceof Player player&&Bukkit.isOwnedByCurrentRegion(player)&&has(actor,STAR_BLESSING)){
            var advancement=Bukkit.getAdvancement(NamespacedKey.minecraft("kaleidoscope_nether/star_blessing_buff"));
            if(advancement!=null){var progress=player.getAdvancementProgress(advancement);if(!progress.isDone())progress.awardCriteria("star_blessing_buff");}
        }
    }
    @Override protected void departed(LivingEntity actor) { crimsonUsers.remove(actor.getUniqueId()); striderUsers.remove(actor.getUniqueId()); tropicalProjection.departed(actor); }
    public boolean armorNeeded() { return !crimsonUsers.isEmpty(); }
    public boolean speedNeeded() { return !striderUsers.isEmpty(); }
    @Override public boolean apply(LivingEntity actor, String id, int ticks, int amplifier) {
        if (id.equals("kaleidoscope_nether:mysterious_poison") && starBlessed(actor)) return false;
        return super.apply(actor, id, ticks, amplifier);
    }
    @Override protected void added(LivingEntity actor, String id, boolean first) {
        if (STAR_BLESSING.equals(id)) {
            for (var effect : List.copyOf(actor.getActivePotionEffects())) if (effect.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL) actor.removePotionEffect(effect.getType());
            remove(actor, "kaleidoscope_nether:mysterious_poison");
            clearGrillingPoison(actor);
        }
        if (first && id.equals("kaleidoscope_nether:warped") && actor instanceof Player player) {
            UUID caster = player.getUniqueId(); var bounds = player.getBoundingBox().expand(40);
            nearby(player.getLocation(), 64, candidate -> {
                if (!has(caster, id) || !(candidate instanceof Mob mob) || mob.isInvulnerable() || mob.isDead() || !mob.getBoundingBox().overlaps(bounds)) return;
                var target = mob.getTarget(); if (target != null && target.getUniqueId().equals(caster)) access.stopTargeting(mob);
            });
        }
    }
    public boolean starBlessed(LivingEntity actor) {
        return Bukkit.isOwnedByCurrentRegion(actor) && actor.isValid() && has(actor, STAR_BLESSING);
    }

    @Override protected void restored(LivingEntity actor) {
        // Older plugin versions could save both effects. Whichever provider restores last clears the conflict.
        if (starBlessed(actor)) clearGrillingPoison(actor);
    }

    @SuppressWarnings("unchecked")
    private static void clearGrillingPoison(LivingEntity actor) {
        var provider = Bukkit.getPluginManager().getPlugin("KaleidoscopeGrillingPlugin");
        if (provider == null || !provider.isEnabled() || !(provider instanceof Function<?, ?> function)) return;
        var callback = ((Function<String, ?>) function).apply("ictClearHeavyMetalPoisoning");
        if (callback instanceof Consumer<?> clear) ((Consumer<LivingEntity>) clear).accept(actor);
    }

    @Override protected void tick(LivingEntity actor, int tick) {
        if (has(actor, "kaleidoscope_nether:ghost")) {
            if (access.horizontal(actor)) {
                var velocity = actor.getVelocity(); actor.setFallDistance(0);
                actor.setVelocity(new Vector(Math.clamp(velocity.getX(), -.15f, .15f), access.suppressSliding(actor) ? 0 : .2, Math.clamp(velocity.getZ(), -.15f, .15f)));
            }
            if (access.nativeTickCount(actor) % 10 == 0) {
                var random = ThreadLocalRandom.current();
                for (int index = 0; index <= amplifier(actor, "kaleidoscope_nether:ghost"); index++) {
                    Location point = actor.getLocation().add((random.nextDouble() - .5) * actor.getWidth(), random.nextDouble() * actor.getHeight(), (random.nextDouble() - .5) * actor.getWidth());
                    actor.getWorld().spawnParticle(Particle.SOUL, point, 1, (random.nextDouble() - .5) * .01, random.nextDouble() * .03 + .01, (random.nextDouble() - .5) * .01, 0);
                }
            }
        }
        if (has(actor, STAR_BLESSING) && actor instanceof Player player) access.tickStarBlessingHealing(player);
        if (has(actor, TROPICAL) && TropicalProjection.inNether(actor)
                && remainingTicks(actor, TROPICAL) % 20 == 0 && actor.getFireTicks() > 0) {
            var below = access.below(actor, false); if (below != null && below.getType() == Material.MAGMA_BLOCK) actor.setFireTicks(0);
        }
        int poison = amplifier(actor, "kaleidoscope_nether:mysterious_poison");
        if (poison >= 0 && remainingTicks(actor, "kaleidoscope_nether:mysterious_poison") % NetherEffectRules.poisonInterval(poison) == 0)
            actor.damage(NetherEffectRules.poisonDamage((float) actor.getAttribute(Attribute.MAX_HEALTH).getValue(), poison), DamageSource.builder(DamageType.MAGIC).build());
    }
    public Float armor(Object[] args) {
        LivingEntity attacker=args[1] instanceof LivingEntity living?living:access.attacker(args[1]);if(attacker==null)return null;
        int level = amplifier(attacker, "kaleidoscope_nether:crimson");
        return level < 0 ? null : NetherEffectRules.crimsonArmor(((Number) args[2]).floatValue(), access.armor(args[0]), level);
    }
    public Float speed(LivingEntity actor) {
        if (!Bukkit.isOwnedByCurrentRegion(actor) || !has(actor, TROPICAL) || !TropicalProjection.inNether(actor)) return null;
        var below = access.below(actor, true); if (below == null) return null;
        var efficiency = actor.getAttribute(Attribute.MOVEMENT_EFFICIENCY);
        return NetherEffectRules.striderSpeed(access.friction(below), efficiency == null ? 0 : (float) efficiency.getValue());
    }
    public Float nativeSpeed(Object actor) {
        var proxy = net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE;
        if (!striderUsers.contains(proxy.getUUID(actor))) return null;
        return proxy.getBukkitEntity(actor) instanceof LivingEntity living ? speed(living) : null;
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void immune(EntityPotionEffectEvent event) {
        if (event.getNewEffect() != null && event.getNewEffect().getType().getEffectCategory() == PotionEffectType.Category.HARMFUL
                && has(event.getEntity().getUniqueId(), STAR_BLESSING)) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void knockback(EntityKnockbackEvent event) { if (has(event.getEntity().getUniqueId(), STAR_BLESSING)) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void target(EntityTargetLivingEntityEvent event) {
        if (event.getEntity() instanceof Mob && event.getTarget() instanceof Player player && has(player.getUniqueId(), "kaleidoscope_nether:warped")) event.setTarget(null);
    }
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        if (has(target, TROPICAL) && access.fire(event.getDamageSource())) { event.setCancelled(true); target.setFireTicks(0); return; }
        var source = event.getDamageSource();
        LivingEntity attacker=ict.minesunshineone.addons.util.RangedActors.attacker(source);
        if (attacker!=null && has(attacker.getUniqueId(), "kaleidoscope_nether:warped")) {
            if (Bukkit.isOwnedByCurrentRegion(attacker)) remove(attacker, "kaleidoscope_nether:warped");
            else attacker.getScheduler().run(plugin, task -> remove(attacker, "kaleidoscope_nether:warped"), null);
        }
        boolean blessing = has(target, STAR_BLESSING);
        int directCrimson = -1;
        if (source.getDirectEntity() instanceof LivingEntity directAttacker) {
            directCrimson = amplifier(directAttacker, "kaleidoscope_nether:crimson");
        }
        if (!blessing && directCrimson < 0) {
            return;
        }
        boolean hasAbsorption = event.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION);
        double before = event.getFinalDamage() - (hasAbsorption ? event.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION) : 0.0);
        if (!Double.isFinite(before) || before < 0.0) {
            return;
        }
        NetherEffectRules.PreDamage after = NetherEffectRules.preDamage(before, target.getAbsorptionAmount(), directCrimson, blessing);
        // Native Pre modifies the post-reduction amount without recalculating armor, then absorption consumes it.
        EntityDamageEvent.DamageModifier modifier = event.isApplicable(EntityDamageEvent.DamageModifier.MAGIC)
                ? EntityDamageEvent.DamageModifier.MAGIC
                : EntityDamageEvent.DamageModifier.BASE;
        event.setDamage(modifier, event.getDamage(modifier) + after.reduced() - before);
        if (hasAbsorption) {
            event.setDamage(EntityDamageEvent.DamageModifier.ABSORPTION, -after.absorbed());
        }
    }
}
