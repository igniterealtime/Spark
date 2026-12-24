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
import org.jivesoftware.spark.ui.DecoratedParagraphView;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import javax.swing.UIManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;

/**
 * A layout of conversations that groups messages by sender.
 *
 * Consecutive messages of one sender are grouped under a header that holds the sender's name and the time of the first
 * message. Quotations get a bar in the margin, code blocks a shaded background, and notifications and day changes are
 * centered and muted. Everything is added to the document of the {@link TranscriptWindow}, so that selecting, copying
 * and printing keep working as they do in the classic layout.
 */
final class GroupedTranscriptRenderer implements TranscriptRenderer {

    static final GroupedTranscriptRenderer INSTANCE = new GroupedTranscriptRenderer();

    /**
     * Messages of one sender are grouped under one header when each follows the previous one within this period.
     */
    static final Duration GROUPING_PERIOD = Duration.ofMinutes(5);

    private static final int GROUP_SPACING = 8;
    private static final int NOTICE_SPACING = 4;
    private static final int CODE_PADDING = 6;

    private GroupedTranscriptRenderer() {
    }

    @Override
    public String getId() {
        return "grouped";
    }

    @Override
    public String getDisplayName() {
        return Res.getString("transcript.style.grouped");
    }

    @Override
    public void render(TranscriptWindow window, TranscriptWindowEntry entry, TranscriptWindowEntry previous) throws BadLocationException {
        StyledDocument doc = window.getStyledDocument();
        // Content added by others does not always end its paragraph; never append to it.
        if (doc.getLength() > 0 && !"\n".equals(doc.getText(doc.getLength() - 1, 1))) {
            doc.insertString(doc.getLength(), "\n", null);
        }
        Class<?> type = entry.getClass();
        if (type == MessageEntry.class) {
            renderMessage(window, (MessageEntry) entry, previous);
        } else if (type == CustomTextEntry.class) {
            renderNotice(window, (CustomTextEntry) entry);
        } else if (type == StartOfDayEntry.class) {
            renderDay(window, (StartOfDayEntry) entry);
        } else {
            // Horizontal lines, and entries from plugins (including subclasses of the above), lay themselves out.
            entry.addInOwnLayout(window);
        }
        // The empty paragraph at the end of the document copies the attributes of the one before it. Reset them, so
        // that neither a stray bar or background is drawn, nor content added by others inherits them.
        doc.setParagraphAttributes(doc.getLength(), 0, paragraphStyle(doc), true);
    }

    /**
     * Checks whether a message continues the group of the message before it: same sender, sent at most the
     * {@link #GROUPING_PERIOD} after the first message of that group, so that the time in its header stays close to
     * that of each message in it. Only a message that this layout drew in a group can be continued: a subclass of
     * {@link MessageEntry} draws itself, and an action that starts no group is shown on a line of its own.
     */
    static boolean isContinuation(MessageEntry entry, TranscriptWindowEntry previous) {
        if (previous == null || previous.getClass() != MessageEntry.class) {
            return false;
        }
        MessageEntry prev = (MessageEntry) previous;
        return prev.groupStart != null
            && prev.prefix.equals(entry.prefix)
            && Objects.equals(prev.prefixColor, entry.prefixColor)
            && isWithinGroupingPeriod(prev.groupStart, entry.getTimestamp());
    }

    /**
     * Checks whether a moment is not before an earlier one, and at most the {@link #GROUPING_PERIOD} after it.
     */
    static boolean isWithinGroupingPeriod(ZonedDateTime earlier, ZonedDateTime later) {
        Duration gap = Duration.between(earlier, later);
        return !gap.isNegative() && gap.compareTo(GROUPING_PERIOD) <= 0;
    }

