package com.github.zhgzhg.doncon.ui;

import cc.arduino.packages.Uploader;
import com.github.zhgzhg.doncon.DonCon;
import com.github.zhgzhg.doncon.launch.TerminalLauncher;
import com.github.zhgzhg.doncon.terminal.Os;
import com.github.zhgzhg.doncon.terminal.Preferences;
import com.github.zhgzhg.doncon.terminal.Shell;
import com.github.zhgzhg.doncon.terminal.Shells;
import com.github.zhgzhg.doncon.terminal.TerminalEnvironment;
import com.github.zhgzhg.doncon.update.Updater;
import processing.app.Base;
import processing.app.BaseNoGui;
import processing.app.Editor;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Adds the terminal to an editor window.
 */
final class EditorTerminal {
    static final KeyStroke TOGGLE_KEY = KeyStroke.getKeyStroke("alt F12");
    static final KeyStroke ALTERNATIVE_TOGGLE_KEY = KeyStroke.getKeyStroke("ctrl BACK_QUOTE");

    // of all windows; used only on the event dispatch thread
    private static final List<TerminalDock> DOCKS = new ArrayList<>();
    private static final Updater UPDATER = Updater.create(version(), settingsFolder().toPath());

    private final Editor editor;
    private final TerminalDock dock;

    EditorTerminal(final Editor editor) {
        this.editor = editor;
        this.dock = new TerminalDock(new TerminalDock.Host() {
            @Override
            public File workingFolder() {
                return sketchFolder();
            }

            @Override
            public Map<String, String> environment() {
                String ideHome = System.getProperty("APP_DIR"); // set by the IDE's launcher
                return TerminalEnvironment.create(System.getenv(), ideHome != null ? new File(ideHome) : null, Os.CURRENT, version());
            }

            @Override
            public void openUrl(final String url) {
                Base.openURL(url);
            }

            @Override
            public boolean handleShortcut(final KeyEvent e) {
                KeyStroke key = KeyStroke.getKeyStrokeForEvent(e);
                if (!TOGGLE_KEY.equals(key) && !ALTERNATIVE_TOGGLE_KEY.equals(key)) return false;
                toggle();
                return true;
            }

            @Override
            public void hidden() {
                if (editor.getCurrentTab() != null) editor.getCurrentTab().requestFocusInWindow();
            }

            @Override
            public void restartIde() {
                EditorTerminal.this.restartIde();
            }
        }, UPDATER);
    }

