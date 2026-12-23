package com.github.zhgzhg.doncon.terminal;

import cc.arduino.net.CustomProxySelector;
import processing.app.PreferencesData;
import processing.app.Theme;

import java.awt.Font;
import java.net.Proxy;
import java.net.URI;

/**
 * DonCon's settings. They are in the IDE's preferences.txt, which the IDE saves when it quits.
 */
public final class Preferences {
    /** The name of an installed shell, or a command line */
    public static final String SHELL = "doncon.shell";
    public static final String THEME = "doncon.theme";
    /** The same format as editor.font has: name,style,size */
    public static final String FONT = "doncon.font";
    public static final String VISIBLE = "doncon.visible";
    public static final String WIDTH = "doncon.width";
    public static final String BELL = "doncon.bell";
    public static final String UPDATE_CHECK = "doncon.update.check";
    public static final String LAST_UPDATE_CHECK = "doncon.update.last";

    private static volatile ColorScheme colorScheme; // cached, as it's needed for every painted character

    private Preferences() {}

    public static String shell() {
        return PreferencesData.get(SHELL, "");
    }

    public static void setShell(final String shell) {
        PreferencesData.set(SHELL, shell);
    }

    public static ColorScheme colorScheme() {
        ColorScheme current = colorScheme;
        if (current == null) {
            current = ColorScheme.of(PreferencesData.get(THEME, ""));
            colorScheme = current;
        }
        return current;
    }

    public static void setColorScheme(final ColorScheme scheme) {
        PreferencesData.set(THEME, scheme.name().toLowerCase(java.util.Locale.ROOT));
        colorScheme = scheme;
    }

    /**
     * @return the font to use, scaled as the IDE's interface is; by default it's as big as the code editor's one
     */
    public static Font font(final String defaultFamily) {
        Font font = PreferencesData.has(FONT) ? PreferencesData.getFont(FONT) : null;
        if (font == null) {
            Font editorFont = PreferencesData.getFont("editor.font");
            font = new Font(defaultFamily, Font.PLAIN, editorFont != null ? editorFont.getSize() : 12);
        }
        return Theme.scale(font);
    }

    public static boolean isVisible() {
        return PreferencesData.getBoolean(VISIBLE, false);
    }

    public static void setVisible(final boolean visible) {
        PreferencesData.setBoolean(VISIBLE, visible);
    }

    /**
     * @return 0 if it isn't set
     */
    public static int width() {
        try {
            return PreferencesData.getInteger(WIDTH, 0);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static void setWidth(final int width) {
        PreferencesData.setInteger(WIDTH, width);
    }

    public static boolean isBellEnabled() {
        return PreferencesData.getBoolean(BELL, false);
    }

    /**
     * @return whether to check for a newer version automatically. The IDE's own setting for updates is respected too.
     */
    public static boolean isUpdateCheckEnabled() {
        return PreferencesData.getBoolean(UPDATE_CHECK, true) && PreferencesData.getBoolean("update.check", true);
    }

    public static long lastUpdateCheck() {
        try {
            return Long.parseLong(PreferencesData.get(LAST_UPDATE_CHECK, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static void setLastUpdateCheck(final long time) {
        PreferencesData.set(LAST_UPDATE_CHECK, String.valueOf(time));
    }

    /**
     * @return the proxy set in the IDE for this address, or null
     */
    public static Proxy proxyFor(final URI address) {
        try {
            return new CustomProxySelector(PreferencesData.getMap()).getProxyFor(address);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isExternalEditorUsed() {
        return PreferencesData.getBoolean("editor.external", false);
    }
}
