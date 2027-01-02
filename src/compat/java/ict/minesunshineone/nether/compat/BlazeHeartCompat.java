package ict.minesunshineone.nether.compat;

import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.ActiveHook;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;

import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version (1.21.1-26.3) ThrowableProjectile/Snowball hooks using EntityClassResolver and NativeHookInstaller.MultiSlottedHook.
 * All 3 slots stay inactive while 0 Blaze Heart projectiles are in flight (~0.5ns idle fast path on all throwables).
 */
final class BlazeHeartCompat {
    public static final String KEY_TICK = "kaleidoscope_nether:blaze_tick";
    public static final String KEY_HIT = "kaleidoscope_nether:blaze_hit";
    public static final String KEY_SKIP_ENTITY = "kaleidoscope_nether:blaze_skip_entity";
    private static final String THROWABLE = "net.minecraft.world.entity.projectile.ThrowableProjectile";

    private BlazeHeartCompat() {
    }

    static ActiveHook install(Consumer<Object> tick, BiPredicate<Object, Object> hit,
                              Predicate<Object> skipEntityHit, boolean initiallyActive) {
        Class<?> snowballClass = EntityClassResolver.snowball();
        String snowballName = snowballClass.getName();
        try {
            Class.forName(THROWABLE);
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Native ThrowableProjectile unavailable", error);
        }
        return NativeHookInstaller.installMultiSlotted(
                snowballClass.getClassLoader(),
                "Native blaze-heart",
                new String[]{KEY_TICK, KEY_HIT, KEY_SKIP_ENTITY},
                new Object[]{tick, hit, skipEntityHit},
                namedOneOf(THROWABLE, snowballName),
                2,
                false,
                initiallyActive,
                slots -> (builder, type, loader, module, domain) -> type.getName().equals(THROWABLE)
                        ? builder.visit(NativeHookInstaller.adviceForSlot(Tick.class, slots[0])
                                .on(named("tick").and(takesArguments(0))))
                        : builder
                                .visit(NativeHookInstaller.adviceForSlot(Hit.class, slots[1])
                                        .on(named("onHit").and(takesArguments(1))))
                                .visit(NativeHookInstaller.adviceForSlot(EntityHit.class, slots[2])
                                        .on(named("onHitEntity").and(takesArguments(1)))));
    }

    public static final class Tick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object raw, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            if (callback instanceof Consumer tick) {
                tick.accept(raw);
            }
        }
    }

    public static final class Hit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object result, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof BiPredicate hit && hit.test(raw, result);
        }
    }

    public static final class EntityHit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return false;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof Predicate hit && hit.test(raw);
        }
    }
}
