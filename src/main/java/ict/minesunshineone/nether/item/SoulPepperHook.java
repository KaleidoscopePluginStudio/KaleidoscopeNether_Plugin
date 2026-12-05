package ict.minesunshineone.nether.item;

import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Base Item entry runs after the shared stack consumption gate, before native food settlement. */
public final class SoulPepperHook implements AutoCloseable {
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public SoulPepperHook(){
        try{Class.forName("net.minecraft.world.item.Item").getMethod("finishUsingItem",Class.forName("net.minecraft.world.item.ItemStack"),Class.forName("net.minecraft.world.level.Level"),Class.forName("net.minecraft.world.entity.LivingEntity"));}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native pepper completion signature changed",error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException absent){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicInteger applied=new AtomicInteger();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){
                @Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}
                @Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.incrementAndGet();}
            }).type(named("net.minecraft.world.item.Item"))
            .transform((builder,type,loader,module,domain)->builder.visit(Advice.to(FinishAdvice.class).on(named("finishUsingItem").and(takesArguments(3)))))
            .installOn(instrumentation);
        if(failure.get()!=null||applied.get()==0){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native pepper completion hook not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native pepper completion hook reset rejected");}
    public static final class FinishAdvice {
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"})
        public static void enter(@Advice.Argument(0) Object stack,@Advice.Argument(2) Object actor){
            var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin");
            if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictSoulPepperBurn");if(callback instanceof BiConsumer burn)burn.accept(stack,actor);}
        }
    }
}
