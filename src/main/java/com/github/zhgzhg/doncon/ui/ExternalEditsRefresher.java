package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.Preferences;
import processing.app.Editor;
import processing.app.EditorTab;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * When "Use external editor" is on, the IDE reads the changed files again only once its window gets activated. Programs
 * in the terminal, like coding agents, change them while the window stays active, so the same is done here.
 * With the setting off nothing happens: the code in the IDE's editor is the one that counts then.
 */
final class ExternalEditsRefresher {
    private static final int CHECK_INTERVAL_MS = 1000;

    private final Editor editor;
    private final Thread thread = new Thread(this::watch, "doncon-external-edits");
    private String lastState;

    ExternalEditsRefresher(final Editor editor) {
        this.editor = editor;
        this.thread.setDaemon(true);
    }

    void start() {
        this.thread.start();
    }

    void stop() {
        this.thread.interrupt();
    }

    private void watch() {
        try {
            while (!Thread.interrupted()) {
                Thread.sleep(CHECK_INTERVAL_MS);
                if (Preferences.isExternalEditorUsed()) check();
                else this.lastState = null;
            }
        } catch (InterruptedException e) {
            // stopped
        }
    }

    private void check() {
        File folder = this.editor.getSketch() != null ? this.editor.getSketch().getFolder() : null;
        String state = folder != null ? stateOf(folder) : null;
        // the first time too, as there may have been changes since the setting was turned on
        if (state != null && !state.equals(this.lastState)) SwingUtilities.invokeLater(this::refresh);
        this.lastState = state;
    }

    static String stateOf(final File folder) {
        File[] files = folder.listFiles(File::isFile);
        if (files == null) return null;

        Arrays.sort(files);
        StringBuilder state = new StringBuilder(folder.getPath());
        for (File file : files) {
            state.append('|').append(file.getName()).append(':').append(file.lastModified()).append(':').append(file.length());
        }
        return state.toString();
    }

    // the same as in Base.handleActivated()
    private void refresh() {
        if (!Preferences.isExternalEditorUsed()) return;
        try {
            if (this.editor.getSketch().reload()) recreateTabs();
            else if (this.editor.getCurrentTab() != null) this.editor.getCurrentTab().activated();
        } catch (IOException e) {
            System.err.println(e);
        }
    }

    /**
     * The IDE also goes to the first tab, and moves the focus there, even if the user is typing in the terminal.
     */
    private void recreateTabs() {
        Component focused = this.editor.getMostRecentFocusOwner();
        EditorTab shown = this.editor.getCurrentTab();
        this.editor.createTabs();

        int index = shown != null ? this.editor.findTabIndex(shown.getSketchFile().getFile()) : -1;
        if (index > 0) this.editor.selectTab(index);
        // after the IDE does it, which is later too
        SwingUtilities.invokeLater(() -> {
            if (focused != null && focused.isShowing()) focused.requestFocusInWindow();
        });
    }
}
