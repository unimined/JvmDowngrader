package xyz.wagyourtail.jvmdg.runtime;

import xyz.wagyourtail.jvmdg.ClassDowngrader;
import xyz.wagyourtail.jvmdg.Constants;
import xyz.wagyourtail.jvmdg.classloader.DowngradingClassLoader;
import xyz.wagyourtail.jvmdg.cli.Flags;
import xyz.wagyourtail.jvmdg.compile.ZipDowngrader;
import xyz.wagyourtail.jvmdg.logging.Logger;
import xyz.wagyourtail.jvmdg.util.Utils;

import java.io.File;
import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.lang.instrument.UnmodifiableClassException;
import java.lang.reflect.InvocationTargetException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.jar.JarFile;

public class Bootstrap {
    static final Flags flags = new Flags();
    static final ClassDowngrader currentVersionDowngrader = ClassDowngrader.getCurrentVersionDowngrader(flags);
    static final Logger LOGGER = new Logger("JVMDowngrader", flags.getLogLevel(), flags.logAnsiColors, System.out);

    public static void main(String[] args) throws Throwable {
        LOGGER.info("Starting JVMDowngrader Bootstrap in standalone mode.");
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: Bootstrap <classpath> <main class> [args...]");
        }
        String[] newArgs = new String[args.length - 2];
        String[] classpath = args[0].split(File.pathSeparator);
        String mainClass = args[1];
        System.arraycopy(args, 2, newArgs, 0, args.length - 2);
        URL[] cp = new URL[classpath.length];
        for (int i = 0; i < classpath.length; i++) {
            cp[i] = new File(classpath[i]).toURI().toURL();
        }
        DowngradingClassLoader appLoader = currentVersionDowngrader.getClassLoader();
        appLoader.addDelegate(cp);
        // match `java -cp` semantics: TCCL is the loader that loads the app,
        // so ServiceLoader.load / resource lookups see the downgraded classpath
        Thread thread = Thread.currentThread();
        ClassLoader prevTccl = thread.getContextClassLoader();
        thread.setContextClassLoader(appLoader);
        try {
            Class.forName(mainClass, false, appLoader).getMethod("main", String[].class).invoke(
                null,
                (Object) newArgs
            );
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        } finally {
            thread.setContextClassLoader(prevTccl);
        }
    }

    public static String sha1(Path p) {
        try {
            return Utils.getSha1(p);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }


    public static void premain(String args, Instrumentation instrumentation) throws IOException, URISyntaxException, UnmodifiableClassException {
        LOGGER.info("Starting JVMDowngrader Bootstrap in agent mode.");
        // downgrade api
        for (File zip : flags.findJavaApi()) {
            String zipSha = sha1(zip.toPath());
            String name = zip.getName();
            int idx = name.lastIndexOf('.');
            if (idx != -1) {
                name = name.substring(0, idx);
            }
            Path tmp = Constants.DIR.toPath().resolve(name + "-downgraded-" + currentVersionDowngrader.target + "-" + zipSha.substring(0, 8) + ".jar");
            boolean downgrade = false;
            if (!Files.exists(tmp)) {
                LOGGER.warn("Downgrading " + zip.getName() + " as its hash changed or this is first launch, this may take a minute...");
                downgrade = true;
            }
            if (downgrade) {
                for (File file : tmp.getParent().toFile().listFiles()) {
                    if (file.isDirectory()) continue;
                    if (file.getName().startsWith(name + "-downgraded-" + currentVersionDowngrader.target) && file.getName().endsWith(".jar")) {
                        file.delete();
                    }
                }
                Files.createDirectories(tmp.getParent());
                ZipDowngrader.downgradeZip(currentVersionDowngrader, zip.toPath(), new HashSet<URL>(), tmp);
            }
            instrumentation.appendToBootstrapClassLoaderSearch(new JarFile(tmp.toFile()));
        }
        // add self (skipped when jvmdg is already bootstrap-defined — a null
        // CodeSource means AgentEntry appended this jar before delegating)
        CodeSource selfCs = ClassDowngrader.class.getProtectionDomain().getCodeSource();
        if (selfCs != null) {
            instrumentation.appendToBootstrapClassLoaderSearch(new JarFile(selfCs.getLocation().toURI().getPath()));
        }
        instrumentation.addTransformer(new ClassDowngradingAgent(), instrumentation.isRetransformClassesSupported());
        if (!instrumentation.isModifiableClass(CodeSource.class) || !instrumentation.isRetransformClassesSupported()) {
            LOGGER.fatal("CodeSource is not modifiable, this will prevent loading signed classes properly!!!");
        } else {
            LOGGER.info("CodeSource is modifiable, attempting to retransform it to fix code signing.");
            instrumentation.retransformClasses(CodeSource.class);
        }
        LOGGER.info("JVMDowngrader Bootstrap agent loaded.");
    }

    public static void agentmain(String args, Instrumentation instrumentation) throws URISyntaxException, IOException, UnmodifiableClassException {
        premain(args, instrumentation);
    }

}
