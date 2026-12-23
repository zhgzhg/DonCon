package com.github.zhgzhg.doncon.ui;

import processing.app.Theme;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Colors and sizes that go with the IDE's theme.
 */
final class Look {
    private Look() {}

    static Color background() {
        return color("buttons.bgcolor", new Color(0x006468));
    }

    static Color foreground() {
        return color("buttons.status.color", Color.WHITE);
    }

    static Color highlight() {
        return color("header.bgcolor", new Color(0x17A1A5));
    }

    static Font font() {
        Font font = Theme.getFont("header.text.font"); // scaled already
        return font != null ? font : Theme.scale(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
    }

    static int scale(final int size) {
        return Theme.scale(size);
    }

    static Graphics2D smooth(final Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    private static Color color(final String name, final Color defaultColor) {
        try {
            Color color = Theme.getColor(name);
            return color != null ? color : defaultColor;
        } catch (RuntimeException e) { // not in a custom theme
            return defaultColor;
        }
    }
}
