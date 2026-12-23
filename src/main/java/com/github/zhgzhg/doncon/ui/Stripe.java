package com.github.zhgzhg.doncon.ui;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * The always visible button at the window's right edge that shows and hides the terminal.
 */
final class Stripe extends JComponent {
    private static final String TEXT = "Terminal";

    private boolean hovered;
    private boolean active;
    private boolean marked;

    Stripe(final Runnable action) {
        setFont(Look.font());
        setToolTipText("Show or hide the terminal (Alt+F12)");
        setFocusable(false);
        setPreferredSize(new Dimension(getFontMetrics(getFont()).getHeight() + Look.scale(6), 0));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(final MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                hovered = false;
                repaint();
            }

            @Override
            public void mousePressed(final MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) action.run();
            }
        });
    }

    void setActive(final boolean active) {
        this.active = active;
        repaint();
    }

    /**
     * Shows a dot, as there's something to see in the panel.
     */
    void setMarked(final boolean marked) {
        this.marked = marked;
        repaint();
    }

    @Override
    protected void paintComponent(final Graphics g) {
        Graphics2D g2 = Look.smooth(g);
        g2.setColor(Look.background());
        g2.fillRect(0, 0, getWidth(), getHeight());

        FontMetrics metrics = g2.getFontMetrics(getFont());
        int length = metrics.stringWidth(TEXT) + Look.scale(20);
        if (this.active || this.hovered) {
            g2.setColor(Look.highlight());
            g2.fillRect(0, 0, getWidth(), length);
        }
        g2.setColor(Look.foreground());
        if (this.marked) {
            int size = Look.scale(6);
            g2.fillOval((getWidth() - size) / 2, length + Look.scale(4), size, size);
        }
        g2.setFont(getFont());
        g2.translate((getWidth() - metrics.getHeight()) / 2 + metrics.getDescent(), Look.scale(10));
        g2.rotate(Math.PI / 2);
        g2.drawString(TEXT, 0, 0);
        g2.dispose();
    }
}
