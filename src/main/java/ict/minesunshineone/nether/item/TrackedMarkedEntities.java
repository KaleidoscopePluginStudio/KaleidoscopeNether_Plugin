package ict.minesunshineone.nether.item;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks PDC-marked world entities and fires a hook-activation callback on empty/non-empty transitions. */
final class TrackedMarkedEntities<T extends Entity> {
    private final Class<T> type;
    private final NamespacedKey mark;
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private volatile Runnable activeSync;

    TrackedMarkedEntities(Class<T> type, NamespacedKey mark) {
        this.type = type;
        this.mark = mark;
    }

    boolean hasActive() {
        return !this.active.isEmpty();
    }

    boolean contains(UUID id) {
        return !this.active.isEmpty() && this.active.contains(id);
    }

    void onActiveChanged(Runnable sync) {
        this.activeSync = sync;
        if (sync != null) {
            sync.run();
        }
    }

    private void syncHook() {
        Runnable sync = this.activeSync;
        if (sync != null) {
            sync.run();
        }
    }

    void track(UUID id) {
        if (this.active.add(id)) {
            syncHook();
        }
    }

    void untrack(UUID id) {
        if (!this.active.isEmpty() && this.active.remove(id)) {
            syncHook();
        }
    }

    void onAdded(EntityAddToWorldEvent event) {
        Entity entity = event.getEntity();
        if (this.type.isInstance(entity)
                && Bukkit.isOwnedByCurrentRegion(entity)
                && entity.getPersistentDataContainer().has(this.mark, PersistentDataType.BYTE)) {
            track(entity.getUniqueId());
        }
    }

    void onLoaded(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (this.type.isInstance(entity)
                    && Bukkit.isOwnedByCurrentRegion(entity)
                    && entity.getPersistentDataContainer().has(this.mark, PersistentDataType.BYTE)) {
                track(entity.getUniqueId());
            }
        }
    }

    void onRemoved(EntityRemoveFromWorldEvent event) {
        if (!this.active.isEmpty() && this.type.isInstance(event.getEntity())) {
            untrack(event.getEntity().getUniqueId());
        }
    }

    void clear() {
        this.activeSync = null;
        this.active.clear();
    }
}
