package ict.minesunshineone.nether.item;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Server-loader boundary for the cloud's native effect traversal. */
public final class PoisonCloudBridge {
    public static volatile Predicate<Object> marked;
    public static volatile BiPredicate<Object, Object> target;
    public static volatile Predicate<Object[]> validate;
    public static volatile BiConsumer<Object, Object> apply;

    private PoisonCloudBridge() {}

    private static boolean custom(Object cloud) {
        var marker = marked;
        return marker != null && marker.test(cloud);
    }

    public static boolean hasEffects(boolean nativeEffects, Object cloud) {
        return nativeEffects || custom(cloud);
    }

    public static boolean noEligibleEffect(boolean noNativeEffect, Object cloud, Object entity) {
        if (!noNativeEffect) return false;
        var test = target;
        return test == null || !custom(cloud) || !test.test(cloud, entity);
    }

    public static boolean accept(Object cloud, Object entity, List<?> effects, Map<?, ?> victims) {
        var guard = validate;
        if (guard == null || !custom(cloud)) return true;
        return !victims.containsKey(entity) && guard.test(new Object[]{cloud, entity, effects});
    }

    public static void apply(Object cloud, Object entity) {
        var effect = apply;
        if (effect != null && custom(cloud)) effect.accept(cloud, entity);
    }
}
