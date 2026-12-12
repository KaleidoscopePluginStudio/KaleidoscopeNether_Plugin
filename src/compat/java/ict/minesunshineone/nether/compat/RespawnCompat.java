package ict.minesunshineone.nether.compat;

import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.momirealms.craftengine.core.util.VersionHelper;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.entity.CraftEntityProxy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;

/** The unvalidated block is only a scheduling hint. The finder captures no live player. */
record RespawnCompat(Location block, RespawnCompat.Finder finder) implements NetherPlatform.RespawnSnapshot {
    private interface Finder {
        ServerPlayer.RespawnPosAngle find(ServerLevel level);
    }

    @SuppressWarnings("deprecation")
    static RespawnCompat snapshot(Player player) {
        ServerPlayer handle = (ServerPlayer) CraftEntityProxy.INSTANCE.getEntity(player);
        Finder finder = VersionHelper.isOrAbove1_21_5 ? Modern.snapshot(handle) : Legacy.snapshot(handle);
        if (finder == null) {
            return null;
        }
        // The boolean overload arrived during 1.21.5. Older builds expose the same block without
        // the angle, which is fine: the native finder already captured the actual respawn angle.
        Location block = VersionHelper.isOrAbove1_21_6 ? player.getRespawnLocation(false) : player.getPotentialBedLocation();
        return new RespawnCompat(block, finder);
    }

    @Override
    public void resolve(Plugin plugin, Consumer<Location> onFound) {
        if (block == null || !block.isWorldLoaded() || !plugin.isEnabled()) {
            return; // Configured, but the dimension is unavailable. Never substitute world spawn.
        }
        World world = block.getWorld();
        int x = block.getBlockX() >> 4;
        int z = block.getBlockZ() >> 4;
        Runnable loaded = () -> {
            if (plugin.isEnabled() && Bukkit.getWorld(world.getUID()) == world) {
                SafeScheduler.runRegionOrNow(plugin, world, x, z, () -> validate(plugin, world, x, z, onFound));
            }
        };

        // Bed/anchor stand-up and collision checks can cross a chunk edge, including diagonally.
        if (VersionHelper.isOrAbove1_21_5) {
            world.getChunksAtAsync(x - 1, z - 1, x + 1, z + 1, false, loaded);
        } else {
            CompletableFuture<?>[] chunks = new CompletableFuture<?>[9];
            int i = 0;
            for (int cx = x - 1; cx <= x + 1; cx++) {
                for (int cz = z - 1; cz <= z + 1; cz++) {
                    chunks[i++] = world.getChunkAtAsync(cx, cz);
                }
            }
            CompletableFuture.allOf(chunks).thenRun(loaded).exceptionally(error -> {
                plugin.getLogger().log(Level.WARNING, "Cannot load food respawn destination", error);
                return null;
            });
        }
    }

    private void validate(Plugin plugin, World world, int x, int z, Consumer<Location> onFound) {
        if (!plugin.isEnabled() || Bukkit.getWorld(world.getUID()) != world || !Bukkit.isOwnedByCurrentRegion(world, x, z, 1)) {
            return;
        }
        // A chunk may have unloaded between the async completion and the region task.
        for (int cx = x - 1; cx <= x + 1; cx++) {
            for (int cz = z - 1; cz <= z + 1; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    return;
                }
            }
        }
        ServerPlayer.RespawnPosAngle result = finder.find(((CraftWorld) world).getHandle());
        if (result != null) {
            Vec3 pos = result.position();
            onFound.accept(new Location(world, pos.x, pos.y, pos.z));
        }
    }

    // Keep references to RespawnConfig out of classes loaded on 1.21.1-1.21.4. Paper reads the
    // unvalidated coordinates for us, whether stored directly in the config or nested in RespawnData.
    private static final class Modern {
        static Finder snapshot(ServerPlayer handle) {
            ServerPlayer.RespawnConfig config = handle.getRespawnConfig();
            return config == null ? null : level -> ServerPlayer.findRespawnAndUseSpawnBlock(level, config, false).orElse(null);
        }
    }

    private static final class Legacy {
        private static final MethodHandle POSITION, ANGLE, FORCED, FIND;

        static {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            try {
                POSITION = lookup.findVirtual(ServerPlayer.class, "getRespawnPosition", MethodType.methodType(BlockPos.class));
                ANGLE = lookup.findVirtual(ServerPlayer.class, "getRespawnAngle", MethodType.methodType(float.class));
                FORCED = lookup.findVirtual(ServerPlayer.class, "isRespawnForced", MethodType.methodType(boolean.class));
                FIND = lookup.findStatic(ServerPlayer.class, "findRespawnAndUseSpawnBlock", MethodType.methodType(
                        Optional.class, ServerLevel.class, BlockPos.class, float.class, boolean.class, boolean.class));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot bind legacy respawn lookup", error);
            }
        }

        static Finder snapshot(ServerPlayer handle) {
            try {
                BlockPos position = (BlockPos) POSITION.invokeExact(handle);
                if (position == null) {
                    return null;
                }
                BlockPos pos = position.immutable();
                float angle = (float) ANGLE.invokeExact(handle);
                boolean forced = (boolean) FORCED.invokeExact(handle);
                return level -> find(level, pos, angle, forced);
            } catch (RuntimeException | Error error) {
                throw error;
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot read legacy respawn configuration", error);
            }
        }

        private static ServerPlayer.RespawnPosAngle find(ServerLevel level, BlockPos pos, float angle, boolean forced) {
            try {
                // Last argument changed from keepInventory (1.21.1) to useCharge (1.21.2+). Never drain an anchor.
                Optional<?> result = (Optional<?>) FIND.invokeExact(level, pos, angle, forced, !VersionHelper.isOrAbove1_21_2);
                return (ServerPlayer.RespawnPosAngle) result.orElse(null);
            } catch (RuntimeException | Error error) {
                throw error;
            } catch (Throwable error) {
                throw new IllegalStateException("Cannot validate legacy respawn location", error);
            }
        }
    }
}
