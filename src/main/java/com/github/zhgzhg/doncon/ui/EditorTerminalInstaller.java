package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.JnaLoader;
import processing.app.Editor;

import java.io.File;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The entry point of the terminal's class loader; see {@link com.github.zhgzhg.doncon.launch.TerminalLauncher}.
 */
public final class EditorTerminalInstaller implements Consumer<Editor> {
    private static final String NATIVES_PROPERTY = "pty4j.tmpdir";

    // strong references, or the levels would be lost once the loggers are garbage collected
    private static final Logger[] LOGGERS = { Logger.getLogger("com.jediterm"), Logger.getLogger("com.pty4j") };

    static {
        JnaLoader.load();
        useStableNativesFolder();
        if (!Boolean.getBoolean("doncon.debug")) {
            // the IDE shows everything logged in its console, and there are warnings about each unknown escape sequence
            for (Logger logger : LOGGERS) {
                logger.setLevel(Level.SEVERE);
            }
        }
    }

    /**
     * By default pty4j unpacks its native files in a new temporary folder on each run, and on Windows it can't delete it afterwards.
     */
    private static void useStableNativesFolder() {
        if (System.getProperty(NATIVES_PROPERTY) != null) return;

        File folder = EditorTerminal.settingsFolder();
        folder.mkdirs(); // fails too when another IDE has just created it
        if (folder.isDirectory()) System.setProperty(NATIVES_PROPERTY, folder.getAbsolutePath());
    }

    @Override
    public void accept(final Editor editor) {
        new EditorTerminal(editor).install();
    }
}
