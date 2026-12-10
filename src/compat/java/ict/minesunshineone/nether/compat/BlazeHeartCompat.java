package ict.minesunshineone.nether.compat;

import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.kaleidoscope.lib.hook.NativeHookRegistry;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.takesArguments;

/** Multi-version (1.21.1-26.3) ThrowableProjectile/Snowball hooks using EntityClassResolver and NativeHookRegistry. */
final class BlazeHeartCompat implements AutoCloseable {
    public static final String KEY_TICK = "kaleidoscope_nether:blaze_tick";
    public static final String KEY_HIT = "kaleidoscope_nether:blaze_hit";
    public static final String KEY_SKIP_ENTITY = "kaleidoscope_nether:blaze_skip_entity";
    private static final String THROWABLE = "net.minecraft.world.entity.projectile.ThrowableProjectile";

    private final ClassLoader serverLoader;
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    private final Consumer<Object> tickCallback;
    private final BiPredicate<Object, Object> hitCallback;
    private final Predicate<Object> skipEntityCallback;

    BlazeHeartCompat(Consumer<Object> tick, BiPredicate<Object, Object> hit, Predicate<Object> skipEntityHit) {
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
        NativeHookInstaller.bind(this.serverLoader, KEY_TICK, tick);
        NativeHookInstaller.bind(this.serverLoader, KEY_HIT, hit);
        NativeHookInstaller.bind(this.serverLoader, KEY_SKIP_ENTITY, skipEntityHit);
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
                .type(named(THROWABLE))
                .transform((builder, type, loader, module, domain) -> builder.visit(Advice.to(Tick.class).on(named("tick").and(takesArguments(0)))))
                .type(named(snowballName))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.to(Hit.class).on(named("onHit").and(takesArguments(1))))
                        .visit(Advice.to(EntityHit.class).on(named("onHitEntity").and(takesArguments(1)))))
                .installOn(this.instrumentation);
        if (failure.get() != null || applied.get() < 2) {
            this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            unbindAll();
            throw new IllegalStateException("Native blaze-heart hooks not installed", failure.get());
        }
    }

    private void unbindAll() {
        NativeHookInstaller.unbind(this.serverLoader, KEY_TICK, this.tickCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_HIT, this.hitCallback);
        NativeHookInstaller.unbind(this.serverLoader, KEY_SKIP_ENTITY, this.skipEntityCallback);
    }

    @Override
    public void close() {
        unbindAll();
        if (!this.transformer.reset(this.instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Native blaze-heart reset rejected");
        }
    }

    public static final class Tick {
        @Advice.OnMethodExit
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void exit(@Advice.This Object raw) {
            Object callback = NativeHookRegistry.get(KEY_TICK);
            if (callback instanceof Consumer tick) {
                tick.accept(raw);
            }
        }
    }

    public static final class Hit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw, @Advice.Argument(0) Object result) {
            Object callback = NativeHookRegistry.get(KEY_HIT);
            return callback instanceof BiPredicate hit && hit.test(raw, result);
        }
    }

    public static final class EntityHit {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static boolean enter(@Advice.This Object raw) {
            Object callback = NativeHookRegistry.get(KEY_SKIP_ENTITY);
            return callback instanceof Predicate hit && hit.test(raw);
        }
    }
}
