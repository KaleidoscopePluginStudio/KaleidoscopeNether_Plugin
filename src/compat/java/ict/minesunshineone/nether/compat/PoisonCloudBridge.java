package ict.minesunshineone.nether.compat;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Server-loader boundary for AreaEffectCloud's native effect traversal (pure JDK, zero inner classes). */
public final class PoisonCloudBridge {
    public static volatile boolean active;
    public static volatile Predicate<Object> marked;
    public static volatile BiPredicate<Object, Object> target;
    public static volatile BiFunction<Object, Object, Boolean> validate;
    public static volatile BiPredicate<Object, Object> canReceive;
    public static volatile BiConsumer<Object, Object> apply;

    private PoisonCloudBridge() {
    }

    private static boolean custom(Object cloud) {
        if (!active) {
            return false;
        }
        Predicate<Object> marker = marked;
        return marker != null && marker.test(cloud);
    }

    public static boolean hasEffects(boolean nativeEffects, Object cloud) {
        return nativeEffects || custom(cloud);
    }

    public static boolean noEligibleEffect(boolean noNativeEffect, Object cloud, Object entity) {
        if (!noNativeEffect) {
            return false;
        }
        if (!active) {
            return true;
        }
        BiPredicate<Object, Object> test = target;
        return test == null || !custom(cloud) || !test.test(cloud, entity);
    }

    public static boolean accept(Object cloud, Object entity, List<?> effects, Map<?, ?> victims) {
        if (!active) {
            return true;
        }
        BiFunction<Object, Object, Boolean> guard = validate;
        if (guard == null || !custom(cloud)) {
            return true;
        }
        if (victims.containsKey(entity)) {
            return false;
        }
        Boolean decision = guard.apply(cloud, entity);
        if (decision != null) {
            return decision;
        }
        BiPredicate<Object, Object> receive = canReceive;
        if (receive != null) {
            for (int i = 0, size = effects.size(); i < size; i++) {
                if (receive.test(entity, effects.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void apply(Object cloud, Object entity) {
        if (!active) {
            return;
        }
        BiConsumer<Object, Object> effect = apply;
        if (effect != null && custom(cloud)) {
            effect.accept(cloud, entity);
        }
    }
}