    /**
     * Adds a message: a header with name and time unless it continues a group, followed by each block of its text. An
     * action that does not continue a group already names its sender, so it gets no header: it is shown on a line of
     * its own, with the time at its end, and starts no group.
     */
    private void renderMessage(TranscriptWindow window, MessageEntry entry, TranscriptWindowEntry previous) throws BadLocationException {
        StyledDocument doc = window.getStyledDocument();
        Color fg = entry.messageColor != null ? entry.messageColor : window.getForeground();
        Color bg = window.getBackground();
        Color highlight = entry.backgroundColor.getAlpha() == 0 ? null : entry.backgroundColor;
        MutableAttributeSet textStyle = entry.getMessageStyle();
        textStyle.removeAttribute(StyleConstants.Background);

        boolean continuation = isContinuation(entry, previous);
        boolean showHeader = !continuation && !entry.isAction();
        if (continuation) {
            entry.groupStart = ((MessageEntry) previous).groupStart;
        } else {
            entry.groupStart = showHeader ? entry.getTimestamp() : null;
        }
        if (showHeader) {
            int start = doc.getLength();
            MutableAttributeSet nameStyle = entry.getPrefixStyle();
            nameStyle.removeAttribute(StyleConstants.Background);
            StyleConstants.setBold(nameStyle, true);
            doc.insertString(start, entry.prefix, nameStyle);
            doc.insertString(doc.getLength(), "  " + entry.getFormattedTime(), smallStyle(textStyle, mix(fg, bg, 0.45f)));
            MutableAttributeSet header = paragraphStyle(doc);
            StyleConstants.setSpaceAbove(header, GROUP_SPACING);
            header.addAttribute(TranscriptWindow.GROUP_START, true);
            setBackground(header, highlight);
            closeParagraph(doc, start, textStyle, header);
        }

        if (entry.isAction()) {
            renderAction(window, entry, textStyle, highlight, continuation ? null : smallStyle(textStyle, mix(fg, bg, 0.45f)));
            if (entry.getDeliveryStatus() != DeliveryStatus.NONE) {
                insertDeliveryStatus(doc, entry, textStyle, mix(fg, bg, 0.45f), accentColor());
            }
            return;
        }
        List<MessageBlock> blocks = MessageBlock.parse(entry.message);
        for (MessageBlock block : blocks) {
            switch (block.getType()) {
                case QUOTE:
                    MutableAttributeSet quoteStyle = new SimpleAttributeSet(textStyle);
                    StyleConstants.setForeground(quoteStyle, mix(fg, bg, 0.3f));
                    MutableAttributeSet quote = paragraphStyle(doc);
                    StyleConstants.setLeftIndent(quote, block.getDepth() * DecoratedParagraphView.BAR_SPACING + 4);
                    quote.addAttribute(DecoratedParagraphView.BAR_COLOR, mix(fg, bg, 0.6f));
                    quote.addAttribute(DecoratedParagraphView.BAR_COUNT, block.getDepth());
                    setBackground(quote, highlight);
                    for (String line : block.getLines()) {
                        int start = doc.getLength();
                        entry.insertSpans(window, line, quoteStyle);
                        closeParagraph(doc, start, textStyle, quote);
                    }
                    break;
                case CODE:
                    // A highlighted message tints its code too, so that the highlight shows even without a header.
                    Color codeBackground = mix(fg, highlight != null ? highlight : bg, highlight != null ? 0.88f : 0.92f);
                    MutableAttributeSet codeStyle = entry.applyMessageStyle('`', textStyle);
                    List<String> lines = block.getLines();
                    for (int i = 0; i < lines.size(); i++) {
                        int start = doc.getLength();
                        doc.insertString(start, lines.get(i), codeStyle);
                        MutableAttributeSet code = paragraphStyle(doc);
                        StyleConstants.setLeftIndent(code, CODE_PADDING);
                        StyleConstants.setRightIndent(code, CODE_PADDING);
                        StyleConstants.setSpaceAbove(code, i == 0 ? 2 : 0);
                        StyleConstants.setSpaceBelow(code, i == lines.size() - 1 ? 2 : 0);
                        code.addAttribute(DecoratedParagraphView.BACKGROUND, codeBackground);
                        closeParagraph(doc, start, codeStyle, code);
                    }
                    break;
                default:
                    MutableAttributeSet text = paragraphStyle(doc);
                    setBackground(text, highlight);
                    for (String line : block.getLines()) {
                        int start = doc.getLength();
                        entry.insertSpans(window, line, textStyle);
                        closeParagraph(doc, start, textStyle, text);
                    }
            }
        }
        if (entry.getDeliveryStatus() != DeliveryStatus.NONE && !blocks.isEmpty()) {
            insertDeliveryStatus(doc, entry, textStyle, mix(fg, bg, 0.45f), accentColor());
        }
    }

