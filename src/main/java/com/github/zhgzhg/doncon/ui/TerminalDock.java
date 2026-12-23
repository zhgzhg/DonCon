package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.ColorScheme;
import com.github.zhgzhg.doncon.terminal.Preferences;
import com.github.zhgzhg.doncon.terminal.Shell;
import com.github.zhgzhg.doncon.terminal.Shells;
import com.github.zhgzhg.doncon.update.Updater;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The right side of the editor window: a stripe that's always visible, and the terminals, which can be hidden. The
 * programs in them keep running then.
 */
final class TerminalDock extends JPanel {
    private static final int MIN_WIDTH = 160;
    private static final int MIN_EDITOR_WIDTH = 200;

    /** The editor window the dock is in */
    interface Host {
        /** Where the shells start */
        File workingFolder();

        Map<String, String> environment();

        void openUrl(String url);

        /** @return whether the key is a shortcut of the window, which the terminal shouldn't get */
        boolean handleShortcut(KeyEvent e);

        void hidden();

        void restartIde();
    }

    private final Host host;
    private final List<TerminalSession> sessions = new ArrayList<>();
    private final Stripe stripe = new Stripe(this::toggle);
    private final TabStrip tabs = new TabStrip();
    private final CardLayout cards = new CardLayout();
    private final JPanel terminals = new JPanel(this.cards);
    private final JPanel content = new JPanel(new BorderLayout());
    private final Updater updater;
    private final UpdateNotice notice;
    private final Consumer<Updater.State> updateListener = this::showUpdate;
    private TerminalSession selected;
    private int nextId;
    private int width = Preferences.width();

    TerminalDock(final Host host, final Updater updater) {
        super(new BorderLayout());
        this.host = host;
        this.updater = updater;
        this.notice = createNotice();

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Look.background());
        header.add(this.tabs, BorderLayout.CENTER);
        header.add(createButtons(), BorderLayout.EAST);

        this.content.add(new ResizeHandle(new ResizeHandle.Target() {
            @Override
            public int width() {
                return contentWidth();
            }

            @Override
            public void resize(final int wantedWidth) {
                width = wantedWidth;
                layoutWindow();
            }

            @Override
            public void resized() {
                if (width > 0) width = contentWidth(); // within the limits
                Preferences.setWidth(width);
            }
        }), BorderLayout.WEST);
        JPanel body = new JPanel(new BorderLayout());
        body.add(this.notice, BorderLayout.NORTH);
        body.add(this.terminals, BorderLayout.CENTER);
        JPanel main = new JPanel(new BorderLayout());
        main.add(header, BorderLayout.NORTH);
        main.add(body, BorderLayout.CENTER);
        this.content.add(main, BorderLayout.CENTER);
        this.content.setVisible(false);

