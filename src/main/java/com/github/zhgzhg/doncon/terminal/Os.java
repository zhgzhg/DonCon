package com.github.zhgzhg.doncon.terminal;

import java.util.Locale;

public enum Os {
    WINDOWS, MACOS, UNIX;

    public static final Os CURRENT = of(System.getProperty("os.name", ""));

    static Os of(final String osName) {
        String name = osName.toLowerCase(Locale.ROOT);
        if (name.startsWith("windows")) return WINDOWS;
        return name.startsWith("mac") || name.startsWith("darwin") ? MACOS : UNIX;
    }
}
