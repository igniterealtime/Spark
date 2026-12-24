/*
 * Copyright (C) 2017-2026 Ignite Realtime Foundation. All rights reserved.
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
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.emoticons.EmoticonManager;
import org.jivesoftware.sparkimpl.settings.local.LocalPreferences;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.time.ZonedDateTime;
import java.util.*;

import static javax.swing.text.StyleConstants.Foreground;
import static org.jivesoftware.spark.ui.preview.ImagePreview.insertPicture;
import static org.jivesoftware.spark.ui.preview.LinkPreview.insertLink;
import static org.jivesoftware.spark.ui.preview.NetworkAddressPreview.insertAddress;

/**
 * An entry that represents a single (chat) message.
 *
 * An entry is displayed in this format: <tt>(timestamp) prefix: message</tt>,
 * for example: <tt>(10:03) Guus: Hello everyone!</tt>
 *
 * Messages are formatted according to <a href="https://xmpp.org/extensions/xep-0393.html">XEP-0393: Message Styling</a>
 *
 * @author Guus der Kinderen, guus.der.kinderen@gmail.com
 */
public class MessageEntry extends TimeStampedEntry implements DeliveryStatus.Tracked
{
    public static final String DIRECTIVE_CHARS = "*_~`";
    private static final String ACTION_PREFIX = "/me ";
    /**
     * Default background color (white/transparent)
     */
    private static final Color COLOR_MSG_BG = new Color(255, 255, 255, 0);
    protected final String prefix;
    protected final Color prefixColor;
    protected final String message;
    protected final Color messageColor;
    protected final Color backgroundColor;
    private final LocalPreferences pref = SettingsManager.getLocalPreferences();
    private final String messageId;
    private volatile DeliveryStatus deliveryStatus;
    /**
     * When the group that the grouped layout last showed this message in was started, or null if it showed the message
     * outside any group, or never showed it.
     */
    ZonedDateTime groupStart;

    /**
     * Creates a new entry using the default background color (white/transparent).
     *
     * @param timestamp The timestamp of the entry (cannot be null).
     * @param isDelayed Set true if entry contain delayed delivery, historic timestamp.
     * @param prefix The prefix of the message (typically, the name of the author of the message.
     * @param prefixColor The color to be used for the timestamp and prefix text.
     * @param message The message text itself.
     * @param messageColor The color to be used for the message text.
     * @param backgroundColor The color to be used for the entire entry (prefix as well ass message text).
     */
    public MessageEntry( ZonedDateTime timestamp, boolean isDelayed, String prefix, Color prefixColor, String message, Color messageColor, Color backgroundColor )
    {
        this(timestamp, isDelayed, prefix, prefixColor, message, messageColor, backgroundColor, null, DeliveryStatus.NONE);
    }

    /**
     * Creates a new entry for a message whose delivery to its recipient can be tracked.
     *
     * @param timestamp The timestamp of the entry (cannot be null).
     * @param isDelayed Set true if entry contain delayed delivery, historic timestamp.
     * @param prefix The prefix of the message (typically, the name of the author of the message.
     * @param prefixColor The color to be used for the timestamp and prefix text.
     * @param message The message text itself.
     * @param messageColor The color to be used for the message text.
     * @param backgroundColor The color to be used for the entire entry (prefix as well ass message text).
     * @param messageId The stanza id of the message, or null if it has none.
     * @param deliveryStatus The initial delivery status; {@link DeliveryStatus#NONE} for a message that is not tracked.
     */
    public MessageEntry(ZonedDateTime timestamp, boolean isDelayed, String prefix, Color prefixColor, String message, Color messageColor, Color backgroundColor, String messageId, DeliveryStatus deliveryStatus) {
        super(timestamp, isDelayed);
        this.messageId = messageId;
        this.deliveryStatus = Objects.requireNonNull(deliveryStatus);
        this.prefix = prefix == null ? "" : prefix;
        this.prefixColor = prefixColor;
        this.message = message;
        this.messageColor = messageColor;
        this.backgroundColor = backgroundColor != null ? backgroundColor : COLOR_MSG_BG;
    }

    /**
     * Get the name of the sender of this message, or another text that precedes it.
     */
    public String getPrefix() {
        return prefix;
    }

    /**
     * Get the color in which the {@link #getPrefix() prefix} is shown, which typically identifies the sender.
     */
    public Color getPrefixColor() {
        return prefixColor;
    }

