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
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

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
        return message(body, new Date());
    }

    /**
     * Creates a history message with the given body and date.
     */
    private static HistoryMessage message(String body, Date date) {
        HistoryMessage message = new HistoryMessage();
        message.setFrom(JidCreate.fromOrThrowUnchecked("alice@example.org/phone"));
        message.setTo(JidCreate.fromOrThrowUnchecked("me@example.org"));
        message.setBody(body);
        message.setDate(date);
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

    /**
     * History saved by Spark 3.0.2 under the old file name is read along with that under the current name, by date.
     */
    @Test
    public void mergeReadsTheFileUnderTheOldNameByDate() throws IOException {
        // Setup test fixture.
        File legacy = new File(folder.getRoot(), "jos\u00e9@example.org.xml");
        ChatTranscripts.writeToFile(legacy, Arrays.asList(message("First", new Date(1_000_000L)), message("Third", new Date(3_000_000L))), false);
        File current = new File(folder.getRoot(), "jos%C3%A9@example.org.xml");
        ChatTranscripts.writeToFile(current, Collections.singletonList(message("Second", new Date(2_000_000L))), false);

        // Execute system under test.
        List<HistoryMessage> merged = ChatTranscripts.merge(current, legacy).getMessages();

        // Verify result.
        assertEquals("The messages of both files should be read.", 3, merged.size());
        assertEquals("The oldest message should come first.", "First", merged.get(0).getBody());
        assertEquals("The messages should be ordered by date, whichever file they are in.", "Second", merged.get(1).getBody());
        assertEquals("The newest message should come last.", "Third", merged.get(2).getBody());
    }

    /**
     * When the old and the current name are the same, as for most addresses, the file is read once.
     */
    @Test
    public void mergeReadsTheSameFileOnce() throws IOException {
        // Setup test fixture.
        File file = new File(folder.getRoot(), "alice@example.org.xml");
        ChatTranscripts.writeToFile(file, Collections.singletonList(message("Only")), false);

        // Execute system under test.
        List<HistoryMessage> read = ChatTranscripts.merge(file, new File(folder.getRoot(), "alice@example.org.xml")).getMessages();

        // Verify result.
        assertEquals("A file under a name that did not change should be read once.", 1, read.size());
    }

    /**
     * When there is no file under the old name, the file under the current name is read as it is.
     */
    @Test
    public void mergeWithoutFileUnderTheOldName() throws IOException {
        // Setup test fixture.
        File current = new File(folder.getRoot(), "jos%C3%A9@example.org.xml");
        ChatTranscripts.writeToFile(current, Collections.singletonList(message("Only")), false);

        // Execute system under test.
        List<HistoryMessage> read = ChatTranscripts.merge(current, new File(folder.getRoot(), "jos\u00e9@example.org.xml")).getMessages();

        // Verify result.
        assertEquals("Only the message in the file under the current name should be read.", 1, read.size());
    }

    /**
     * The 3.0.2 name of a private chat in a group chat room is a file in a folder per room, as that version saved it.
     */
    @Test
    public void oldNameOfPrivateChatIsInFolderPerRoom() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/Nick Name"), ".xml");

        // Verify result.
        assertEquals("The 3.0.2 name should put the nickname's file in a folder named after the room.",
            new File(new File(directory, "room@conference.example.org"), "Nick Name.xml"), legacy);
    }

    /**
     * A nickname that would make the 3.0.2 name point outside the transcripts folder gives no old name.
     */
    @Test
    public void oldNameOutsideTheFolderIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/../../../notes"), ".xml");

        // Verify result.
        assertNull("A name that points outside the transcripts folder should not be used.", legacy);
    }

    /**
     * A message without a date, as a file may hold, is written without one instead of failing.
     */
    @Test
    public void writesMessageWithoutDate() throws IOException {
        // Setup test fixture.
        File file = new File(folder.getRoot(), "alice@example.org.xml");

        // Execute system under test.
        ChatTranscripts.writeToFile(file, Collections.singletonList(message("Undated", null)), false);

        // Verify result.
        List<HistoryMessage> read = ChatTranscripts.getTranscript(file).getMessages();
        assertEquals("The message without a date should be written and read back.", 1, read.size());
        assertNull("The message read back should have no date.", read.get(0).getDate());
    }

    /**
     * A nickname that would make the 3.0.2 name of a private chat point to the history of a contact gives no old name,
     * so that the contact's history is neither shown in, nor deleted with, that private chat.
     */
    @Test
    public void oldNamePointingToAnotherHistoryIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/../alice@example.org"), ".xml");

        // Verify result.
        assertNull("A private chat's old name that points to a contact's history should not be used.", legacy);
    }

    /**
     * The 3.0.2 name of a contact's history is a file directly in the transcripts folder.
     */
    @Test
    public void oldNameOfContactIsInTheFolder() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityBareFromOrThrowUnchecked("jos\u00e9@example.org"), ".xml");

        // Verify result.
        assertEquals("The old name of a contact's history should be used as Spark 3.0.2 wrote it.", new File(directory, "jos\u00e9@example.org.xml"), legacy);
    }

    /**
     * A write that fails reports so, so that the messages are not taken as saved.
     */
    @Test
    public void failedWriteReportsFailure() throws IOException {
        // Setup test fixture.
        File notAFolder = folder.newFile("not-a-folder");
        File file = new File(notAFolder, "alice@example.org.xml");

        // Execute system under test.
        boolean written = ChatTranscripts.writeToFile(file, Collections.singletonList(message("Lost")), true);

        // Verify result.
        assertFalse("Writing into a folder that cannot exist should report a failure.", written);
    }

    /**
     * Message text that looks like escaped markup is read back exactly as it was written, not decoded into markup.
     */
    @Test
    public void textLikeEscapedMarkupIsReadBackAsWritten() throws IOException {
        // Setup test fixture.
        File file = new File(folder.getRoot(), "alice@example.org.xml");
        String body = "Type &lt;b&gt; for <b>bold</b> & more";
        ChatTranscripts.writeToFile(file, Collections.singletonList(message(body)), false);

        // Execute system under test.
        List<HistoryMessage> read = ChatTranscripts.getTranscript(file).getMessages();

        // Verify result.
        assertEquals("The message text should be read back exactly as it was written.", body, read.get(0).getBody());
    }
}
