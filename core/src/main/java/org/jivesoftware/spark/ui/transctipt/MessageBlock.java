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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A run of message lines that share one layout: plain text, a (possibly nested) quotation, or a preformatted code
 * block. Message text is split into blocks with {@link #parse(String)}, following the block syntax of XEP-0393
 * Message Styling: lines starting with <tt>&gt;</tt> are quoted, and lines between two <tt>```</tt> fences are code.
 *
 * Layouts can use this to show quotations and code in their own way (see {@link TranscriptRenderer}). The text within
 * a block can still hold inline styling, which {@link MessageEntry#insertSpans} applies.
 */
public final class MessageBlock {

    /**
     * The kinds of block.
     */
    public enum Type { TEXT, QUOTE, CODE }

    private final Type type;
    private final int depth;
    private final List<String> lines = new ArrayList<>();

    private MessageBlock(Type type, int depth) {
        this.type = type;
        this.depth = depth;
    }

    /**
     * Get the kind of this block.
     */
    public Type getType() {
        return type;
    }

    /**
     * Get the nesting level of a quotation (1 for <tt>&gt;</tt>, 2 for <tt>&gt;&gt;</tt>, and so on); 0 for other blocks.
     */
    public int getDepth() {
        return depth;
    }

    /**
     * Get the lines of this block, without line breaks, quotation markers or code fences.
     */
    public List<String> getLines() {
        return Collections.unmodifiableList(lines);
    }

    /**
     * Splits message text into blocks. Trailing empty lines are dropped. An unclosed code block runs to the end of the
     * text. Two leniencies keep text from disappearing: a line that starts and ends with a fence (<tt>```ls -la```</tt>)
     * is a code block of one line, and an opening fence that is neither closed nor followed by any line is plain text.
     * Code blocks without lines are left out.
     */
    public static List<MessageBlock> parse(String text) {
        var result = new ArrayList<MessageBlock>();
        if (text == null) {
            return result;
        }
        String[] lines = text.split("\r?\n", -1);
        int end = lines.length;
        while (end > 0 && lines[end - 1].isEmpty()) {
            end--;
        }
        MessageBlock current = null;
        for (int i = 0; i < end; i++) {
            String line = lines[i];
            if (isOneLineCodeBlock(line)) {
                current = new MessageBlock(Type.CODE, 0);
                current.lines.add(line.substring(3, line.length() - 3));
                result.add(current);
                current = null;
                continue;
            }
            // An opening fence on the last line would open an empty block that is never closed: show it as text.
            if (line.startsWith("```") && i + 1 < end) {
                current = new MessageBlock(Type.CODE, 0);
                while (++i < end && !lines[i].trim().equals("```")) {
                    current.lines.add(lines[i]);
                }
                if (!current.lines.isEmpty()) {
                    result.add(current);
                }
                current = null;
                continue;
            }
            int depth = countQuoteMarkers(line);
            Type type = depth > 0 ? Type.QUOTE : Type.TEXT;
            if (current == null || current.type != type || current.depth != depth) {
                current = new MessageBlock(type, depth);
                result.add(current);
            }
            current.lines.add(depth > 0 ? stripQuoteMarkers(line, depth) : line);
        }
        return result;
    }

    /**
     * Checks if a line holds a whole code block: an opening fence, some text, and a closing fence.
     */
    private static boolean isOneLineCodeBlock(String line) {
        return line.length() > 6 && line.startsWith("```") && line.endsWith("```");
    }

    /**
     * Counts the quotation markers at the start of the line.
     */
    private static int countQuoteMarkers(String line) {
        int depth = 0;
        while (depth < line.length() && line.charAt(depth) == '>') {
            depth++;
        }
        return depth;
    }

    /**
     * Removes the quotation markers, and one space after them, from the start of the line.
     */
    private static String stripQuoteMarkers(String line, int depth) {
        if (line.length() > depth && line.charAt(depth) == ' ') {
            return line.substring(depth + 1);
        }
        return line.substring(depth);
    }

    /**
     * Returns a description of this block, for debugging.
     */
    @Override
    public String toString() {
        return type + (depth > 0 ? "(" + depth + ")" : "") + lines;
    }
}
