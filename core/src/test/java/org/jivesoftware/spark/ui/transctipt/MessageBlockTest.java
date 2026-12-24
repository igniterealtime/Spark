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

import java.util.List;

import static java.util.Arrays.asList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Tests for splitting message text into blocks with {@link MessageBlock#parse(String)}.
 */
public class MessageBlockTest {

    /**
     * Plain text of several lines forms one text block that keeps empty lines in between.
     */
    @Test
    public void plainTextIsOneBlock() {
        // Setup test fixture.
        String text = "Hello\n\nworld";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Plain text should form exactly one block.", 1, result.size());
        assertEquals("The block should be a text block.", MessageBlock.Type.TEXT, result.get(0).getType());
        assertEquals("All lines, including the empty one, should be kept.", asList("Hello", "", "world"), result.get(0).getLines());
    }

    /**
     * A quotation is separated from the text that follows it, and its markers are removed.
     */
    @Test
    public void quoteIsSeparatedFromReply() {
        // Setup test fixture.
        String text = "> Are you there?\n> Hello?\nYes, I am.";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("A quote followed by a reply should form two blocks.", 2, result.size());
        assertEquals("The first block should be a quote.", MessageBlock.Type.QUOTE, result.get(0).getType());
        assertEquals("A single quotation marker should give depth 1.", 1, result.get(0).getDepth());
        assertEquals("Quotation markers and the space after them should be removed.", asList("Are you there?", "Hello?"), result.get(0).getLines());
        assertEquals("The second block should be the reply text.", MessageBlock.Type.TEXT, result.get(1).getType());
        assertEquals("The reply should be kept as-is.", asList("Yes, I am."), result.get(1).getLines());
    }

    /**
     * A change in quotation depth starts a new block that records the nesting level.
     */
    @Test
    public void nestedQuoteHasOwnDepth() {
        // Setup test fixture.
        String text = ">> original\n> answer";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Two quotation depths should form two blocks.", 2, result.size());
        assertEquals("The nested quote should have depth 2.", 2, result.get(0).getDepth());
        assertEquals("Both markers should be removed from the nested quote.", asList("original"), result.get(0).getLines());
        assertEquals("The outer quote should have depth 1.", 1, result.get(1).getDepth());
    }

    /**
     * The lines of a code block are kept verbatim, without the fences, and quote markers inside it are not parsed.
     */
    @Test
    public void codeBlockKeepsContentVerbatim() {
        // Setup test fixture.
        String text = "Look:\n```java\n  int a = 1;\n> not a quote\n```\nDone";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Text, code and text should form three blocks.", 3, result.size());
        assertEquals("The middle block should be code.", MessageBlock.Type.CODE, result.get(1).getType());
        assertEquals("Code lines should be verbatim, without fences.", asList("  int a = 1;", "> not a quote"), result.get(1).getLines());
        assertEquals("Text after the closing fence should be a new block.", asList("Done"), result.get(2).getLines());
    }

    /**
     * A code block without a closing fence runs to the end of the text.
     */
    @Test
    public void unclosedCodeBlockRunsToEnd() {
        // Setup test fixture.
        String text = "```\nline one\nline two";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("An unclosed code block should form one block.", 1, result.size());
        assertEquals("All lines after the opening fence should be code.", asList("line one", "line two"), result.get(0).getLines());
    }

    /**
     * A line that both opens and closes a code block is a code block of one line, rather than an empty block.
     */
    @Test
    public void oneLineCodeBlockKeepsItsText() {
        // Setup test fixture.
        String text = "```ls -la```";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("A one-line code block should form one block.", 1, result.size());
        assertEquals("The block should be code.", MessageBlock.Type.CODE, result.get(0).getType());
        assertEquals("The text between the fences should be kept.", asList("ls -la"), result.get(0).getLines());
    }

    /**
     * An opening fence on the last line, which would open an empty block that is never closed, is shown as text.
     */
    @Test
    public void lonelyOpeningFenceIsText() {
        // Setup test fixture.
        String text = "Look at this:\n```java";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Without any code, the text should form one block.", 1, result.size());
        assertEquals("The block should be text.", MessageBlock.Type.TEXT, result.get(0).getType());
        assertEquals("The fence should be kept as text.", asList("Look at this:", "```java"), result.get(0).getLines());
    }

    /**
     * A code block without any lines between its fences is left out.
     */
    @Test
    public void emptyCodeBlockIsLeftOut() {
        // Setup test fixture.
        String text = "Before\n```\n```\nAfter";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Only the two text blocks should remain.", 2, result.size());
        assertEquals("The first block should be the text before the code block.", asList("Before"), result.get(0).getLines());
        assertEquals("The second block should be the text after the code block.", asList("After"), result.get(1).getLines());
    }

    /**
     * Trailing line breaks and Windows line endings do not produce extra lines.
     */
    @Test
    public void trailingLineBreaksAndCarriageReturnsAreIgnored() {
        // Setup test fixture.
        String text = "Hi\r\nthere\r\n\n";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("Only the two lines of text should remain.", asList("Hi", "there"), result.get(0).getLines());
    }

    /**
     * Null text has no blocks.
     */
    @Test
    public void nullTextHasNoBlocks() {
        // Setup test fixture.
        String text = null;

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertTrue("Null text should not produce any blocks.", result.isEmpty());
    }

    /**
     * Quotation markers separated by a space nest just like adjacent ones, as XEP-0393 trims one whitespace character
     * after each marker before it parses the quotation's content.
     */
    @Test
    public void spacedQuoteMarkersNest() {
        // Setup test fixture.
        String text = "> > inner\n> outer";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("The two quotation levels should form two blocks.", 2, result.size());
        assertEquals("'> > inner' should be quoted two levels deep.", 2, result.get(0).getDepth());
        assertEquals("Both markers should be removed from the nested line.", asList("inner"), result.get(0).getLines());
        assertEquals("'> outer' should be quoted one level deep.", 1, result.get(1).getDepth());
        assertEquals("The marker should be removed from the outer line.", asList("outer"), result.get(1).getLines());
    }

    /**
     * Text that consists of nothing but an empty code block still yields a block, so that a message is never shown
     * without any content.
     */
    @Test
    public void onlyEmptyCodeBlockIsText() {
        // Setup test fixture.
        String text = "```\n```";

        // Execute system under test.
        List<MessageBlock> result = MessageBlock.parse(text);

        // Verify result.
        assertEquals("The text should form one block.", 1, result.size());
        assertEquals("The block should be plain text.", MessageBlock.Type.TEXT, result.get(0).getType());
        assertEquals("The text should be kept as it is.", asList("```", "```"), result.get(0).getLines());
    }
}
