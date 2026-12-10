package ict.minesunshineone.nether.compat;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Server-loader boundary for AreaEffectCloud's native effect traversal (pure JDK, zero inner classes). */
public final class PoisonCloudBridge {
    public static volatile boolean active;
    public static volatile Predicate<Object> marked;
    public static volatile BiPredicate<Object, Object> target;
    public static volatile Predicate<Object[]> validate;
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
        Predicate<Object[]> guard = validate;
        if (guard == null || !custom(cloud)) {
            return true;
        }
        return !victims.containsKey(entity) && guard.test(new Object[]{cloud, entity, effects});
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
