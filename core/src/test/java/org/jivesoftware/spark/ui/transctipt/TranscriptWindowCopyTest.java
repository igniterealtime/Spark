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

import org.junit.Test;

import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyledDocument;

import static org.junit.Assert.assertEquals;

/**
 * Tests for the text that is copied from a {@link TranscriptWindow}.
 */
public class TranscriptWindowCopyTest {

    private static final String TEXT = "Alice\nHello\nHow are you?\nBob\nFine\n";

    /**
     * Creates a document that holds the test text, optionally marking the lines that name a sender.
     */
    private static StyledDocument createDocument(boolean grouped) throws BadLocationException {
        StyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, TEXT, null);
        if (grouped) {
            SimpleAttributeSet header = new SimpleAttributeSet();
            header.addAttribute(TranscriptWindow.GROUP_START, true);
            doc.setParagraphAttributes(TEXT.indexOf("Alice"), 1, header, false);
            doc.setParagraphAttributes(TEXT.indexOf("Bob"), 1, header, false);
        }
        return doc;
    }

    /**
     * An empty line separates the messages of two senders, but does not precede the first sender.
     */
    @Test
    public void emptyLineSeparatesSenders() throws Exception {
        // Setup test fixture.
        StyledDocument doc = createDocument(true);

        // Execute system under test.
        String result = TranscriptWindow.separateGroups(doc, 0, TEXT);

        // Verify result.
        assertEquals("Only the second sender's name should have an empty line before it.", "Alice\nHello\nHow are you?\n\nBob\nFine\n", result);
    }

    /**
     * A selection that starts and ends halfway a line is separated at the right position.
     */
    @Test
    public void partialSelectionIsSeparated() throws Exception {
        // Setup test fixture.
        StyledDocument doc = createDocument(true);
        int start = TEXT.indexOf("are you");
        String selected = TEXT.substring(start, TEXT.indexOf("ne\n"));

        // Execute system under test.
        String result = TranscriptWindow.separateGroups(doc, start, selected);

        // Verify result.
        assertEquals("The empty line should be right before the second sender's name.", "are you?\n\nBob\nFi", result);
    }

    /**
     * A selection that ends just before a sender's name gets no empty line at its end.
     */
    @Test
    public void selectionUpToNextSenderIsUnchanged() throws Exception {
        // Setup test fixture.
        StyledDocument doc = createDocument(true);
        String selected = TEXT.substring(0, TEXT.indexOf("Bob"));

        // Execute system under test.
        String result = TranscriptWindow.separateGroups(doc, 0, selected);

        // Verify result.
        assertEquals("No empty line should be added when the next sender's name is not selected.", selected, result);
    }

    /**
     * Text of a layout that does not group messages is copied as it is.
     */
    @Test
    public void textWithoutGroupsIsUnchanged() throws Exception {
        // Setup test fixture.
        StyledDocument doc = createDocument(false);

        // Execute system under test.
        String result = TranscriptWindow.separateGroups(doc, 0, TEXT);

        // Verify result.
        assertEquals("Text without marked lines should be copied unchanged.", TEXT, result);
    }
}
