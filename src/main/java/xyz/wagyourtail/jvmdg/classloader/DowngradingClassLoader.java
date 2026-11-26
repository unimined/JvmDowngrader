package xyz.wagyourtail.jvmdg.classloader;

import xyz.wagyourtail.jvmdg.ClassDowngrader;
import xyz.wagyourtail.jvmdg.logging.Logger;
import xyz.wagyourtail.jvmdg.util.Utils;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.lang.instrument.IllegalClassFormatException;
import java.net.URL;
import java.security.CodeSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.jar.JarFile;

public class DowngradingClassLoader extends ResourceClassLoader implements Closeable {
    private final ClassDowngrader holder;
    /**
     * the downgrader targeting the <i>current</i> jvm, used to load api/provider
     * classes when this loader's holder targets a lower version. Lazily created:
     * constructing it eagerly in the ctor spins up a whole second
     * {@link ClassDowngrader} (its own classloader + provider scan) for every
     * {@code DowngradingClassLoader}, even though most loads never need it.
     */
    private volatile ClassDowngrader currentVersionDowngrader;

    private final Logger logger;

    public DowngradingClassLoader(ClassDowngrader downgrader) throws IOException {
        super(null);
        initDelegates(downgrader);
        this.holder = downgrader;
        logger = holder.logger.subLogger(DowngradingClassLoader.class);
    }

    public DowngradingClassLoader(ClassDowngrader downgrader, ClassLoader parent) throws IOException {
        this(downgrader, Collections.<ResourceProvider>emptyList(), parent);
    }

    public DowngradingClassLoader(ClassDowngrader downgrader, List<ResourceProvider> provider, ClassLoader parent) throws IOException {
        super(provider, parent);
        initDelegates(downgrader);
        this.holder = downgrader;
        logger = holder.logger.subLogger(DowngradingClassLoader.class);
    }

    private void initDelegates(ClassDowngrader downgrader) throws IOException {
        List<File> apiJar = downgrader.flags.findJavaApi();
        if (apiJar != null) {
            for (File file : apiJar) {
                addDelegate(new JarFile(file));
            }
        }
        // the api jar doesn't carry jvmdg's own core classes, and the
        // parent may not serve them as resources — in agent mode a
        // bootstrap-defined copy of this loader has a null parent, and
        // JDK8 resource lookups don't reach bootstrap-appended jars
        // (CodeSource is also null there). Delegates are resource-only;
        // class loading still goes through the parent chain.
        CodeSource cs = DowngradingClassLoader.class.getProtectionDomain().getCodeSource();
        if (cs != null && cs.getLocation() != null) {
            addDelegate(new URL[]{cs.getLocation()});
        }
        // system-classpath delegate: an empty-URL loader resolves purely
        // through its implicit system-classloader parent, covering realms
        // where CodeSource was null — the core jar is on java.class.path
        // in every supported invocation (-javaagent appends it, -cp/-jar
        // carry it). Listed last so the api jar still wins on overlap.
        addDelegate(new URL[]{});
    }

    private ClassDowngrader currentVersionDowngrader() {
        if (holder.target == Utils.getCurrentClassVersion()) {
            return holder;
        }
        ClassDowngrader d = currentVersionDowngrader;
        if (d == null) {
            synchronized (this) {
                d = currentVersionDowngrader;
                if (d == null) {
                    d = ClassDowngrader.getCurrentVersionDowngrader(holder.flags);
                    currentVersionDowngrader = d;
                }
            }
        }
        return d;
    }

    public DowngradingClassLoader(ClassDowngrader downgrader, List<ResourceProvider> providers) throws IOException {
        this(downgrader, providers, null);
    }

