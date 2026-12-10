package ict.minesunshineone.nether.compat;

import ict.minesunshineone.nether.NetherPlatform;
import net.kaleidoscope.lib.compat.NativeHookInstaller;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.momirealms.craftengine.core.util.VersionHelper;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.AgentBuilder;
import net.momirealms.craftengine.libraries.bytebuddy.agent.builder.ResettableClassFileTransformer;
import net.momirealms.craftengine.libraries.bytebuddy.asm.AsmVisitorWrapper;
import net.momirealms.craftengine.libraries.bytebuddy.description.method.MethodDescription;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.Implementation;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassWriter;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Label;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.MethodVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;
import net.momirealms.craftengine.libraries.bytebuddy.utility.JavaModule;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.hasDescriptor;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;

/** Multi-version (1.21.1 tick() / >=1.21.2 serverTick(ServerLevel); 1-arg / 2-arg forEachEffect) AreaEffectCloud weave. */
final class PoisonCloudHooks implements NetherPlatform.ActiveHook {
    static final String TARGET = "net.minecraft.world.entity.AreaEffectCloud";
    private static final String CLOUD = TARGET.replace('.', '/');
    private static final String BRIDGE = PoisonCloudBridge.class.getName().replace('.', '/');
    private static final String NATIVE_LIVING = "net/minecraft/world/entity/LivingEntity";
    private static final String CRAFT_LIVING = "org/bukkit/craftbukkit/entity/CraftLivingEntity";

    private final Instrumentation agent;
    private final ResettableClassFileTransformer transformer;
    private final Field activeField;
    private final Field marker;
    private final Field target;
    private final Field validate;
    private final Field apply;
    private final BooleanSupplier activeCheck;
    private final Object activeLock = new Object();
    private boolean activeState;
    private boolean closed;

