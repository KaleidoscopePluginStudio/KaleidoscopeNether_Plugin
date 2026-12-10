package ict.minesunshineone.nether.effect;

import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.effect.TrackedLivingEffect;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;

final class TropicalProjection implements AutoCloseable {
    private final TrackedLivingEffect tracking;
    private final NetherPlatform platform;

    TropicalProjection(JavaPlugin plugin, NetherPlatform platform) {
        this.tracking = new TrackedLivingEffect(plugin, "tropical_prediction/tracked_v1");
        this.platform = platform;
    }

    boolean inNether(LivingEntity actor) {
        return this.platform.inNether(actor);
    }

    void start() {
        this.tracking.start();
    }

    void update(LivingEntity actor, boolean active) {
        this.tracking.update(actor, active);
    }

    void departed(LivingEntity actor) {
        this.tracking.departed(actor);
    }

    @Override
    public void close() {
        this.tracking.close();
    }
}
