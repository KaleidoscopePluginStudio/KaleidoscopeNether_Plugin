package ict.minesunshineone.nether.item;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.bytecode.assign.Assigner;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Native nutrition/effects run once; only the immortal food's original complete stack is retained. */
public final class NetherFoodHooks implements AutoCloseable {
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public NetherFoodHooks(){
        try{Class.forName("net.minecraft.world.item.ItemStack").getMethod("finishUsingItem",Class.forName("net.minecraft.world.level.Level"),Class.forName("net.minecraft.world.entity.LivingEntity"));}catch(ReflectiveOperationException error){throw new IllegalStateException("Native everlasting food signature changed",error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException missing){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicInteger applied=new AtomicInteger();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.incrementAndGet();}})
            .type(named("net.minecraft.world.item.ItemStack")).transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Finish.class).on(named("finishUsingItem").and(takesArguments(2))))).installOn(instrumentation);
        if(failure.get()!=null||applied.get()!=1){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native everlasting food hook not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native everlasting food hook reset rejected");}
    public static final class Finish {
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static UnaryOperator enter(@Advice.This Object stack){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function getter){Object callback=getter.apply("ictNetherFoodRestore");if(callback instanceof Function restore)return (UnaryOperator)restore.apply(stack);}return null;}
        @Advice.OnMethodExit(onThrowable=Throwable.class) @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Enter UnaryOperator restore,@Advice.Return(readOnly=false,typing=Assigner.Typing.DYNAMIC) Object result){if(restore!=null)result=restore.apply(result);}
    }
}
