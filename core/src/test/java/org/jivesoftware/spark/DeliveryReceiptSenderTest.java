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
package org.jivesoftware.spark;

import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.MessageBuilder;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.jivesoftware.smackx.receipts.DeliveryReceipt;
import org.jivesoftware.smackx.receipts.DeliveryReceiptRequest;
import org.jivesoftware.spark.PresenceManager.ActivityVisibility;
import org.junit.Test;
import org.jxmpp.jid.impl.JidCreate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Tests that {@link DeliveryReceiptSender} sends, withholds and keeps delivery receipts as the activity rule says.
 */
public class DeliveryReceiptSenderTest {

    private final List<Message> sent = new ArrayList<>();
    private ActivityVisibility answer = ActivityVisibility.VISIBLE;
    private final DeliveryReceiptSender receipts = new DeliveryReceiptSender(contact -> answer, sent::add);

    /**
     * Creates a message from Alice with the given id that asks for a receipt.
     */
    private static Message request(String id) {
        MessageBuilder builder = StanzaBuilder.buildMessage(id)
            .ofType(Message.Type.chat)
            .from(JidCreate.fromOrThrowUnchecked("alice@example.org/phone"))
            .to(JidCreate.fromOrThrowUnchecked("me@example.org/spark"))
            .setBody("Hello");
        DeliveryReceiptRequest.addTo(builder);
        return builder.build();
    }

    /**
     * A contact that may see that the user is active gets a receipt for the message it sent.
     */
    @Test
    public void visibleContactGetsReceipt() {
        // Setup test fixture.
        answer = ActivityVisibility.VISIBLE;

        // Execute system under test.
        receipts.processStanza(request("m1"));

        // Verify result.
        assertEquals("One receipt should be sent to a contact that may see the user is active.", 1, sent.size());
        assertEquals("The receipt should confirm the message it answers.", "m1", DeliveryReceipt.from(sent.get(0)).getId());
    }

    /**
     * A contact that may not see that the user is active gets no receipt, and none is kept for later.
     */
    @Test
    public void hiddenContactGetsNoReceipt() {
        // Setup test fixture.
        answer = ActivityVisibility.HIDDEN;

        // Execute system under test.
        receipts.processStanza(request("m1"));

        // Verify result.
        assertEquals("No receipt should be sent to a contact that may not see the user is active.", 0, sent.size());
        assertEquals("No receipt should be kept for a contact that may not see the user is active.", 0, receipts.getPendingCount());
    }

    /**
     * A receipt is kept while it is not known whether it may be sent, and sent once that becomes known.
     */
    @Test
    public void unknownReceiptIsSentOnceKnown() {
        // Setup test fixture.
        answer = ActivityVisibility.UNKNOWN;
        receipts.processStanza(request("m1"));

        // Execute system under test.
        answer = ActivityVisibility.VISIBLE;
        receipts.sendPending();

        // Verify result.
        assertEquals("The kept receipt should be sent once it is known that it may be.", 1, sent.size());
        assertEquals("No receipt should remain kept after it was sent.", 0, receipts.getPendingCount());
    }

    /**
     * A kept receipt is dropped when it becomes known that it may not be sent.
     */
    @Test
    public void unknownReceiptIsDroppedWhenHidden() {
        // Setup test fixture.
        answer = ActivityVisibility.UNKNOWN;
        receipts.processStanza(request("m1"));

        // Execute system under test.
        answer = ActivityVisibility.HIDDEN;
        receipts.sendPending();

        // Verify result.
        assertEquals("The kept receipt should not be sent once it is known that it may not be.", 0, sent.size());
        assertEquals("The kept receipt should be dropped once it is known that it may not be sent.", 0, receipts.getPendingCount());
    }

    /**
     * A receipt that was kept again while being decided on is sent when the answer became known in the meantime.
     */
    @Test
    public void receiptKeptDuringDrainIsSentOnceKnown() {
        // Setup test fixture.
        List<ActivityVisibility> answers = new ArrayList<>(List.of(
            // Kept on arrival, and still unknown when checked again right after.
            ActivityVisibility.UNKNOWN, ActivityVisibility.UNKNOWN,
            // Kept again while being decided on, then known.
            ActivityVisibility.UNKNOWN, ActivityVisibility.VISIBLE));
        DeliveryReceiptSender racing = new DeliveryReceiptSender(contact -> answers.size() > 1 ? answers.remove(0) : answers.get(0), sent::add);
        racing.processStanza(request("m1"));

        // Execute system under test.
        racing.sendPending();

        // Verify result.
        assertEquals("The receipt should be sent once the answer is known, without waiting for another request.", 1, sent.size());
        assertEquals("No receipt should remain kept once it was sent.", 0, racing.getPendingCount());
    }

    /**
     * No more than a limited number of receipts is kept; the oldest are dropped.
     */
    @Test
    public void keptReceiptsAreLimited() {
        // Setup test fixture.
        answer = ActivityVisibility.UNKNOWN;

        // Execute system under test.
        for (int i = 0; i <= DeliveryReceiptSender.MAX_PENDING; i++) {
            receipts.processStanza(request("m" + i));
        }

        // Verify result.
        assertEquals("No more than the limit of receipts should be kept.", DeliveryReceiptSender.MAX_PENDING, receipts.getPendingCount());
        answer = ActivityVisibility.VISIBLE;
        receipts.sendPending();
        assertEquals("The oldest receipt should have been dropped.", "m1", DeliveryReceipt.from(sent.get(0)).getId());
    }
}