    /**
     * The api jar is a delegate of this loader, but it may ALSO sit on the
     * app classpath (e.g. tests, cli usage). Plain parent-first delegation
     * would then load provider/stub classes raw — including versions this
     * JVM cannot run — and their stub-class literals would never be
     * transformed (UnsupportedClassVersionError on old JVMs). These packages
     * are loaded child-first so they are defined by this loader and every
     * class literal inside them routes through {@link #transformClass}.
     * {@code gen.} holds the generated dispatchers — their defining loader
     * is also the context {@code RetroTypes} resolves reflective api
     * classes through, so they must be defined here, not by the parent.
     *
     * <p>Shared packages (util, exc, version, the stub annotations under
     * {@code stub.} itself) deliberately stay parent-first: they must keep
     * class identity with the main jar for things like
     * {@code getAnnotation(Stub.class)}.
     */
    private static boolean isApiClass(String name) {
        if (!name.startsWith("xyz.wagyourtail.jvmdg.")) {
            return false;
        }
        String rest = name.substring("xyz.wagyourtail.jvmdg.".length());
        if (rest.startsWith("providers.") || rest.startsWith("stub.all.") || rest.startsWith("gen.")) {
            return true;
        }
        // versioned packages: j8., j9., j10., ...
        if (rest.length() > 2 && rest.charAt(0) == 'j' && Character.isDigit(rest.charAt(1))) {
            int i = 1;
            while (i < rest.length() && Character.isDigit(rest.charAt(i))) {
                i++;
            }
            return i < rest.length() && rest.charAt(i) == '.';
        }
        return false;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> c = findLoadedClass(name);
            if (c == null && isApiClass(name)) {
                try {
                    c = findClass(name);
                } catch (ClassNotFoundException ignored) {
                }
            }
            if (c == null) {
                c = super.loadClass(name, resolve);
            } else if (resolve) {
                resolveClass(c);
            }
            return c;
        }
    }

    @Override
    protected Class<?> transformClass(String name, byte[] classBytes) throws ClassNotFoundException {
        if (classBytes.length >= 8 && (((classBytes[6] & 0xFF) << 8) | (classBytes[7] & 0xFF)) <= Utils.getCurrentClassVersion()) {
            // already loadable on this JVM — same result as the downgrader's
            // version<=target early-out, but skips the provider chain entirely.
            // Provider classes land here, which also avoids recursing into
            // provider init while collectProviders() is still running.
            return defineClass(name, classBytes, 0, classBytes.length);
        }
        String internalName = name.replace('.', '/');
        try {
            Map<String, byte[]> outputs = currentVersionDowngrader().downgrade(new AtomicReference<>(internalName), classBytes, true, s -> {
                try {
                    URL url = findResource(s + ".class");
                    if (url == null) return null;
                    return Utils.readAllBytes(Utils.openUrl(url));
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
            if (outputs == null) {
                // doesn't need downgrading
                return defineClass(name, classBytes, 0, classBytes.length);
            }
            Class<?> returnValue;
            try {
                classBytes = outputs.get(internalName);
                if (classBytes == null) {
                    throw new ClassNotFoundException("removed by downgrader: " + internalName);
                }
                returnValue = defineClass(name, classBytes, 0, classBytes.length);
            } catch (ClassFormatError e) {
                currentVersionDowngrader().writeBytesToDebug(name, classBytes);
                logger.fatal("Failed to load class " + name + " with downgraded bytes, writing to debug folder.", e);
                throw new ClassNotFoundException(name, e);
            }
            for (Map.Entry<String, byte[]> entry : outputs.entrySet()) {
                if (entry.getKey().equals(internalName)) continue; // skip the main class (load later and returned)
                if (entry.getKey().startsWith("META-INF/versions")) continue; // skip the versioned classes
                String extraName = entry.getKey().replace('/', '.');
                byte[] extraBytes = entry.getValue();
                try {
                    // defineClass outside loadClass bypasses the per-name lock;
                    // take it explicitly so concurrent extras can't double-define
                    synchronized (getClassLoadingLock(extraName)) {
                        defineClass(extraName, extraBytes, 0, extraBytes.length);
                    }
                } catch (ClassFormatError | ClassCircularityError e) {
                    logger.fatal("Failed to load class " + extraName + " with downgraded bytes, writing to debug folder.", e);
                    currentVersionDowngrader().writeBytesToDebug(extraName, extraBytes);
                    throw e;
                }
            }
            return returnValue;
        } catch (IllegalClassFormatException e) {
            throw new ClassNotFoundException(name, e);
        }
    }

    @Override
    protected int maxClassVersionSupported() {
        if (!holder.flags.downgradeFromMultiReleases) {
            return Utils.getCurrentClassVersion();
        } else {
            return holder.maxVersion();
        }
    }

    @Override
    protected List<String> multiVersionPrefixes() {
        if (holder.maxVersion() == -1) {
            return Collections.singletonList("");
        }
        return super.multiVersionPrefixes();
    }

    @Override
    public void close() throws IOException {
        ClassDowngrader d = currentVersionDowngrader;
        if (d != null && d != holder) {
            d.close();
        }
        super.close();
    }

}
