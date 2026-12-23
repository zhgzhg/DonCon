package com.github.zhgzhg.doncon.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * A text button that doesn't take the focus away from the terminal.
 */
final class LinkButton extends JLabel {
    LinkButton(final String text, final Runnable action) {
        super(text);
        setFont(Look.font());
        setForeground(Look.foreground());
        setBorder(BorderFactory.createEmptyBorder(Look.scale(2), 0, Look.scale(2), Look.scale(14)));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(final MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && contains(e.getPoint())) action.run();
            }
        });
    }

    @Override
    protected void paintComponent(final Graphics g) {
        super.paintComponent(g);
        int y = getInsets().top + getFontMetrics(getFont()).getAscent() + Look.scale(2);
        g.setColor(getForeground());
        g.fillRect(0, y, getWidth() - getInsets().right, Math.max(1, Look.scale(1)));
    }
}
