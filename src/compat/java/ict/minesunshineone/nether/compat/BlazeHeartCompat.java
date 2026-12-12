package ict.minesunshineone.nether.compat;

import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;

import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version (1.21.1-26.3) ThrowableProjectile/Snowball hooks using EntityClassResolver and NativeHookRegistry slots.
 * All 3 slots stay inactive while 0 Blaze Heart projectiles are in flight (~0.5ns idle fast path on all throwables).
 */
final class BlazeHeartCompat implements NetherPlatform.ActiveHook {
    public static final String KEY_TICK = "kaleidoscope_nether:blaze_tick";
    public static final String KEY_HIT = "kaleidoscope_nether:blaze_hit";
    public static final String KEY_SKIP_ENTITY = "kaleidoscope_nether:blaze_skip_entity";
    private static final String THROWABLE = "net.minecraft.world.entity.projectile.ThrowableProjectile";

    private final ClassLoader serverLoader;
    private final NativeHookInstaller.InstalledHook hook;
    private final int tickSlot;
    private final int hitSlot;
    private final int skipEntitySlot;
    private final Consumer<Object> tickCallback;
    private final BiPredicate<Object, Object> hitCallback;
    private final Predicate<Object> skipEntityCallback;
    private final BooleanSupplier activeCheck;
    private final Object bindingLock = new Object();
    private boolean bound;
    private boolean closed;

    BlazeHeartCompat(Consumer<Object> tick, BiPredicate<Object, Object> hit,
                     Predicate<Object> skipEntityHit, BooleanSupplier activeCheck) {
        Class<?> snowballClass = EntityClassResolver.snowball();
        String snowballName = snowballClass.getName();
        try {
            Class.forName(THROWABLE);
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Native ThrowableProjectile unavailable", error);
        }
        this.serverLoader = snowballClass.getClassLoader();
        this.tickCallback = tick;
        this.hitCallback = hit;
        this.skipEntityCallback = skipEntityHit;
        this.activeCheck = activeCheck;
        this.tickSlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_TICK);
        this.hitSlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_HIT);
        this.skipEntitySlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_SKIP_ENTITY);

        int boundTickSlot = this.tickSlot;
        int boundHitSlot = this.hitSlot;
        int boundSkipSlot = this.skipEntitySlot;
        this.hook = NativeHookInstaller.retransform(
                "Native blaze-heart",
                namedOneOf(THROWABLE, snowballName),
                2,
                (builder, type, loader, module, domain) -> type.getName().equals(THROWABLE)
                        ? builder.visit(NativeHookInstaller.adviceForSlot(Tick.class, boundTickSlot)
                                .on(named("tick").and(takesArguments(0))))
                        : builder
                                .visit(NativeHookInstaller.adviceForSlot(Hit.class, boundHitSlot)
                                        .on(named("onHit").and(takesArguments(1))))
                                .visit(NativeHookInstaller.adviceForSlot(EntityHit.class, boundSkipSlot)
                                        .on(named("onHitEntity").and(takesArguments(1)))));
        syncActive();
    }

    @Override
    public void syncActive() {
        synchronized (this.bindingLock) {
            if (this.closed) {
                return;
            }
            boolean want = this.activeCheck.getAsBoolean();
            if (want == this.bound) {
                return;
            }
            if (want) {
                NativeHookInstaller.bindSlot(this.serverLoader, this.tickSlot, this.tickCallback);
                NativeHookInstaller.bindSlot(this.serverLoader, this.hitSlot, this.hitCallback);
                NativeHookInstaller.bindSlot(this.serverLoader, this.skipEntitySlot, this.skipEntityCallback);
            } else {
                NativeHookInstaller.unbindSlot(this.serverLoader, this.tickSlot, this.tickCallback);
                NativeHookInstaller.unbindSlot(this.serverLoader, this.hitSlot, this.hitCallback);
                NativeHookInstaller.unbindSlot(this.serverLoader, this.skipEntitySlot, this.skipEntityCallback);
            }
            this.bound = want;
        }
    }

    @Override
    public void close() {
        try {
            this.hook.close();
        } finally {
            synchronized (this.bindingLock) {
                this.closed = true;
                if (this.bound) {
                    NativeHookInstaller.unbindSlot(this.serverLoader, this.tickSlot, this.tickCallback);
                    NativeHookInstaller.unbindSlot(this.serverLoader, this.hitSlot, this.hitCallback);
                    NativeHookInstaller.unbindSlot(this.serverLoader, this.skipEntitySlot, this.skipEntityCallback);
                    this.bound = false;
                }
            }
        }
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