    /**
     * Adds an action (<tt>/me waves</tt>) as the sender's own text, as XEP-0245 recommends: an asterisk and the name of
     * the sender, followed by what they do in italics (<tt>* Guus waves</tt>).
     *
     * @param timeStyle the style of the time to show after the action, with the spacing of a new group above it; null
     *                  for an action within a group, which shows neither.
     */
    private static void renderAction(TranscriptWindow window, MessageEntry entry, MutableAttributeSet textStyle, Color highlight, MutableAttributeSet timeStyle) throws BadLocationException {
        StyledDocument doc = window.getStyledDocument();
        MutableAttributeSet actionStyle = new SimpleAttributeSet(textStyle);
        StyleConstants.setItalic(actionStyle, true);
        MutableAttributeSet nameStyle = new SimpleAttributeSet(actionStyle);
        StyleConstants.setForeground(nameStyle, entry.prefixColor);
        MutableAttributeSet text = paragraphStyle(doc);
        setBackground(text, highlight);
        MutableAttributeSet first = new SimpleAttributeSet(text);
        if (timeStyle != null) {
            StyleConstants.setSpaceAbove(first, GROUP_SPACING);
            first.addAttribute(TranscriptWindow.GROUP_START, true);
        }
        String[] lines = entry.getActionText().split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            int start = doc.getLength();
            if (i == 0) {
                doc.insertString(start, "* " + entry.prefix + " ", nameStyle);
            }
            entry.insertSpans(window, lines[i], actionStyle);
            if (timeStyle != null && i == lines.length - 1) {
                doc.insertString(doc.getLength(), "  " + entry.getFormattedTime(), timeStyle);
            }
            closeParagraph(doc, start, textStyle, i == 0 ? first : text);
        }
    }

    /**
     * Adds an icon that shows the delivery status of a sent message to the end of its last line, which is just before
     * the final line break of the document.
     */
    private static void insertDeliveryStatus(StyledDocument doc, MessageEntry entry, MutableAttributeSet textStyle, Color muted, Color accent) throws BadLocationException {
        int height = Math.max(10, SettingsManager.getLocalPreferences().getChatRoomFontSize() - 2);
        MutableAttributeSet iconStyle = new SimpleAttributeSet(textStyle);
        StyleConstants.setIcon(iconStyle, new DeliveryStatusIcon(entry, muted, accent, height));
        int end = doc.getLength() - 1;
        doc.insertString(end, " ", textStyle);
        doc.insertString(end + 1, " ", iconStyle);
    }

    /**
     * Get the accent color of the look and feel, used to make a status stand out, with a blue fallback.
     */
    private static Color accentColor() {
        for (String key : new String[] {"Component.accentColor", "Component.focusColor"}) {
            Color color = UIManager.getColor(key);
            if (color != null) {
                return color;
            }
        }
        return new Color(0x2675BF);
    }

    /**
     * Adds a notification (presence changes, errors, room events) as a centered line, followed by its time.
     */
    private void renderNotice(TranscriptWindow window, CustomTextEntry entry) throws BadLocationException {
        StyledDocument doc = window.getStyledDocument();
        Color fg = entry.getTextColor() != null ? entry.getTextColor() : window.getForeground();
        MutableAttributeSet style = smallStyle(entry.getStyle(), fg);
        int start = doc.getLength();
        doc.insertString(start, entry.getMessage(), style);
        doc.insertString(doc.getLength(), "  " + entry.getFormattedTime(), smallStyle(style, mix(fg, window.getBackground(), 0.45f)));
        MutableAttributeSet notice = paragraphStyle(doc);
        StyleConstants.setAlignment(notice, StyleConstants.ALIGN_CENTER);
        StyleConstants.setSpaceAbove(notice, NOTICE_SPACING);
        StyleConstants.setSpaceBelow(notice, NOTICE_SPACING);
        closeParagraph(doc, start, style, notice);
    }

    /**
     * Adds the name of a new day as a centered, muted heading.
     */
    private void renderDay(TranscriptWindow window, StartOfDayEntry entry) throws BadLocationException {
        StyledDocument doc = window.getStyledDocument();
        MutableAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, "Dialog");
        StyleConstants.setFontSize(style, SettingsManager.getLocalPreferences().getChatRoomFontSize());
        StyleConstants.setBold(style, true);
        StyleConstants.setForeground(style, mix(window.getForeground(), window.getBackground(), 0.45f));
        int start = doc.getLength();
        doc.insertString(start, entry.getFormattedDate(), style);
        MutableAttributeSet day = paragraphStyle(doc);
        StyleConstants.setAlignment(day, StyleConstants.ALIGN_CENTER);
        StyleConstants.setSpaceAbove(day, GROUP_SPACING * 2);
        StyleConstants.setSpaceBelow(day, NOTICE_SPACING);
        closeParagraph(doc, start, style, day);
    }

    /**
     * Creates paragraph attributes that, like the document's default, resolve to its default style.
     */
    private static MutableAttributeSet paragraphStyle(StyledDocument doc) {
        MutableAttributeSet attrs = new SimpleAttributeSet();
        attrs.setResolveParent(doc.getStyle(StyleContext.DEFAULT_STYLE));
        return attrs;
    }

    /**
     * Ends the paragraph that starts at the given offset, and replaces its paragraph attributes.
     */
    private static void closeParagraph(StyledDocument doc, int start, MutableAttributeSet textStyle, MutableAttributeSet paragraph) throws BadLocationException {
        doc.insertString(doc.getLength(), "\n", textStyle);
        doc.setParagraphAttributes(start, doc.getLength() - start - 1, paragraph, true);
    }

    /**
     * Sets the paragraph background, if there is one.
     */
    private static void setBackground(MutableAttributeSet paragraph, Color color) {
        if (color != null) {
            paragraph.addAttribute(DecoratedParagraphView.BACKGROUND, color);
        }
    }

    /**
     * Creates a copy of a text style in a smaller font and the given color.
     */
    private static MutableAttributeSet smallStyle(AttributeSet base, Color color) {
        MutableAttributeSet style = new SimpleAttributeSet(base);
        style.removeAttribute(StyleConstants.Background);
        StyleConstants.setFontSize(style, Math.max(9, SettingsManager.getLocalPreferences().getChatRoomFontSize() - 3));
        StyleConstants.setForeground(style, color);
        return style;
    }

    /**
     * Blends two colors: a weight of 0 gives the first, a weight of 1 the second. Used to derive muted colors that work
     * on both light and dark themes.
     */
    static Color mix(Color a, Color b, float weight) {
        float w = Math.max(0, Math.min(1, weight));
        return new Color(
            Math.round(a.getRed() * (1 - w) + b.getRed() * w),
            Math.round(a.getGreen() * (1 - w) + b.getGreen() * w),
            Math.round(a.getBlue() * (1 - w) + b.getBlue() * w));
    }
}
