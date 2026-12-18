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
        int steakCooldown,
        double starDamageMultiplier,
        int starHealInterval,
        double starHealFraction,
        boolean starImmunity,
        boolean starKnockbackImmunity) {
    public static final NetherParameters DEFAULTS = new NetherParameters(4, 29, true, 25, 150, true, 300, .2, 10, .02, true, true);

    NetherParameters reload(ConfigurationSection config, Logger log) {
        return new NetherParameters(
                ConfigValues.number(config, log, "soul-pepper.damage", DEFAULTS.pepperDamage, pepperDamage, 0, 1000000),
                ConfigValues.number(config, log, "lava-roasted-chicken.fire-seconds", DEFAULTS.fireSeconds, fireSeconds, 0, 3600),
                ConfigValues.flag(config, log, "star-dust.repair-enabled", DEFAULTS.repairEnabled, repairEnabled),
                ConfigValues.integer(config, log, "star-dust.repair-percentage", DEFAULTS.repairPercentage, repairPercentage, 1, 100),
                ConfigValues.integer(config, log, "star-dust.repair-flat", DEFAULTS.repairFlat, repairFlat, 1, 1000),
                ConfigValues.flag(config, log, "everlasting-flame-steak.enabled", DEFAULTS.steakEnabled, steakEnabled),
                ConfigValues.integer(config, log, "everlasting-flame-steak.cooldown", DEFAULTS.steakCooldown, steakCooldown, 0, 1200),
                ConfigValues.number(config, log, "star-blessing.damage-multiplier", DEFAULTS.starDamageMultiplier, starDamageMultiplier, 0, 1),
                ConfigValues.integer(config, log, "star-blessing.heal-interval-ticks", DEFAULTS.starHealInterval, starHealInterval, 1, 72000),
                ConfigValues.number(config, log, "star-blessing.heal-fraction", DEFAULTS.starHealFraction, starHealFraction, 0, 1),
                ConfigValues.flag(config, log, "star-blessing.negative-immunity", DEFAULTS.starImmunity, starImmunity),
                ConfigValues.flag(config, log, "star-blessing.knockback-immunity", DEFAULTS.starKnockbackImmunity, starKnockbackImmunity));
    }
}
