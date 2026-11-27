package xyz.wagyourtail.jvmdg.version;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import xyz.wagyourtail.jvmdg.ClassDowngrader;
import xyz.wagyourtail.jvmdg.asm.ASMUtils;
import xyz.wagyourtail.jvmdg.cli.Flags;
import xyz.wagyourtail.jvmdg.config.NoIndyMode;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Crafted-bytecode unit tests for the {@code --noIndy} post-chain sweep
 * ({@code java-api}'s {@code NoIndyContributor}/{@code NoIndyTransform},
 * appended at {@code AFTER_VERSION_CHAIN}).
 *
 * <p>Inputs are authored at V12 targeting V11: the j8 (lambda), j9 (concat)
 * and j11 (ldcCondyToIndy) provider boundaries are all below the chain, so
 * indy/condy sites survive the version chain untouched and only the sweep
 * removes them — this exercises the union of <em>all</em> providers'
 * {@code @IndyDesugar} registries, the generic {@code jvmdg$indy$}
 * fallback for unregistered bootstrap methods, and {@code jvmdg$condy$}
 * field lowering for {@code ldc <ConstantDynamic>}.</p>
 */
public class TestNoIndy {

    private static final Handle METAFACTORY = new Handle(Opcodes.H_INVOKESTATIC,
        "java/lang/invoke/LambdaMetafactory", "metafactory",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
            "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;" +
            "Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)" +
            "Ljava/lang/invoke/CallSite;", false);
    private static final Handle ALT_METAFACTORY = new Handle(Opcodes.H_INVOKESTATIC,
        "java/lang/invoke/LambdaMetafactory", "altMetafactory",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
            "Ljava/lang/invoke/MethodType;[Ljava/lang/Object;)" +
            "Ljava/lang/invoke/CallSite;", false);
    private static final Handle MAKE_CONCAT = new Handle(Opcodes.H_INVOKESTATIC,
        "java/lang/invoke/StringConcatFactory", "makeConcat",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
            "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
    private static final Handle USER_BSM = new Handle(Opcodes.H_INVOKESTATIC,
        "t/Boot", "bootstrap",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
            "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
    private static final Handle CONDY_BSM = new Handle(Opcodes.H_INVOKESTATIC,
        "t/Boot", "condy",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;)" +
            "Ljava/lang/Object;", false);
    private static final Handle GAINED_BSM = new Handle(Opcodes.H_INVOKESTATIC,
        "xyz/wagyourtail/jvmdg/stub/runtime/GainedRuntime", "bootstrap",
        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
            "Ljava/lang/invoke/MethodType;Ljava/lang/String;Ljava/lang/String;I)" +
            "Ljava/lang/invoke/CallSite;", false);

    private static Flags flags(int version) {
        return flags(version, NoIndyMode.ALL);
    }

    private static Flags flags(int version, NoIndyMode mode) {
        Flags f = new Flags();
        f.classVersion = version;
        f.noIndy = mode;
        f.quiet = true;
        return f;
    }

    private static ClassNode node(int version, int access, String name) {
        ClassNode n = new ClassNode();
        n.version = version;
        n.access = access;
        n.name = name;
        n.superName = "java/lang/Object";
        return n;
    }

    private static MethodNode method(int access, String name, String desc) {
        MethodNode m = new MethodNode(access, name, desc, null, null);
        m.instructions = new InsnList();
        return m;
    }

    private static Map<String, ClassNode> downgrade(int target, ClassNode input) throws Exception {
        return downgrade(target, input, NoIndyMode.ALL);
    }

    private static Map<String, ClassNode> downgrade(int target, ClassNode input,
                                                    NoIndyMode mode) throws Exception {
        Map<String, byte[]> raw = new HashMap<>();
        raw.put(input.name, ASMUtils.classNodeToBytes(input, 0));
        Flags f = flags(target, mode);
        try (ClassDowngrader d = ClassDowngrader.downgradeTo(f)) {
            Map<String, byte[]> out = d.downgrade(new AtomicReference<>(), raw.get(input.name), false,
                name -> raw.get(name.replace(".", "/")));
            Map<String, ClassNode> nodes = new HashMap<>();
            for (Map.Entry<String, byte[]> e : (out == null ? raw : out).entrySet()) {
                ClassNode n = new ClassNode();
                new org.objectweb.asm.ClassReader(e.getValue()).accept(n, 0);
                nodes.put(n.name, n);
            }
            return nodes;
        }
    }

    private static void assertNoIndyOrCondy(Map<String, ClassNode> out) {
        for (ClassNode n : out.values()) {
            for (MethodNode m : n.methods) {
                for (AbstractInsnNode i : m.instructions) {
                    assertFalse(i instanceof InvokeDynamicInsnNode,
                        n.name + "." + m.name + " retains invokedynamic");
                    if (i instanceof LdcInsnNode) {
                        assertFalse(((LdcInsnNode) i).cst instanceof ConstantDynamic,
                            n.name + "." + m.name + " retains a ConstantDynamic ldc");
                    }
                }
            }
        }
    }

    private static FieldNode field(ClassNode n, String prefix) {
        for (FieldNode f : n.fields) {
            if (f.name.startsWith(prefix)) return f;
        }
        return null;
    }

    private static MethodNode find(ClassNode n, String prefix) {
        for (MethodNode m : n.methods) {
            if (m.name.startsWith(prefix)) return m;
        }
        return null;
    }

    private static MethodNode sam(ClassNode n, String name, String desc) {
        for (MethodNode m : n.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) return m;
        }
        return null;
    }

