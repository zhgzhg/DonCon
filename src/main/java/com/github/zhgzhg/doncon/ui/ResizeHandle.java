package com.github.zhgzhg.doncon.ui;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * The left edge of the terminals: dragging it changes their width, and a double click brings the default one back.
 */
final class ResizeHandle extends JComponent {
    /** The programs in the terminal draw themselves anew on each resize, so there shouldn't be too many of them */
    private static final int RESIZE_INTERVAL_MS = 60;

    interface Target {
        int width();

        /** @param width what the user wants, which can be more or less than what's possible; 0 for the default */
        void resize(int width);

        void resized();
    }

    private int pressedAt;
    private int widthWhenPressed;
    private int wantedWidth;

    ResizeHandle(final Target target) {
        setPreferredSize(new Dimension(Look.scale(7), 0));
        setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
        setToolTipText("Drag to resize, double-click to reset");

        Timer timer = new Timer(RESIZE_INTERVAL_MS, e -> target.resize(this.wantedWidth));
        timer.setRepeats(false);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(final MouseEvent e) {
                pressedAt = e.getXOnScreen();
                widthWhenPressed = target.width();
            }

            @Override
            public void mouseDragged(final MouseEvent e) {
                wantedWidth = Math.max(1, widthWhenPressed + pressedAt - e.getXOnScreen());
                if (!timer.isRunning()) timer.start();
            }

            @Override
            public void mouseReleased(final MouseEvent e) {
                if (timer.isRunning()) {
                    timer.stop();
                    target.resize(wantedWidth);
                }
                target.resized();
            }

            @Override
            public void mouseClicked(final MouseEvent e) {
                if (e.getClickCount() != 2) return;
                target.resize(0);
                target.resized();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    @Override
    protected void paintComponent(final Graphics g) {
        g.setColor(Look.background());
        g.fillRect(0, 0, getWidth(), getHeight());

        g.setColor(Look.highlight());
        int dot = Look.scale(3);
        for (int i = -2; i <= 2; ++i) {
            g.fillRect((getWidth() - dot) / 2, getHeight() / 2 + i * dot * 2, dot, dot);
        }
    }
}
