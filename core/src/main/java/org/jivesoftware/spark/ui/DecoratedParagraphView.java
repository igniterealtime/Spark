/*
 * Copyright (C) 2026 Ignite Realtime Foundation. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jivesoftware.spark.ui;

import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.ParagraphView;
import javax.swing.text.StyleConstants;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Shape;

/**
 * A paragraph view that, depending on paragraph attributes, fills the full width of the paragraph with a background
 * color and draws vertical bars in its left indent (as used for quotations). A paragraph without these attributes is
 * drawn exactly like a plain {@link ParagraphView}.
 */
public class DecoratedParagraphView extends ParagraphView {

    /**
     * Paragraph attribute holding the {@link Color} to fill the paragraph with, excluding the space above and below it.
     */
    public static final Object BACKGROUND = new Key("spark.paragraph.background");

    /**
     * Paragraph attribute holding the {@link Color} of the bars drawn in the left indent.
     */
    public static final Object BAR_COLOR = new Key("spark.paragraph.barColor");

    /**
     * Paragraph attribute holding the number ({@link Integer}) of bars to draw in the left indent.
     */
    public static final Object BAR_COUNT = new Key("spark.paragraph.barCount");

    /**
     * Horizontal distance between the start of two bars. Paragraphs with bars should have a left indent of at least
     * this distance times the number of bars.
     */
    public static final int BAR_SPACING = 10;

    private static final int BAR_WIDTH = 3;

    public DecoratedParagraphView(Element elem) {
        super(elem);
    }

    @Override
    public void paint(Graphics g, Shape allocation) {
        AttributeSet attrs = getAttributes();
        Rectangle r = allocation instanceof Rectangle ? (Rectangle) allocation : allocation.getBounds();
        int top = r.y + (int) StyleConstants.getSpaceAbove(attrs);
        int height = r.height - (int) StyleConstants.getSpaceAbove(attrs) - (int) StyleConstants.getSpaceBelow(attrs);
        Object background = attrs.getAttribute(BACKGROUND);
        if (background instanceof Color) {
            g.setColor((Color) background);
            g.fillRect(r.x, top, r.width, height);
        }
        Object barColor = attrs.getAttribute(BAR_COLOR);
        Object barCount = attrs.getAttribute(BAR_COUNT);
        if (barColor instanceof Color && barCount instanceof Integer) {
            g.setColor((Color) barColor);
            for (int i = 0; i < (Integer) barCount; i++) {
                g.fillRect(r.x + i * BAR_SPACING, top, BAR_WIDTH, height);
            }
        }
        super.paint(g, allocation);
    }

    /**
     * Key of a paragraph attribute that is specific to this view.
     */
    private static final class Key {
        private final String name;

        private Key(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
