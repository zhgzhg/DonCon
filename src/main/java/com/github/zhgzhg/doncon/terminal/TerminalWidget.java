package com.github.zhgzhg.doncon.terminal;

import com.jediterm.terminal.TextStyle;
import com.jediterm.terminal.model.StyleState;
import com.jediterm.terminal.model.TerminalTextBuffer;
import com.jediterm.terminal.ui.JediTermWidget;
import com.jediterm.terminal.ui.TerminalPanel;
import com.jediterm.terminal.ui.settings.SettingsProvider;
import com.jediterm.terminal.util.CharUtils;

import javax.swing.JScrollBar;
import javax.swing.KeyStroke;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * JediTerm's terminal adapted to Arduino IDE.
 */
public final class TerminalWidget extends JediTermWidget {
    private static final GlyphFallback GLYPH_FALLBACK = new GlyphFallback(Os.CURRENT); // used only while painting

    /**
     * @param browser opens web addresses
     */
    public TerminalWidget(final Consumer<String> browser) {
        super(new TerminalSettings(Os.CURRENT));

        UrlFilter urlFilter = new UrlFilter(browser);
        addHyperlinkFilter(urlFilter);
        this.myTerminal.setUrlHyperlinkFilter(urlFilter);
        ((Panel) getTerminalPanel()).browser = browser;
    }

    @Override
    protected TerminalPanel createTerminalPanel(final SettingsProvider settings, final StyleState style, final TerminalTextBuffer buffer) {
        return new Panel(settings, buffer, style);
    }

    @Override
    protected JScrollBar createScrollBar() {
        JScrollBar scrollBar = new JScrollBar();
        scrollBar.setUI(new SlimScrollBarUI(() -> getTerminalPanel().getFindResult()));
        return scrollBar;
    }

    /**
     * @param shortcuts gets the keys before the program in the terminal does; returns true for the ones it has used
     */
    public void setShortcuts(final Predicate<KeyEvent> shortcuts) {
        ((Panel) getTerminalPanel()).shortcuts = shortcuts;
    }

    public void setTitleListener(final Consumer<String> titleListener) {
        ((Panel) getTerminalPanel()).titleListener = titleListener;
    }

    /**
     * Unlike with typing, most programs let the user review a text of several lines before running it.
     */
    public void paste(final String text) {
        getTerminalPanel().paste(text.replace("\r\n", "\n"));
    }

    /**
     * Gets the keys which the Find field has no use for. As with the terminal itself, they aren't for the IDE.
     */
    @Override
    protected boolean processKeyBinding(final KeyStroke key, final KeyEvent e, final int condition, final boolean pressed) {
        if (super.processKeyBinding(key, e, condition, pressed)) return true;
        if (condition != WHEN_ANCESTOR_OF_FOCUSED_COMPONENT || !pressed) return false;
        return ((Panel) getTerminalPanel()).shortcuts.test(e) || isMenuShortcut(e);
    }

    static boolean isMenuShortcut(final KeyEvent e) {
        if (!e.isControlDown() && !e.isMetaDown()) return false;

        // AltGr is Ctrl+Alt on Windows
        char typed = e.getKeyChar();
        return !e.isAltDown() || typed == KeyEvent.CHAR_UNDEFINED || Character.isISOControl(typed);
    }

    /**
     * Shows a message of ours, not of the program in the terminal.
     */
    public void print(final String message) {
        for (String line : message.split("\r?\n")) {
            getTerminal().carriageReturn();
            getTerminal().writeCharacters(line);
            getTerminal().nextLine();
        }
    }

    private static final class Panel extends TerminalPanel {
        private Predicate<KeyEvent> shortcuts = e -> false;
        private Consumer<String> titleListener = title -> {};
        private Consumer<String> browser = url -> {};
        private boolean ignoreNextTyped;

        Panel(final SettingsProvider settings, final TerminalTextBuffer buffer, final StyleState style) {
            super(settings, buffer, style);
        }

        /**
         * No key gets to the IDE from here, or e.g. the shell's Ctrl+W and Ctrl+R would close the window and compile.
         */
        @Override
        public void processKeyEvent(final KeyEvent e) {
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                this.ignoreNextTyped = this.shortcuts.test(e);
                if (!this.ignoreNextTyped) super.processKeyEvent(e);
            } else if (e.getID() != KeyEvent.KEY_TYPED || !this.ignoreNextTyped) {
                super.processKeyEvent(e);
            }
            e.consume(); // or releasing Alt would open the IDE's menu
        }

        @Override
        public void setWindowTitle(final String title) {
            super.setWindowTitle(title);
            this.titleListener.accept(title);
        }

        /**
         * @return null if something else is selected, including addresses that aren't safe to open
         */
        private String selectedUrl() {
            String text = getSelectionText();
            String url = text != null ? text.trim() : null; // selecting a whole line includes its end
            return UrlFilter.isWebAddress(url) ? url : null;
        }

        @Override
        protected Boolean selectionTextIsUrl() {
            return selectedUrl() != null;
        }

        @Override
        protected boolean openSelectionAsURL() {
            String url = selectedUrl();
            if (url != null) this.browser.accept(url);
            return false;
        }

        @Override
        protected Font getFontToDisplay(final char[] text, final int start, final int end, final TextStyle style) {
            Font font = super.getFontToDisplay(text, start, end, style);
            int cells = 0;
            for (int i = start; i < end; i = Character.offsetByCodePoints(text, start, end - start, i, 1)) {
                cells += CharUtils.isDoubleWidthCharacter(Character.codePointAt(text, i, end), false) ? 2 : 1;
            }
            return GLYPH_FALLBACK.fontFor(font, text, start, end, Math.max(1, cells) * this.myCharSize.width);
        }
    }
}
