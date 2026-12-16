package ict.minesunshineone.nether.plugin;

import java.util.logging.Logger;
import net.kaleidoscope.lib.plugin.ConfigValues;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable, per-plugin gameplay values. Missing keys reset; invalid overrides keep the last good value. */
public record NetherParameters(
        double pepperDamage,
        double fireSeconds,
        boolean repairEnabled,
        int repairPercentage,
        int repairFlat,
        boolean steakEnabled,
        int steakCooldown) {
    public static final NetherParameters DEFAULTS = new NetherParameters(4, 29, true, 25, 150, true, 300);

    NetherParameters reload(ConfigurationSection config, Logger log) {
        return new NetherParameters(
                ConfigValues.number(config, log, "soul-pepper.damage", DEFAULTS.pepperDamage, pepperDamage, 0, 1000000),
                ConfigValues.number(config, log, "lava-roasted-chicken.fire-seconds", DEFAULTS.fireSeconds, fireSeconds, 0, 3600),
                ConfigValues.flag(config, log, "star-dust.repair-enabled", DEFAULTS.repairEnabled, repairEnabled),
                ConfigValues.integer(config, log, "star-dust.repair-percentage", DEFAULTS.repairPercentage, repairPercentage, 1, 100),
                ConfigValues.integer(config, log, "star-dust.repair-flat", DEFAULTS.repairFlat, repairFlat, 1, 1000),
                ConfigValues.flag(config, log, "everlasting-flame-steak.enabled", DEFAULTS.steakEnabled, steakEnabled),
                ConfigValues.integer(config, log, "everlasting-flame-steak.cooldown", DEFAULTS.steakCooldown, steakCooldown, 0, 1200));
    }
}
