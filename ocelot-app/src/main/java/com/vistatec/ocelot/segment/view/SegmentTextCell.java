/*
 * Copyright (C) 2013-2015, VistaTEC or third-party contributors as indicated
 * by the @author tags or express copyright attribution statements applied by
 * the authors. All third-party contributions are distributed under license by
 * VistaTEC.
 *
 * This file is part of Ocelot.
 *
 * Ocelot is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Ocelot is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, write to:
 *
 *     Free Software Foundation, Inc.
 *     51 Franklin Street, Fifth Floor
 *     Boston, MA 02110-1301
 *     USA
 *
 * Also, see the full LGPL text here: <http://www.gnu.org/copyleft/lesser.html>
 */
package com.vistatec.ocelot.segment.view;

import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;

import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.segment.model.CodeAtom;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SegmentVariant;

/**
 * Representation of source/target segment text in segment table view. Handles
 * the style of the text with Inline tags and the link between the editor
 * behavior and the underlying data structure.
 * 
 * This class is for drawing only; see SegmentTextEditor cell for editing
 * functionality.
 */
public class SegmentTextCell extends JTextPane {
    private static final long serialVersionUID = 1L;

    private static Logger LOG = LoggerFactory.getLogger(SegmentTextCell.class);
    public static final String tagStyle = "tag", regularStyle = "regular",
            insertStyle = "insert", deleteStyle = "delete", enrichedStyle = "enriched", highlightStyle="highlight", currHighlightStyle="currHighlight";
    protected int row = -1;
    protected SegmentVariant v;
    protected boolean raw;
    
    protected static StyleContext newStyles() {
        StyleContext styles = new StyleContext();
        Style style = StyleContext.getDefaultStyleContext().getStyle(StyleContext.DEFAULT_STYLE);
        Style regular = styles.addStyle(regularStyle, style);

        Style s = styles.addStyle(tagStyle, regular);
        StyleConstants.setBackground(s, Color.LIGHT_GRAY);

        Style insert = styles.addStyle(insertStyle, s);
        StyleConstants.setForeground(insert, Color.BLUE);
        StyleConstants.setUnderline(insert, true);

        Style delete = styles.addStyle(deleteStyle, insert);
        StyleConstants.setForeground(delete, Color.RED);
        StyleConstants.setStrikeThrough(delete, true);
        StyleConstants.setUnderline(delete, false);
        
        Style highlight = styles.addStyle(highlightStyle, regular);
        StyleConstants.setBackground(highlight, Color.yellow);
        
        Style currHighlight = styles.addStyle(currHighlightStyle, regular);
        StyleConstants.setBackground(currHighlight, Color.green);
        return styles;
    }

    /**
     * Create a dummy cell for the purposes of cell sizing.  This cell
     * doesn't contain the style information and isn't linked to any of
     * the control logic.
     * @return dummy cell
     */
    public static SegmentTextCell createDummyCell() {
        return new SegmentTextCell();
    }

    /**
     * Create an empty cell for the purpose of holding live content. This
     * cell contains style information and is linked to the document.
     * @return real cell
     */
    public static SegmentTextCell createCell() {
        return new SegmentTextCell(newStyles());
    }

    /**
     * Create an empty cell holding the specified content. This
     * cell contains style information and is linked to the document.
     * @param v
     * @param raw
     * @param isBidi whether the cell contains bidi content
     * @return
     */
    public static SegmentTextCell createCell(int row, SegmentVariant v, boolean raw, boolean isBidi) {
        return new SegmentTextCell(row, v, raw, isBidi);
    }

    /** The styles of a cell made with them, for {@link #startOver()}. */
    private StyleContext styles;

    private SegmentTextCell(StyleContext styleContext) {
        super(new DefaultStyledDocument(styleContext));
        this.styles = styleContext;
    }

    /**
     * Gives the cell a new, empty document with the same styles, for a
     * renderer that fills one cell again for every table cell. Emptying and
     * refilling the same document gets slower as it goes: each piece of
     * styled text leaves a position mark that's only dropped once garbage
     * collected, and every removal scans them all.
     */
    public void startOver() {
        if (styles != null) {
            setStyledDocument(new DefaultStyledDocument(styles));
        }
    }

    protected SegmentTextCell() {
        super();
    }

    private SegmentTextCell(int row, SegmentVariant v, boolean raw, boolean isBidi) {
        this(newStyles());
        setVariant(row, v, raw);
        setBidi(isBidi);
    }

    public void setBidi(boolean isBidi) {
        if (isBidi) {
            setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        }
    }

    public final void setDisplayCategories() {
        Style style = StyleContext.getDefaultStyleContext().getStyle(StyleContext.DEFAULT_STYLE);
        StyledDocument styleDoc = this.getStyledDocument();
        Style regular = styleDoc.addStyle(regularStyle, style);

        Style highlight = styleDoc.addStyle(highlightStyle, regular);
        StyleConstants.setBackground(highlight, Color.yellow);
        
        Style currHighlight = styleDoc.addStyle(currHighlightStyle, regular);
        StyleConstants.setBackground(currHighlight, Color.green);
        
        Style s = styleDoc.addStyle(tagStyle, regular);
        StyleConstants.setBackground(s, Color.LIGHT_GRAY);

        Style insert = styleDoc.addStyle(insertStyle, s);
        StyleConstants.setForeground(insert, Color.BLUE);
        StyleConstants.setUnderline(insert, true);

        Style delete = styleDoc.addStyle(deleteStyle, insert);
        StyleConstants.setForeground(delete, Color.RED);
        StyleConstants.setStrikeThrough(delete, true);
        StyleConstants.setUnderline(delete, false);
        
        Style enriched = styleDoc.addStyle(enrichedStyle, regular);
        StyleConstants.setForeground(enriched, Color.BLUE);
        StyleConstants.setUnderline(enriched, true);
        
    }

