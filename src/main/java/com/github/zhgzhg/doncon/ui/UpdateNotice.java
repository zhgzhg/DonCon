package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.update.Updater;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;

/**
 * Tells about newer versions of DonCon in a bar above the terminal.
 */
final class UpdateNotice extends JPanel {
    interface Actions {
        void install();

        void retry();

        void restart();

        void dismiss();

        void openUrl(String url);
    }

    private final String currentVersion;
    private final Actions actions;
    private final JTextArea text = new JTextArea();
    private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JPanel closePanel = new JPanel(new BorderLayout());

    UpdateNotice(final String currentVersion, final Actions actions) {
        super(new BorderLayout());
        this.currentVersion = currentVersion;
        this.actions = actions;

        setBackground(Look.highlight());
        setBorder(BorderFactory.createEmptyBorder(Look.scale(5), Look.scale(8), Look.scale(4), Look.scale(4)));
        this.text.setFont(Look.font());
        this.text.setForeground(Look.foreground());
        this.text.setOpaque(false);
        this.text.setEditable(false);
        this.text.setFocusable(false);
        this.text.setHighlighter(null);
        this.text.setLineWrap(true);
        this.text.setWrapStyleWord(true);
        this.buttons.setOpaque(false);
        this.closePanel.setOpaque(false);
        IconButton close = new IconButton(IconButton.Icon.CLOSE, "Close", actions::dismiss);
        close.setForeground(Look.foreground());
        this.closePanel.add(close, BorderLayout.NORTH);

        add(this.text, BorderLayout.CENTER);
        add(this.buttons, BorderLayout.SOUTH);
        add(this.closePanel, BorderLayout.EAST);
        setVisible(false);
    }

    void show(final Updater.State state) {
        this.buttons.removeAll();
        this.text.setText(message(state, this.currentVersion));
        boolean isBusy = false;
        switch (state.status) {
            case CHECKING:
            case DOWNLOADING:
                isBusy = true;
                break;
            case AVAILABLE:
                if (state.problem == null) {
                    addButton("Install", this.actions::install);
                    addButton("What's new", () -> this.actions.openUrl(state.page));
                } else {
                    addButton("Download page", () -> this.actions.openUrl(state.page));
                }
                break;
            case READY:
                addButton("Restart now", this.actions::restart);
                break;
            case FAILED:
                addButton("Try again", this.actions::retry);
                addButton("Download page", () -> this.actions.openUrl(state.page));
                break;
            default:
        }
        this.buttons.setVisible(this.buttons.getComponentCount() > 0);
        this.closePanel.setVisible(!isBusy);
        setVisible(state.status != Updater.Status.IDLE);
    }

    private void addButton(final String label, final Runnable action) {
        this.buttons.add(new LinkButton(label, action));
    }

    static String message(final Updater.State state, final String currentVersion) {
        String newVersion = "DonCon " + state.version;
        switch (state.status) {
            case CHECKING:
                return "Checking for a newer version of DonCon...";
            case UP_TO_DATE:
                return "DonCon " + currentVersion + " is up to date.";
            case AVAILABLE:
                return newVersion + " is available. This is " + currentVersion + "."
                        + (state.problem != null ? " It has to be installed by hand. " + state.problem + "." : "");
            case DOWNLOADING:
                return "Downloading " + newVersion + "...";
            case READY:
                return newVersion + " is downloaded. " + (state.problem == null
                        ? "It gets installed when Arduino IDE closes."
                        : "It couldn't be installed when Arduino IDE closed the last time (" + state.problem
                                + "). There will be another attempt the next time.");
            case FAILED:
                return (state.version != null ? "Couldn't download " + newVersion : "Couldn't check for a newer version of DonCon")
                        + ": " + state.problem + ".";
            default:
                return "";
        }
    }

    /**
     * The height depends on how many lines the text takes in the available width.
     */
    @Override
    public Dimension getPreferredSize() {
        Insets insets = getInsets();
        int width = getParent() != null ? getParent().getWidth() : 0;
        int close = this.closePanel.isVisible() ? this.closePanel.getPreferredSize().width : 0;
        this.text.setSize(Math.max(1, width - insets.left - insets.right - close), Short.MAX_VALUE);
        int buttonsHeight = this.buttons.isVisible() ? this.buttons.getPreferredSize().height : 0;
        return new Dimension(width, insets.top + this.text.getPreferredSize().height + buttonsHeight + insets.bottom);
    }
}