    PoisonCloudHooks(ClassLoader loader, Predicate<Object> marked, BiPredicate<Object, Object> eligible,
                     Predicate<Object[]> guard, BiConsumer<Object, Object> effect, BooleanSupplier activeCheck) {
        boolean useServerTick = VersionHelper.isOrAbove1_21_2;
        String methodName = useServerTick ? "serverTick" : "tick";
        String methodDescriptor = useServerTick ? "(Lnet/minecraft/server/level/ServerLevel;)V" : "()V";
        this.activeCheck = activeCheck;
        try {
            if (useServerTick) {
                AreaEffectCloud.class.getDeclaredMethod("serverTick", ServerLevel.class);
            } else {
                AreaEffectCloud.class.getDeclaredMethod("tick");
            }
            Class<?> bridge = NativeHookInstaller.injectClass(AreaEffectCloud.class.getClassLoader(), PoisonCloudBridge.class);
            this.activeField = bridge.getField("active");
            this.marker = bridge.getField("marked");
            this.target = bridge.getField("target");
            this.validate = bridge.getField("validate");
            this.apply = bridge.getField("apply");
            if (this.marker.get(null) != null) {
                throw new IllegalStateException("Poison cloud route already bound");
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native poison cloud link changed", error);
        }
        this.agent = NativeHookInstaller.instrumentation();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean applied = new AtomicBoolean();
        this.transformer = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String name, ClassLoader l, JavaModule module, boolean loaded, Throwable error) {
                        failure.compareAndSet(null, error);
                    }

                    @Override
                    public void onTransformation(TypeDescription type, ClassLoader l, JavaModule module, boolean loaded, DynamicType dynamic) {
                        applied.set(true);
                    }
                })
                .type(named(TARGET))
                .transform((builder, type, actualLoader, module, domain) -> visitor(builder, methodName, methodDescriptor))
                .installOn(this.agent);
        if (failure.get() != null || !applied.get()) {
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException("Native poison cloud hook failed", failure.get());
        }
        try {
            this.activeField.setBoolean(null, false);
            this.target.set(null, eligible);
            this.validate.set(null, guard);
            this.apply.set(null, effect);
            this.marker.set(null, marked);
        } catch (IllegalAccessException error) {
            this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION);
            throw new IllegalStateException(error);
        }
        syncActive();
    }

    @Override
    public void syncActive() {
        synchronized (this.activeLock) {
            if (this.closed) {
                return;
            }
            boolean want = this.activeCheck.getAsBoolean();
            if (want == this.activeState) {
                return;
            }
            try {
                this.activeField.setBoolean(null, want);
                this.activeState = want;
            } catch (IllegalAccessException error) {
                throw new IllegalStateException(error);
            }
        }
    }

    static DynamicType.Builder<?> visitor(DynamicType.Builder<?> builder, String methodName, String descriptor) {
        return builder.visit(new AsmVisitorWrapper.ForDeclaredMethods()
                .method(named(methodName).and(hasDescriptor(descriptor)), new NativePass())
                .writerFlags(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES));
    }

    private static final class NativePass implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {
        @Override
        public MethodVisitor wrap(TypeDescription type, MethodDescription method, MethodVisitor delegate,
                                  Implementation.Context context, TypePool pool, int writerFlags, int readerFlags) {
            return new MethodVisitor(Opcodes.ASM9, delegate) {
                int effectList = -1;
                int lastRef = -1;
                int targetRef = -1;
                int accepted = -1;
                int effects;
                int candidates;
                int acceptances;
                int applies;
                int events;
                boolean instanceGuard;
                boolean storeVictim;
                Label nextVictim;

                @Override
                public void visitVarInsn(int opcode, int slot) {
                    super.visitVarInsn(opcode, slot);
                    if (opcode == Opcodes.ALOAD) {
                        this.lastRef = slot;
                    }
                    if (this.storeVictim && opcode == Opcodes.ASTORE) {
                        if (this.effectList < 0 || this.nextVictim == null) {
                            throw new IllegalStateException("Native cloud post-event branch changed");
                        }
                        this.accepted = slot;
                        this.storeVictim = false;
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitVarInsn(Opcodes.ALOAD, slot);
                        super.visitVarInsn(Opcodes.ALOAD, this.effectList);
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitFieldInsn(Opcodes.GETFIELD, CLOUD, "victims", "Ljava/util/Map;");
                        invoke("accept", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/List;Ljava/util/Map;)Z");
                        super.visitJumpInsn(Opcodes.IFEQ, this.nextVictim);
                        this.acceptances++;
                    }
                }

                @Override
                public void visitTypeInsn(int opcode, String typeName) {
                    super.visitTypeInsn(opcode, typeName);
                    if (this.events == 1 && opcode == Opcodes.INSTANCEOF && typeName.equals(CRAFT_LIVING)) {
                        this.instanceGuard = true;
                    }
                }

                @Override
                public void visitJumpInsn(int opcode, Label label) {
                    if (this.instanceGuard) {
                        if (opcode != Opcodes.IFEQ || this.nextVictim != null) {
                            throw new IllegalStateException("Native cloud recipient branch changed");
                        }
                        this.nextVictim = label;
                        this.instanceGuard = false;
                    }
                    super.visitJumpInsn(opcode, label);
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean itf) {
                    super.visitMethodInsn(opcode, owner, name, descriptor, itf);
                    if (owner.equals("net/minecraft/world/item/alchemy/PotionContents")
                            && name.equals("hasEffects") && descriptor.equals("()Z")) {
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        invoke("hasEffects", "(ZLjava/lang/Object;)Z");
                        this.effects++;
                    }
                    // 1.21.1-1.21.4 uses 1-arg forEachEffect(Consumer); 1.21.5+ uses 2-arg forEachEffect(Consumer, float).
                    if (owner.equals("net/minecraft/world/item/alchemy/PotionContents")
                            && name.equals("forEachEffect")
                            && (descriptor.equals("(Ljava/util/function/Consumer;F)V") || descriptor.equals("(Ljava/util/function/Consumer;)V"))) {
                        if (this.effects != 1) {
                            throw new IllegalStateException("Native cloud effect list moved");
                        }
                    }
                    if (owner.equals(NATIVE_LIVING) && name.equals("isAffectedByPotions") && descriptor.equals("()Z")) {
                        this.targetRef = this.lastRef;
                    }
                    if (this.targetRef >= 0 && owner.equals("java/util/List") && name.equals("stream")) {
                        this.effectList = this.lastRef;
                    }
                    if (owner.equals("java/util/stream/Stream") && name.equals("noneMatch")
                            && descriptor.equals("(Ljava/util/function/Predicate;)Z")) {
                        if (this.targetRef < 0 || this.effectList < 0) {
                            throw new IllegalStateException("Native cloud candidate layout changed");
                        }
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitVarInsn(Opcodes.ALOAD, this.targetRef);
                        invoke("noEligibleEffect", "(ZLjava/lang/Object;Ljava/lang/Object;)Z");
                        this.candidates++;
                    }
                    if (owner.equals("org/bukkit/craftbukkit/event/CraftEventFactory") && name.equals("callAreaEffectCloudApplyEvent")) {
                        this.events++;
                    }
                    if (this.events == 1 && owner.equals(CRAFT_LIVING) && name.equals("getHandle")
                            && descriptor.equals("()L" + NATIVE_LIVING + ";")) {
                        this.storeVictim = true;
                    }
                    if (this.accepted >= 0 && owner.equals("java/util/Map") && name.equals("put")
                            && descriptor.equals("(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")) {
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitVarInsn(Opcodes.ALOAD, this.accepted);
                        invoke("apply", "(Ljava/lang/Object;Ljava/lang/Object;)V");
                        this.applies++;
                    }
                }

                private void invoke(String name, String descriptor) {
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, BRIDGE, name, descriptor, false);
                }

                @Override
                public void visitEnd() {
                    if (this.effects != 1 || this.candidates != 1 || this.events != 1 || this.acceptances != 1 || this.applies != 1) {
                        throw new IllegalStateException("Unexpected native cloud layout: "
                                + this.effects + "/" + this.candidates + "/" + this.events + "/" + this.acceptances + "/" + this.applies);
                    }
                    super.visitEnd();
                }
            };
        }
    }

    @Override
    public void close() {
        synchronized (this.activeLock) {
            this.closed = true;
            this.activeState = false;
            try {
                this.activeField.setBoolean(null, false);
                this.marker.set(null, null);
                this.target.set(null, null);
                this.validate.set(null, null);
                this.apply.set(null, null);
            } catch (IllegalAccessException error) {
                throw new IllegalStateException(error);
            }
        }
        if (!this.transformer.reset(this.agent, AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)) {
            throw new IllegalStateException("Native poison cloud hook reset rejected");
        }
    }
}
