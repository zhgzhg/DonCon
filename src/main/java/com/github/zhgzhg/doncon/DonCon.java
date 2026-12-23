package com.github.zhgzhg.doncon;

import com.github.zhgzhg.doncon.launch.TerminalLauncher;
import processing.app.Editor;
import processing.app.tools.Tool;

import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * What Arduino IDE loads and instantiates, once per editor window. Everything else runs in a class loader of its own
 * (see {@link TerminalLauncher}), so this class must not refer to the terminal's classes directly.
 */
public class DonCon implements Tool {
    public static final String TITLE = "DonCon";

    private Editor editor;

    @Override
    public void init(final Editor editor) {
        this.editor = editor;

        // the IDE calls this while it's still building its menus, when there is no layout to extend yet
        editor.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(final ComponentEvent e) {
                editor.removeComponentListener(this);
                try {
                    TerminalLauncher.install(editor);
                } catch (Throwable t) { // including linkage errors: a broken terminal mustn't break the IDE
                    System.err.println(TITLE + " couldn't add its terminal to the IDE:");
                    t.printStackTrace();
                }
            }
        });
    }

    /**
     * Called by the IDE's own menu item, which is there only if it couldn't be replaced with DonCon's submenu.
     */
    @Override
    public void run() {
        TerminalLauncher.toggle(this.editor);
    }

    @Override
    public String getMenuTitle() {
        return TITLE;
    }
}
