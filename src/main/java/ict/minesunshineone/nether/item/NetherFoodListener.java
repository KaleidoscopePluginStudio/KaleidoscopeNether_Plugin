package ict.minesunshineone.nether.item;

import ict.minesunshineone.nether.NetherPlatform;
import ict.minesunshineone.nether.plugin.KaleidoscopeNetherPlugin;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.behavior.ItemBehavior;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import java.util.logging.Level;

/** Successful native completion owns food settlement; Bukkit events gate cancelled consumption and everlasting steak replacement. */
public final class NetherFoodListener extends ItemBehavior implements Listener {
    public static final String STEAK = "kaleidoscope_nether:everlasting_flame_steak";

    private record Settings(boolean enabled, int cooldown) {
    }

    private final KaleidoscopeNetherPlugin plugin;
    private final NetherPlatform platform;
    private volatile Settings settings;

    public NetherFoodListener(KaleidoscopeNetherPlugin plugin, NetherPlatform platform) {
        this.plugin = plugin;
        this.platform = platform;
        reload();
    }

    public void reload() {
        boolean enabled = this.plugin.getConfig().getBoolean("everlasting-flame-steak.enabled", true);
        int cooldown = this.plugin.getConfig().getInt("everlasting-flame-steak.cooldown", 300);
        if (cooldown < 0 || cooldown > 1200) {
            throw new IllegalArgumentException("不灭牛排冷却应为0..1200 tick；保留上一份可用设置");
        }
        this.settings = new Settings(enabled, cooldown);
    }

    @Override
    public InteractionResult use(net.momirealms.craftengine.core.world.World world,
                                 net.momirealms.craftengine.core.entity.player.Player player,
                                 InteractionHand hand) {
        if (player == null) {
            return InteractionResult.PASS;
        }
        Player actor = (Player) player.platformPlayer();
        ItemStack stack = (ItemStack) player.getItemInHand(hand).platformItem();
        return !this.settings.enabled() || this.platform.hasItemCooldown(actor, stack)
                ? InteractionResult.FAIL
                : InteractionResult.PASS;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void finish(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        if (!Items.id(item).equals(STEAK)) {
            return;
        }
        if (!this.settings.enabled() || this.platform.hasItemCooldown(event.getPlayer(), item)) {
            event.setCancelled(true);
            return;
        }
        if (event.getReplacement() == null) {
            event.setReplacement(item.clone());
        }
    }

    public void committed(LivingEntity actor, ItemStack food) {
        if (!(actor instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        String id = Items.id(food);
        if (STEAK.equals(id)) {
            this.platform.setItemCooldown(player, food, this.settings.cooldown());
        } else if ("kaleidoscope_nether:lava_roasted_chicken".equals(id)) {
            player.getWorld().playSound(player.getLocation(), "kaleidoscope_nether:lava_roasted_chicken_eat", SoundCategory.PLAYERS, 1, 1);
            this.platform.igniteForSeconds(player, 29f);
        } else if ("kaleidoscope_nether:soul_return_rice".equals(id) || "kaleidoscope_nether:forgetfulness_soup".equals(id)) {
            Location target = teleportTarget(player, id);
            if (target != null) {
                teleport(player, target);
            }
        }
    }

    private Location teleportTarget(Player player, String id) {
        Location target;
        if ("kaleidoscope_nether:soul_return_rice".equals(id)) {
            target = player.getLastDeathLocation();
        } else {
            target = player.getRespawnLocation();
            if (target == null) {
                if (this.platform.hasRespawnConfig(player)) {
                    return null;
                }
                World world = Bukkit.getWorld(NamespacedKey.minecraft("overworld"));
                if (world == null) {
                    return null;
                }
                target = world.getSpawnLocation();
            }
        }
        return target == null || target.getWorld() == null
                ? null
                : new Location(target.getWorld(), target.getBlockX() + 0.5, target.getBlockY(), target.getBlockZ() + 0.5, player.getYaw(), player.getPitch());
    }

    private void teleport(Player player, Location target) {
        SafeScheduler.runEntity(this.plugin, player, () -> {
            if (!this.plugin.isEnabled() || !player.isValid() || player.isDead()) {
                return;
            }
            PlayerTeleportEvent event = new PlayerTeleportEvent(player, player.getLocation(), target.clone(), PlayerTeleportEvent.TeleportCause.PLUGIN);
            if (!event.callEvent() || !this.plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(player) || !player.isValid() || player.isDead()) {
                return;
            }
            Location approved = event.getTo();
            if (approved == null || approved.getWorld() == null) {
                return;
            }
            approved = approved.clone();
            try {
                approved.checkFinite();
            } catch (IllegalArgumentException invalid) {
                this.plugin.getLogger().warning("Source food teleport listener supplied a non-finite destination; native food settlement retained");
                return;
            }
            player.teleportAsync(approved, PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(success -> {
                if (Boolean.TRUE.equals(success) && this.plugin.isEnabled()) {
                    SafeScheduler.runEntity(this.plugin, player, () -> {
                        if (player.isValid() && !player.isDead()) {
                            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1, 1);
                        }
                    });
                }
            }).exceptionally(error -> {
                this.plugin.getLogger().log(Level.WARNING, "Source food teleport failed; native food settlement retained", error);
                return null;
            });
        });
    }
}
