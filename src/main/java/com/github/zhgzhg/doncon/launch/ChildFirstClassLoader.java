package com.github.zhgzhg.doncon.launch;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Enumeration;

/**
 * Prefers the classes and resources of its own URLs to its parent's.
 * <p>
 * Arduino IDE has JNA 4 and SLF4J in its classpath, and loads its tools parent-first. The terminal needs JNA 5, which
 * can't be relocated to another package as its native library refers to the Java classes by name.
 */
final class ChildFirstClassLoader extends URLClassLoader {
    static {
        registerAsParallelCapable();
    }

    ChildFirstClassLoader(final URL[] urls, final ClassLoader parent) {
        super(urls, parent);
    }

    @Override
    protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("java.")) return super.loadClass(name, resolve);

        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                try {
                    loaded = findClass(name);
                } catch (ClassNotFoundException e) {
                    return super.loadClass(name, resolve);
                }
            }
            if (resolve) resolveClass(loaded);
            return loaded;
        }
    }

    @Override
    public URL getResource(final String name) {
        URL own = findResource(name);
        return own != null ? own : super.getResource(name);
    }

    /**
     * Either the own resources or the parent's, but not both. Otherwise SLF4J would find the IDE's binding besides ours.
     */
    @Override
    public Enumeration<URL> getResources(final String name) throws IOException {
        Enumeration<URL> own = findResources(name);
        return own.hasMoreElements() ? own : super.getResources(name);
    }
}
