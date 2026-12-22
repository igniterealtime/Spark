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
import org.jxmpp.jid.EntityJid;
import org.jxmpp.jid.impl.JidCreate;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Tests that {@link ChatTranscripts} writes history files that it can read back.
 */
public class ChatTranscriptsTest {

    /**
     * The transcripts folder of each test.
     */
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
        assertEquals("The one message written should be read back.", 1, read.size());
        assertEquals("The message text should be read back exactly as it was written.", body, read.get(0).getBody());
    }

    /**
     * A nickname with a path separator gives no old name, as it could point to the history of another participant in
     * the same room, without leaving the room's folder.
     */
    @Test
    public void oldNameWithSeparatorInNicknameIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/x/../bob"), ".xml");

        // Verify result.
        assertNull("A private chat's old name that could point to another participant's history should not be used.", legacy);
    }

    /**
     * A full history name that ends as a recent history name gives no old name, as it could be the recent history of
     * another participant.
     */
    @Test
    public void oldFullNameEndingAsRecentNameIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();
        EntityJid jid = JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/bob_current");

        // Execute system under test.
        File full = ChatTranscripts.findLegacyFile(directory, jid, ".xml");

        // Verify result.
        assertNull("The old full history name that equals another participant's recent history name should not be used.", full);
    }

    /**
     * A full history name that ends as a recent history name in another case gives no old name either, as it names the
     * same file as that recent history where case is ignored.
     */
    @Test
    public void oldFullNameEndingAsRecentNameInOtherCaseIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();
        EntityJid jid = JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/bob_CURRENT");

        // Execute system under test.
        File full = ChatTranscripts.findLegacyFile(directory, jid, ".xml");

        // Verify result.
        assertNull("The old full history name that equals another participant's recent history name, but for case, should not be used.", full);
    }

    /**
     * Message text containing "]]>", which the writer escapes in a special way, is read back as it was written.
     */
    @Test
    public void textWithCdataEndIsReadBackAsWritten() throws IOException {
        // Setup test fixture.
        File file = new File(folder.getRoot(), "alice@example.org.xml");
        String body = "Ends with ]]> here";
        ChatTranscripts.writeToFile(file, Collections.singletonList(message(body)), false);

        // Execute system under test.
        List<HistoryMessage> read = ChatTranscripts.getTranscript(file).getMessages();

        // Verify result.
        assertEquals("The one message written should be read back.", 1, read.size());
        assertEquals("Text containing \"]]>\" should be read back exactly as it was written.", body, read.get(0).getBody());
    }

    /**
     * A 3.0.2 name with a '%' gives no old name: where case is ignored, as on Windows, it could be the current name of
     * another contact, such as "a%2bb@example.org" for "a+b@example.org".
     */
    @Test
    public void oldNameWithPercentIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityBareFromOrThrowUnchecked("a%2bb@example.org"), ".xml");

        // Verify result.
        assertNull("An old name that could be another contact's current name should not be used.", legacy);
    }

    /**
     * The 3.0.2 recent history name of a private chat gives no old name, as it could be the full history of another
     * participant whose nickname ends in "_current".
     */
    @Test
    public void oldRecentNameOfPrivateChatIsNotUsed() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File legacy = ChatTranscripts.findLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/bob"), "_current.xml");

        // Verify result.
        assertNull("The old recent history name of a private chat could be another's full history, so it should not be used.", legacy);
    }

    /**
     * The old recent history of a private chat is read from its old full history; when that old name cannot be used,
     * there is none, so that the chat's own current history is not read as such, which would show it twice.
     */
    @Test
    public void oldRecentHistoryOfPrivateChat() {
        // Setup test fixture.
        File directory = folder.getRoot();

        // Execute system under test.
        File usable = ChatTranscripts.findRecentLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/bob"));
        File refused = ChatTranscripts.findRecentLegacyFile(directory, JidCreate.entityFullFromOrThrowUnchecked("room@conference.example.org/bob_current"));

        // Verify result.
        assertEquals("The old recent history of a private chat should be read from its old full history.", new File(directory, "room@conference.example.org/bob.xml"), usable);
        assertNull("A private chat whose old name cannot be used should have no old recent history.", refused);
    }
}
