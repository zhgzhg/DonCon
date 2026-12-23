package com.github.zhgzhg.doncon.terminal;

import com.jediterm.terminal.SubstringFinder.FindResult;
import processing.app.Theme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.util.function.Supplier;

/**
 * A flat scroll bar in the terminal's colors, which also marks where the searched text is.
 */
final class SlimScrollBarUI extends BasicScrollBarUI {
    private static final Color FOUND = new Color(0xF1B500);

    private final Supplier<FindResult> findResult;

    SlimScrollBarUI(final Supplier<FindResult> findResult) {
        this.findResult = findResult;
    }

    @Override
    public Dimension getPreferredSize(final JComponent c) {
        return new Dimension(Theme.scale(10), Theme.scale(48));
    }

    @Override
    protected JButton createDecreaseButton(final int orientation) {
        return noButton();
    }

    @Override
    protected JButton createIncreaseButton(final int orientation) {
        return noButton();
    }

    private static JButton noButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        button.setMinimumSize(new Dimension(0, 0));
        button.setMaximumSize(new Dimension(0, 0));
        return button;
    }

    @Override
    protected void paintTrack(final Graphics g, final JComponent c, final Rectangle track) {
        g.setColor(Preferences.colorScheme().awtBackground());
        g.fillRect(track.x, track.y, track.width, track.height);

        FindResult found = this.findResult.get();
        int lines = this.scrollbar.getMaximum() - this.scrollbar.getMinimum();
        if (found == null || lines <= 0) return;
        g.setColor(FOUND);
        for (FindResult.FindItem item : found.getItems()) {
            int line = item.getStart().y - this.scrollbar.getMinimum();
            g.fillRect(track.x, track.y + (int) ((long) track.height * line / lines), track.width, Math.max(2, track.height / lines));
        }
    }

    @Override
    protected void paintThumb(final Graphics g, final JComponent c, final Rectangle thumb) {
        if (this.scrollbar.getVisibleAmount() >= this.scrollbar.getMaximum() - this.scrollbar.getMinimum()) return; // all is shown

        Color text = Preferences.colorScheme().awtForeground();
        g.setColor(new Color(text.getRed(), text.getGreen(), text.getBlue(), isDragging || isThumbRollover() ? 150 : 80));
        g.fillRect(thumb.x + thumb.width / 4, thumb.y, thumb.width - thumb.width / 4, thumb.height);
    }
}
