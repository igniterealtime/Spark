/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.spark.plugin.jingle;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.Insets;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import javax.swing.Icon;
import javax.swing.JButton;

import static org.jivesoftware.spark.plugin.jingle.JingleRes.*;
import static org.jivesoftware.spark.util.GraphicUtils.DEFAULT_CURSOR;
import static org.jivesoftware.spark.util.GraphicUtils.HAND_CURSOR;

public class CallPanelButton extends JButton implements MouseListener {
    private final Icon normalIcon;
    private final Icon hoverIcon;
    private final Icon downIcon;
    private final Image backgroundImage;
    private final String text;

    private boolean selected;

    public CallPanelButton(Image image, String text) {
        super();
        this.text = text;

        normalIcon = CALLPANEL_BIG_BUTTON;
        hoverIcon = CALLPANEL_BIG_BUTTON_HOVER;
        downIcon = CALLPANEL_BIG_BUTTON_DOWN;
        backgroundImage = image;

        setIcon(normalIcon);
        decorate();
        addMouseListener(this);
        setDisabledIcon(normalIcon);
    }

    /**
     * Decorates the button with the appropriate UI configurations.
     */
    private void decorate() {
        setBorderPainted(false);
        setOpaque(true);

        setContentAreaFilled(false);
        setMargin(new Insets(0, 0, 0, 0));
    }


    @Override
    public void mouseClicked(MouseEvent e) {
    }

    @Override
    public void mousePressed(MouseEvent e) {
        setIcon(downIcon);
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (!selected) {
            setIcon(normalIcon);
        }
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        if (!selected) {
            setIcon(hoverIcon);
        }
        setCursor(HAND_CURSOR);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        if (!selected) {
            setIcon(normalIcon);
        }
        setCursor(DEFAULT_CURSOR);
    }

    public void setButtonSelected(boolean selected) {
        this.selected = selected;
        if (selected) {
            setIcon(downIcon);
        } else {
            setIcon(normalIcon);
        }
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        int width = getWidth();
        int height = getHeight();

        int x = (width - backgroundImage.getWidth(null)) / 2;
        int y = (height - backgroundImage.getHeight(null)) / 2;
        g.drawImage(backgroundImage, x, y - 5, null);

        if (isEnabled()) {
            g.setColor(Color.black);
        } else {
            g.setColor(Color.lightGray);
        }
        g.setFont(new Font("Dialog", Font.PLAIN, 11));

        int stringWidth = g.getFontMetrics().stringWidth(text);
        x = (width - stringWidth) / 2;
        y = height - 12;
        g.drawString(text, x, y);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            removeMouseListener(this);
        } else {
            addMouseListener(this);
        }
    }
}
