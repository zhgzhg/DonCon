package com.github.zhgzhg.doncon.launch;

import processing.app.Editor;

import javax.swing.UIManager;
import java.net.URL;
import java.util.function.Consumer;

/**
 * Runs the terminal in a class loader of its own, shared by all editor windows: the IDE loads its tools anew for every
 * window, while the terminal's native libraries should be loaded just once.
 * <p>
 * As each window has its own copy of this class, only JDK and IDE types can be passed to the other side.
 */
public final class TerminalLauncher {
    /** The key of the editor root pane's client property holding a Runnable that shows or hides the terminal */
    public static final String TOGGLE_PROPERTY = "DonCon.toggle";

    private static final String CLASS_LOADER_KEY = "DonCon.classLoader";
    private static final String INSTALLER_CLASS = "com.github.zhgzhg.doncon.ui.EditorTerminalInstaller";

    private TerminalLauncher() {}

    @SuppressWarnings("unchecked")
    public static void install(final Editor editor) throws ReflectiveOperationException {
        Class<?> installer = sharedClassLoader().loadClass(INSTALLER_CLASS);
        ((Consumer<Editor>) installer.getDeclaredConstructor().newInstance()).accept(editor);
    }

    public static void toggle(final Editor editor) {
        Object toggle = editor.getRootPane().getClientProperty(TOGGLE_PROPERTY);
        if (toggle instanceof Runnable) ((Runnable) toggle).run();
    }

    private static ClassLoader sharedClassLoader() {
        synchronized (UIManager.class) {
            // UIManager is a place all windows can reach that also accepts any kind of object
            Object shared = UIManager.get(CLASS_LOADER_KEY);
            if (shared instanceof ClassLoader) return (ClassLoader) shared;

            URL ownJar = TerminalLauncher.class.getProtectionDomain().getCodeSource().getLocation();
            ClassLoader created = new ChildFirstClassLoader(new URL[] { ownJar }, Editor.class.getClassLoader());
            UIManager.put(CLASS_LOADER_KEY, created);
            return created;
        }
    }
}
