package ict.minesunshineone.nether.item;

import ict.minesunshineone.addons.util.SourceItems;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.Advice;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;
import org.bukkit.Bukkit;
import java.lang.instrument.Instrumentation;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Native bow owns ammunition, events, arrows and wear; only the source charge curve changes. */
public final class BlowgunHooks implements AutoCloseable {
    private final ThreadLocal<ArrayDeque<Boolean>> scopes=new ThreadLocal<>();
    private final Instrumentation instrumentation;private final ResettableClassFileTransformer transformer;
    public AutoCloseable scope(Object stack){var values=scopes.get();if(values==null){values=new ArrayDeque<>();scopes.set(values);}values.push(SourceItems.id(ItemStackUtils.asCraftMirror(stack)).equals("kaleidoscope_nether:blowgun"));return ()->{var active=scopes.get();if(active!=null&&!active.isEmpty()){active.pop();if(active.isEmpty())scopes.remove();}};}
    public Float power(int ticks){var active=scopes.get();return active!=null&&!active.isEmpty()&&active.peek()?Math.max(0,Math.min(ticks,5))/5f:null;}
    public BlowgunHooks(){
        try{var bow=Class.forName("net.minecraft.world.item.BowItem");bow.getMethod("getPowerForTime",int.class);bow.getMethod("releaseUsing",Class.forName("net.minecraft.world.item.ItemStack"),Class.forName("net.minecraft.world.level.Level"),Class.forName("net.minecraft.world.entity.LivingEntity"),int.class);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Native blowgun bow API changed",error);}
        Instrumentation agent;try{agent=ByteBuddyAgent.getInstrumentation();}catch(IllegalStateException absent){agent=ByteBuddyAgent.install();}instrumentation=agent;
        AtomicReference<Throwable> failure=new AtomicReference<>();AtomicInteger applied=new AtomicInteger();
        transformer=new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .with(new AgentBuilder.Listener.Adapter(){@Override public void onError(String name,ClassLoader loader,JavaModule module,boolean loaded,Throwable error){failure.compareAndSet(null,error);}@Override public void onTransformation(net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription type,ClassLoader loader,JavaModule module,boolean loaded,net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType dynamic){applied.incrementAndGet();}})
            .type(named("net.minecraft.world.item.BowItem")).transform((builder,type,loader,module,domain)->builder.visit(Advice.to(Release.class).on(named("releaseUsing").and(takesArguments(4)))).visit(Advice.to(Power.class).on(named("getPowerForTime").and(takesArguments(int.class))))).installOn(instrumentation);
        if(failure.get()!=null||applied.get()!=1){transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);throw new IllegalStateException("Native blowgun charge hook not installed",failure.get());}
    }
    @Override public void close(){if(!transformer.reset(instrumentation,AgentBuilder.RedefinitionStrategy.RETRANSFORMATION))throw new IllegalStateException("Native blowgun charge reset rejected");scopes.remove();}
    public static final class Release {
        @Advice.OnMethodEnter @SuppressWarnings({"rawtypes","unchecked"}) public static AutoCloseable enter(@Advice.Argument(0) Object stack){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictBlowgunScope");if(callback instanceof Function scope)return (AutoCloseable)scope.apply(stack);}return null;}
        @Advice.OnMethodExit(onThrowable=Throwable.class) public static void exit(@Advice.Enter AutoCloseable scope)throws Exception{if(scope!=null)scope.close();}
    }
    public static final class Power {
        @Advice.OnMethodExit @SuppressWarnings({"rawtypes","unchecked"}) public static void exit(@Advice.Argument(0) int ticks,@Advice.Return(readOnly=false) float result){var plugin=Bukkit.getPluginManager().getPlugin("KaleidoscopeNetherPlugin");if(plugin!=null&&plugin.isEnabled()&&plugin instanceof Function function){Object callback=function.apply("ictBlowgunPower");if(callback instanceof IntFunction power){Object value=power.apply(ticks);if(value instanceof Float changed)result=changed;}}}
    }
}