        add(this.content, BorderLayout.CENTER);
        add(this.stripe, BorderLayout.EAST);
        updater.addListener(this.updateListener);
    }

    private UpdateNotice createNotice() {
        return new UpdateNotice(EditorTerminal.version(), new UpdateNotice.Actions() {
            @Override
            public void install() {
                updater.install();
            }

            @Override
            public void retry() {
                updater.retry();
            }

            @Override
            public void restart() {
                host.restartIde();
            }

            @Override
            public void dismiss() {
                updater.dismiss();
            }

            @Override
            public void openUrl(final String url) {
                host.openUrl(url);
            }
        });
    }

    private void showUpdate(final Updater.State state) {
        this.notice.show(state);
        this.stripe.setMarked(this.notice.isVisible() && !isExpanded());
        layoutWindow();
    }

    private JPanel createButtons() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Look.scale(2), Look.scale(3)));
        buttons.setOpaque(false);
        buttons.add(button(IconButton.Icon.PLUS, "New terminal (Ctrl+Shift+T)", () -> openTerminal(EditorTerminal.preferredShell())));
        IconButton[] menuButton = new IconButton[1];
        menuButton[0] = button(IconButton.Icon.DOWN, "Shells and settings",
                () -> createPopup().show(menuButton[0], 0, menuButton[0].getHeight()));
        buttons.add(menuButton[0]);
        buttons.add(button(IconButton.Icon.HIDE, "Hide (Alt+F12). The programs keep running", this::collapse));
        return buttons;
    }

    private static IconButton button(final IconButton.Icon icon, final String toolTip, final Runnable action) {
        IconButton button = new IconButton(icon, toolTip, action);
        button.setForeground(Look.foreground());
        return button;
    }

    private JPopupMenu createPopup() {
        JPopupMenu popup = new JPopupMenu();
        List<Shell> shells = new Shells().installed();
        for (Shell shell : shells) {
            popup.add(item("New " + shell.name(), () -> openTerminal(shell)));
        }

        popup.addSeparator();
        JMenu defaultShell = new JMenu("Default Shell");
        ButtonGroup shellGroup = new ButtonGroup();
        String preferred = EditorTerminal.preferredShell().name();
        for (Shell shell : shells) {
            addChoice(defaultShell, shellGroup, shell.name(), shell.name().equals(preferred), () -> Preferences.setShell(shell.name()));
        }
        popup.add(defaultShell);

        JMenu colors = new JMenu("Colors");
        ButtonGroup colorGroup = new ButtonGroup();
        for (ColorScheme scheme : ColorScheme.values()) {
            addChoice(colors, colorGroup, scheme.title(), scheme == Preferences.colorScheme(), () -> {
                Preferences.setColorScheme(scheme);
                SwingUtilities.getWindowAncestor(this).repaint();
                this.sessions.forEach(TerminalSession::repaint);
            });
        }
        popup.add(colors);

        if (this.sessions.size() > 1) {
            popup.addSeparator();
            for (TerminalSession session : this.sessions) {
                popup.add(item("Go to " + session.title(), () -> select(session, true)));
            }
        }
        return popup;
    }

    private static JMenuItem item(final String text, final Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        return item;
    }

    private static void addChoice(final JMenu menu, final ButtonGroup group, final String text, final boolean isSelected,
            final Runnable action) {

        JRadioButtonMenuItem item = new JRadioButtonMenuItem(text, isSelected);
        item.addActionListener(e -> action.run());
        group.add(item);
        menu.add(item);
    }

    boolean isExpanded() {
        return this.content.isVisible();
    }

    private void toggle() {
        if (isExpanded()) collapse();
        else expand(true);
    }

    /**
     * Shows the terminals, opening one if there's none.
     */
    void expand(final boolean focus) {
        setExpanded(true);
        if (this.sessions.isEmpty()) open(EditorTerminal.preferredShell(), focus);
        else if (focus) this.selected.focus();
    }

    /**
     * Hides the terminals. The programs in them keep running.
     */
    void collapse() {
        setExpanded(false);
        this.host.hidden();
    }

    private void setExpanded(final boolean expanded) {
        Preferences.setVisible(expanded);
        this.content.setVisible(expanded);
        this.stripe.setActive(expanded);
        this.stripe.setMarked(this.notice.isVisible() && !expanded);
        layoutWindow();
    }

    void openTerminal(final Shell shell) {
        setExpanded(true);
        open(shell, true);
    }

    private void open(final Shell shell, final boolean focus) {
        String card = "terminal-" + this.nextId++;
        TerminalSession session = new TerminalSession(shell, card, this.host);
        TabStrip.Tab tab = this.tabs.addTab(shell.name(), () -> select(session, true), () -> close(session));
        session.setTab(tab);
        session.setShortcuts(this::handleShortcut);
        session.setExitListener(() -> close(session));

        this.sessions.add(session);
        this.terminals.add(session.component(), card);
        select(session, focus);
        layoutWindow(); // the shell has to know the terminal's size when it starts
        session.start();
    }

    private void select(final TerminalSession session, final boolean focus) {
        this.selected = session;
        this.tabs.select(session.tab());
        this.cards.show(this.terminals, session.card());
        if (focus) session.focus();
    }

    private void close(final TerminalSession session) {
        int index = this.sessions.indexOf(session);
        if (index < 0) return;

        boolean hadFocus = session.hasFocus();
        this.sessions.remove(index);
        this.tabs.removeTab(session.tab());
        this.terminals.remove(session.component());
        session.close();

        if (this.sessions.isEmpty()) {
            this.selected = null;
            if (isExpanded()) collapse();
        } else if (this.selected == session) {
            select(this.sessions.get(Math.min(index, this.sessions.size() - 1)), hadFocus);
        }
    }

    List<String> titles() {
        return this.sessions.stream().map(TerminalSession::title).collect(Collectors.toList());
    }

    /**
     * To be called when the window closes.
     */
    void closeAll() {
        this.updater.removeListener(this.updateListener);
        for (TerminalSession session : this.sessions) {
            session.close();
        }
        this.sessions.clear();
        this.selected = null;
    }

    private boolean handleShortcut(final KeyEvent e) {
        if (this.host.handleShortcut(e)) return true;

        int modifiers = e.getModifiersEx();
        if (modifiers == (InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK)) {
            if (e.getKeyCode() == KeyEvent.VK_T) {
                openTerminal(EditorTerminal.preferredShell());
                return true;
            }
            if (e.getKeyCode() == KeyEvent.VK_W) {
                close(this.selected);
                return true;
            }
        }
        if (modifiers == InputEvent.CTRL_DOWN_MASK && this.sessions.size() > 1
                && (e.getKeyCode() == KeyEvent.VK_PAGE_UP || e.getKeyCode() == KeyEvent.VK_PAGE_DOWN)) {
            int step = e.getKeyCode() == KeyEvent.VK_PAGE_UP ? this.sessions.size() - 1 : 1;
            select(this.sessions.get((this.sessions.indexOf(this.selected) + step) % this.sessions.size()), true);
            return true;
        }
        return false;
    }

    private int contentWidth() {
        int available = getParent() != null ? getParent().getWidth() - this.stripe.getPreferredSize().width : 0;
        return limitWidth(this.width, available, Look.scale(MIN_WIDTH), Look.scale(MIN_EDITOR_WIDTH));
    }

    /**
     * @param wanted 0 for the default
     * @param available for both the editor and the terminal
     */
    static int limitWidth(final int wanted, final int available, final int min, final int minEditor) {
        int width = wanted > 0 ? wanted : available * 9 / 20;
        return Math.max(min, Math.min(width, available - minEditor));
    }

    private void layoutWindow() {
        revalidate();
        if (getParent() != null) getParent().validate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(this.stripe.getPreferredSize().width + (isExpanded() ? contentWidth() : 0), 0);
    }

    @Override
    protected void paintComponent(final Graphics g) {
        g.setColor(Look.background());
        g.fillRect(0, 0, getWidth(), getHeight());
    }
}
