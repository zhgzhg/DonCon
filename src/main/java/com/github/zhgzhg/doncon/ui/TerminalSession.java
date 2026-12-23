package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.PtyConnector;
import com.github.zhgzhg.doncon.terminal.Shell;
import com.github.zhgzhg.doncon.terminal.TerminalWidget;
import com.jediterm.core.util.TermSize;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A terminal tab and the shell running in it. To be used on the event dispatch thread.
 */
final class TerminalSession {
    /** A shell that fails this early is most likely misconfigured, so the tab stays open for the user to see why */
    private static final long FAILED_START_MS = 3000;
    private static final Pattern SHELL_TITLE = Pattern.compile("[^\\s@:]+@[^\\s@:]+:\\s*(?:.*/)?([^/\\s][^/]*)/?");
    private static final Pattern PROGRAM_PATH = Pattern.compile("(?:[A-Za-z]:)?[\\\\/](?:.*[\\\\/])?([^\\\\/]+?)(?:\\.exe)?");

    private final Shell shell;
    private final String card;
    private final TerminalDock.Host host;
    private final TerminalWidget widget;
    private TabStrip.Tab tab;
    private Runnable exitListener = () -> {};
    private boolean closed;

    TerminalSession(final Shell shell, final String card, final TerminalDock.Host host) {
        this.shell = shell;
        this.card = card;
        this.host = host;
        this.widget = new TerminalWidget(host::openUrl);
        this.widget.setTitleListener(title -> SwingUtilities.invokeLater(() -> this.tab.setTitle(tabTitle(title, shell.name()))));
        this.widget.getTerminalPanel().setTransferHandler(new FileDropHandler(shell, this.widget::paste));
    }

    /**
     * @param title what the program in the terminal has set as a title
     */
    static String tabTitle(final String title, final String defaultTitle) {
        String trimmed = title != null ? title.trim() : "";
        if (trimmed.isEmpty()) return defaultTitle;

        // Linux distributions' shells set user@host: folder
        Matcher shellTitle = SHELL_TITLE.matcher(trimmed);
        if (shellTitle.matches()) return shellTitle.group(1);

        // Windows sets the program's path if there's no other title
        Matcher programPath = PROGRAM_PATH.matcher(trimmed);
        return programPath.matches() && trimmed.toLowerCase(java.util.Locale.ROOT).endsWith(".exe") ? defaultTitle : trimmed;
    }

    /**
     * Starts the shell once the terminal's size is known.
     */
    void start() {
        TermSize shown = this.widget.getTerminalPanel().getTerminalSizeFromComponent();
        TermSize size = shown != null ? shown : new TermSize(80, 24);
        File folder = this.host.workingFolder();
        Map<String, String> environment = this.host.environment();

        Thread starter = new Thread(() -> {
            PtyConnector connector;
            try {
                connector = PtyConnector.start(this.shell, folder, environment, size);
            } catch (Exception | LinkageError e) {
                SwingUtilities.invokeLater(() -> this.widget.print("Couldn't start " + this.shell + "\n" + e));
                return;
            }
            SwingUtilities.invokeLater(() -> connect(connector));
            waitForExit(connector);
        }, "doncon-" + this.card);
        starter.setDaemon(true);
        starter.start();
    }

    private void connect(final PtyConnector connector) {
        if (this.closed) {
            connector.close();
            return;
        }
        this.widget.setTtyConnector(connector);
        this.widget.start();
    }

    private void waitForExit(final PtyConnector connector) {
        long startedAt = System.nanoTime();
        try {
            int exitCode = connector.waitFor();
            boolean failed = exitCode != 0 && System.nanoTime() - startedAt < FAILED_START_MS * 1_000_000;
            if (failed) Thread.sleep(300); // for the rest of its output to be shown
            SwingUtilities.invokeLater(() -> {
                if (this.closed) return;
                if (failed) this.widget.print("\n" + this.shell + " exited with code " + exitCode);
                else this.exitListener.run();
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void close() {
        this.closed = true;
        this.widget.close();
    }

    void focus() {
        // the component may have just been shown
        SwingUtilities.invokeLater(() -> this.widget.getTerminalPanel().requestFocusInWindow());
    }

    boolean hasFocus() {
        java.awt.Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        return focused != null && SwingUtilities.isDescendingFrom(focused, this.widget);
    }

    void repaint() {
        this.widget.getTerminalPanel().repaint();
        this.widget.repaint();
    }

    JComponent component() {
        return this.widget;
    }

    String card() {
        return this.card;
    }

    String title() {
        return this.tab.title();
    }

    TabStrip.Tab tab() {
        return this.tab;
    }

    void setTab(final TabStrip.Tab tab) {
        this.tab = tab;
    }

    void setShortcuts(final Predicate<KeyEvent> shortcuts) {
        this.widget.setShortcuts(shortcuts);
    }

    void setExitListener(final Runnable exitListener) {
        this.exitListener = exitListener;
    }
}
