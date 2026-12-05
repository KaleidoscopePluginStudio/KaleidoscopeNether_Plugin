package ict.minesunshineone.nether.effect;

import ict.minesunshineone.kaleidoscope.effect.TrackedLivingEffect;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;

final class TropicalProjection implements AutoCloseable {
    private final TrackedLivingEffect tracking;

    TropicalProjection(JavaPlugin plugin) {
        tracking = new TrackedLivingEffect(plugin, "tropical_prediction/tracked_v1");
    }

    static boolean inNether(LivingEntity actor) {
        return BukkitAdaptor.adapt(actor).minecraftEntity() instanceof net.minecraft.world.entity.Entity entity
                && entity.level().dimension().equals(Level.NETHER);
    }

    void start() { tracking.start(); }
    void update(LivingEntity actor, boolean active) { tracking.update(actor, active); }
    void departed(LivingEntity actor) { tracking.departed(actor); }
    @Override public void close() { tracking.close(); }
}
