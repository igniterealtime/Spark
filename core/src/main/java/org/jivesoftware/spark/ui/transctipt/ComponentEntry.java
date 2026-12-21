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

import org.jivesoftware.spark.ui.ChatArea;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.Component;
import java.time.ZonedDateTime;

/**
 * An entry that shows a Swing component, such as a file transfer, a call or an invitation. Keeping the component as
 * an entry lets the transcript window add it again whenever it lays out its entries anew, so that it is not lost.
 */
class ComponentEntry extends TranscriptWindowEntry {

    private final Component component;

    /**
     * Creates an entry for a component.
     *
     * @param timestamp the time at which the component was added.
     * @param component the component to show.
     */
    ComponentEntry(ZonedDateTime timestamp, Component component) {
        super(timestamp);
        this.component = component;
    }

    /**
     * Adds the component on a line of its own. Both layouts show components this way.
     */
    @Override
    protected void addTo(ChatArea chatArea) throws BadLocationException {
        MutableAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setComponent(style, component);
        Document doc = chatArea.getDocument();
        doc.insertString(doc.getLength(), "ignored text", style);
        doc.insertString(doc.getLength(), "\n", null);
    }
}