    /**
     * Get the text of this message, which can hold inline styling directives (XEP-0393) and several lines.
     */
    public String getMessage() {
        return message;
    }

    /**
     * Checks if this message is an action, such as <tt>/me waves</tt>: a body that starts with exactly <tt>/me </tt>
     * (XEP-0245). An action describes what its sender does, and is shown with the sender's name in place of
     * <tt>/me</tt>.
     */
    public boolean isAction() {
        return message != null && message.startsWith(ACTION_PREFIX);
    }

    /**
     * Get what the sender does, if this message is an {@link #isAction() action}: its text without the leading
     * <tt>/me </tt>. Returns the whole text for other messages.
     */
    public String getActionText() {
        return isAction() ? message.substring(ACTION_PREFIX.length()) : message;
    }

    /**
     * Get the color of the text of this message.
     */
    public Color getMessageColor() {
        return messageColor;
    }

    /**
     * Get the background color of this message, which is transparent unless the message is highlighted (for example,
     * because it mentions the user).
     */
    public Color getBackgroundColor() {
        return backgroundColor;
    }

    /**
     * Get a new style for the {@link #getPrefix() prefix}, in the font size that the user chose.
     */
    public MutableAttributeSet getPrefixStyle() {
        MutableAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, "Dialog");
        StyleConstants.setFontSize(style, pref.getChatRoomFontSize());
        StyleConstants.setForeground(style, prefixColor);
        StyleConstants.setBackground(style, backgroundColor);
        return style;
    }

    /**
     * Get a new style for the text of this message, in the font size that the user chose.
     */
    public MutableAttributeSet getMessageStyle() {
        MutableAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, "Dialog");
        StyleConstants.setFontSize(style, pref.getChatRoomFontSize());
        StyleConstants.setForeground(style, messageColor);
        StyleConstants.setBackground(style, backgroundColor);
        return style;
    }

    @Override
    public String getMessageId() {
        return messageId;
    }

    @Override
    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }

    @Override
    public void setDeliveryStatus(DeliveryStatus deliveryStatus) {
        this.deliveryStatus = Objects.requireNonNull(deliveryStatus);
    }

    /**
     * Adds this message in the classic layout. Transcript windows use their own renderer instead.
     */
    @Override
    protected void addTo(ChatArea chatArea) throws BadLocationException {
        ClassicTranscriptRenderer.INSTANCE.renderMessage(chatArea, this);
    }

    /**
     * Inserts one line of message text at the end of the chat area, applying the inline styling directives and
     * replacing links, addresses, pictures and emoticons with their rich representation.
     *
     * @param chatArea the chat area to add the text to.
     * @param line the text, which is expected to contain no line breaks other than those already in it.
     * @param messageStyle the style of plain text, on which the styles of directives are based.
     */
    public void insertSpans(ChatArea chatArea, String line, MutableAttributeSet messageStyle) throws BadLocationException {
        if (line.isEmpty()) {
            return;
        }
        Document doc = chatArea.getDocument();
        int to = 0;
        do {
            int from = to;
            // Handle whitespace
            if (Character.isWhitespace(line.charAt(to))) {
                while (++to < line.length()) {
                    if (!Character.isWhitespace(line.charAt(to))) {
                        break;
                    }
                }
                doc.insertString(doc.getLength(), line.substring(from, to), messageStyle);
                continue;
            }
            // Handle directives
            char charAtFrom = line.charAt(from);
            if (DIRECTIVE_CHARS.indexOf(charAtFrom) != -1) {
                to = line.indexOf(charAtFrom, from + 1); // directive closing
                if (to != -1 && !Character.isWhitespace(line.charAt(to - 1)) && (to - from) > 1) {
                    String fragment = line.substring(from + 1, to++);
                    insertFragment(chatArea, fragment, applyMessageStyle(charAtFrom, messageStyle));
                    continue;
                }
            }
            // Handle quoted text ("", not >)
            if (charAtFrom == '\"') {
                to = line.indexOf('\"', from + 1); // quote closing
                if (to != -1) {
                    doc.insertString(doc.getLength(), "\"", messageStyle);
                    insertFragment(chatArea, line.substring(from + 1, to++), messageStyle);
                    doc.insertString(doc.getLength(), "\"", messageStyle);
                    continue;
                }
            }
            to = from;
            while (++to < line.length()) {
                if (Character.isWhitespace(line.charAt(to))) {
                    break;
                }
            }
            insertFragment(chatArea, line.substring(from, to), messageStyle);
        } while (to < line.length());
    }

    protected void insertFragment(ChatArea chatArea, String fragment, MutableAttributeSet style) throws BadLocationException {
        if (insertPicture(chatArea, fragment, style)) return;
        if (insertLink(chatArea.getDocument(), fragment, style)) return;
        if (insertAddress(chatArea.getDocument(), fragment, style)) return;
        if (insertEmoticon(chatArea, fragment)) return;
        chatArea.getDocument().insertString(chatArea.getDocument().getLength(), fragment, style);
    }

    /**
     * Splits the provided text into a sequence of blocks.
     *
     * @param text The text to be parsed
     * @return the
     */
    protected java.util.List<Block> asBlocks( String text )
    {
        final java.util.List<Block> result = new ArrayList<>();

        // Process the text line-by-line
        final StringTokenizer tokenizer = new StringTokenizer(text, "\n", true);
        Block block = null;
        while ( tokenizer.hasMoreTokens() )
        {
            final String line = tokenizer.nextToken();

            if ( block == null )
            {
                block = new Block(line);
            }
            else if ( !block.tryAppend( line ) )
            {
                // If this line does not belong to the block that's already being constructed, then that block is
                // done. Add it to the result, and create a new one.
                result.add( block );
                block = new Block(line);
            }
        }

        if (block != null)
        {
            result.add( block );
        }

        return result;
    }

    /**
     * A block is any chunk of text that can be parsed unambiguously in one pass.
     *
     * <ul>
     * <li>A single line of text comprising one or more spans</li>
     * <li>A block quotation</li>
     * <li>A preformatted code block</li>
     * </ul>
     */
    static class Block
    {
        final java.util.Deque<String> lines = new ArrayDeque<>();

        Block( String line )
        {
            lines.add( line );
        }

        boolean isBlockQuotation() {
            return !lines.isEmpty() && lines.getFirst().startsWith( ">" );
        }

        boolean isPreformattedCodeBlock() {
            return !lines.isEmpty() && lines.getFirst().startsWith( "```" );
        }

        boolean tryAppend( String line )
        {
            if ( isBlockQuotation() && line.startsWith( ">" ) )
            {
                // Only add when this is a new line in the same block quote.
                if ( !line.startsWith( ">" ) )
                {
                    return false;
                }

                lines.add( line );
                return true;
            }

            if ( isPreformattedCodeBlock() )
            {
                // Only add if the code block was not already closed.
                if ( lines.size() > 1 && lines.getLast().trim().endsWith( "```" ) )
                {
                    return false;
                }

                lines.add( line );
                return true;
            }

            if ( line.startsWith( ">" ) || line.startsWith( "```" ))
            {
                // Start a new block!
                return false;
            }
            lines.add( line );
            return true;
        }
    }

    public MutableAttributeSet applyMessageStyle( char directive, MutableAttributeSet messageStyle )
    {
        final MutableAttributeSet style = new SimpleAttributeSet( messageStyle.copyAttributes() );
        switch ( directive )
        {
            case '*':
                StyleConstants.setBold( style, true );
                break;
            case '_':
                StyleConstants.setItalic( style, true );
                break;
            case '~':
                StyleConstants.setStrikeThrough( style, true );
                break;
            case '`':
                StyleConstants.setFontFamily( style, "Monospaced" );
                break;
            case 'K': // Keyword
                StyleConstants.setForeground( style, ((Color) messageStyle.getAttribute( Foreground )).brighter().brighter().brighter() );
                break;

            default:
                Log.warning( "Cannot apply message style for unrecognized directive: " + directive );
        }
        return style;
    }

    /**
     * Inserts an emotion icon into the current document.
     *
     * @param imageKey - the smiley representation of the image.( ex. :) )
     * @return true if the image was found, otherwise false.
     */
    public boolean insertEmoticon(ChatArea chatArea, String imageKey )
    {
        if (!chatArea.getForceEmoticons() && !pref.areEmoticonsEnabled()) {
            return false;
        }

        EmoticonManager emoticonManager = EmoticonManager.getInstance();
        Icon emotion = emoticonManager.getEmoticonImage(imageKey);
        if ( emotion == null )
        {
            return false;
        }

        final Document doc = chatArea.getDocument();
        chatArea.select( doc.getLength(), doc.getLength() );

        chatArea.insertIcon( emotion );
        return true;
    }
}
