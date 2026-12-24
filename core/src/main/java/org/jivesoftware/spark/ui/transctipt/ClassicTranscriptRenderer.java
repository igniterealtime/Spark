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

import org.jivesoftware.resource.Res;
import org.jivesoftware.spark.ui.ChatArea;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.Color;

/**
 * The classic layout of conversations, and the default one: every message on its own line, as
 * <tt>(10:03) Guus: Hello everyone!</tt>, and every notification as <tt>(10:04) Bob has joined the room</tt>.
 */
final class ClassicTranscriptRenderer implements TranscriptRenderer {

    static final ClassicTranscriptRenderer INSTANCE = new ClassicTranscriptRenderer();

    /**
     * The color of actions (<tt>/me waves</tt>), which this layout shows as a line of their own: <tt>(10:03) Guus waves</tt>.
     */
    private static final Color ACTION_COLOR = Color.MAGENTA;

    private ClassicTranscriptRenderer() {
    }

    @Override
    public String getId() {
        return "classic";
    }

    @Override
    public String getDisplayName() {
        return Res.getString("transcript.style.classic");
    }

    @Override
    public void render(TranscriptWindow window, TranscriptWindowEntry entry, TranscriptWindowEntry previous) throws BadLocationException {
        Class<?> type = entry.getClass();
        if (type == MessageEntry.class) {
            renderMessage(window, (MessageEntry) entry);
        } else if (type == CustomTextEntry.class) {
            renderNotice(window, (CustomTextEntry) entry);
        } else if (type == StartOfDayEntry.class) {
            renderDay(window, (StartOfDayEntry) entry);
        } else {
            // Horizontal lines, and entries from plugins (including subclasses of the above), lay themselves out.
            entry.addInOwnLayout(window);
        }
    }

    /**
     * Adds a message as one line that starts with the time and the name of the sender. An action shows as a magenta
     * line of its own, with the name of the sender in place of <tt>/me</tt>.
     */
    void renderMessage(ChatArea chatArea, MessageEntry entry) throws BadLocationException {
        if (entry.isAction()) {
            renderAction(chatArea, entry);
            return;
        }
        MutableAttributeSet messageStyle = entry.getMessageStyle();
        Document doc = chatArea.getDocument();
        doc.insertString(doc.getLength(), entry.getFormattedTimestamp() + entry.prefix + ": ", entry.getPrefixStyle());
        // Special style used on the directives themselves.
        MutableAttributeSet directiveStyle = entry.applyMessageStyle('K', messageStyle);
        for (MessageEntry.Block block : entry.asBlocks(entry.message)) {
            if (block.isPreformattedCodeBlock()) {
                MutableAttributeSet codeStyle = entry.applyMessageStyle('`', messageStyle);
                for (String line : block.lines) {
                    boolean isFence = line.trim().startsWith("```");
                    doc.insertString(doc.getLength(), line, isFence ? directiveStyle : codeStyle);
                }
            } else {
                // For now, quotes are not visually differentiated from non-quotes.
                for (String line : block.lines) {
                    entry.insertSpans(chatArea, line, messageStyle);
                }
            }
            doc.insertString(doc.getLength(), "\n", messageStyle);
        }
        // Enabling the 'setCaretPosition' line below causes Spark to freeze (often, not always) when trying to print the subject of a chatroom that's just being loaded.
        // chatArea.setCaretPosition( doc.getLength() );
    }

    /**
     * Adds a notification as one line that starts with the time.
     */
    /**
     * Adds an action as one magenta line: the time, the name of the sender in place of <tt>/me</tt>, and the action, with
     * its inline styling and the highlight of the message, if any.
     */
    private void renderAction(ChatArea chatArea, MessageEntry entry) throws BadLocationException {
        MutableAttributeSet style = entry.getMessageStyle();
        StyleConstants.setForeground(style, ACTION_COLOR);
        Document doc = chatArea.getDocument();
        doc.insertString(doc.getLength(), entry.getFormattedTimestamp() + entry.prefix + " ", style);
        // One line at a time, as for other messages, so that styling never spans lines.
        String[] lines = entry.getActionText().split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                doc.insertString(doc.getLength(), "\n", style);
            }
            entry.insertSpans(chatArea, lines[i], style);
        }
        doc.insertString(doc.getLength(), "\n", style);
    }

    void renderNotice(ChatArea chatArea, CustomTextEntry entry) throws BadLocationException {
        Document doc = chatArea.getDocument();
        doc.insertString(doc.getLength(), entry.getFormattedTimestamp() + entry.getMessage() + "\n", entry.getStyle());
    }

    /**
     * Adds the name of a new day as a bold, underlined line.
     */
    void renderDay(ChatArea chatArea, StartOfDayEntry entry) throws BadLocationException {
        MutableAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, "Dialog");
        StyleConstants.setFontSize(style, SettingsManager.getLocalPreferences().getChatRoomFontSize());
        StyleConstants.setBold(style, true);
        StyleConstants.setUnderline(style, true);
        StyleConstants.setForeground(style, Color.BLACK);
        Document doc = chatArea.getDocument();
        doc.insertString(doc.getLength(), entry.getFormattedDate() + '\n', style);
    }
}
