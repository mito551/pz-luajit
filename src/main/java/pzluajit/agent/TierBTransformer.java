package pzluajit.agent;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.Label;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodTransform;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.BranchInstruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LoadInstruction;
import java.lang.classfile.instruction.StoreInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.List;

/**
 * Tier-B surgical bytecode optimizer using JDK 25 {@code java.lang.classfile}.
 * Instruments:
 * <ul>
 *   <li>{@code LuaJavaInvoker.call} / {@code MultiLuaJavaInvoker.call} (Priority 2)</li>
 *   <li>{@code zombie.Lua.Event.trigger} (Priority 4)</li>
 *   <li>{@code zombie.ui.UIElement.render}/{@code update} and {@code zombie.Lua.LuaBackendClass.callVoid} (Priority 6)</li>
 * </ul>
 * Any unexpected bytecode shape logs and skips cleanly (zero impact on Tier-A).
 */
final class TierBTransformer {
    static final String LUA_JAVA_INVOKER = "se/krka/kahlua/integration/expose/LuaJavaInvoker";
    static final String MULTI_LUA_JAVA_INVOKER = "se/krka/kahlua/integration/expose/MultiLuaJavaInvoker";
    static final String ZOMBIE_EVENT = "zombie/Lua/Event";
    static final String ZOMBIE_UI_ELEMENT = "zombie/ui/UIElement";
    static final String ZOMBIE_LUA_BACKEND_CLASS = "zombie/Lua/LuaBackendClass";