    @Test
    public void indyInClassAtOrBelowTargetStillRunsNoIndySweep() throws Exception {
        for (int inputVersion : new int[]{Opcodes.V11, Opcodes.V1_7}) {
            ClassNode caller = node(inputVersion, Opcodes.ACC_PUBLIC,
                "t/SameVersionCaller" + inputVersion);
            MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V");
            m.instructions.add(new InvokeDynamicInsnNode("run", "()V", USER_BSM));
            m.instructions.add(new InsnNode(Opcodes.RETURN));
            caller.methods.add(m);

            Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
            assertNoIndyOrCondy(out);
        }
    }

    @Test
    public void lambdaIndyDesugarsViaUnionRegistry() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/Caller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Getter;");
        m.instructions.add(new InvokeDynamicInsnNode("get", "()Lt/Getter;", METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "impl", "()Ljava/lang/Object;", false),
            Type.getType("()Ljava/lang/Object;")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode n = out.get("t/Caller");
        assertNotNull(find(n, "jvmdowngrader$lambda$"),
            "caller-side lambda factory method must be emitted");
        assertTrue(out.keySet().stream().anyMatch(k -> k.startsWith("t/Caller$")),
            "lambda impl class must be emitted via ctx.extras: " + out.keySet());
    }

    @Test
    public void lambdaPrimitiveReturnWideningIsEmitted() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/PrimitiveCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/DoubleSupplier;");
        m.instructions.add(new InvokeDynamicInsnNode("getAsDouble", "()Lt/DoubleSupplier;", METAFACTORY,
            Type.getType("()D"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "pendingCount", "()I", false),
            Type.getType("()D")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/PrimitiveCaller$1");
        assertNotNull(impl, "lambda impl class must be emitted: " + out.keySet());
        MethodNode sam = null;
        for (MethodNode mn : impl.methods) {
            if (mn.name.equals("getAsDouble") && mn.desc.equals("()D")) {
                sam = mn;
            }
        }
        assertNotNull(sam, "DoubleSupplier SAM implementation missing");
        boolean sawI2d = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn.getOpcode() == Opcodes.I2D) {
                sawI2d = true;
            }
        }
        assertTrue(sawI2d, "int implementation result must be widened before dreturn");
    }

    @Test
    public void privateInterfaceLambdaHandleUsesInterfaceInvoke() throws Exception {
        ClassNode itf = node(Opcodes.V12, Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT,
            "t/PrivateItf");
        MethodNode priv = method(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, "priv", "()Ljava/lang/String;");
        priv.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
        priv.instructions.add(new InsnNode(Opcodes.ARETURN));
        itf.methods.add(priv);
        MethodNode factorySite = method(Opcodes.ACC_PUBLIC, "supplier", "()Ljava/util/function/Supplier;");
        factorySite.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        factorySite.instructions.add(new InvokeDynamicInsnNode("get",
            "(Lt/PrivateItf;)Ljava/util/function/Supplier;", METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKEINTERFACE, "t/PrivateItf", "priv", "()Ljava/lang/String;", true),
            Type.getType("()Ljava/lang/String;")));
        factorySite.instructions.add(new InsnNode(Opcodes.ARETURN));
        itf.methods.add(factorySite);

        Map<String, ClassNode> out = downgrade(Opcodes.V1_8, itf);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/PrivateItf$1");
        assertNotNull(impl, "lambda impl class must be emitted: " + out.keySet());
        MethodNode sam = null;
        for (MethodNode mn : impl.methods) {
            if (mn.name.equals("get") && mn.desc.equals("()Ljava/lang/String;")) {
                sam = mn;
            }
        }
        assertNotNull(sam, "supplier SAM implementation missing");
        boolean sawInterfaceCall = false;
        boolean sawSpecialCall = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).name.equals("priv")) {
                sawInterfaceCall |= insn.getOpcode() == Opcodes.INVOKEINTERFACE;
                sawSpecialCall |= insn.getOpcode() == Opcodes.INVOKESPECIAL;
            }
        }
        assertTrue(sawInterfaceCall, "same-owner private interface implementation must use invokeinterface");
        assertFalse(sawSpecialCall, "generated sibling cannot invokespecial an indirect/non-implemented interface");
    }

    @Test
    public void lambdaValueResultCanBeDiscardedForVoidSam() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/VoidCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Runnable;");
        m.instructions.add(new InvokeDynamicInsnNode("run", "()Lt/Runnable;", METAFACTORY,
            Type.getType("()V"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "add", "()Z", false),
            Type.getType("()V")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/VoidCaller$1");
        assertNotNull(impl, "lambda impl class must be emitted: " + out.keySet());
        MethodNode sam = null;
        for (MethodNode mn : impl.methods) {
            if (mn.name.equals("run") && mn.desc.equals("()V")) {
                sam = mn;
            }
        }
        assertNotNull(sam, "void SAM implementation missing");
        boolean sawPop = false;
        boolean sawReturn = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn.getOpcode() == Opcodes.POP) {
                sawPop = true;
            }
            if (insn.getOpcode() == Opcodes.RETURN) {
                sawReturn = true;
            }
        }
        assertTrue(sawPop && sawReturn, "value-returning implementation must pop its result before returning void");
    }

    @Test
    public void lambdaConstructorResultUsesConstructedType() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/CtorCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Supplier;");
        m.instructions.add(new InvokeDynamicInsnNode("get", "()Lt/Supplier;", METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_NEWINVOKESPECIAL, "java/util/ArrayList", "<init>", "()V", false),
            Type.getType("()Ljava/lang/Object;")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/CtorCaller$1");
        assertNotNull(impl, "lambda impl class must be emitted: " + out.keySet());
        MethodNode sam = null;
        for (MethodNode mn : impl.methods) {
            if (mn.name.equals("get") && mn.desc.equals("()Ljava/lang/Object;")) {
                sam = mn;
            }
        }
        assertNotNull(sam, "supplier SAM implementation missing");
        boolean sawAreturn = false;
        boolean sawObjectResult = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn.getOpcode() == Opcodes.ARETURN) {
                sawAreturn = true;
            }
            if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.equals("java/util/ArrayList")) {
                sawObjectResult = true;
            }
        }
        assertTrue(sawObjectResult && sawAreturn, "constructor method reference must return the constructed object");
    }

    @Test
    public void lambdaPrimitiveReturnBoxesBeforeReferenceReturn() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/BoxingCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Supplier;");
        m.instructions.add(new InvokeDynamicInsnNode("get", "()Lt/Supplier;", METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "pendingCount", "()I", false),
            Type.getType("()Ljava/lang/Object;")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        MethodNode sam = sam(out.get("t/BoxingCaller$1"), "get", "()Ljava/lang/Object;");
        assertNotNull(sam, "supplier SAM implementation missing");
        boolean sawBox = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                sawBox |= call.owner.equals("java/lang/Integer") && call.name.equals("valueOf");
            }
        }
        assertTrue(sawBox, "int implementation result must be boxed before areturn as Object");
    }

    @Test
    public void lambdaExactPrimitiveWrapperBoxesWithoutWideningOpcode() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/ExactBoxCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Supplier;");
        m.instructions.add(new InvokeDynamicInsnNode("get", "()Lt/Supplier;", METAFACTORY,
            Type.getType("()Ljava/lang/Float;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "degrees", "()F", false),
            Type.getType("()Ljava/lang/Float;")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        MethodNode sam = sam(out.get("t/ExactBoxCaller$1"), "get", "()Ljava/lang/Float;");
        assertNotNull(sam, "supplier SAM implementation missing");
        boolean sawBox = false;
        boolean sawWidening = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn.getOpcode() == Opcodes.F2D || insn.getOpcode() == Opcodes.F2L ||
                insn.getOpcode() == Opcodes.L2D || insn.getOpcode() == Opcodes.L2F) {
                sawWidening = true;
            }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                sawBox |= call.owner.equals("java/lang/Float") && call.name.equals("valueOf") &&
                    call.desc.equals("(F)Ljava/lang/Float;");
            }
        }
        assertTrue(sawBox, "float result must be boxed with Float.valueOf(float)");
        assertFalse(sawWidening, "identity primitive conversion must not emit a widening opcode");
    }

    @Test
    public void lambdaCharacterReturnUnboxesBeforeWidening() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/CharacterCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/IntSupplier;");
        m.instructions.add(new InvokeDynamicInsnNode("getAsInt", "()Lt/IntSupplier;", METAFACTORY,
            Type.getType("()I"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "letter", "()Ljava/lang/Character;", false),
            Type.getType("()I")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        MethodNode sam = sam(out.get("t/CharacterCaller$1"), "getAsInt", "()I");
        assertNotNull(sam, "int supplier SAM implementation missing");
        boolean sawCharUnbox = false;
        boolean sawNumberInt = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                sawCharUnbox |= call.owner.equals("java/lang/Character") && call.name.equals("charValue");
                sawNumberInt |= call.owner.equals("java/lang/Number") && call.name.equals("intValue");
            }
        }
        assertTrue(sawCharUnbox, "Character result must unbox through charValue");
        assertFalse(sawNumberInt, "Character is not a Number and cannot use Number.intValue");
    }

    @Test
    public void lambdaObjectReturnCastsToBaseWrapperBeforeUnboxing() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/ObjectNumericCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/IntSupplier;");
        m.instructions.add(new InvokeDynamicInsnNode("getAsInt", "()Lt/IntSupplier;", METAFACTORY,
            Type.getType("()I"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "boxed", "()Ljava/lang/Object;", false),
            Type.getType("()I")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        MethodNode sam = sam(out.get("t/ObjectNumericCaller$1"), "getAsInt", "()I");
        assertNotNull(sam, "int supplier SAM implementation missing");
        boolean sawNumberCast = false;
        boolean sawIntUnbox = false;
        for (AbstractInsnNode insn : sam.instructions) {
            if (insn instanceof TypeInsnNode && insn.getOpcode() == Opcodes.CHECKCAST) {
                sawNumberCast |= ((TypeInsnNode) insn).desc.equals("java/lang/Number");
            }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                sawIntUnbox |= call.owner.equals("java/lang/Number") && call.name.equals("intValue");
            }
        }
        assertTrue(sawNumberCast && sawIntUnbox,
            "Object result must be cast to Number before numeric unboxing");
    }

    @Test
    public void altLambdaIndyDesugarsWithMarkersAndBridges() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/AltCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Func;");
        // samMethodType (erased) differs from instantiatedMethodType → implicit bridge
        m.instructions.add(new InvokeDynamicInsnNode("f", "()Lt/Func;", ALT_METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "impl", "()Ljava/lang/String;", false),
            Type.getType("()Ljava/lang/String;"),
            2 | 4, // FLAG_MARKERS | FLAG_BRIDGES
            1, Type.getType("Lt/Marker;"),
            1, Type.getType("()I")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/AltCaller$1");
        assertNotNull(impl, "alt lambda impl class must be emitted via ctx.extras: " + out.keySet());
        assertTrue((impl.access & Opcodes.ACC_FINAL) != 0, "impl class must be final like JDK lambda impls");
        assertTrue(impl.interfaces.contains("t/Func"), "impl must implement the SAM: " + impl.interfaces);
        assertTrue(impl.interfaces.contains("t/Marker"), "impl must implement marker interfaces: " + impl.interfaces);
        assertTrue(hasMethod(impl, "f", "()Ljava/lang/String;"), "instantiated SAM method missing");
        assertTrue(hasMethod(impl, "f", "()Ljava/lang/Object;"), "implicit erased-sam bridge missing");
        assertTrue(hasMethod(impl, "f", "()I"), "explicit FLAG_BRIDGES method missing");
        // no FLAG_SERIALIZABLE → hostile methods instead of writeReplace
        assertTrue(hasMethod(impl, "readObject", "(Ljava/io/ObjectInputStream;)V"), "hostile readObject missing");
        assertTrue(hasMethod(impl, "writeObject", "(Ljava/io/ObjectOutputStream;)V"), "hostile writeObject missing");
        assertTrue(hasMethod(impl, "readObjectNoData", "()V"), "hostile readObjectNoData missing");
        assertNull(find(impl, "writeReplace"), "non-serializable impl must not get writeReplace");
        assertNull(find(out.get("t/AltCaller"), "$deserializeLambda$"), "non-serializable caller must not get $deserializeLambda$");
    }

    @Test
    public void altLambdaIndyDesugarsSerializable() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/SerCaller");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Func;");
        m.instructions.add(new InvokeDynamicInsnNode("f", "()Lt/Func;", ALT_METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/SerCaller", "impl", "()Ljava/lang/String;", false),
            Type.getType("()Ljava/lang/Object;"),
            1 | 4, // FLAG_SERIALIZABLE | FLAG_BRIDGES
            0));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode impl = out.get("t/SerCaller$1");
        assertNotNull(impl, "serializable impl class must be emitted: " + out.keySet());
        assertTrue(impl.interfaces.contains("java/io/Serializable"), "impl must implement Serializable: " + impl.interfaces);
        assertTrue(impl.fields.stream().anyMatch(f -> f.name.equals("instantiatedMethodType")),
            "instantiatedMethodType field missing");
        assertFalse(hasMethodTypeLdc(impl), "instantiatedMethodType must not need a CONSTANT_MethodType ldc");
        assertTrue(hasMethod(impl, "writeReplace", "()Ljava/lang/Object;"), "writeReplace missing");
        assertNull(find(impl, "readObject"), "serializable impl must not get hostile readObject");
        ClassNode callerOut = out.get("t/SerCaller");
        MethodNode dser = null;
        for (MethodNode mn : callerOut.methods) {
            if (mn.name.equals("$deserializeLambda$")
                && mn.desc.equals("(Ljava/lang/invoke/SerializedLambda;)Ljava/lang/Object;")) {
                dser = mn;
                break;
            }
        }
        assertNotNull(dser, "caller must get $deserializeLambda$");
        boolean callsFactory = false;
        for (AbstractInsnNode i : dser.instructions) {
            if (i instanceof MethodInsnNode && ((MethodInsnNode) i).name.startsWith("jvmdowngrader$lambda$")) {
                callsFactory = true;
            }
        }
        assertTrue(callsFactory, "$deserializeLambda$ must dispatch to the lambda factory");
    }

    private static boolean hasMethodTypeLdc(ClassNode n) {
        for (MethodNode mn : n.methods) {
            for (AbstractInsnNode insn : mn.instructions) {
                if (insn instanceof LdcInsnNode) {
                    Object cst = ((LdcInsnNode) insn).cst;
                    if (cst instanceof Type && ((Type) cst).getSort() == Type.METHOD) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasMethod(ClassNode n, String name, String desc) {
        for (MethodNode mn : n.methods) {
            if (mn.name.equals(name) && mn.desc.equals(desc)) return true;
        }
        return false;
    }

    @Test
    public void concatIndyDesugars() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/Concat");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cat",
            "(Ljava/lang/String;)Ljava/lang/String;");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new InvokeDynamicInsnNode("makeConcat",
            "(Ljava/lang/String;)Ljava/lang/String;", MAKE_CONCAT));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
    }

    @Test
    public void unknownBsmFallsBackToGenericLowering() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/User");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "site", "()Ljava/lang/String;");
        m.instructions.add(new InvokeDynamicInsnNode("site", "()Ljava/lang/String;", USER_BSM));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode n = out.get("t/User");
        assertNotNull(field(n, "jvmdg$indy$"), "generic CallSite field must be emitted");
        assertNotNull(find(n, "jvmdg$indy$"), "generic dispatch method must be emitted");
        assertNotNull(find(n, "<clinit>"), "clinit must resolve the callsite once");
    }

    @Test
    public void ldcCondyLowersToSyntheticField() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/Condy");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cst", "()Ljava/lang/Object;");
        m.instructions.add(new LdcInsnNode(new ConstantDynamic("c", "Ljava/lang/Object;",
            CONDY_BSM)));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        ClassNode n = out.get("t/Condy");
        FieldNode f = field(n, "jvmdg$condy$");
        assertNotNull(f, "condy must resolve to a synthetic field");
        assertEquals("Ljava/lang/Object;", f.desc);
    }

    @Test
    public void combinedSweepLeavesNoDynamicSites() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/All");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "all", "()Ljava/lang/Object;");
        m.instructions.add(new LdcInsnNode(new ConstantDynamic("c", "Ljava/lang/Object;",
            CONDY_BSM)));
        m.instructions.add(new InsnNode(Opcodes.POP));
        m.instructions.add(new InvokeDynamicInsnNode("site", "()Ljava/lang/String;", USER_BSM));
        m.instructions.add(new InvokeDynamicInsnNode("makeConcat",
            "(Ljava/lang/String;)Ljava/lang/String;", MAKE_CONCAT));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
    }

    @Test
    public void gainedIndyDesugarsToGainedCall() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/Gained");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "idx",
            "(Ljava/lang/Object;Ljava/lang/Object;)I");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        // gained-site shape: receiver + ref args erased to Object,
        // primitive return kept; iName/member/ceiling ride bsmArgs
        m.instructions.add(new InvokeDynamicInsnNode("indexOf",
            "(Ljava/lang/Object;Ljava/lang/Object;)I", GAINED_BSM,
            "java/util/List", "indexOf (Ljava/lang/Object;)I", 52));
        m.instructions.add(new InsnNode(Opcodes.IRETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, caller);
        assertNoIndyOrCondy(out);
        MethodNode idx = null;
        for (MethodNode mn : out.get("t/Gained").methods) {
            if (mn.name.equals("idx")) idx = mn;
        }
        assertNotNull(idx);
        boolean callsGained = false;
        boolean sawIName = false;
        boolean sawMember = false;
        boolean sawUnbox = false;
        for (AbstractInsnNode i : idx.instructions) {
            if (i instanceof LdcInsnNode) {
                if ("java/util/List".equals(((LdcInsnNode) i).cst)) sawIName = true;
                if ("indexOf (Ljava/lang/Object;)I".equals(((LdcInsnNode) i).cst)) sawMember = true;
            }
            if (i instanceof MethodInsnNode) {
                MethodInsnNode mi = (MethodInsnNode) i;
                if (mi.owner.equals("xyz/wagyourtail/jvmdg/stub/runtime/RetroTypes")
                    && mi.name.equals("gainedCall")) callsGained = true;
                if (mi.name.equals("intValue")) sawUnbox = true;
            }
        }
        assertTrue(callsGained, "gained indy must lower to RetroTypes.gainedCall");
        assertTrue(sawIName && sawMember, "bsmArg constants must ride the emitted sequence");
        assertTrue(sawUnbox, "primitive return must unbox the Object result");
    }

    private static boolean retainsIndyOrCondy(ClassNode n) {
        for (MethodNode m : n.methods) {
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof InvokeDynamicInsnNode ||
                    (i instanceof LdcInsnNode && ((LdcInsnNode) i).cst instanceof ConstantDynamic)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    public void newerKeepsLambdaIndyAtItsNativeTarget() throws Exception {
        ClassNode caller = node(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "t/NewerLambda");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "get", "()Lt/Getter;");
        m.instructions.add(new InvokeDynamicInsnNode("get", "()Lt/Getter;", METAFACTORY,
            Type.getType("()Ljava/lang/Object;"),
            new Handle(Opcodes.H_INVOKESTATIC, "t/Impl", "impl", "()Ljava/lang/Object;", false),
            Type.getType("()Ljava/lang/Object;")));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V1_8, caller, NoIndyMode.NEWER);
        ClassNode n = out.get("t/NewerLambda");
        assertTrue(retainsIndyOrCondy(n), "lambda metafactory is native at 8 — NEWER must keep it");
        assertNull(find(n, "jvmdowngrader$lambda$"), "a kept lambda must not spin an impl method");
    }

    @Test
    public void newerKeepsConcatIndyAtItsNativeTarget() throws Exception {
        ClassNode caller = node(Opcodes.V9, Opcodes.ACC_PUBLIC, "t/NewerConcat");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cat",
            "(Ljava/lang/String;)Ljava/lang/String;");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new InvokeDynamicInsnNode("makeConcat",
            "(Ljava/lang/String;)Ljava/lang/String;", MAKE_CONCAT));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V9, caller, NoIndyMode.NEWER);
        assertTrue(retainsIndyOrCondy(out.get("t/NewerConcat")),
            "string concat is native at 9 — NEWER must keep it");
    }

    @Test
    public void newerDesugarsConcatBelowItsBoundary() throws Exception {
        // an SCF site in an at-target-v52 class is malformed input, but it is
        // the only shape that reaches the sweep below 53 — crossing chains
        // desugar concat at their own boundary first
        ClassNode caller = node(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "t/LowConcat");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cat",
            "(Ljava/lang/String;)Ljava/lang/String;");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new InvokeDynamicInsnNode("makeConcat",
            "(Ljava/lang/String;)Ljava/lang/String;", MAKE_CONCAT));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V1_8, caller, NoIndyMode.NEWER);
        assertNoIndyOrCondy(out);
    }

    @Test
    public void newerDesugarsUserBsm() throws Exception {
        ClassNode caller = node(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "t/NewerUser");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "site", "()Ljava/lang/String;");
        m.instructions.add(new InvokeDynamicInsnNode("site", "()Ljava/lang/String;", USER_BSM));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V1_8, caller, NoIndyMode.NEWER);
        assertNoIndyOrCondy(out);
        ClassNode n = out.get("t/NewerUser");
        assertNotNull(field(n, "jvmdg$indy$"), "unregistered bsm must take the generic lowering");
    }

    @Test
    public void newerDesugarsGainedSite() throws Exception {
        // jvmdg's own sites are never native — NEWER strips them like ALL
        ClassNode caller = node(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "t/NewerGained");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "idx",
            "(Ljava/lang/Object;Ljava/lang/Object;)I");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        m.instructions.add(new InvokeDynamicInsnNode("indexOf",
            "(Ljava/lang/Object;Ljava/lang/Object;)I", GAINED_BSM,
            "java/util/List", "indexOf (Ljava/lang/Object;)I", 52));
        m.instructions.add(new InsnNode(Opcodes.IRETURN));
        caller.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V1_8, caller, NoIndyMode.NEWER);
        assertNoIndyOrCondy(out);
        MethodNode idx = null;
        for (MethodNode mn : out.get("t/NewerGained").methods) {
            if (mn.name.equals("idx")) idx = mn;
        }
        assertNotNull(idx);
        boolean callsGained = false;
        for (AbstractInsnNode i : idx.instructions) {
            if (i instanceof MethodInsnNode && ((MethodInsnNode) i).name.equals("gainedCall")) {
                callsGained = true;
            }
        }
        assertTrue(callsGained, "jvmdg sites must desugar under NEWER — they are the custom shapes");
    }

    @Test
    public void newerKeepsCondyAt11AndLowersItBelow() throws Exception {
        ClassNode kept = node(Opcodes.V11, Opcodes.ACC_PUBLIC, "t/CondyKept");
        MethodNode mk = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cst", "()Ljava/lang/Object;");
        mk.instructions.add(new LdcInsnNode(new ConstantDynamic("c", "Ljava/lang/Object;", CONDY_BSM)));
        mk.instructions.add(new InsnNode(Opcodes.ARETURN));
        kept.methods.add(mk);

        Map<String, ClassNode> out = downgrade(Opcodes.V11, kept, NoIndyMode.NEWER);
        assertTrue(retainsIndyOrCondy(out.get("t/CondyKept")),
            "ldc condy is native at 11 — NEWER must keep it");

        // a condy in a <55 class can't exist in the output constant pool —
        // NEWER lowers it to the jvmdg$condy$ field like ALL does
        ClassNode low = node(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "t/CondyLow");
        MethodNode ml = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cst", "()Ljava/lang/Object;");
        ml.instructions.add(new LdcInsnNode(new ConstantDynamic("c", "Ljava/lang/Object;", CONDY_BSM)));
        ml.instructions.add(new InsnNode(Opcodes.ARETURN));
        low.methods.add(ml);

        Map<String, ClassNode> out2 = downgrade(Opcodes.V1_8, low, NoIndyMode.NEWER);
        assertNoIndyOrCondy(out2);
        assertNotNull(field(out2.get("t/CondyLow"), "jvmdg$condy$"),
            "condy must lower to a synthetic field below 11");
    }

    @Test
    public void newerKeepsRecordBootstrapAt16() throws Exception {
        Handle objectMethods = new Handle(Opcodes.H_INVOKESTATIC,
            "java/lang/runtime/ObjectMethods", "bootstrap",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
                "Ljava/lang/invoke/TypeDescriptor;Ljava/lang/Class;Ljava/lang/String;" +
                "[Ljava/lang/invoke/MethodHandle;)Ljava/lang/Object;", false);
        ClassNode rec = node(Opcodes.V16, Opcodes.ACC_PUBLIC, "t/NewerRecord");
        MethodNode m = method(Opcodes.ACC_PUBLIC, "toString", "()Ljava/lang/String;");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new InvokeDynamicInsnNode("toString",
            "(Lt/NewerRecord;)Ljava/lang/String;", objectMethods,
            Type.getType("Lt/NewerRecord;"), ""));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        rec.methods.add(m);

        Map<String, ClassNode> out = downgrade(Opcodes.V16, rec, NoIndyMode.NEWER);
        assertTrue(retainsIndyOrCondy(out.get("t/NewerRecord")),
            "records bootstrap is native at 16 — NEWER must keep it");
    }

    @Test
    public void sweepIsInertWithoutFlag() throws Exception {
        ClassNode caller = node(Opcodes.V12, Opcodes.ACC_PUBLIC, "t/Keep");
        MethodNode m = method(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "cat",
            "(Ljava/lang/String;)Ljava/lang/String;");
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new InvokeDynamicInsnNode("makeConcat",
            "(Ljava/lang/String;)Ljava/lang/String;", MAKE_CONCAT));
        m.instructions.add(new InsnNode(Opcodes.ARETURN));
        caller.methods.add(m);

        Map<String, byte[]> raw = new HashMap<>();
        raw.put(caller.name, ASMUtils.classNodeToBytes(caller, 0));
        Flags f = new Flags();
        f.classVersion = Opcodes.V11;
        f.quiet = true;
        try (ClassDowngrader d = ClassDowngrader.downgradeTo(f)) {
            Map<String, byte[]> out = d.downgrade(new AtomicReference<>(), raw.get(caller.name),
                false, name -> raw.get(name.replace(".", "/")));
            ClassNode n = new ClassNode();
            new org.objectweb.asm.ClassReader(out.get("t/Keep")).accept(n, 0);
            boolean foundIndy = false;
            for (MethodNode mn : n.methods) {
                for (AbstractInsnNode i : mn.instructions) {
                    if (i instanceof InvokeDynamicInsnNode) foundIndy = true;
                }
            }
            assertTrue(foundIndy, "indy must pass through untouched without --noIndy");
        }
    }
}
