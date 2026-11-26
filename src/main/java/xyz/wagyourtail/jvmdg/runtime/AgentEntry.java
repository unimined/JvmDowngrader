package xyz.wagyourtail.jvmdg.runtime;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.lang.instrument.UnmodifiableClassException;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.jar.JarFile;

/**
 * Agent entry point. This class must stay free of references to any other
 * jvmdg class until after {@code appendToBootstrapClassLoaderSearch} — it is
 * the only class the system classloader ever defines; everything afterwards
 * delegates parent-first to the bootstrap loader, so all jvmdg classes are
 * defined exactly once by the bootstrap loader. Loading jvmdg classes from
 * the system loader before the append creates a second copy (realm) of core
 * classes like {@code shade.asm.Type}, and signature checks between the two
 * realms then fail with {@code LinkageError: loader constraint violation}.
 */
public class AgentEntry {

    public static void premain(String args, Instrumentation instrumentation) throws IOException, URISyntaxException, UnmodifiableClassException {
        appendSelf(instrumentation);
        Bootstrap.premain(args, instrumentation);
    }

    public static void agentmain(String args, Instrumentation instrumentation) throws IOException, URISyntaxException, UnmodifiableClassException {
        appendSelf(instrumentation);
        Bootstrap.agentmain(args, instrumentation);
    }

    private static void appendSelf(Instrumentation instrumentation) throws URISyntaxException, IOException {
        URL self = AgentEntry.class.getProtectionDomain().getCodeSource().getLocation();
        instrumentation.appendToBootstrapClassLoaderSearch(new JarFile(self.toURI().getPath()));
    }
}