    void install() {
        addDock();
        addShortcuts();
        addMenu();

        ExternalEditsRefresher refresher = new ExternalEditsRefresher(this.editor);
        refresher.start();
        Runnable cleanUp = () -> {
            refresher.stop();
            DOCKS.remove(this.dock);
            this.dock.closeAll();
        };
        this.editor.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(final WindowEvent e) {
                cleanUp.run();
            }
        });
        // on macOS the IDE stays open without windows. It hides the last one for good, but doesn't close it
        this.editor.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentHidden(final ComponentEvent e) {
                cleanUp.run();
            }
        });

        DOCKS.add(this.dock);
        UPDATER.start();
        if (Preferences.isVisible()) this.dock.expand(false);
    }

    /**
     * The dock goes next to the IDE's own content, whose structure stays intact as other tools rely on it.
     */
    private void addDock() {
        Container content = this.editor.getContentPane();
        Component main = centerOf(content);
        Container host = main instanceof Container && centerOf((Container) main) != null
                && ((BorderLayout) ((Container) main).getLayout()).getLayoutComponent(BorderLayout.EAST) == null
                ? (Container) main : content;
        host.add(this.dock, BorderLayout.EAST);
        this.editor.validate();
    }

    private static Component centerOf(final Container container) {
        return container.getLayout() instanceof BorderLayout
                ? ((BorderLayout) container.getLayout()).getLayoutComponent(BorderLayout.CENTER) : null;
    }

    private void addShortcuts() {
        AbstractAction toggle = new AbstractAction() {
            @Override
            public void actionPerformed(final ActionEvent e) {
                toggle();
            }
        };
        JComponent root = this.editor.getRootPane();
        for (KeyStroke key : new KeyStroke[] { TOGGLE_KEY, ALTERNATIVE_TOGGLE_KEY }) {
            root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, TerminalLauncher.TOGGLE_PROPERTY);
        }
        root.getActionMap().put(TerminalLauncher.TOGGLE_PROPERTY, toggle);
        root.putClientProperty(TerminalLauncher.TOGGLE_PROPERTY, (Runnable) this::toggle);
    }

    /**
     * Goes to the terminal, or if that's where the user already is, hides it.
     */
    private void toggle() {
        Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (this.dock.isExpanded() && focused != null && this.dock.isAncestorOf(focused)) {
            this.dock.collapse();
        } else {
            this.dock.expand(true);
        }
    }

    /**
     * Replaces the menu item the IDE has created with a submenu.
     */
    private void addMenu() {
        JMenuBar menuBar = this.editor.getJMenuBar();
        for (int i = 0; menuBar != null && i < menuBar.getMenuCount(); ++i) {
            JMenu menu = menuBar.getMenu(i);
            for (int j = 0; menu != null && j < menu.getItemCount(); ++j) {
                JMenuItem item = menu.getItem(j); // null for separators
                if (item != null && !(item instanceof JMenu) && DonCon.TITLE.equals(item.getText())) {
                    menu.remove(j);
                    menu.insert(createMenu(), j);
                    return;
                }
            }
        }
    }

    // No check boxes or radio buttons: the IDE would add the selected one to the title of the submenu
    private JMenu createMenu() {
        JMenu menu = new JMenu(DonCon.TITLE);

        JMenuItem toggle = new JMenuItem("Show / Hide Terminal");
        toggle.setAccelerator(TOGGLE_KEY);
        toggle.addActionListener(e -> {
            if (this.dock.isExpanded()) this.dock.collapse();
            else this.dock.expand(true);
        });
        menu.add(toggle);

        JMenuItem newTerminal = new JMenuItem("New Terminal");
        newTerminal.addActionListener(e -> this.dock.openTerminal(preferredShell()));
        menu.add(newTerminal);

        menu.addSeparator();
        JMenuItem updates = new JMenuItem("Check for Updates");
        updates.addActionListener(e -> {
            this.dock.expand(false); // that's where the result appears
            UPDATER.check();
        });
        menu.add(updates);
        JMenuItem about = new JMenuItem("About DonCon");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this.editor,
                String.format("DonCon %s - a terminal for Arduino IDE%n%nhttps://github.com/zhgzhg/DonCon%n%n"
                        + "Based on JetBrains' JediTerm and pty4j", version()), "About DonCon", JOptionPane.PLAIN_MESSAGE));
        menu.add(about);
        return menu;
    }

    private void restartIde() {
        Process upload = Uploader.programmerPid;
        if (upload != null && upload.isAlive()) { // the IDE would interrupt it
            JOptionPane.showMessageDialog(this.editor, "The IDE is uploading to a board. Restart it after that.", DonCon.TITLE,
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<String> terminals = DOCKS.stream().flatMap(d -> d.titles().stream()).collect(Collectors.toList());
        if (!terminals.isEmpty()) {
            Object[] options = { "Restart", "Cancel" };
            String message = "Restarting Arduino IDE closes these terminals and the programs running in them:\n\n    "
                    + String.join("\n    ", terminals) + "\n\nRestart now?";
            int answer = JOptionPane.showOptionDialog(this.editor, message, DonCon.TITLE, JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[1]);
            if (answer != 0) return;
        }
        UPDATER.restart(Base.INSTANCE::handleQuit); // asks about unsaved sketches
    }

    static Shell preferredShell() {
        return new Shells().preferred(Preferences.shell());
    }

    private File sketchFolder() {
        File folder = this.editor.getSketch() != null ? this.editor.getSketch().getFolder() : null;
        if (folder != null && folder.isDirectory()) return folder;

        File sketchbook = BaseNoGui.getSketchbookFolder();
        return sketchbook != null && sketchbook.isDirectory() ? sketchbook : new File(System.getProperty("user.home"));
    }

    /**
     * @return where DonCon keeps its own files. May not exist
     */
    static File settingsFolder() {
        return new File(BaseNoGui.getSettingsFolder(), "doncon");
    }

    static String version() {
        String version = EditorTerminal.class.getPackage() != null
                ? EditorTerminal.class.getPackage().getImplementationVersion() : null;
        return version != null ? version : "(development version)";
    }
}
