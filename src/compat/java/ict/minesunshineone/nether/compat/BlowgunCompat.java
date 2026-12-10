package ict.minesunshineone.nether.compat;

import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.IntFunction;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version (1.21.1-26.3) BowItem charge-curve hook for Blowgun via NativeHookRegistry. */
final class BlowgunCompat implements AutoCloseable {
    public static final String KEY_SCOPE = "kaleidoscope_nether:blowgun_scope";
    public static final String KEY_POWER = "kaleidoscope_nether:blowgun_power";

    private final ClassLoader serverLoader;
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    private final Function<Object, AutoCloseable> scopeCallback;
    private final IntFunction<Float> powerCallback;

    BlowgunCompat(Function<Object, AutoCloseable> scope, IntFunction<Float> power) {
        try {
            BowItem.class.getMethod("getPowerForTime", int.class);
            BowItem.class.getMethod("releaseUsing", ItemStack.class, Level.class, LivingEntity.class, int.class);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native blowgun bow API changed", error);
        }
        this.serverLoader = BowItem.class.getClassLoader();
        this.scopeCallback = scope;
        this.powerCallback = power;
        NativeHookInstaller.bind(this.serverLoader, KEY_SCOPE, scope);
        NativeHookInstaller.bind(this.serverLoader, KEY_POWER, power);
        this.instrumentation = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicInteger applied = new AtomicInteger();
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
                        applied.incrementAndGet();
                    }
                })
                .type(named("net.minecraft.world.item.BowItem"))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.to(Release.class).on(named("releaseUsing").and(takesArguments(4))))
                        .visit(Advice.to(Power.class).on(named("getPowerForTime").and(takesArguments(int.class)))))
                .installOn(this.instrumentation);
        if (failure.get() != null || applied.get() != 1) {
            this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            NativeHookInstaller.unbind(this.serverLoader, KEY_SCOPE, scope);
            NativeHookInstaller.unbind(this.serverLoader, KEY_POWER, power);
            throw new IllegalStateException("Native blowgun charge hook not installed", failure.get());
        }
    }

    @Override
    public void close() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_SCOPE, this.scopeCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_POWER, this.powerCallback);
        if (!this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Native blowgun charge reset rejected");
        }
    }

    public static final class Release {
        @Advice.OnMethodEnter
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static AutoCloseable enter(@Advice.Argument(0) Object stack) {
            Object callback = NativeHookRegistry.get(KEY_SCOPE);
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
        public static void exit(@Advice.Argument(0) int ticks, @Advice.Return(readOnly = false) float result) {
            Object callback = NativeHookRegistry.get(KEY_POWER);
            if (callback instanceof IntFunction power) {
                Object value = power.apply(ticks);
                if (value instanceof Float changed) {
                    result = changed;
                }
            }
        }
    }
}
