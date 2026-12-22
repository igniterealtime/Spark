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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for applying status updates to a conversation with {@link DeliveryStatus#update(Iterable, String, DeliveryStatus)}.
 */
public class DeliveryStatusTest {

    /**
     * A minimal tracked message.
     */
    private static final class Entry implements DeliveryStatus.Tracked {
        private final String id;
        private DeliveryStatus status;

        /**
         * Creates a message with the given id and status.
         */
        Entry(String id, DeliveryStatus status) {
            this.id = id;
            this.status = status;
        }

        @Override
        public String getMessageId() {
            return id;
        }

        @Override
        public DeliveryStatus getDeliveryStatus() {
            return status;
        }

        @Override
        public void setDeliveryStatus(DeliveryStatus status) {
            this.status = status;
        }
    }

    /**
     * A delivery receipt applies only to the message that it names.
     */
    @Test
    public void deliveredAppliesOnlyToNamedMessage() {
        // Setup test fixture.
        Entry first = new Entry("a", DeliveryStatus.SENT);
        Entry second = new Entry("b", DeliveryStatus.SENT);
        List<Entry> entries = asList(first, second);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "b", DeliveryStatus.DELIVERED);

        // Verify result.
        assertTrue("Marking a sent message as delivered should be reported as a change.", changed);
        assertEquals("The named message should be delivered.", DeliveryStatus.DELIVERED, second.status);
        assertEquals("An earlier message should not be affected by a receipt for a later one.", DeliveryStatus.SENT, first.status);
    }

    /**
     * A displayed marker also applies to all earlier tracked messages, but not to later ones or untracked ones.
     */
    @Test
    public void displayedAppliesToAllEarlierTrackedMessages() {
        // Setup test fixture.
        Entry first = new Entry("a", DeliveryStatus.SENT);
        Entry received = new Entry("x", DeliveryStatus.NONE);
        Entry second = new Entry("b", DeliveryStatus.DELIVERED);
        Entry third = new Entry("c", DeliveryStatus.SENT);
        List<Entry> entries = asList(first, received, second, third);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "b", DeliveryStatus.DISPLAYED);

        // Verify result.
        assertTrue("A displayed marker for a delivered message should be reported as a change.", changed);
        assertEquals("An earlier sent message should be displayed too.", DeliveryStatus.DISPLAYED, first.status);
        assertEquals("The named message should be displayed.", DeliveryStatus.DISPLAYED, second.status);
        assertEquals("A received (untracked) message should stay untracked.", DeliveryStatus.NONE, received.status);
        assertEquals("A later message should not be affected.", DeliveryStatus.SENT, third.status);
    }

    /**
     * A status never moves backward, for example when a receipt arrives after a displayed marker.
     */
    @Test
    public void statusNeverMovesBackward() {
        // Setup test fixture.
        Entry message = new Entry("a", DeliveryStatus.DISPLAYED);
        List<Entry> entries = asList(message);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "a", DeliveryStatus.DELIVERED);

        // Verify result.
        assertFalse("A late delivery receipt should not be reported as a change.", changed);
        assertEquals("A displayed message should stay displayed.", DeliveryStatus.DISPLAYED, message.status);
    }

    /**
     * An update for an id that does not belong to a tracked message is ignored.
     */
    @Test
    public void unknownIdIsIgnored() {
        // Setup test fixture.
        Entry sent = new Entry("a", DeliveryStatus.SENT);
        Entry received = new Entry("b", DeliveryStatus.NONE);
        List<Entry> entries = asList(sent, received);

        // Execute system under test.
        boolean unknown = DeliveryStatus.update(entries, "zzz", DeliveryStatus.DISPLAYED);
        boolean untracked = DeliveryStatus.update(entries, "b", DeliveryStatus.DISPLAYED);

        // Verify result.
        assertFalse("An unknown id should not change anything.", unknown);
        assertFalse("An id of an untracked (received) message should not change anything.", untracked);
        assertEquals("The sent message should be untouched.", DeliveryStatus.SENT, sent.status);
        assertEquals("The received message should stay untracked.", DeliveryStatus.NONE, received.status);
    }

    /**
     * Entries that are not tracked messages, such as notifications, are skipped.
     */
    @Test
    public void otherEntriesAreSkipped() {
        // Setup test fixture.
        Entry message = new Entry("a", DeliveryStatus.PENDING);
        List<Object> entries = asList("a notification", message);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "a", DeliveryStatus.SENT);

        // Verify result.
        assertTrue("A pending message should be marked as sent.", changed);
        assertEquals("The message should be sent.", DeliveryStatus.SENT, message.status);
    }

    /**
     * A displayed marker does not apply to an earlier message that is still pending, as that message failed to leave
     * this client and cannot have been read.
     */
    @Test
    public void displayedSkipsEarlierPendingMessage() {
        // Setup test fixture.
        Entry failed = new Entry("a", DeliveryStatus.PENDING);
        Entry sent = new Entry("b", DeliveryStatus.SENT);
        List<Entry> entries = asList(failed, sent);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "b", DeliveryStatus.DISPLAYED);

        // Verify result.
        assertTrue("Marking a sent message as displayed should be reported as a change.", changed);
        assertEquals("The named message should be displayed.", DeliveryStatus.DISPLAYED, sent.status);
        assertEquals("A message that never left this client should stay pending.", DeliveryStatus.PENDING, failed.status);
    }

    /**
     * An error for a sent message marks only that message as failed.
     */
    @Test
    public void failedMarksOnlyNamedSentMessage() {
        // Setup test fixture.
        Entry earlier = new Entry("a", DeliveryStatus.SENT);
        Entry bounced = new Entry("b", DeliveryStatus.SENT);
        List<Entry> entries = asList(earlier, bounced);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(entries, "b", DeliveryStatus.FAILED);

        // Verify result.
        assertTrue("Marking a sent message as failed should be reported as a change.", changed);
        assertEquals("The bounced message should be failed.", DeliveryStatus.FAILED, bounced.status);
        assertEquals("An earlier message should not be affected by the error of another.", DeliveryStatus.SENT, earlier.status);
    }

    /**
     * An error does not undo a delivery that the contact already confirmed.
     */
    @Test
    public void failedDoesNotUndoDelivered() {
        // Setup test fixture.
        Entry delivered = new Entry("a", DeliveryStatus.DELIVERED);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(asList(delivered), "a", DeliveryStatus.FAILED);

        // Verify result.
        assertFalse("An error for a delivered message should be ignored.", changed);
        assertEquals("The message should stay delivered.", DeliveryStatus.DELIVERED, delivered.status);
    }

    /**
     * A receipt for a message that was marked as failed shows that it was delivered after all.
     */
    @Test
    public void receiptOverridesFailed() {
        // Setup test fixture.
        Entry message = new Entry("a", DeliveryStatus.FAILED);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(asList(message), "a", DeliveryStatus.DELIVERED);

        // Verify result.
        assertTrue("A receipt for a failed message should be reported as a change.", changed);
        assertEquals("The message should be delivered.", DeliveryStatus.DELIVERED, message.status);
    }

    /**
     * A displayed marker for a later message does not apply to an earlier message that failed.
     */
    @Test
    public void displayedSkipsEarlierFailedMessage() {
        // Setup test fixture.
        Entry failed = new Entry("a", DeliveryStatus.FAILED);
        Entry sent = new Entry("b", DeliveryStatus.SENT);
        List<Entry> entries = asList(failed, sent);

        // Execute system under test.
        DeliveryStatus.update(entries, "b", DeliveryStatus.DISPLAYED);

        // Verify result.
        assertEquals("The named message should be displayed.", DeliveryStatus.DISPLAYED, sent.status);
        assertEquals("A message that failed should stay failed.", DeliveryStatus.FAILED, failed.status);
    }

    /**
     * A 'sent' update that arrives after an error for the same message does not hide the failure.
     */
    @Test
    public void sentDoesNotUndoFailed() {
        // Setup test fixture.
        Entry message = new Entry("a", DeliveryStatus.FAILED);

        // Execute system under test.
        boolean changed = DeliveryStatus.update(asList(message), "a", DeliveryStatus.SENT);

        // Verify result.
        assertFalse("A late 'sent' update for a failed message should be ignored.", changed);
        assertEquals("The message should stay failed.", DeliveryStatus.FAILED, message.status);
    }
}
