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

import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.StanzaListener;
import org.jivesoftware.smack.XMPPConnection;
import org.jivesoftware.smack.filter.AndFilter;
import org.jivesoftware.smack.filter.MessageTypeFilter;
import org.jivesoftware.smack.filter.NotFilter;
import org.jivesoftware.smack.filter.StanzaExtensionFilter;
import org.jivesoftware.smack.filter.StanzaFilter;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.Stanza;
import org.jivesoftware.smackx.receipts.DeliveryReceipt;
import org.jivesoftware.smackx.receipts.DeliveryReceiptManager;
import org.jivesoftware.smackx.receipts.DeliveryReceiptRequest;
import org.jivesoftware.spark.PresenceManager.ActivityVisibility;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.privacy.PrivacyManager;
import org.jxmpp.jid.Jid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Answers requests for delivery receipts (XEP-0184) in place of Smack, so that a receipt only goes to a contact that
 * may see that the user is active ({@link PresenceManager#findActivityVisibility(Jid)}): a receipt shows that the user
 * is online. Receipts for messages that arrive while that is not known yet, such as the messages that were sent while
 * the user was offline and arrive while the privacy lists load, are kept until it is.
 */
public final class DeliveryReceiptSender implements StanzaListener {

    /**
     * The most receipts kept while it is not known whether they may be sent. Beyond it, the oldest are dropped.
     */
    static final int MAX_PENDING = 200;

    /**
     * Messages that ask for a receipt, as Smack itself answers them: not errors, and not group chat messages.
     */
    private static final StanzaFilter REQUESTS = new AndFilter(
        new NotFilter(MessageTypeFilter.ERROR),
        new NotFilter(MessageTypeFilter.GROUPCHAT),
        new StanzaExtensionFilter(DeliveryReceiptRequest.ELEMENT, DeliveryReceiptRequest.NAMESPACE));

    private final Function<Jid, ActivityVisibility> visibility;
    private final Consumer<Message> sender;
    /**
     * The receipts kept until it is known whether they may be sent, oldest first. Guarded by itself.
     */
    private final Deque<Message> pending = new ArrayDeque<>();

    /**
     * Creates a sender that decides with the given rule, and sends with the given action.
     */
    DeliveryReceiptSender(Function<Jid, ActivityVisibility> visibility, Consumer<Message> sender) {
        this.visibility = visibility;
        this.sender = sender;
    }

    /**
     * Stops Smack from answering requests for delivery receipts on the given connection, and answers them instead.
     */
    public static void install(XMPPConnection connection) {
        DeliveryReceiptManager.getInstanceFor(connection).setAutoReceiptMode(DeliveryReceiptManager.AutoReceiptMode.disabled);
        DeliveryReceiptSender receipts = new DeliveryReceiptSender(PresenceManager::findActivityVisibility, receipt -> {
            try {
                connection.sendStanza(receipt);
            } catch (SmackException.NotConnectedException e) {
                Log.debug("Could not send a delivery receipt to " + receipt.getTo() + ", as the connection is closed.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        connection.addAsyncStanzaListener(receipts, REQUESTS);
        PrivacyManager.addKnownListener(receipts::sendPending);
    }

    @Override
    public void processStanza(Stanza stanza) {
        Message receipt = DeliveryReceiptManager.receiptMessageFor((Message) stanza);
        if (receipt == null) {
            return;
        }
        if (!decide(receipt)) {
            return;
        }
        // The answer may have become known after it was asked, without anything left to tell this sender.
        if (visibility.apply(receipt.getTo()) != ActivityVisibility.UNKNOWN) {
            sendPending();
        }
    }

    /**
     * Sends the kept receipts that may now be sent, and drops those that may not. Keeps those that are still unknown.
     */
    void sendPending() {
        List<Message> receipts;
        synchronized (pending) {
            receipts = new ArrayList<>(pending);
            pending.clear();
        }
        Message kept = null;
        for (Message receipt : receipts) {
            if (decide(receipt)) {
                kept = receipt;
            }
        }
        // The answer may have become known while receipts were taken out to decide on, after the notice that it did.
        if (kept != null && visibility.apply(kept.getTo()) != ActivityVisibility.UNKNOWN) {
            sendPending();
        }
    }

    /**
     * Sends a receipt, drops it, or keeps it, as the rule says. Returns true if it was kept.
     */
    private boolean decide(Message receipt) {
        switch (visibility.apply(receipt.getTo())) {
            case VISIBLE:
                sender.accept(receipt);
                return false;
            case HIDDEN:
                return false;
            default:
                synchronized (pending) {
                    pending.addLast(receipt);
                    if (pending.size() > MAX_PENDING) {
                        Message dropped = pending.removeFirst();
                        Log.debug("Dropped the delivery receipt for message " + DeliveryReceipt.from(dropped).getId() + " to " + dropped.getTo() + ", as too many are waiting for the privacy lists.");
                    }
                }
                return true;
        }
    }

    /**
     * Get the number of receipts kept until it is known whether they may be sent.
     */
    int getPendingCount() {
        synchronized (pending) {
            return pending.size();
        }
    }
}
