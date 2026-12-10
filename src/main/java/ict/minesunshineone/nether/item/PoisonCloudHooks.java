package ict.minesunshineone.nether.item;

import ict.minesunshineone.kaleidoscope.util.BridgeBytecode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.momirealms.craftengine.libraries.bytebuddy.ByteBuddy;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.*;
import net.momirealms.craftengine.libraries.bytebuddy.asm.AsmVisitorWrapper;
import net.momirealms.craftengine.libraries.bytebuddy.description.method.MethodDescription;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.*;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.Implementation;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.*;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.*;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** One native AABB, apply event, victim cooldown and consumption for both the ported and registered potion effects. */
final class PoisonCloudHooks implements AutoCloseable {
    static final String TARGET = "net.minecraft.world.entity.AreaEffectCloud";
    private static final String CLOUD = TARGET.replace('.', '/');
    private static final String BRIDGE_CLASS = PoisonCloudBridge.class.getName(), BRIDGE = BRIDGE_CLASS.replace('.', '/');
    private static final String NATIVE_LIVING = "net/minecraft/world/entity/LivingEntity";
    private static final String CRAFT_LIVING = "org/bukkit/craftbukkit/entity/CraftLivingEntity";
    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final Field marker, target, validate, apply;

    PoisonCloudHooks(ClassLoader loader, Predicate<Object> marked, BiPredicate<Object,Object> eligible,
                     Predicate<Object[]> guard, BiConsumer<Object,Object> effect) {
        try {
            Class<AreaEffectCloud> cloud = AreaEffectCloud.class;
            cloud.getDeclaredMethod("serverTick", ServerLevel.class);
            ClassLoader server = cloud.getClassLoader();
            Class<?> bridge;
            try { bridge = Class.forName(BRIDGE_CLASS, false, server); }
            catch (ClassNotFoundException missing) {
                var locator = BridgeBytecode.locator(loader);
                bridge = new ByteBuddy().redefine(TypePool.Default.of(locator).describe(BRIDGE_CLASS).resolve(), locator)
                        .make().load(server, ClassLoadingStrategy.Default.INJECTION).getLoaded();
            }
            marker = bridge.getField("marked"); target = bridge.getField("target");
            validate = bridge.getField("validate"); apply = bridge.getField("apply");
            if (marker.get(null) != null) throw new IllegalStateException("Poison cloud route already bound");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Native poison cloud link changed", error); }
        Instrumentation current;
        try { current = ByteBuddyAgent.getInstrumentation(); }
        catch (IllegalStateException missing) { current = ByteBuddyAgent.install(); }
        agent = current;
        var failure = new AtomicReference<Throwable>();
        var applied = new AtomicBoolean();
        transformer = new AgentBuilder.Default().disableClassFormatChanges().with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override public void onError(String name, ClassLoader loader, JavaModule module, boolean loaded, Throwable error) { failure.compareAndSet(null, error); }
                    @Override public void onTransformation(TypeDescription type, ClassLoader loader, JavaModule module, boolean loaded, DynamicType dynamic) { applied.set(true); }
                }).type(named(TARGET)).transform((builder,type,actualLoader,module,domain) -> visitor(builder)).installOn(agent);
        if (failure.get() != null || !applied.get()) {
            transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native poison cloud hook failed", failure.get());
        }
        try { target.set(null, eligible); validate.set(null, guard); apply.set(null, effect); marker.set(null, marked); }
        catch (IllegalAccessException error) {
            transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException(error);
        }
    }

    static DynamicType.Builder<?> visitor(DynamicType.Builder<?> builder) {
        return builder.visit(new AsmVisitorWrapper.ForDeclaredMethods()
                .method(named("serverTick").and(hasDescriptor("(Lnet/minecraft/server/level/ServerLevel;)V")), new NativePass())
                .writerFlags(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES));
    }

    private static final class NativePass implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {
        @Override public MethodVisitor wrap(TypeDescription type, MethodDescription method, MethodVisitor delegate,
                                           Implementation.Context context, TypePool pool, int writerFlags, int readerFlags) {
            return new MethodVisitor(Opcodes.ASM9, delegate) {
                int effectList = -1, lastRef = -1, targetRef = -1, accepted = -1;
                int effects, candidates, acceptances, applies, events;
                boolean instanceGuard, storeVictim;
                Label nextVictim;
                @Override public void visitVarInsn(int opcode, int slot) {
                    super.visitVarInsn(opcode, slot);
                    if (opcode == Opcodes.ALOAD) lastRef = slot;
                    if (storeVictim && opcode == Opcodes.ASTORE) {
                        if (effectList < 0 || nextVictim == null) throw new IllegalStateException("Native cloud post-event branch changed");
                        accepted = slot; storeVictim = false;
                        super.visitVarInsn(Opcodes.ALOAD, 0); super.visitVarInsn(Opcodes.ALOAD, slot); super.visitVarInsn(Opcodes.ALOAD, effectList);
                        super.visitVarInsn(Opcodes.ALOAD, 0); super.visitFieldInsn(Opcodes.GETFIELD, CLOUD, "victims", "Ljava/util/Map;");
                        invoke("accept", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/List;Ljava/util/Map;)Z");
                        super.visitJumpInsn(Opcodes.IFEQ, nextVictim);
                        acceptances++;
                    }
                }
                @Override public void visitTypeInsn(int opcode, String type) {
                    super.visitTypeInsn(opcode, type);
                    if (events == 1 && opcode == Opcodes.INSTANCEOF && type.equals(CRAFT_LIVING)) instanceGuard = true;
                }
                @Override public void visitJumpInsn(int opcode, Label label) {
                    if (instanceGuard) {
                        if (opcode != Opcodes.IFEQ || nextVictim != null) throw new IllegalStateException("Native cloud recipient branch changed");
                        nextVictim = label; instanceGuard = false;
                    }
                    super.visitJumpInsn(opcode,label);
                }
                @Override public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean itf) {
                    super.visitMethodInsn(opcode, owner, name, descriptor, itf);
                    if (owner.equals("net/minecraft/world/item/alchemy/PotionContents") && name.equals("hasEffects") && descriptor.equals("()Z")) {
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        invoke("hasEffects", "(ZLjava/lang/Object;)Z"); effects++;
                    }
                    if (owner.equals("net/minecraft/world/item/alchemy/PotionContents") && name.equals("forEachEffect") && descriptor.equals("(Ljava/util/function/Consumer;F)V")) {
                        // The receiver's scale is loaded from this after the list consumer. The local is captured at its stream use, below.
                        if (effects != 1) throw new IllegalStateException("Native cloud effect list moved");
                    }
                    if (owner.equals(NATIVE_LIVING) && name.equals("isAffectedByPotions") && descriptor.equals("()Z")) targetRef = lastRef;
                    if (targetRef >= 0 && owner.equals("java/util/List") && name.equals("stream")) effectList = lastRef;
                    if (owner.equals("java/util/stream/Stream") && name.equals("noneMatch") && descriptor.equals("(Ljava/util/function/Predicate;)Z")) {
                        if (targetRef < 0 || effectList < 0) throw new IllegalStateException("Native cloud candidate layout changed");
                        super.visitVarInsn(Opcodes.ALOAD, 0); super.visitVarInsn(Opcodes.ALOAD, targetRef);
                        invoke("noEligibleEffect", "(ZLjava/lang/Object;Ljava/lang/Object;)Z"); candidates++;
                    }
                    if (owner.equals("org/bukkit/craftbukkit/event/CraftEventFactory") && name.equals("callAreaEffectCloudApplyEvent")) events++;
                    if (events == 1 && owner.equals(CRAFT_LIVING) && name.equals("getHandle") && descriptor.equals("()L" + NATIVE_LIVING + ";")) storeVictim = true;
                    if (accepted >= 0 && owner.equals("java/util/Map") && name.equals("put") && descriptor.equals("(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")) {
                        super.visitVarInsn(Opcodes.ALOAD, 0); super.visitVarInsn(Opcodes.ALOAD, accepted);
                        invoke("apply", "(Ljava/lang/Object;Ljava/lang/Object;)V"); applies++;
                    }
                }
                private void invoke(String name, String descriptor) { super.visitMethodInsn(Opcodes.INVOKESTATIC, BRIDGE, name, descriptor, false); }
                @Override public void visitEnd() {
                    if (effects != 1 || candidates != 1 || events != 1 || acceptances != 1 || applies != 1)
                        throw new IllegalStateException("Unexpected native cloud layout: " + effects + "/" + candidates + "/" + events + "/" + acceptances + "/" + applies);
                    super.visitEnd();
                }
            };
        }
    }

    @Override public void close() {
        try { marker.set(null, null); target.set(null, null); validate.set(null, null); apply.set(null, null); }
        catch (IllegalAccessException error) { throw new IllegalStateException(error); }
        if (!transformer.reset(agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) throw new IllegalStateException("Native poison cloud hook reset rejected");
    }
}
