package xyz.wagyourtail.jvmdg.compile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;
import xyz.wagyourtail.jvmdg.asm.ASMUtils;
import xyz.wagyourtail.jvmdg.cli.Flags;
import xyz.wagyourtail.jvmdg.config.NoIndyMode;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The downgraded-api cache filename must include every flag that changes the
 * produced bytecode — previously only classVersion was keyed, so runs with
 * different flags silently reused each other's artifacts.
 */
public class TestDowngradedApiName {

    private static File apiJar(Path dir) throws Exception {
        Path p = dir.resolve("fake-api.jar");
        Files.write(p, new byte[]{1, 2, 3, 4, 5});
        return p.toFile();
    }

    private static Flags baseFlags() {
        Flags flags = new Flags();
        flags.classVersion = 52;
        flags.multiReleaseOriginal = false;
        flags.multiReleaseVersions = Collections.emptySet();
        flags.downgradeFromMultiReleases = false;
        flags.debugNoSynthetic = false;
        flags.debugSkipStubs = Collections.emptySet();
        flags.debugSkipJeps = Collections.emptySet();
        flags.debugSkipStub = Collections.emptySet();
        return flags;
    }

    @Test
    public void sameFlagsProduceSameName(@TempDir Path dir) throws Exception {
        File f = apiJar(dir);
        assertEquals(ApiShader.downgradedApiName(f, baseFlags()),
            ApiShader.downgradedApiName(f, baseFlags()));
    }

    @Test
    public void outputAffectingFlagsChangeTheName(@TempDir Path dir) throws Exception {
        File f = apiJar(dir);
        String base = ApiShader.downgradedApiName(f, baseFlags());

        Flags f1 = baseFlags();
        f1.multiReleaseOriginal = true;
        assertNotEquals(base, ApiShader.downgradedApiName(f, f1), "multiReleaseOriginal must key the cache");

        Flags f2 = baseFlags();
        f2.multiReleaseVersions = new TreeSet<>(Collections.singleton(9));
        assertNotEquals(base, ApiShader.downgradedApiName(f, f2), "multiReleaseVersions must key the cache");

        Flags f3 = baseFlags();
        f3.downgradeFromMultiReleases = true;
        assertNotEquals(base, ApiShader.downgradedApiName(f, f3), "downgradeFromMultiReleases must key the cache");

        Flags f4 = baseFlags();
        f4.debugNoSynthetic = true;
        assertNotEquals(base, ApiShader.downgradedApiName(f, f4), "debugNoSynthetic must key the cache");

        Flags f5 = baseFlags();
        f5.classVersion = 61;
        assertNotEquals(base, ApiShader.downgradedApiName(f, f5), "classVersion must key the cache");
    }

    @Test
    public void nameContainsVersionAndSha(@TempDir Path dir) throws Exception {
        File f = apiJar(dir);
        String name = ApiShader.downgradedApiName(f, baseFlags());
        assertTrue(name.startsWith("fake-api-"), name);
        assertTrue(name.contains("-downgraded-52-"), name);
        assertTrue(name.endsWith(".jar"), name);
    }

    @Test
    public void stampedApiJarIsNotAcceptedAsNoIndyCompliant(@TempDir Path dir) throws Exception {
        Path api = dir.resolve("stamped-api.jar");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue(ManifestUtils.DOWNGRADE_TARGET, "52");

        ClassNode node = new ClassNode();
        node.version = Opcodes.V1_8;
        node.access = Opcodes.ACC_PUBLIC;
        node.name = "t/StampedApi";
        node.superName = "java/lang/Object";
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
        method.instructions.add(new InvokeDynamicInsnNode("run", "()V", new Handle(Opcodes.H_INVOKESTATIC,
            "t/Boot", "bootstrap", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;" +
                "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false)));
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(method);

        try (JarOutputStream jos = new JarOutputStream(new FileOutputStream(api.toFile()), manifest)) {
            jos.putNextEntry(new JarEntry("t/StampedApi.class"));
            jos.write(ASMUtils.classNodeToBytes(node, 0));
            jos.closeEntry();
        }

        Flags flags = baseFlags();
        flags.noIndy = NoIndyMode.ALL;
        Set<Path> resolved = ApiShader.resolveDowngradedApi(flags, Collections.singleton(api.toFile()));
        assertEquals(1, resolved.size());
        Path out = resolved.iterator().next();
        assertNotEquals(api, out, "a version-only downgrade stamp is not evidence of noIndy compliance");

        boolean foundIndy = false;
        try (JarFile jar = new JarFile(out.toFile())) {
            JarEntry entry = jar.getJarEntry("t/StampedApi.class");
            assertNotNull(entry);
            ClassNode result = new ClassNode();
            new ClassReader(jar.getInputStream(entry)).accept(result, 0);
            for (org.objectweb.asm.tree.MethodNode m : result.methods) {
                for (org.objectweb.asm.tree.AbstractInsnNode insn : m.instructions) {
                    foundIndy |= insn instanceof InvokeDynamicInsnNode;
                }
            }
        }
        assertFalse(foundIndy, "reprocessed stamped api output must satisfy noIndy");
    }

    @Test
    public void fileWithoutExtensionRejected(@TempDir Path dir) throws Exception {
        Path p = dir.resolve("noext");
        Files.write(p, new byte[]{1});
        assertThrows(IllegalArgumentException.class,
            () -> ApiShader.downgradedApiName(p.toFile(), baseFlags()));
    }
}
