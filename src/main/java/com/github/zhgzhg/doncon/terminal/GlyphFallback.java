package com.github.zhgzhg.doncon.terminal;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds a font for the symbols missing in the terminal's one, as Java 8 doesn't do that for most fonts. Programs like
 * Claude Code use many of them.
 */
final class GlyphFallback {
    private static final int MAX_CACHED = 2000;
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

    private final List<Font> candidates = new ArrayList<>();
    private final Map<String, Font> cache = new HashMap<>();

    GlyphFallback(final Os os) {
        String[] families;
        switch (os) {
            case WINDOWS:
                families = new String[] { "Segoe UI Symbol", "Segoe UI Emoji", "MS Gothic", "Malgun Gothic" };
                break;
            case MACOS:
                families = new String[] { "Apple Symbols", "Arial Unicode MS", "Hiragino Sans" };
                break;
            default:
                families = new String[] { "DejaVu Sans Mono", "DejaVu Sans", "Noto Sans Symbols2", "Noto Sans Symbols 2",
                        "Noto Sans Symbols", "Noto Sans Math", "Symbola", "FreeMono", "Noto Sans Mono CJK SC", "Noto Sans CJK SC",
                        "WenQuanYi Zen Hei Mono", "Droid Sans Fallback", "Unifont" };
        }
        for (String family : families) {
            if (TerminalSettings.isInstalled(family)) this.candidates.add(new Font(family, Font.PLAIN, 12));
        }
        this.candidates.add(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        this.candidates.add(new Font(Font.DIALOG, Font.PLAIN, 12));
    }

    /**
     * @param width the width in pixels the text has to fit in
     * @return the same font if it has everything needed, or if no other does
     */
    Font fontFor(final Font font, final char[] text, final int start, final int end, final int width) {
        if (isCommon(text, start, end) || font.canDisplayUpTo(text, start, end) == -1) return font;

        String symbol = new String(text, start, end - start);
        String key = font.getStyle() + "|" + font.getSize2D() + "|" + width + "|" + symbol;
        Font found = this.cache.get(key);
        if (found == null) {
            found = find(font, symbol, width);
            if (this.cache.size() >= MAX_CACHED) this.cache.clear();
            this.cache.put(key, found);
        }
        return found;
    }

    private static boolean isCommon(final char[] text, final int start, final int end) {
        for (int i = start; i < end; ++i) {
            if (text[i] >= 0x250) return false;
        }
        return true;
    }

    private Font find(final Font original, final String symbol, final int width) {
        for (Font candidate : this.candidates) {
            if (candidate.canDisplayUpTo(symbol) != -1) continue;

            Font fallback = candidate.deriveFont(original.getStyle(), original.getSize2D());
            double actualWidth = fallback.getStringBounds(symbol, CONTEXT).getWidth();
            // proportional fonts' symbols are often wider than a cell, and would cover the next one
            return actualWidth > width && width > 0
                    ? fallback.deriveFont((float) (original.getSize2D() * width / actualWidth)) : fallback;
        }
        return original;
    }
}
