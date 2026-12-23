package com.github.zhgzhg.doncon.terminal;

import com.jediterm.core.Color;
import com.jediterm.terminal.emulator.ColorPalette;

public enum ColorScheme {
    DARK("Dark", 0x1E1E1E, 0xD4D4D4, 0x264F78,
            0x3A3A3A, 0xF14C4C, 0x23D18B, 0xE5C07B, 0x4C9DF3, 0xD670D6, 0x29B8DB, 0xCCCCCC,
            0x808080, 0xFF7B72, 0x56E3A6, 0xF5F543, 0x79B8FF, 0xE58FE5, 0x56D4E8, 0xFFFFFF),
    LIGHT("Light", 0xFFFFFF, 0x24292E, 0xADD6FF,
            0x24292E, 0xC91B1B, 0x0E7A3B, 0x8A6500, 0x0451A5, 0xA626A4, 0x05728F, 0x6E7781,
            0x57606A, 0xE5383B, 0x14893F, 0x9A6700, 0x0969DA, 0xBC05BC, 0x0598BC, 0x8C959F);

    private final String title;
    private final Color background;
    private final Color foreground;
    private final Color selection;
    private final ColorPalette palette;

    ColorScheme(final String title, final int background, final int foreground, final int selection, final int... ansi) {
        this.title = title;
        this.background = new Color(background);
        this.foreground = new Color(foreground);
        this.selection = new Color(selection);

        Color[] colors = new Color[ansi.length];
        for (int i = 0; i < ansi.length; ++i) {
            colors[i] = new Color(ansi[i]);
        }
        this.palette = new ColorPalette() {
            @Override
            protected Color getForegroundByColorIndex(final int index) {
                return colors[index];
            }

            @Override
            protected Color getBackgroundByColorIndex(final int index) {
                return colors[index];
            }
        };
    }

    /**
     * @return the dark one if there's no such
     */
    public static ColorScheme of(final String name) {
        for (ColorScheme scheme : values()) {
            if (scheme.name().equalsIgnoreCase(name)) return scheme;
        }
        return DARK;
    }

    public String title() {
        return this.title;
    }

    public ColorPalette palette() {
        return this.palette;
    }

    public Color background() {
        return this.background;
    }

    public Color foreground() {
        return this.foreground;
    }

    public Color selection() {
        return this.selection;
    }

    public java.awt.Color awtBackground() {
        return new java.awt.Color(this.background.getRGB());
    }

    public java.awt.Color awtForeground() {
        return new java.awt.Color(this.foreground.getRGB());
    }
}
