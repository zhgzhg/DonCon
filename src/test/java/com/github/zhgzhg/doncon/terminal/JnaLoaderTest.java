package com.github.zhgzhg.doncon.terminal;

import com.sun.jna.Native;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses separate class loaders, as JNA looks for its native library just once in each. The tests here must not use the one of
 * their own class loader, which the other tests need.
 */
class JnaLoaderTest {
    private final Map<String, String> launcherOptions = new HashMap<>();

    @BeforeEach
    void setTheOptionsOfArduinoExe(@TempDir final Path lib) {
        this.launcherOptions.put("jna.nosys", "true");
        this.launcherOptions.put("jna.nounpack", "true");
        this.launcherOptions.put("jna.boot.library.name", "jnidispatch-4.2.2-win32-x86");
        this.launcherOptions.put("jna.boot.library.path", lib.toString());
        this.launcherOptions.forEach(System::setProperty);
    }

    @AfterEach
    void removeTheOptions() {
        this.launcherOptions.keySet().forEach(System::clearProperty);
    }

    @Test
    void loadsOwnLibraryDespiteTheOptions() throws Exception {
        try (URLClassLoader loader = separateClassLoader()) {
            Class.forName(JnaLoader.class.getName(), true, loader).getMethod("load").invoke(null);
            Class<?> jna = Class.forName(Native.class.getName(), true, loader);
            assertNotSame(Native.class, jna);
            assertTrue(jna.getField("POINTER_SIZE").getInt(null) > 0);
        }
        this.launcherOptions.forEach((option, value) -> assertEquals(value, System.getProperty(option)));
    }

    @Test
    void isNeeded() throws Exception {
        try (URLClassLoader loader = separateClassLoader()) {
            assertThrows(LinkageError.class, () -> Class.forName(Native.class.getName(), true, loader));
        }
    }

    private static URLClassLoader separateClassLoader() throws IOException {
        URL[] urls = { locationOf(JnaLoader.class), locationOf(Native.class) };
        return new URLClassLoader(urls, null);
    }

    private static URL locationOf(final Class<?> type) {
        return type.getProtectionDomain().getCodeSource().getLocation();
    }
}
