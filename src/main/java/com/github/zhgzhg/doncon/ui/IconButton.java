package com.github.zhgzhg.doncon.ui;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

/**
 * A small flat button that doesn't take the focus away from the terminal.
 */
final class IconButton extends JComponent {
    enum Icon {
        PLUS(new double[][] { { .5, .2, .5, .8 }, { .2, .5, .8, .5 } }),
        DOWN(new double[][] { { .25, .4, .5, .65, .75, .4 } }),
        HIDE(new double[][] { { .2, .5, .8, .5 } }),
        CLOSE(new double[][] { { .3, .3, .7, .7 }, { .3, .7, .7, .3 } });

        private final double[][] lines;

        Icon(final double[][] lines) {
            this.lines = lines;
        }
    }

    private final Icon icon;
    private boolean hovered;

    IconButton(final Icon icon, final String toolTip, final Runnable action) {
        this.icon = icon;
        int size = Look.scale(icon == Icon.CLOSE ? 14 : 22);
        setPreferredSize(new Dimension(size, size));
        setToolTipText(toolTip);
        setFocusable(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(final MouseEvent e) {
                setHovered(true);
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                setHovered(false);
            }

            @Override
            public void mouseClicked(final MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) action.run();
            }
        });
    }

    private void setHovered(final boolean hovered) {
        this.hovered = hovered;
        repaint();
    }

    @Override
    protected void paintComponent(final Graphics g) {
        Graphics2D g2 = Look.smooth(g);
        int size = Math.min(getWidth(), getHeight());
        g2.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
        if (this.hovered) {
            g2.setColor(Look.highlight());
            g2.fillRoundRect(0, 0, size, size, size / 4, size / 4);
        }
        g2.setColor(this.hovered ? Look.foreground() : getForeground());
        g2.setStroke(new BasicStroke(Math.max(1f, Look.scale(15) / 10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (double[] line : this.icon.lines) {
            Path2D path = new Path2D.Double();
            path.moveTo(line[0] * size, line[1] * size);
            for (int i = 2; i < line.length; i += 2) {
                path.lineTo(line[i] * size, line[i + 1] * size);
            }
            g2.draw(path);
        }
        g2.dispose();
    }
}
