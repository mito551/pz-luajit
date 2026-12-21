package pzluajit.agent;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Label;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodTransform;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;

/**
 * Tier-B surgical bytecode optimizer using JDK 25 {@code java.lang.classfile}.
 * Instruments {@code LuaJavaInvoker.call(LuaCallFrame, int)} to probe
 * {@code pzluajit.vm.FastInvoker.tryCall} before falling back to stock reflection.
 * Any unexpected bytecode shape logs and skips cleanly (zero impact on Tier-A).
 */
final class TierBTransformer {
    static final String LUA_JAVA_INVOKER = "se/krka/kahlua/integration/expose/LuaJavaInvoker";
    static final String MULTI_LUA_JAVA_INVOKER = "se/krka/kahlua/integration/expose/MultiLuaJavaInvoker";
    static final String ZOMBIE_EVENT = "zombie/Lua/Event";

    private static final ClassDesc FAST_INVOKER = ClassDesc.of("pzluajit.vm.FastInvoker");
    private static final ClassDesc EVENT_FAST_PATH = ClassDesc.of("pzluajit.vm.EventFastPath");
    private static final MethodTypeDesc TRY_CALL_DESC = MethodTypeDesc.of(
            ClassDesc.ofDescriptor("I"),
            ClassDesc.of("se.krka.kahlua.integration.expose.LuaJavaInvoker"),
            ClassDesc.of("se.krka.kahlua.vm.LuaCallFrame"),
            ClassDesc.ofDescriptor("I"));
    private static final MethodTypeDesc TRY_CALL_MULTI_DESC = MethodTypeDesc.of(
            ClassDesc.ofDescriptor("I"),
            ClassDesc.of("se.krka.kahlua.integration.expose.MultiLuaJavaInvoker"),
            ClassDesc.of("se.krka.kahlua.vm.LuaCallFrame"),
            ClassDesc.ofDescriptor("I"));
    private static final MethodTypeDesc TRY_TRIGGER_DESC = MethodTypeDesc.of(
            ClassDesc.ofDescriptor("Z"),
            ClassDesc.of("zombie.Lua.Event"),
            ClassDesc.of("se.krka.kahlua.vm.KahluaTable"),
            ClassDesc.of("se.krka.kahlua.integration.LuaCaller"),
            ClassDesc.of("java.lang.Object").arrayType());

    private TierBTransformer() {
    }

    static byte[] transformIfTarget(String internalName, byte[] classBytes) {
        if (ZOMBIE_EVENT.equals(internalName)) {
            return transformEvent(internalName, classBytes);
        }
        String targetMethod;
        MethodTypeDesc hookDesc;
        if (LUA_JAVA_INVOKER.equals(internalName)) {
            targetMethod = "tryCall";
            hookDesc = TRY_CALL_DESC;
        } else if (MULTI_LUA_JAVA_INVOKER.equals(internalName)) {
            targetMethod = "tryCallMulti";
            hookDesc = TRY_CALL_MULTI_DESC;
        } else {
            return null;
        }
        try {
            ClassFile cf = ClassFile.of();
            ClassModel model = cf.parse(classBytes);
            boolean[] patched = {false};
            byte[] out = cf.transformClass(model, ClassTransform.transformingMethods(
                    (MethodModel m) -> m.methodName().equalsString("call")
                            && m.methodType().equalsString("(Lse/krka/kahlua/vm/LuaCallFrame;I)I"),
                    MethodTransform.transformingCode((CodeBuilder cb, CodeElement element) -> {
                        if (!patched[0]) {
                            patched[0] = true;
                            Label fallback = cb.newLabel();
                            cb.aload(0);
                            cb.aload(1);
                            cb.iload(2);
                            cb.invokestatic(FAST_INVOKER, targetMethod, hookDesc);
                            cb.dup();
                            cb.iflt(fallback);
                            cb.ireturn();
                            cb.labelBinding(fallback);
                            cb.pop();
                        }
                        cb.with(element);
                    })));
            if (!patched[0]) {
                return null;
            }
            AgentLog.log("tier-b patched " + internalName);
            return out;
        } catch (Throwable t) {
            AgentLog.log("tier-b skipped " + internalName + ": " + t);
            return null;
        }
    }

    private static byte[] transformEvent(String internalName, byte[] classBytes) {
        try {
            ClassFile cf = ClassFile.of();
            ClassModel model = cf.parse(classBytes);
            boolean[] patched = {false};
            byte[] out = cf.transformClass(model, ClassTransform.transformingMethods(
                    (MethodModel m) -> m.methodName().equalsString("trigger")
                            && m.methodType().equalsString("(Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/integration/LuaCaller;[Ljava/lang/Object;)Z"),
                    MethodTransform.transformingCode((CodeBuilder cb, CodeElement element) -> {
                        if (!patched[0]) {
                            patched[0] = true;
                            Label fallback = cb.newLabel();
                            cb.aload(0);
                            cb.aload(1);
                            cb.aload(2);
                            cb.aload(3);
                            cb.invokestatic(EVENT_FAST_PATH, "tryTrigger", TRY_TRIGGER_DESC);
                            cb.ifeq(fallback);
                            cb.iconst_1();
                            cb.ireturn();
                            cb.labelBinding(fallback);
                        }
                        cb.with(element);
                    })));
            if (!patched[0]) {
                return null;
            }
            AgentLog.log("tier-b patched " + internalName);
            return out;
        } catch (Throwable t) {
            AgentLog.log("tier-b skipped " + internalName + ": " + t);
            return null;
        }
    }
}
