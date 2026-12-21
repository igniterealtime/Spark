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
import org.jxmpp.stringprep.XmppStringprepException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link ChatRoom#isFromUser(Message, org.jxmpp.jid.BareJid)}, which decides if a message in a one-to-one
 * chat was sent by the local user.
 */
public class ChatRoomTest {

    /**
     * Creates a chat message sent from the given address.
     */
    private static Message createMessage(String from) throws XmppStringprepException {
        return StanzaBuilder.buildMessage()
            .ofType(Message.Type.chat)
            .from(JidCreate.from(from))
            .setBody("Hello")
            .build();
    }

    /**
     * A message from another resource of the local user is the user's own message.
     */
    @Test
    public void messageFromOwnAddressIsOwn() throws Exception {
        // Setup test fixture.
        Message message = createMessage("me@example.org/phone");

        // Execute system under test.
        boolean result = ChatRoom.isFromUser(message, JidCreate.bareFrom("me@example.org"));

        // Verify result.
        assertTrue("A message from a resource of the user's own address should be recognised as the user's own message.", result);
    }

    /**
     * A message from a contact is not the user's own message.
     */
    @Test
    public void messageFromContactIsNotOwn() throws Exception {
        // Setup test fixture.
        Message message = createMessage("contact@example.org/laptop");

        // Execute system under test.
        boolean result = ChatRoom.isFromUser(message, JidCreate.bareFrom("me@example.org"));

        // Verify result.
        assertFalse("A message from a contact should not be recognised as the user's own message.", result);
    }

    /**
     * When the local user's address is not known, no message is treated as the user's own.
     */
    @Test
    public void unknownUserAddressMatchesNothing() throws Exception {
        // Setup test fixture.
        Message message = createMessage("me@example.org/phone");

        // Execute system under test.
        boolean result = ChatRoom.isFromUser(message, null);

        // Verify result.
        assertFalse("Without a known user address, a message should not be recognised as the user's own message.", result);
    }
}
