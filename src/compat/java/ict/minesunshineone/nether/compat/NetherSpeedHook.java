package ict.minesunshineone.nether.compat;

import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.world.entity.LivingEntity;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.returns;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Multi-version (1.21.1-26.3) LivingEntity.getBlockSpeedFactor hook via NativeHookRegistry dynamic slot & activeMask.
 * Slot is bound only while at least one entity holds Tropical Strider (~0.5ns idle fast path).
 */
final class NetherSpeedHook implements NetherPlatform.ActiveHook {
    public static final String KEY_SPEED = "kaleidoscope_nether:speed";
    private static final String TARGET = "net.minecraft.world.entity.LivingEntity";

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    public @interface HookSlot { }

    private final ClassLoader serverLoader;
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    private final int slot;
    private final Function<Object, Float> callback;
    private final BooleanSupplier activeCheck;
    private final Object bindingLock = new Object();
    private boolean bound;
    private boolean closed;

    NetherSpeedHook(Function<Object, Float> callback, BooleanSupplier activeCheck) {
        try {
            LivingEntity.class.getDeclaredMethod("getBlockSpeedFactor");
        } catch (NoSuchMethodException error) {
            throw new IllegalStateException("Native LivingEntity.getBlockSpeedFactor unavailable", error);
        }
        this.serverLoader = LivingEntity.class.getClassLoader();
        this.callback = callback;
        this.activeCheck = activeCheck;
        this.slot = NativeHookInstaller.allocateSlot(this.serverLoader, KEY_SPEED);
        this.instrumentation = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicInteger applied = new AtomicInteger();
        int boundSlot = this.slot;
        this.transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded, DynamicType dynamic) {
                        if (TARGET.equals(type.getName())) {
                            applied.incrementAndGet();
                        }
                    }
                })
                .type(named(TARGET))
                .transform((builder, type, loader, module, domain) -> builder.visit(
                        Advice.withCustomMapping().bind(HookSlot.class, boundSlot).to(SpeedAdvice.class)
                                .on(named("getBlockSpeedFactor").and(takesArguments(0)).and(returns(float.class)))))
                .installOn(this.instrumentation);
        if (failure.get() != null || applied.get() != 1) {
            this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native Nether speed hook failed to install", failure.get());
        }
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
                NativeHookInstaller.bindSlot(this.serverLoader, this.slot, this.callback);
            } else {
                NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.callback);
            }
            this.bound = want;
        }
    }

    @Override
    public void close() {
        synchronized (this.bindingLock) {
            this.closed = true;
            if (this.bound) {
                NativeHookInstaller.unbindSlot(this.serverLoader, this.slot, this.callback);
                this.bound = false;
            }
        }
        if (!this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Native Nether speed hook reset rejected");
        }
    }

    public static final class SpeedAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static Float enter(@Advice.This Object target, @HookSlot int slot) {
            if ((NativeHookRegistry.activeMask & (1L << slot)) == 0L) {
                return null;
            }
            Object callback = NativeHookRegistry.getSlot(slot);
            return callback instanceof Function function ? (Float) function.apply(target) : null;
        }

        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Float custom, @Advice.Return(readOnly = false) float result) {
            if (custom != null) {
                result = custom;
            }
        }
    }
}
