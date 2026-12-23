package com.github.zhgzhg.doncon.terminal;

import com.sun.jna.Native;

import java.util.HashMap;
import java.util.Map;

/**
 * Loads the native library of the JNA version DonCon comes with.
 * <p>
 * Arduino IDE has an older JNA, and on Windows its launcher tells JNA through system properties to use the older native
 * library only. They apply to every JNA in the process, and the newer one refuses to work with that library.
 */
public final class JnaLoader {
    private static final String[] LOCATION_PROPERTIES = { "jna.boot.library.name", "jna.boot.library.path", "jna.nounpack",
            "jna.noclasspath", "jna.nosys", "jnidispatch.path" };

    private JnaLoader() {}

    /**
     * Has to be called before anything else uses JNA. The properties are back in place afterwards, as they are for the IDE.
     */
    public static synchronized void load() {
        Map<String, String> original = new HashMap<>();
        for (String property : LOCATION_PROPERTIES) {
            String value = System.clearProperty(property);
            if (value != null) original.put(property, value);
        }
        try {
            Native.isProtected(); // any call loads the library
        } finally {
            for (String property : LOCATION_PROPERTIES) {
                String value = original.get(property);
                if (value != null) System.setProperty(property, value);
                else System.clearProperty(property);
            }
        }
    }
}
