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
package org.jivesoftware.spark.ui;

import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.junit.Test;
import org.jxmpp.jid.impl.JidCreate;
import org.jxmpp.jid.parts.Resourcepart;
import org.jxmpp.stringprep.XmppStringprepException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link ChatContainer#isOwnGroupChatMessage(Message, Resourcepart)}, which keeps the reflection of the
 * user's own chat room messages from being counted as unread.
 */
public class ChatContainerTest {

    /**
     * Creates a message with the given type, sent from the given address.
     */
    private static Message createMessage(Message.Type type, String from) throws XmppStringprepException {
        return StanzaBuilder.buildMessage()
            .ofType(type)
            .from(JidCreate.from(from))
            .to(JidCreate.from("me@example.org/spark"))
            .setBody("Hello")
            .build();
    }

    /**
     * A group chat message from the room occupant that has the local user's nickname is the user's own message.
     */
    @Test
    public void ownGroupChatMessageIsRecognised() throws Exception {
        // Setup test fixture.
        Message message = createMessage(Message.Type.groupchat, "room@conference.example.org/me");

        // Execute system under test.
        boolean result = ChatContainer.isOwnGroupChatMessage(message, Resourcepart.from("me"));

        // Verify result.
        assertTrue("A group chat message sent from the user's own nickname should be recognised as the user's own message.", result);
    }

    /**
     * A group chat message from another occupant is not the user's own message.
     */
    @Test
    public void otherOccupantsGroupChatMessageIsNotOwn() throws Exception {
        // Setup test fixture.
        Message message = createMessage(Message.Type.groupchat, "room@conference.example.org/someone");

        // Execute system under test.
        boolean result = ChatContainer.isOwnGroupChatMessage(message, Resourcepart.from("me"));

        // Verify result.
        assertFalse("A group chat message sent by another occupant should not be recognised as the user's own message.", result);
    }

    /**
     * A one-to-one chat message is never treated as the user's own, even if the sender's resource equals the nickname.
     */
    @Test
    public void oneToOneMessageIsNotOwn() throws Exception {
        // Setup test fixture.
        Message message = createMessage(Message.Type.chat, "contact@example.org/me");

        // Execute system under test.
        boolean result = ChatContainer.isOwnGroupChatMessage(message, Resourcepart.from("me"));

        // Verify result.
        assertFalse("A one-to-one chat message should not be recognised as an own group chat message.", result);
    }

    /**
     * A message from the room itself (without an occupant nickname) is not the user's own message.
     */
    @Test
    public void messageFromRoomIsNotOwn() throws Exception {
        // Setup test fixture.
        Message message = createMessage(Message.Type.groupchat, "room@conference.example.org");

        // Execute system under test.
        boolean result = ChatContainer.isOwnGroupChatMessage(message, Resourcepart.from("me"));

        // Verify result.
        assertFalse("A group chat message sent by the room itself should not be recognised as the user's own message.", result);
    }

    /**
     * When the local user's nickname is not known, no message is treated as the user's own.
     */
    @Test
    public void unknownNicknameMatchesNothing() throws Exception {
        // Setup test fixture.
        Message message = createMessage(Message.Type.groupchat, "room@conference.example.org/me");

        // Execute system under test.
        boolean result = ChatContainer.isOwnGroupChatMessage(message, null);

        // Verify result.
        assertFalse("Without a known nickname, a message should not be recognised as the user's own message.", result);
    }
}
