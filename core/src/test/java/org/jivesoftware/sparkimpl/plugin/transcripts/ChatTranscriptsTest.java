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
package org.jivesoftware.sparkimpl.plugin.transcripts;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.jxmpp.jid.impl.JidCreate;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Tests that {@link ChatTranscripts} writes history files that it can read back.
 */
public class ChatTranscriptsTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /**
     * Creates a history message with the given body.
     */
    private static HistoryMessage message(String body) {
        HistoryMessage message = new HistoryMessage();
        message.setFrom(JidCreate.fromOrThrowUnchecked("alice@example.org/phone"));
        message.setTo(JidCreate.fromOrThrowUnchecked("me@example.org"));
        message.setBody(body);
        message.setDate(new Date());
        return message;
    }

    /**
     * Appending to an empty history file, such as one left by a failed write, writes it anew instead of failing.
     */
    @Test
    public void appendToEmptyFileWritesItAnew() throws IOException {
        // Setup test fixture.
        File file = folder.newFile("alice@example.org.xml");

        // Execute system under test.
        ChatTranscripts.writeToFile(file, Collections.singletonList(message("Hello")), true);

        // Verify result.
        List<HistoryMessage> read = ChatTranscripts.getTranscript(file).getMessages();
        assertEquals("The message appended to an empty file should be readable.", 1, read.size());
        assertEquals("The message read back should have the body that was written.", "Hello", read.get(0).getBody());
    }

    /**
     * Appending to a history file keeps the messages that it held, and adds the new ones after them.
     */
    @Test
    public void appendKeepsEarlierMessages() throws IOException {
        // Setup test fixture.
        File file = new File(folder.getRoot(), "alice@example.org.xml");
        ChatTranscripts.writeToFile(file, Collections.singletonList(message("First")), true);

        // Execute system under test.
        ChatTranscripts.writeToFile(file, Collections.singletonList(message("Second")), true);

        // Verify result.
        List<HistoryMessage> read = ChatTranscripts.getTranscript(file).getMessages();
        assertEquals("Both messages should be in the file.", 2, read.size());
        assertEquals("The earlier message should come first.", "First", read.get(0).getBody());
        assertEquals("The appended message should come last.", "Second", read.get(1).getBody());
    }
}