    public void setTextPane(List<String> styledText) {
        StyledDocument doc = this.getStyledDocument();
        try {
            doc.remove(0, doc.getLength());
            for (int i = 0; i < styledText.size(); i += 2) {
                doc.insertString(doc.getLength(), styledText.get(i),
                        doc.getStyle(styledText.get(i + 1)));
            }
        } catch (BadLocationException ex) {
            LOG.error("Error rendering text", ex);
        }
    }

    public SegmentVariant getVariant() {
        return this.v;
    }

    /** A display preference for every cell, so it's global. */
    private static volatile boolean showWhitespace;

    private static final Color WHITESPACE_COLOR = new Color(70, 130, 180, 170);

    public static boolean isShowWhitespace() {
        return showWhitespace;
    }

    /** Whether cells mark whitespace. Repaint them after changing it. */
    public static void setShowWhitespace(boolean show) {
        showWhitespace = show;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (showWhitespace) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                paintWhitespace(g2);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Marks whitespace over the text, which is left as it is: a dot for a
     * space, a circle for other spaces (no-break, ideographic, ...), an arrow
     * for a tab and a pilcrow for a line break.
     */
    private void paintWhitespace(Graphics2D g) {
        String text;
        try {
            text = getDocument().getText(0, getDocument().getLength());
        } catch (BadLocationException e) {
            return;
        }
        Rectangle clip = g.getClipBounds();
        g.setColor(WHITESPACE_COLOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        FontMetrics fm = getFontMetrics(getFont());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            WhitespaceMark mark = WhitespaceMark.of(c);
            if (mark == null) {
                continue;
            }
            try {
                Rectangle2D r = modelToView2D(i);
                if (r == null || (clip != null && !clip.intersects(r.getX() - 20, r.getY(), 40, r.getHeight()))) {
                    continue;
                }
                double x = r.getX(), w = fm.charWidth(' ');
                Rectangle2D next = i + 1 <= text.length() ? modelToView2D(i + 1) : null;
                if (mark != WhitespaceMark.LINE_BREAK && next != null
                        && Math.abs(next.getY() - r.getY()) < 1 && next.getX() != r.getX()) {
                    // Right to left text runs the other way.
                    x = Math.min(r.getX(), next.getX());
                    w = Math.abs(next.getX() - r.getX());
                }
                double cy = r.getY() + r.getHeight() / 2;
                double cx = x + w / 2;
                switch (mark) {
                case SPACE -> {
                    double d = Math.max(2, fm.getHeight() / 7.0);
                    g.fill(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
                }
                case OTHER_SPACE -> {
                    double d = Math.max(4, fm.getHeight() / 4.0);
                    g.draw(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
                }
                case TAB -> {
                    double x0 = x + 2, x1 = Math.max(x + 6, x + w - 2), h = Math.max(2, fm.getHeight() / 6.0);
                    g.draw(new Line2D.Double(x0, cy, x1, cy));
                    g.draw(new Line2D.Double(x1 - h, cy - h, x1, cy));
                    g.draw(new Line2D.Double(x1 - h, cy + h, x1, cy));
                }
                case LINE_BREAK -> g.drawString("\u00B6", (float) (r.getX() + 1),
                        (float) (r.getY() + r.getHeight() - fm.getDescent()));
                }
            } catch (BadLocationException e) {
                return;
            }
        }
    }

    enum WhitespaceMark {
        SPACE, OTHER_SPACE, TAB, LINE_BREAK;

        static WhitespaceMark of(char c) {
            if (c == ' ') {
                return SPACE;
            } else if (c == '\t') {
                return TAB;
            } else if (c == '\n' || c == '\r' || c == '\u2028' || c == '\u2029') {
                return LINE_BREAK;
            } else if (Character.isSpaceChar(c)) {
                return OTHER_SPACE;
            }
            return null;
        }
    }

    public void setVariant(int row, SegmentVariant v, boolean raw) {
        this.row = row;
        this.v = v;
        this.raw = raw;
        syncModelToView();
    }

    protected void syncModelToView() {
        if (v != null) {
            setTextPane(v.getStyleData(raw));
        } else {
            setTextPane(Collections.<String> emptyList());
        }
    }

    public void setTargetDiff(List<String> targetDiff) {
        setTextPane(targetDiff);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        String text = getToolTipText(event.getPoint());
        return text == null ? super.getToolTipText(event) : text;
    }

    String getToolTipText(Point p) {
        return getToolTipText(viewToModel(p));
    }

    String getToolTipText(int offset) {
        if (v != null && v.containsTag(offset, 0)) {
            SegmentAtom atom = v.getAtomAt(offset);
            if (atom instanceof CodeAtom) {
                return ((CodeAtom) atom).getVerboseData();
            }
        }
        return null;
    }
}