    private static final ClassDesc FAST_INVOKER = ClassDesc.of("pzluajit.vm.FastInvoker");
    private static final ClassDesc EVENT_FAST_PATH = ClassDesc.of("pzluajit.vm.EventFastPath");
    private static final ClassDesc UI_FAST_PATH = ClassDesc.of("pzluajit.vm.UiFastPath");
    private static final ClassDesc KAHLUA_TABLE = ClassDesc.of("se.krka.kahlua.vm.KahluaTable");
    private static final ClassDesc UI_ELEMENT_DESC = ClassDesc.of("zombie.ui.UIElement");
    private static final ClassDesc LUA_BACKEND_DESC = ClassDesc.of("zombie.Lua.LuaBackendClass");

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
            KAHLUA_TABLE,
            ClassDesc.of("se.krka.kahlua.integration.LuaCaller"),
            ClassDesc.of("java.lang.Object").arrayType());
    private static final MethodTypeDesc TRY_CALL_UI_DESC = MethodTypeDesc.of(
            ClassDesc.ofDescriptor("Z"),
            KAHLUA_TABLE,
            ClassDesc.of("java.lang.String"));
    private static final MethodTypeDesc TRY_CALL_BACKEND_DESC = MethodTypeDesc.of(
            ClassDesc.ofDescriptor("Z"),
            KAHLUA_TABLE,
            ClassDesc.of("java.lang.String"),
            KAHLUA_TABLE);

    private TierBTransformer() {
    }

    static byte[] transformIfTarget(String internalName, byte[] classBytes) {
        if (ZOMBIE_EVENT.equals(internalName)) {
            return transformEvent(internalName, classBytes);
        }
        if (ZOMBIE_UI_ELEMENT.equals(internalName)) {
            return transformUiElement(internalName, classBytes);
        }
        if (ZOMBIE_LUA_BACKEND_CLASS.equals(internalName)) {
            return transformLuaBackendClass(internalName, classBytes);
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

    private static byte[] transformLuaBackendClass(String internalName, byte[] classBytes) {
        try {
            ClassFile cf = ClassFile.of();
            ClassModel model = cf.parse(classBytes);
            boolean[] patched = {false};
            byte[] out = cf.transformClass(model, ClassTransform.transformingMethods(
                    (MethodModel m) -> m.methodName().equalsString("callVoid")
                            && m.methodType().equalsString("(Ljava/lang/String;)V"),
                    MethodTransform.transformingCode((CodeBuilder cb, CodeElement element) -> {
                        if (!patched[0]) {
                            patched[0] = true;
                            Label fallback = cb.newLabel();
                            cb.aload(0);
                            cb.getfield(LUA_BACKEND_DESC, "typeTable", KAHLUA_TABLE);
                            cb.aload(1);
                            cb.aload(0);
                            cb.getfield(LUA_BACKEND_DESC, "table", KAHLUA_TABLE);
                            cb.invokestatic(UI_FAST_PATH, "tryCallBackendVoid", TRY_CALL_BACKEND_DESC);
                            cb.ifeq(fallback);
                            cb.return_();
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

    private static byte[] transformUiElement(String internalName, byte[] classBytes) {
        try {
            ClassFile cf = ClassFile.of();
            ClassModel model = cf.parse(classBytes);
            int[] patchCount = {0};
            byte[] out = cf.transformClass(model, ClassTransform.transformingMethods(
                    (MethodModel m) -> m.methodType().equalsString("()V")
                            && (m.methodName().equalsString("render") || m.methodName().equalsString("update")),
                    (mb, me) -> {
                        if (me instanceof CodeModel code) {
                            mb.transformCode(code, new UiMethodTransform(code.elementList(), patchCount));
                        } else {
                            mb.with(me);
                        }
                    }));
            if (patchCount[0] == 0) {
                return null;
            }
            AgentLog.log("tier-b patched " + internalName + " (" + patchCount[0] + " sites)");
            return out;
        } catch (Throwable t) {
            AgentLog.log("tier-b skipped " + internalName + ": " + t);
            return null;
        }
    }

    /**
     * Rewrites matched {@code UIElement.render()} ({@code prerender}/{@code render}) and
     * {@code UIElement.update()} ({@code update}) tableget+pcallvoid blocks by prepending a
     * {@code UiFastPath.tryCallUiMethod(this.table, key)} guard that jumps directly to the
     * block's existing {@code afterLabel} on hit, falling through into the unmodified original
     * bytecode on miss.
     */
    private static final class UiMethodTransform implements java.lang.classfile.CodeTransform {
        private final List<CodeElement> elems;
        private final int[] patchCount;
        private int index;

        UiMethodTransform(List<CodeElement> elems, int[] patchCount) {
            this.elems = elems;
            this.patchCount = patchCount;
        }

        @Override
        public void accept(CodeBuilder cb, CodeElement element) {
            int i = index++;
            if (element instanceof Instruction) {
                Match m = matchRenderSite(elems, i);
                if (m == null) {
                    m = matchUpdateSite(elems, i);
                }
                if (m != null) {
                    patchCount[0]++;
                    cb.aload(0);
                    cb.getfield(UI_ELEMENT_DESC, "table", KAHLUA_TABLE);
                    cb.ldc(m.key);
                    cb.invokestatic(UI_FAST_PATH, "tryCallUiMethod", TRY_CALL_UI_DESC);
                    cb.ifne(m.afterLabel);
                }
            }
            cb.with(element);
        }

        private record Match(String key, Label afterLabel) {
        }

        private static Match matchRenderSite(List<CodeElement> elems, int start) {
            // 0: aload_0
            // 1: getfield UIElement.table
            // 2: ldc "prerender" | "render"
            // 3: invokestatic UIManager.tableget
            // 4: astore <slot>
            // 5: aload <slot>
            // 6: ifnull <afterLabel>
            // 7: getstatic LuaManager.caller
            // 8: invokestatic UIManager.getDefaultThread
            // 9: aload <slot>
            // 10: aload_0
            // 11: getfield UIElement.table
            // 12: invokevirtual LuaCaller.pcallvoid
            int[] p = {start};
            if (!isAload(nextInstr(elems, p), 0)) return null;
            if (!isGetTableField(nextInstr(elems, p))) return null;
            String key = ldcString(nextInstr(elems, p));
            if (!"prerender".equals(key) && !"render".equals(key)) return null;
            if (!isTablegetCall(nextInstr(elems, p))) return null;
            int slot = astoreSlot(nextInstr(elems, p));
            if (slot < 0) return null;
            if (!isAload(nextInstr(elems, p), slot)) return null;
            Label after = ifnullTarget(nextInstr(elems, p));
            if (after == null) return null;
            if (!isCallerGetstatic(nextInstr(elems, p))) return null;
            if (!isDefaultThreadCall(nextInstr(elems, p))) return null;
            if (!isAload(nextInstr(elems, p), slot)) return null;
            if (!isAload(nextInstr(elems, p), 0)) return null;
            if (!isGetTableField(nextInstr(elems, p))) return null;
            if (!isPcallvoid1Call(nextInstr(elems, p))) return null;
            return new Match(key, after);
        }

        private static Match matchUpdateSite(List<CodeElement> elems, int start) {
            // 0: aload_0
            // 1: getfield UIElement.table
            // 2: ldc "update"
            // 3: invokestatic UIManager.tableget
            // 4: ifnull <afterLabel>
            // 5: getstatic LuaManager.caller
            // 6: invokestatic UIManager.getDefaultThread
            // 7: aload_0
            // 8: getfield UIElement.table
            // 9: ldc "update"
            // 10: invokestatic UIManager.tableget
            // 11: aload_0
            // 12: getfield UIElement.table
            // 13: invokevirtual LuaCaller.pcallvoid
            int[] p = {start};
            if (!isAload(nextInstr(elems, p), 0)) return null;
            if (!isGetTableField(nextInstr(elems, p))) return null;
            if (!"update".equals(ldcString(nextInstr(elems, p)))) return null;
            if (!isTablegetCall(nextInstr(elems, p))) return null;
            Label after = ifnullTarget(nextInstr(elems, p));
            if (after == null) return null;
            if (!isCallerGetstatic(nextInstr(elems, p))) return null;
            if (!isDefaultThreadCall(nextInstr(elems, p))) return null;
            if (!isAload(nextInstr(elems, p), 0)) return null;
            if (!isGetTableField(nextInstr(elems, p))) return null;
            if (!"update".equals(ldcString(nextInstr(elems, p)))) return null;
            if (!isTablegetCall(nextInstr(elems, p))) return null;
            if (!isAload(nextInstr(elems, p), 0)) return null;
            if (!isGetTableField(nextInstr(elems, p))) return null;
            if (!isPcallvoid1Call(nextInstr(elems, p))) return null;
            return new Match("update", after);
        }

        /** Returns the next Instruction at or after cursor, skipping non-instruction metadata (LineNumber, LocalVariable, LabelTarget). */
        private static Instruction nextInstr(List<CodeElement> elems, int[] cursor) {
            int i = cursor[0];
            while (i < elems.size() && !(elems.get(i) instanceof Instruction)) {
                i++;
            }
            if (i < elems.size() && elems.get(i) instanceof Instruction ins) {
                cursor[0] = i + 1;
                return ins;
            }
            cursor[0] = elems.size();
            return null;
        }

        private static boolean isAload(Instruction ins, int slot) {
            return ins instanceof LoadInstruction li && li.slot() == slot
                    && li.typeKind() == java.lang.classfile.TypeKind.REFERENCE;
        }

        private static int astoreSlot(Instruction ins) {
            return ins instanceof StoreInstruction si && si.typeKind() == java.lang.classfile.TypeKind.REFERENCE
                    ? si.slot() : -1;
        }

        private static boolean isGetTableField(Instruction ins) {
            return ins instanceof FieldInstruction fi && fi.opcode() == Opcode.GETFIELD
                    && fi.owner().asInternalName().equals(ZOMBIE_UI_ELEMENT)
                    && fi.name().equalsString("table")
                    && fi.type().equalsString("Lse/krka/kahlua/vm/KahluaTable;");
        }

        private static String ldcString(Instruction ins) {
            return ins instanceof ConstantInstruction ci && ci.constantValue() instanceof String s ? s : null;
        }

        private static boolean isTablegetCall(Instruction ins) {
            return ins instanceof InvokeInstruction ii && ii.opcode() == Opcode.INVOKESTATIC
                    && ii.owner().asInternalName().equals("zombie/ui/UIManager")
                    && ii.name().equalsString("tableget")
                    && ii.type().equalsString("(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Ljava/lang/Object;");
        }

        private static Label ifnullTarget(Instruction ins) {
            return ins instanceof BranchInstruction bi && bi.opcode() == Opcode.IFNULL ? bi.target() : null;
        }

        private static boolean isCallerGetstatic(Instruction ins) {
            return ins instanceof FieldInstruction fi && fi.opcode() == Opcode.GETSTATIC
                    && fi.owner().asInternalName().equals("zombie/Lua/LuaManager")
                    && fi.name().equalsString("caller")
                    && fi.type().equalsString("Lse/krka/kahlua/integration/LuaCaller;");
        }

        private static boolean isDefaultThreadCall(Instruction ins) {
            return ins instanceof InvokeInstruction ii && ii.opcode() == Opcode.INVOKESTATIC
                    && ii.owner().asInternalName().equals("zombie/ui/UIManager")
                    && ii.name().equalsString("getDefaultThread")
                    && ii.type().equalsString("()Lse/krka/kahlua/vm/KahluaThread;");
        }

        private static boolean isPcallvoid1Call(Instruction ins) {
            return ins instanceof InvokeInstruction ii && ii.opcode() == Opcode.INVOKEVIRTUAL
                    && ii.owner().asInternalName().equals("se/krka/kahlua/integration/LuaCaller")
                    && ii.name().equalsString("pcallvoid")
                    && ii.type().equalsString("(Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;)V");
        }
    }
}
