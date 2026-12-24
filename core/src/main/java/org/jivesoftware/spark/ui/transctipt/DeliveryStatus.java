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

import org.jivesoftware.resource.Res;

/**
 * How far a message that the local user sent has progressed towards being read by its recipient. A status only ever
 * moves forward, in the order in which the values are declared.
 */
public enum DeliveryStatus {

    /**
     * The progress of the message is not tracked (for example: it was received, or restored from history).
     */
    NONE(null),

    /**
     * The message has not left this client yet: it is being sent, or sending it failed.
     */
    PENDING("message.status.pending"),

    /**
     * The message could not be sent, or was returned with an error. It is ordered before {@link #SENT} so that a
     * displayed marker does not apply to it, but a later receipt or marker for the message itself still does.
     */
    FAILED("message.status.failed"),

    /**
     * The message was handed to the server.
     */
    SENT("message.status.sent"),

    /**
     * A client of the recipient acknowledged that it received the message (XEP-0184: Message Delivery Receipts).
     */
    DELIVERED("message.status.delivered"),

    /**
     * A client of the recipient showed the message, or a later one, to the recipient (XEP-0333: Displayed Markers).
     */
    DISPLAYED("message.status.displayed");

    private final String i18nKey;

    DeliveryStatus(String i18nKey) {
        this.i18nKey = i18nKey;
    }

    /**
     * Get the localized description of this status, or null if it is not shown to the end user.
     */
    public String getDescription() {
        return i18nKey == null ? null : Res.getString(i18nKey);
    }

    /**
     * Something whose delivery status can be tracked, such as a message in a transcript.
     */
    interface Tracked {

        /**
         * Get the stanza id of the message, or null if it has none.
         */
        String getMessageId();

        /**
         * Get the current delivery status.
         */
        DeliveryStatus getDeliveryStatus();

        /**
         * Replace the current delivery status.
         */
        void setDeliveryStatus(DeliveryStatus status);
    }

    /**
     * Applies a status update to the tracked messages of a conversation.
     *
     * The update applies to the most recent tracked message with the given id. A message is tracked when its status is
     * not {@link #NONE}. Unknown ids are ignored, and statuses never move backward. As a displayed marker means that
     * all messages up to that point were displayed, {@link #DISPLAYED} also applies to every message before the one it
     * names that was at least {@link #SENT}. A message that is still {@link #PENDING} never left this client.
     * {@link #FAILED} applies only to a message that is pending or sent: once a message was delivered, a later error
     * does not undo that. Only {@link #DELIVERED} or {@link #DISPLAYED} replaces it, as only the contact can show that
     * the message arrived after all.
     *
     * @param entries the entries of the conversation, oldest first. Entries that are not {@link Tracked} are skipped.
     * @param messageId the stanza id of the message that the update refers to.
     * @param status the new status.
     * @return true if the status of any message changed.
     */
    static boolean update(Iterable<?> entries, String messageId, DeliveryStatus status) {
        if (messageId == null || status == NONE) {
            return false;
        }
        int targetIndex = -1;
        int index = 0;
        for (Object entry : entries) {
            if (entry instanceof Tracked) {
                Tracked tracked = (Tracked) entry;
                if (tracked.getDeliveryStatus() != NONE && messageId.equals(tracked.getMessageId())) {
                    targetIndex = index;
                }
            }
            index++;
        }
        if (targetIndex < 0) {
            return false;
        }
        boolean changed = false;
        index = 0;
        for (Object entry : entries) {
            if (index > targetIndex) {
                break;
            }
            boolean isTarget = index == targetIndex;
            if ((isTarget || status == DISPLAYED) && entry instanceof Tracked) {
                Tracked tracked = (Tracked) entry;
                DeliveryStatus current = tracked.getDeliveryStatus();
                // An earlier message that never left this client (its sending failed) was not displayed either.
                boolean eligible = isTarget ? current != NONE : current.compareTo(SENT) >= 0;
                boolean forward;
                if (status == FAILED) {
                    forward = current == PENDING || current == SENT;
                } else if (current == FAILED) {
                    // Only the contact can show that a failed message arrived after all; a late 'sent' cannot.
                    forward = status == DELIVERED || status == DISPLAYED;
                } else {
                    forward = current.compareTo(status) < 0;
                }
                if (eligible && forward) {
                    tracked.setDeliveryStatus(status);
                    changed = true;
                }
            }
            index++;
        }
        return changed;
    }
}
