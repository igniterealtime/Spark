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
package org.jivesoftware.spark.ui.transctipt;

import javax.swing.Icon;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

/**
 * Shows the delivery status of a sent message: a clock while it is being sent, then check marks: one when sent, two
 * when delivered, and two in an accent color when displayed. A message that failed shows an exclamation mark in the
 * error color of the look and feel. The icon reads the status of its message whenever it is painted, so that a status change only
 * needs a repaint of the transcript, not a change of its document.
 */
public final class DeliveryStatusIcon implements Icon {

    private final DeliveryStatus.Tracked message;
    private final Color mutedColor;
    private final Color accentColor;
    private final int height;

    /**
     * Creates an icon for the given message. Layouts can add it to a document as is: the transcript window repaints
     * itself when the status changes (see {@link TranscriptWindow#setDeliveryStatus(String, DeliveryStatus)}).
     *
     * @param message the message whose status is shown.
     * @param mutedColor the color of the clock and the check marks of a message that is not displayed yet.
     * @param accentColor the color of the check marks of a message that was displayed.
     * @param height the height of the icon, typically related to the font size of the transcript.
     */
    public DeliveryStatusIcon(MessageEntry message, Color mutedColor, Color accentColor, int height) {
        this.message = message;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.height = height;
    }

    /**
     * Get a description of the status shown, for use as a tooltip, or null if nothing is shown.
     */
    public String getDescription() {
        return message.getDeliveryStatus().getDescription();
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        DeliveryStatus status = message.getDeliveryStatus();
        if (status == DeliveryStatus.NONE) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(status == DeliveryStatus.DISPLAYED ? accentColor : mutedColor);
            g2.setStroke(new BasicStroke(Math.max(1.2f, height / 9f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (status == DeliveryStatus.PENDING) {
                drawClock(g2, x, y);
                return;
            }
            if (status == DeliveryStatus.FAILED) {
                Color error = UIManager.getColor("Error.foreground");
                g2.setColor(error != null ? error : Color.RED);
                drawExclamation(g2, x, y);
                return;
            }
            g2.draw(checkMark(x, y));
            if (status != DeliveryStatus.SENT) {
                g2.draw(checkMark(x + height * 0.4, y));
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * Draws a small clock, the sign of a message that has not left this client yet, with its left edge at the given
     * position.
     */
    private void drawClock(Graphics2D g2, double x, double y) {
        double d = height * 0.7;
        double cx = x + 1 + d / 2;
        double cy = y + height * 0.55;
        g2.draw(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
        Path2D hands = new Path2D.Double();
        hands.moveTo(cx, cy - d * 0.3);
        hands.lineTo(cx, cy);
        hands.lineTo(cx + d * 0.22, cy);
        g2.draw(hands);
    }

    /**
     * Draws an exclamation mark in a circle, the sign of a message that failed, with its left edge at the given position.
     */
    private void drawExclamation(Graphics2D g2, double x, double y) {
        double d = height * 0.8;
        double cx = x + 1 + d / 2;
        double cy = y + height * 0.5;
        g2.draw(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
        g2.draw(new Line2D.Double(cx, cy - d * 0.25, cx, cy + d * 0.05));
        g2.draw(new Line2D.Double(cx, cy + d * 0.25, cx, cy + d * 0.25));
    }

    /**
     * Creates the shape of one check mark, with its left edge at the given position.
     */
    private Path2D checkMark(double x, double y) {
        double w = height * 0.75;
        Path2D path = new Path2D.Double();
        path.moveTo(x + 1, y + height * 0.55);
        path.lineTo(x + w * 0.35, y + height * 0.85);
        path.lineTo(x + w, y + height * 0.25);
        return path;
    }

    @Override
    public int getIconWidth() {
        return (int) Math.ceil(height * 1.2) + 2;
    }

    @Override
    public int getIconHeight() {
        return height;
    }
}
