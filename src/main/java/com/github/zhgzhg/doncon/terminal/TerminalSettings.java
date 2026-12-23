package com.github.zhgzhg.doncon.terminal;

import com.jediterm.core.Color;
import com.jediterm.terminal.TerminalColor;
import com.jediterm.terminal.TextStyle;
import com.jediterm.terminal.emulator.ColorPalette;
import com.jediterm.terminal.ui.TerminalActionPresentation;
import com.jediterm.terminal.ui.settings.DefaultSettingsProvider;

import javax.swing.KeyStroke;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Look and keys of the terminal. Keys with just Ctrl are left to the programs in the terminal, except for the usual ones
 * for copying and pasting on Windows.
 */
final class TerminalSettings extends DefaultSettingsProvider {
    private final Os os;

    TerminalSettings(final Os os) {
        this.os = os;
    }

    @Override
    public Font getTerminalFont() {
        String family = Font.MONOSPACED;
        if (this.os == Os.WINDOWS) family = "Consolas";
        else if (this.os == Os.MACOS) family = "Menlo";
        else if (isInstalled("DejaVu Sans Mono")) family = "DejaVu Sans Mono";
        return Preferences.font(family);
    }

    @Override
    public float getTerminalFontSize() {
        return getTerminalFont().getSize2D();
    }

    static boolean isInstalled(final String family) {
        return new Font(family, Font.PLAIN, 12).getFamily().equalsIgnoreCase(family); // Dialog's otherwise
    }

    @Override
    public ColorPalette getTerminalColorPalette() {
        return Preferences.colorScheme().palette();
    }

    @Override
    public TerminalColor getDefaultForeground() {
        return current(ColorScheme::foreground);
    }

    @Override
    public TerminalColor getDefaultBackground() {
        return current(ColorScheme::background);
    }

    @Override
    @SuppressWarnings("deprecation") // JediTerm still uses it
    public TextStyle getDefaultStyle() {
        return new TextStyle(getDefaultForeground(), getDefaultBackground());
    }

    @Override
    public boolean useInverseSelectionColor() {
        return false;
    }

    @Override
    public TextStyle getSelectionColor() {
        return new TextStyle(getDefaultForeground(), current(ColorScheme::selection));
    }

    @Override
    public TextStyle getHyperlinkColor() {
        return new TextStyle(TerminalColor.index(12), getDefaultBackground());
    }

    /** Follows the changes of the color scheme */
    private static TerminalColor current(final Function<ColorScheme, Color> color) {
        return new TerminalColor(() -> color.apply(Preferences.colorScheme()));
    }

    @Override
    public boolean audibleBell() {
        return Preferences.isBellEnabled();
    }

    @Override
    public boolean emulateX11CopyPaste() {
        return this.os == Os.UNIX;
    }

    @Override
    public boolean shiftEnterSendsEscCR() {
        return true; // a new line instead of submitting, e.g. in Claude Code
    }

    @Override
    public TerminalActionPresentation getCopyActionPresentation() {
        // with nothing selected Ctrl+C still interrupts
        return keys("Copy", "meta C", "ctrl shift C", "ctrl C", "ctrl INSERT");
    }

    @Override
    public TerminalActionPresentation getPasteActionPresentation() {
        return keys("Paste", "meta V", "ctrl shift V", "ctrl V", "shift INSERT");
    }

    private TerminalActionPresentation keys(final String name, final String macos, final String common, final String windows,
            final String legacy) {

        List<KeyStroke> keys = new ArrayList<>();
        if (this.os == Os.MACOS) {
            keys.add(KeyStroke.getKeyStroke(macos));
        } else {
            keys.add(KeyStroke.getKeyStroke(common));
            if (this.os == Os.WINDOWS) keys.add(KeyStroke.getKeyStroke(windows));
            keys.add(KeyStroke.getKeyStroke(legacy));
        }
        return new TerminalActionPresentation(name, keys);
    }

    private TerminalActionPresentation key(final String name, final String macos, final String others) {
        return new TerminalActionPresentation(name,
                Collections.singletonList(KeyStroke.getKeyStroke(this.os == Os.MACOS ? macos : others)));
    }

    @Override
    public TerminalActionPresentation getClearBufferActionPresentation() {
        return key("Clear Buffer", "meta K", "ctrl shift K");
    }

    @Override
    public TerminalActionPresentation getFindActionPresentation() {
        return key("Find", "meta F", "ctrl shift F");
    }

    @Override
    public TerminalActionPresentation getLineUpActionPresentation() {
        return key("Line Up", "meta UP", "ctrl shift UP");
    }

    @Override
    public TerminalActionPresentation getLineDownActionPresentation() {
        return key("Line Down", "meta DOWN", "ctrl shift DOWN");
    }
}
