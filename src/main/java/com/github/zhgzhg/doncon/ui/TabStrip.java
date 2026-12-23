package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.Preferences;

import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * The titles of the open terminals. They shrink when there's not enough space for all of them.
 */
final class TabStrip extends JComponent {
    private Tab selected;

    TabStrip() {
        setLayout(null);
    }

    Tab addTab(final String title, final Runnable onSelect, final Runnable onClose) {
        Tab tab = new Tab(title, onSelect, onClose);
        add(tab);
        revalidate();
        return tab;
    }

    void removeTab(final Tab tab) {
        remove(tab);
        if (this.selected == tab) this.selected = null;
        revalidate();
        repaint();
    }

    void select(final Tab tab) {
        this.selected = tab;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(0, Look.scale(28));
    }

    @Override
    public void doLayout() {
        int count = getComponentCount();
        if (count == 0) return;

        int width = Math.min(Look.scale(170), getWidth() / count);
        for (int i = 0; i < count; ++i) {
            getComponent(i).setBounds(i * width, 0, width, getHeight());
        }
    }

    final class Tab extends JComponent {
        private final IconButton close;
        private String title;

        private Tab(final String title, final Runnable onSelect, final Runnable onClose) {
            setLayout(null);
            setFont(Look.font());
            setFocusable(false);
            this.close = new IconButton(IconButton.Icon.CLOSE, "Close this terminal, along with the programs in it", onClose);
            add(this.close);
            setTitle(title);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent e) {
                    if (SwingUtilities.isMiddleMouseButton(e)) onClose.run();
                    else onSelect.run();
                }
            });
        }

        void setTitle(final String title) {
            this.title = title;
            setToolTipText(title);
            repaint();
        }

        String title() {
            return this.title;
        }

        /**
         * The program in the terminal sets the title. As HTML it could make the IDE load things from the network.
         */
        @Override
        public JToolTip createToolTip() {
            JToolTip toolTip = super.createToolTip();
            toolTip.putClientProperty("html.disable", Boolean.TRUE);
            return toolTip;
        }

        @Override
        public void doLayout() {
            Dimension size = this.close.getPreferredSize();
            this.close.setVisible(getWidth() > size.width * 3);
            this.close.setBounds(getWidth() - size.width - Look.scale(5), (getHeight() - size.height) / 2, size.width, size.height);
        }

        @Override
        protected void paintComponent(final Graphics g) {
            boolean isSelected = TabStrip.this.selected == this;
            Graphics2D g2 = Look.smooth(g);
            if (isSelected) {
                g2.setColor(Preferences.colorScheme().awtBackground());
                g2.fillRect(0, Look.scale(3), getWidth() - 1, getHeight());
                g2.setColor(Look.highlight());
                g2.fillRect(0, Look.scale(3), getWidth() - 1, Look.scale(2));
            }
            java.awt.Color text = isSelected ? Preferences.colorScheme().awtForeground() : Look.foreground();
            this.close.setForeground(text);
            g2.setColor(text);
            g2.setFont(getFont());
            FontMetrics metrics = g2.getFontMetrics();
            int start = Look.scale(8);
            int end = this.close.isVisible() ? this.close.getX() - Look.scale(3) : getWidth() - Look.scale(3);
            g2.drawString(shorten(this.title, metrics, end - start), start,
                    Look.scale(2) + (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
            g2.dispose();
        }
    }

    static String shorten(final String text, final FontMetrics metrics, final int width) {
        if (metrics.stringWidth(text) <= width) return text;

        String ellipsis = "...";
        int length = text.length();
        while (length > 0 && metrics.stringWidth(text.substring(0, length)) + metrics.stringWidth(ellipsis) > width) {
            --length;
        }
        return length > 0 ? text.substring(0, length) + ellipsis : "";
    }
}
