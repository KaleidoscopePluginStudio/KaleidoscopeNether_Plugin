package ict.minesunshineone.nether.effect;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Targeted source Mixin equivalents; inlined methods only reference Bukkit and JDK types. */
public final class NetherEffectHooks implements AutoCloseable {
    private final Instrumentation instrumentation;
    private final ResettableClassFileTransformer transformer;
    public NetherEffectHooks() {
        try {
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity"), living = Class.forName("net.minecraft.world.entity.LivingEntity"), damage = Class.forName("net.minecraft.world.damagesource.DamageSource");
            living.getDeclaredMethod("getDamageAfterArmorAbsorb", damage, float.class);
            living.getMethod("getArmorValue"); living.getDeclaredMethod("getBlockSpeedFactor");
            entity.getMethod("getBukkitEntity"); damage.getMethod("getEntity");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native Nether effect hook signatures changed", error); }
        Instrumentation agent;
        try { agent = ByteBuddyAgent.getInstrumentation(); } catch (IllegalStateException unavailable) { agent = ByteBuddyAgent.install(); }
        instrumentation = agent;
        AtomicReference<Throwable> failure = new AtomicReference<>(); Set<String> applied = ConcurrentHashMap.newKeySet();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded,
                                                          net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic) { applied.add(type.getName()); }
                }).type(named("net.minecraft.world.entity.LivingEntity"))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.to(ArmorAdvice.class).on(named("getDamageAfterArmorAbsorb").and(takesArguments(2))))
                        // The 26.3 LivingEntity method already blends Entity's result with movement efficiency.
                        // Match the source LivingEntity Mixin so our complete result is not blended twice.
                        .visit(Advice.to(SpeedAdvice.class).on(named("getBlockSpeedFactor").and(takesArguments(0)).and(returns(float.class)))))
                .installOn(instrumentation);
        if (failure.get() != null || !applied.equals(Set.of("net.minecraft.world.entity.LivingEntity"))) {
            transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native Nether effects were not fully installed: " + applied, failure.get());
        }
    }
    @Override public void close() { if (!transformer.reset(instrumentation, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native Nether effect reset rejected"); }
    public static final class ArmorAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static Float enter(@Advice.This Object target, @Advice.Argument(0) Object source, @Advice.Argument(1) float damage) {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin"); if (plugin == null || !plugin.isEnabled()) return null;
            Object callback = plugin instanceof Function getter?getter.apply("ictNetherNativeArmor"):null;
            if (!(callback instanceof Function function)) return null;
            return (Float) function.apply(new Object[]{target, source, damage});
        }
        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Float custom, @Advice.Return(readOnly = false) float result) { if (custom != null) result = custom; }
    }
    public static final class SpeedAdvice {
        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static Float enter(@Advice.This Object target) {
            var plugin = Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin"); if (plugin == null || !plugin.isEnabled()) return null;
            Object callback = plugin instanceof Function getter ? getter.apply("ictNetherNativeSpeed") : null;
            if (!(callback instanceof Function function)) return null;
            return (Float) function.apply(target);
        }
        @Advice.OnMethodExit
        public static void exit(@Advice.Enter Float custom, @Advice.Return(readOnly = false) float result) { if (custom != null) result = custom; }
    }
}
