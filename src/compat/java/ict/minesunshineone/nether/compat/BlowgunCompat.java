package ict.minesunshineone.nether.compat;

import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;

import java.util.function.Function;
import java.util.function.IntFunction;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version (1.21.1-26.3) BowItem charge-curve hook for Blowgun via slotted NativeHookRegistry.
 * Vanilla bows without CUSTOM_DATA bypass scope lookup in ~1ns, and getPowerForTime stays inactive
 * (~0.5ns activeMask check) unless a blowgun release is currently in flight.
 */
final class BlowgunCompat implements AutoCloseable {
    public static final String KEY_SCOPE = "kaleidoscope_nether:blowgun_scope";
    public static final String KEY_POWER = "kaleidoscope_nether:blowgun_power";

    private final ClassLoader serverLoader;
    private final NativeHookInstaller.InstalledHook hook;
    private final int scopeSlot;
    private final int powerSlot;
    private final Function<Object, AutoCloseable> scopeCallback;
    private final IntFunction<Float> powerCallback;
    private final Object powerLock = new Object();
    private int activeReleases;
    private boolean closed;

    BlowgunCompat(Function<Object, AutoCloseable> scope, IntFunction<Float> power) {
        try {
            BowItem.class.getMethod("getPowerForTime", int.class);
            BowItem.class.getMethod("releaseUsing", ItemStack.class, Level.class, LivingEntity.class, int.class);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native blowgun bow API changed", error);
        }
        this.serverLoader = BowItem.class.getClassLoader();
        this.powerCallback = power;
        this.scopeCallback = stack -> {
            AutoCloseable inner = scope.apply(stack);
            if (inner == null) {
                return null;
            }
            acquirePower();
            return () -> {
                try {
                    inner.close();
                } finally {
                    releasePower();
                }
            };
        };
        this.scopeSlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_SCOPE);
        this.powerSlot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_POWER);
        NativeHookInstaller.bindSlot(this.serverLoader, this.scopeSlot, this.scopeCallback);
        NativeHookInstaller.bindSlot(this.serverLoader, this.powerSlot, this.powerCallback);
        NativeHookInstaller.setSlotActive(this.serverLoader, this.powerSlot, false);
        int boundScopeSlot = this.scopeSlot;
        int boundPowerSlot = this.powerSlot;
        try {
            this.hook = NativeHookInstaller.retransform(
                    "Native blowgun charge",
                    named("net.minecraft.world.item.BowItem"),
                    1,
                    (builder, type, loader, module, domain) -> builder
                            .visit(NativeHookInstaller.adviceForSlot(Release.class, boundScopeSlot)
                                    .on(named("releaseUsing").and(takesArguments(4))))
                            .visit(NativeHookInstaller.adviceForSlot(Power.class, boundPowerSlot)
                                    .on(named("getPowerForTime").and(takesArguments(int.class)))));
        } catch (Throwable error) {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.scopeSlot, this.scopeCallback);
            NativeHookInstaller.unbindSlot(this.serverLoader, this.powerSlot, this.powerCallback);
            throw error;
        }
    }

    private void acquirePower() {
        synchronized (this.powerLock) {
            if (!this.closed && this.activeReleases++ == 0) {
                NativeHookInstaller.setSlotActive(this.serverLoader, this.powerSlot, true);
            }
        }
    }

    private void releasePower() {
        synchronized (this.powerLock) {
            if (--this.activeReleases <= 0) {
                this.activeReleases = 0;
                if (!this.closed) {
                    NativeHookInstaller.setSlotActive(this.serverLoader, this.powerSlot, false);
                }
            }
        }
    }

    @Override
    public void close() {
        synchronized (this.powerLock) {
            this.closed = true;
            this.activeReleases = 0;
        }
        try {
            this.hook.close();
        } finally {
            NativeHookInstaller.unbindSlot(this.serverLoader, this.scopeSlot, this.scopeCallback);
            NativeHookInstaller.unbindSlot(this.serverLoader, this.powerSlot, this.powerCallback);
        }
    }

    public static final class Release {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static AutoCloseable enter(@Advice.Argument(0) Object stack, @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L
                    || !((ItemStack) stack).has(DataComponents.CUSTOM_DATA)) {
                return null;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof Function scope ? (AutoCloseable) scope.apply(stack) : null;
        }

        @Advice.OnMethodExit(onThrowable = Throwable.class)
        public static void exit(@Advice.Enter AutoCloseable scope) throws Exception {
            if (scope != null) {
                scope.close();
            }
        }
    }

    public static final class Power {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.Argument(0) int ticks, @Advice.Return(readOnly = false) float result,
                                @NativeHookInstaller.HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            if (callback instanceof IntFunction power) {
                Object value = power.apply(ticks);
                if (value instanceof Float changed) {
                    result = changed;
                }
            }
        }
    }
}
