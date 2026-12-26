package ict.minesunshineone.nether.effect;

import ict.minesunshineone.nether.NetherPlatform;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.kaleidoscope.lib.combat.DamageArmorHooks;
import net.kaleidoscope.lib.combat.RangedActors;
import net.kaleidoscope.lib.effect.EffectCategory;
import net.kaleidoscope.lib.effect.EffectDefinition;
import net.kaleidoscope.lib.effect.EffectService;
import net.kaleidoscope.lib.effect.LivingEffects;
import net.kaleidoscope.lib.effect.TrackedLivingEffect;
import net.kaleidoscope.lib.hud.ClientEnhancedHandshake;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class NetherEffects extends LivingEffects implements AutoCloseable {
    private static final String CRIMSON = "kaleidoscope_nether:crimson";
    private static final String WARPED = "kaleidoscope_nether:warped";
    private static final String STAR_BLESSING = "kaleidoscope_nether:star_blessing";
    private static final String GHOST = "kaleidoscope_nether:ghost";
    private static final String GHOST_CHANNEL = "ghost_prediction/self_v1";
    private static final String TROPICAL = "kaleidoscope_nether:tropical_strider";
    private static final String POISON = "kaleidoscope_nether:mysterious_poison";
    private static final Set<String> IDS = Set.of(CRIMSON, WARPED, STAR_BLESSING, GHOST, TROPICAL, POISON);

    private static final Attribute MAX_HEALTH = net.kaleidoscope.lib.compat.RegistryCompat.maxHealth();
    private static final Attribute MOVEMENT_EFFICIENCY = net.kaleidoscope.lib.compat.RegistryCompat.attribute(
            "movement_efficiency", "generic.movement_efficiency");

    private final KaleidoscopeNetherPlugin owner;
    private final NetherPlatform platform;
    private final java.util.function.BooleanSupplier farmerProtection;
    private final TropicalProjection tropicalProjection;
    private final Set<UUID> crimsonUsers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> striderUsers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> ghostSynced = ConcurrentHashMap.newKeySet();
    private volatile Runnable speedSync;

    public NetherEffects(KaleidoscopeNetherPlugin plugin, NetherPlatform platform) {
        super(plugin, plugin.namespace());
        this.owner = plugin;
        this.platform = platform;
        this.farmerProtection = plugin.features().bind("farmer-suit-protection");
        this.tropicalProjection = new TropicalProjection(plugin, platform);
    }

    public void arrowPoison(LivingEntity actor) {
        if (!Bukkit.isOwnedByCurrentRegion(actor)) {
            return;
        }
        int level = amplifier(actor, POISON);
        apply(actor, POISON, level < 0 ? 1500 : 187, level < 0 ? 0 : Math.min(255, level + 1));
    }

    public void plantPoison(Player actor) {
        if (!Bukkit.isOwnedByCurrentRegion(actor)) {
            return;
        }
        int level = amplifier(actor, POISON);
        if (level >= 0 && remaining(actor, POISON) > 140) {
            return;
        }
        PlayerInventory inventory = actor.getInventory();
        if (farmerProtection.getAsBoolean() && Items.id(inventory.getBoots()).equals("kaleidoscopecookery:farmer_boots")
                && Items.id(inventory.getLeggings()).equals("kaleidoscopecookery:farmer_leggings")
                && Items.id(inventory.getChestplate()).equals("kaleidoscopecookery:farmer_chest_plate")) {
            return;
        }
        apply(actor, POISON, 180, level < 0 ? 0 : Math.min(255, level + 1));
    }

    @Override
    protected Set<String> supported() {
        return IDS;
    }

    @Override
    public EffectCategory effectCategory(String id) {
        if (!IDS.contains(id)) {
            return EffectCategory.NEUTRAL;
        }
        return POISON.equals(id) ? EffectCategory.HARMFUL : EffectCategory.BENEFICIAL;
    }

    @Override
    protected int effectColor(String id) {
        return switch (id) {
            case CRIMSON -> 16711680;
            case WARPED -> 65442;
            case STAR_BLESSING -> 8900331;
            case GHOST -> 4886754;
            case TROPICAL -> 13382400;
            case POISON -> 9055202;
            default -> -1;
        };
    }

    @Override
    public void start() {
        this.tropicalProjection.start();
        ClientEnhancedHandshake.instance().onEnhanced(this.plugin, this::syncGhost);
        super.start();
        EffectService.instance().registerReduction(this.plugin, STAR_BLESSING,
                source -> (float) this.owner.parameters().starDamageMultiplier());
        EffectService.instance().registerInterceptor(this.plugin, (entity, effectId, ticks, amplifier) -> {
            EffectDefinition definition = EffectService.instance().definition(effectId.asString());
            return definition == null || definition.category() != EffectCategory.HARMFUL || !starBlessed(entity);
        });
    }

    public void onSpeedUsersChanged(Runnable sync) {
        this.speedSync = sync;
        if (sync != null) {
            sync.run();
        }
    }

    private void syncSpeedHook() {
        Runnable sync = this.speedSync;
        if (sync != null) {
            sync.run();
        }
    }

    @Override
    public void close() {
        ClientEnhancedHandshake.instance().unregisterCallbacks(this.plugin);
        if (!this.ghostSynced.isEmpty()) {
            byte[] reset = new byte[0];
            for (UUID id : this.ghostSynced) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    ClientEnhancedHandshake.instance().sendIfEnhanced(player, GHOST_CHANNEL, reset);
                }
            }
            this.ghostSynced.clear();
        }
        this.crimsonUsers.clear();
        DamageArmorHooks.instance().setActive(this.plugin, DamageArmorHooks.Stage.ARMOR, false);
        this.striderUsers.clear();
        syncSpeedHook();
        this.speedSync = null;
        try {
            this.tropicalProjection.close();
        } finally {
            super.close();
        }
    }

    @Override
    protected void changed(LivingEntity actor) {
        if (has(actor, CRIMSON)) {
            this.crimsonUsers.add(actor.getUniqueId());
        } else {
            this.crimsonUsers.remove(actor.getUniqueId());
        }
        DamageArmorHooks.instance().setActive(this.plugin, DamageArmorHooks.Stage.ARMOR, !this.crimsonUsers.isEmpty());
        boolean tropical = has(actor, TROPICAL);
        if (tropical) {
            this.striderUsers.add(actor.getUniqueId());
        } else {
            this.striderUsers.remove(actor.getUniqueId());
        }
        syncSpeedHook();
        this.tropicalProjection.update(actor, tropical);
        if (actor instanceof Player player && Bukkit.isOwnedByCurrentRegion(player)) {
            syncGhost(player);
            if (has(actor, STAR_BLESSING)) {
                Advancement advancement = Bukkit.getAdvancement(NamespacedKey.minecraft("kaleidoscope_nether/star_blessing_buff"));
                if (advancement != null) {
                    AdvancementProgress progress = player.getAdvancementProgress(advancement);
                    if (!progress.isDone()) {
                        progress.awardCriteria("star_blessing_buff");
                    }
                }
            }
        }
    }

    private void syncGhost(Player player) {
        if (!Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        UUID id = player.getUniqueId();
        if (!ClientEnhancedHandshake.instance().isEnhanced(player)) {
            this.ghostSynced.remove(id);
            return;
        }
        boolean active = has(player, GHOST);
        if (active) {
            if (this.ghostSynced.add(id)) {
                ClientEnhancedHandshake.instance().sendPayload(
                        player, GHOST_CHANNEL, TrackedLivingEffect.encode(player.getEntityId(), id, true));
            }
        } else if (this.ghostSynced.remove(id)) {
            ClientEnhancedHandshake.instance().sendPayload(
                    player, GHOST_CHANNEL, TrackedLivingEffect.encode(player.getEntityId(), id, false));
        }
    }

    @Override
    protected void departed(LivingEntity actor) {
        this.crimsonUsers.remove(actor.getUniqueId());
        DamageArmorHooks.instance().setActive(this.plugin, DamageArmorHooks.Stage.ARMOR, !this.crimsonUsers.isEmpty());
        this.striderUsers.remove(actor.getUniqueId());
        this.ghostSynced.remove(actor.getUniqueId());
        syncSpeedHook();
        this.tropicalProjection.departed(actor);
    }

    public boolean armorNeeded() {
        return !this.crimsonUsers.isEmpty();
    }

    public boolean speedNeeded() {
        return !this.striderUsers.isEmpty();
    }

    @Override
    protected void added(LivingEntity actor, String id, boolean first) {
        if (STAR_BLESSING.equals(id) && this.owner.parameters().starImmunity()) {
            for (PotionEffect effect : List.copyOf(actor.getActivePotionEffects())) {
                if (effect.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL) {
                    actor.removePotionEffect(effect.getType());
                }
            }
            EffectService.instance().removeByCategory(actor, EffectCategory.HARMFUL);
        }
        if (first && WARPED.equals(id) && actor instanceof Player player) {
            UUID caster = player.getUniqueId();
            BoundingBox bounds = player.getBoundingBox().expand(40);
            nearby(player.getLocation(), 64, candidate -> {
                if (!has(caster, id) || !(candidate instanceof Mob mob) || mob.isInvulnerable() || mob.isDead() || !mob.getBoundingBox().overlaps(bounds)) {
                    return;
                }
                LivingEntity target = mob.getTarget();
                if (target != null && target.getUniqueId().equals(caster)) {
                    this.platform.stopTargeting(mob);
                }
            });
        }
    }

    public boolean starBlessed(LivingEntity actor) {
        return this.owner.parameters().starImmunity() && Bukkit.isOwnedByCurrentRegion(actor) && actor.isValid() && has(actor, STAR_BLESSING);
    }

    @Override
    protected void restored(LivingEntity actor) {
        if (starBlessed(actor)) {
            EffectService.instance().removeByCategory(actor, EffectCategory.HARMFUL);
        }
    }

    @Override
    protected void tick(LivingEntity actor, int tick) {
        if (has(actor, GHOST)) {
            boolean freeMove = actor.isInsideVehicle()
                    || (actor instanceof Player p && (p.isFlying() || p.isGliding()));
            if (!freeMove && this.platform.horizontal(actor)) {
                Vector velocity = actor.getVelocity();
                actor.setFallDistance(0);
                actor.setVelocity(new Vector(
                        Math.clamp(velocity.getX(), -0.15f, 0.15f),
                        this.platform.suppressSliding(actor) ? 0.0 : 0.2,
                        Math.clamp(velocity.getZ(), -0.15f, 0.15f)
                ));
            }
            if (this.platform.nativeTickCount(actor) % 10 == 0) {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                int count = Math.min(16, Math.max(0, amplifier(actor, GHOST)));
                for (int index = 0; index <= count; index++) {
                    Location point = actor.getLocation().add(
                            (random.nextDouble() - 0.5) * actor.getWidth(),
                            random.nextDouble() * actor.getHeight(),
                            (random.nextDouble() - 0.5) * actor.getWidth()
                    );
                    actor.getWorld().spawnParticle(
                            Particle.SOUL, point, 1,
                            (random.nextDouble() - 0.5) * 0.01,
                            random.nextDouble() * 0.03 + 0.01,
                            (random.nextDouble() - 0.5) * 0.01,
                            0
                    );
                }
            }
        }
        if (has(actor, STAR_BLESSING) && actor instanceof Player player) {
            var policy = this.owner.parameters();
            if (policy.starHealFraction() > 0 && this.platform.nativeTickCount(player) % policy.starHealInterval() == 0) {
                this.platform.healStarBlessing(player, (float) policy.starHealFraction());
            }
        }
        if (has(actor, TROPICAL) && this.tropicalProjection.inNether(actor)
                && remaining(actor, TROPICAL) % 20 == 0 && actor.getFireTicks() > 0) {
            Block below = this.platform.below(actor, false);
            if (below != null && below.getType() == Material.MAGMA_BLOCK) {
                actor.setFireTicks(0);
            }
        }
        int poison = amplifier(actor, POISON);
        if (poison >= 0 && remaining(actor, POISON) % NetherEffectRules.poisonInterval(poison) == 0) {
            AttributeInstance maxHealth = MAX_HEALTH == null ? null : actor.getAttribute(MAX_HEALTH);
            float max = maxHealth == null ? 20f : (float) maxHealth.getValue();
            actor.damage(NetherEffectRules.poisonDamage(max, poison), DamageSource.builder(DamageType.MAGIC).build());
        }
    }

    public Float armor(Object nativeTarget, Object nativeDamageSource, float damage) {
        if (!armorNeeded()) {
            return null;
        }
        LivingEntity attacker;
        if (nativeDamageSource instanceof LivingEntity living) {
            if (!this.crimsonUsers.contains(living.getUniqueId())) {
                return null;
            }
            attacker = living;
        } else {
            UUID causingId = this.platform.causingEntityUuid(nativeDamageSource);
            if (causingId != null && !this.crimsonUsers.contains(causingId)) {
                return null;
            }
            attacker = this.platform.attacker(nativeDamageSource);
        }
        if (attacker == null || !this.crimsonUsers.contains(attacker.getUniqueId())) {
            return null;
        }
        int level = amplifier(attacker, CRIMSON);
        return level < 0 ? null : NetherEffectRules.crimsonArmor(damage, this.platform.armor(nativeTarget), level);
    }

    public Float speed(LivingEntity actor) {
        if (!Bukkit.isOwnedByCurrentRegion(actor) || !has(actor, TROPICAL) || !this.tropicalProjection.inNether(actor)) {
            return null;
        }
        Block below = this.platform.below(actor, true);
        if (below == null) {
            return null;
        }
        AttributeInstance efficiency = MOVEMENT_EFFICIENCY == null ? null : actor.getAttribute(MOVEMENT_EFFICIENCY);
        return NetherEffectRules.striderSpeed(this.platform.friction(below), efficiency == null ? 0f : (float) efficiency.getValue());
    }

    public Float nativeSpeed(Object actor) {
        if (!speedNeeded()) {
            return null;
        }
        if (!this.striderUsers.contains(EntityProxy.INSTANCE.getUUID(actor))) {
            return null;
        }
        return EntityProxy.INSTANCE.getBukkitEntity(actor) instanceof LivingEntity living ? speed(living) : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void immune(EntityPotionEffectEvent event) {
        if (this.owner.parameters().starImmunity() && event.getNewEffect() != null
                && event.getNewEffect().getType().getEffectCategory() == PotionEffectType.Category.HARMFUL
                && has(event.getEntity().getUniqueId(), STAR_BLESSING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void knockback(EntityKnockbackEvent event) {
        if (this.owner.parameters().starKnockbackImmunity() && has(event.getEntity().getUniqueId(), STAR_BLESSING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void target(EntityTargetLivingEntityEvent event) {
        if (event.getEntity() instanceof Mob && event.getTarget() instanceof Player player && has(player.getUniqueId(), WARPED)) {
            event.setTarget(null);
        }
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (has(target, TROPICAL) && this.platform.isFireDamage(event.getDamageSource())) {
            event.setCancelled(true);
            target.setFireTicks(0);
            return;
        }
        DamageSource source = event.getDamageSource();
        LivingEntity attacker = RangedActors.attacker(source);
        boolean externalAttacker = attacker != null && !attacker.getUniqueId().equals(target.getUniqueId());
        if (externalAttacker && has(attacker.getUniqueId(), WARPED)) {
            if (Bukkit.isOwnedByCurrentRegion(attacker)) {
                remove(attacker, WARPED);
            } else {
                SafeScheduler.runEntity(this.plugin, attacker, () -> remove(attacker, WARPED));
            }
        }
        float multiplier = has(target, STAR_BLESSING)
                ? EffectService.instance().reduction(target, source, STAR_BLESSING, (float) this.owner.parameters().starDamageMultiplier())
                : 1f;
        int crimsonLevel = externalAttacker ? amplifier(attacker, CRIMSON) : -1;
        if (multiplier == 1f && crimsonLevel < 0) {
            return;
        }
        boolean hasAbsorption = event.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION);
        double before = event.getFinalDamage() - (hasAbsorption ? event.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION) : 0.0);
        if (!Double.isFinite(before) || before < 0.0) {
            return;
        }
        NetherEffectRules.PreDamage after = NetherEffectRules.preDamage(before, target.getAbsorptionAmount(), crimsonLevel, multiplier);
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
