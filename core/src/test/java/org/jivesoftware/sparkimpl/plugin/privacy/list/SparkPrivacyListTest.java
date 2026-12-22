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
package org.jivesoftware.sparkimpl.plugin.privacy.list;

import org.jivesoftware.smackx.privacy.PrivacyList;
import org.jivesoftware.smackx.privacy.packet.PrivacyItem;
import org.junit.Test;
import org.jxmpp.jid.BareJid;
import org.jxmpp.jid.impl.JidCreate;

import javax.swing.SwingUtilities;
import java.util.Collections;
import java.util.List;

import static java.util.Arrays.asList;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for deciding whether privacy list items hide the user's presence from a contact, with
 * {@link SparkPrivacyList#hidesPresenceFrom}.
 */
public class SparkPrivacyListTest {

    private static final BareJid CONTACT = JidCreate.bareFromOrThrowUnchecked("alice@example.org");

    /**
     * Creates an item that denies or allows outgoing presence only.
     */
    private static PrivacyItem presenceOut(PrivacyItem.Type type, String value, boolean allow, long order) {
        PrivacyItem item = new PrivacyItem(type, value, allow, order);
        item.setFilterPresenceOut(true);
        return item;
    }

    /**
     * Waits until the event dispatch thread handled what was posted to it so far, where the rules shown for editing
     * are replaced.
     */
    private static void awaitEventDispatchThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    /**
     * Checks the given items for the contact, who is in the group "Work" with a subscription of both.
     */
    private static boolean hides(PrivacyItem... items) {
        return SparkPrivacyList.hidesPresenceFrom(asList(items), CONTACT, Collections.singletonList("Work"), "both");
    }

    /**
     * Without items, presence is sent.
     */
    @Test
    public void emptyListHidesNothing() {
        // Setup test fixture.
        List<PrivacyItem> items = Collections.emptyList();

        // Execute system under test.
        boolean result = SparkPrivacyList.hidesPresenceFrom(items, CONTACT, Collections.emptyList(), "none");

        // Verify result.
        assertFalse("An empty privacy list should not hide the user's presence.", result);
    }

    /**
     * An item that denies outgoing presence to the contact's address hides it, as does one for their domain.
     */
    @Test
    public void denyForAddressOrDomainHides() {
        // Setup test fixture.
        PrivacyItem address = presenceOut(PrivacyItem.Type.jid, "alice@example.org", false, 1);
        PrivacyItem domain = presenceOut(PrivacyItem.Type.jid, "example.org", false, 1);

        // Execute system under test.
        boolean byAddress = hides(address);
        boolean byDomain = hides(domain);

        // Verify result.
        assertTrue("Denying outgoing presence to the contact's address should hide it.", byAddress);
        assertTrue("Denying outgoing presence to the contact's domain should hide it.", byDomain);
    }

    /**
     * Items that deny outgoing presence to the contact's group or subscription hide it.
     */
    @Test
    public void denyForGroupOrSubscriptionHides() {
        // Setup test fixture.
        PrivacyItem group = presenceOut(PrivacyItem.Type.group, "Work", false, 1);
        PrivacyItem subscription = presenceOut(PrivacyItem.Type.subscription, "both", false, 1);

        // Execute system under test.
        boolean byGroup = hides(group);
        boolean bySubscription = hides(subscription);

        // Verify result.
        assertTrue("Denying outgoing presence to the contact's group should hide it.", byGroup);
        assertTrue("Denying outgoing presence to the contact's subscription type should hide it.", bySubscription);
    }

    /**
     * Items for other contacts, groups or subscriptions do not hide presence from this one.
     */
    @Test
    public void denyForOthersHidesNothing() {
        // Setup test fixture.
        PrivacyItem other = presenceOut(PrivacyItem.Type.jid, "bob@example.org", false, 1);
        PrivacyItem group = presenceOut(PrivacyItem.Type.group, "Family", false, 2);
        PrivacyItem subscription = presenceOut(PrivacyItem.Type.subscription, "none", false, 3);

        // Execute system under test.
        boolean result = hides(other, group, subscription);

        // Verify result.
        assertFalse("Items that do not match the contact should not hide the user's presence.", result);
    }

    /**
     * An item that only blocks incoming messages does not hide the user's presence.
     */
    @Test
    public void messageOnlyItemHidesNothing() {
        // Setup test fixture.
        PrivacyItem item = new PrivacyItem(PrivacyItem.Type.jid, "alice@example.org", false, 1);
        item.setFilterMessage(true);

        // Execute system under test.
        boolean result = hides(item);

        // Verify result.
        assertFalse("An item that only blocks incoming messages should not hide the user's presence.", result);
    }

    /**
     * An item without stanza types blocks everything, outgoing presence included.
     */
    @Test
    public void itemForEverythingHides() {
        // Setup test fixture.
        PrivacyItem item = new PrivacyItem(PrivacyItem.Type.jid, "alice@example.org", false, 1);

        // Execute system under test.
        boolean result = hides(item);

        // Verify result.
        assertTrue("An item that blocks everything should hide the user's presence.", result);
    }

    /**
     * The first matching item in order decides, whatever the order in which the items are given.
     */
    @Test
    public void lowestOrderDecides() {
        // Setup test fixture.
        PrivacyItem deny = presenceOut(PrivacyItem.Type.group, "Work", false, 2);
        PrivacyItem allow = presenceOut(PrivacyItem.Type.jid, "alice@example.org", true, 1);

        // Execute system under test.
        boolean result = hides(deny, allow);

        // Verify result.
        assertFalse("An allowing item with a lower order should win over a later denying one.", result);
    }

    /**
     * A catch-all item that denies outgoing presence hides it from a contact that no earlier item matches.
     */
    @Test
    public void catchAllDenyHides() {
        // Setup test fixture.
        PrivacyItem other = presenceOut(PrivacyItem.Type.jid, "bob@example.org", true, 1);
        PrivacyItem catchAll = new PrivacyItem(false, 2);
        catchAll.setFilterPresenceOut(true);

        // Execute system under test.
        boolean result = hides(other, catchAll);

        // Verify result.
        assertTrue("A catch-all item that denies outgoing presence should hide it from an unmatched contact.", result);
    }

    /**
     * A list loaded from the server keeps its catch-all items for deciding what is hidden, although they are not shown
     * for editing.
     */
    @Test
    public void loadedListKeepsCatchAllForPolicy() {
        // Setup test fixture.
        PrivacyItem catchAll = new PrivacyItem(false, 2);
        catchAll.setFilterPresenceOut(true);
        PrivacyList serverList = new PrivacyList(true, false, "work", asList(presenceOut(PrivacyItem.Type.jid, "bob@example.org", true, 1), catchAll)) { };

        // Execute system under test.
        SparkPrivacyList list = new SparkPrivacyList(serverList);

        // Verify result.
        assertFalse("The catch-all item should not be shown for editing.", list.getPrivacyItems().contains(catchAll));
        assertTrue("The catch-all item should be part of the policy.", list.getPolicyItems().contains(catchAll));
        assertTrue("The catch-all item of a loaded list should hide presence from an unmatched contact.", SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), CONTACT, Collections.emptyList(), "both"));
    }

    /**
     * In a loaded list, a matching rule that allows the contact decides over a catch-all deny that comes after it.
     */
    @Test
    public void loadedListMatchingAllowBeforeCatchAllDeny() {
        // Setup test fixture.
        PrivacyItem catchAll = new PrivacyItem(false, 2);
        catchAll.setFilterPresenceOut(true);
        PrivacyList serverList = new PrivacyList(true, false, "work", asList(presenceOut(PrivacyItem.Type.jid, CONTACT.toString(), true, 1), catchAll)) { };

        // Execute system under test.
        SparkPrivacyList list = new SparkPrivacyList(serverList);

        // Verify result.
        assertFalse("A matching allow that comes before the catch-all deny should decide, so presence is not hidden.", SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), CONTACT, Collections.emptyList(), "both"));
    }

    /**
     * In a loaded list, a catch-all deny decides over a matching rule that allows the contact but comes after it.
     */
    @Test
    public void loadedListCatchAllDenyBeforeMatchingAllow() {
        // Setup test fixture.
        PrivacyItem catchAll = new PrivacyItem(false, 1);
        catchAll.setFilterPresenceOut(true);
        PrivacyList serverList = new PrivacyList(true, false, "work", asList(presenceOut(PrivacyItem.Type.jid, CONTACT.toString(), true, 2), catchAll)) { };

        // Execute system under test.
        SparkPrivacyList list = new SparkPrivacyList(serverList);

        // Verify result.
        assertTrue("A catch-all deny that comes before a matching allow should decide, so presence is hidden.", SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), CONTACT, Collections.emptyList(), "both"));
    }

    /**
     * Removing a rule in the editor does not change the policy that the check uses, until the server accepted the change.
     */
    @Test
    public void unsavedRemovalKeepsPolicy() {
        // Setup test fixture.
        PrivacyItem deny = presenceOut(PrivacyItem.Type.jid, CONTACT.toString(), false, 1);
        SparkPrivacyList list = new SparkPrivacyList(new PrivacyList(true, false, "work", asList(deny)) { });

        // Execute system under test.
        list.removeItem(deny);

        // Verify result.
        assertFalse("The removed rule should no longer be shown for editing.", list.getPrivacyItems().contains(deny));
        assertTrue("The removed rule should still apply until the server accepted the change.", SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), CONTACT, Collections.emptyList(), "both"));
    }

    /**
     * After a list was changed elsewhere, its new rules replace the old ones, both those shown for editing and those
     * that apply to everyone else.
     */
    @Test
    public void replaceItemsTakesNewRules() throws Exception {
        // Setup test fixture.
        PrivacyItem oldDeny = presenceOut(PrivacyItem.Type.jid, "alice@example.org", false, 1);
        PrivacyList serverList = new PrivacyList(true, false, "work", asList(oldDeny)) { };
        SparkPrivacyList list = new SparkPrivacyList(serverList);
        PrivacyItem newAllow = presenceOut(PrivacyItem.Type.jid, "bob@example.org", true, 1);
        PrivacyItem catchAll = new PrivacyItem(true, 2);

        // Execute system under test.
        list.replaceItems(asList(newAllow, catchAll));
        awaitEventDispatchThread();

        // Verify result.
        assertFalse("The old rule should be gone after the list was changed elsewhere.", list.getPolicyItems().contains(oldDeny));
        assertTrue("The new rule should be shown for editing.", list.getPrivacyItems().contains(newAllow));
        assertTrue("The new catch-all rule should be part of the policy.", list.getPolicyItems().contains(catchAll));
        assertFalse("The new rules should no longer hide the user's presence from the contact.", SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), CONTACT, Collections.emptyList(), "both"));
    }

    /**
     * Rules fetched from the server before the user changed the list here do not undo that change in the rules shown for
     * editing, so that the next save does not send the list without it; the check still takes the fetched rules.
     */
    @Test
    public void rulesFetchedBeforeAnEditKeepTheEdit() throws Exception {
        // Setup test fixture.
        PrivacyItem aliceDeny = presenceOut(PrivacyItem.Type.jid, "alice@example.org", false, 1);
        SparkPrivacyList list = new SparkPrivacyList(new PrivacyList(true, false, "work", asList(aliceDeny)) { });
        int editsSeen = list.getEditCount();
        PrivacyItem bobDeny = presenceOut(PrivacyItem.Type.jid, "bob@example.org", false, 2);
        list.addItem(bobDeny);

        // Execute system under test.
        list.replaceItems(asList(aliceDeny), editsSeen);
        awaitEventDispatchThread();

        // Verify result.
        assertTrue("A rule added while the list was being fetched should still be shown for editing, so that it is saved.", list.getPrivacyItems().contains(bobDeny));
        assertTrue("The rule that the server had should still be shown for editing.", list.getPrivacyItems().contains(aliceDeny));
        assertFalse("The check should use the rules that the server had, without the unsaved one.", list.getPolicyItems().contains(bobDeny));
    }

    /**
     * Rules fetched before a save was accepted, which may lack what was saved, do not replace the rules shown for
     * editing, so that a following save does not send the list without it; rules fetched after the save do.
     */
    @Test
    public void rulesFetchedBeforeASaveKeepTheSavedRule() throws Exception {
        // Setup test fixture.
        PrivacyItem aliceDeny = presenceOut(PrivacyItem.Type.jid, "alice@example.org", false, 1);
        SparkPrivacyList list = new SparkPrivacyList(new PrivacyList(true, false, "work", asList(aliceDeny)) { });
        PrivacyItem bobDeny = presenceOut(PrivacyItem.Type.jid, "bob@example.org", false, 2);
        list.addItem(bobDeny);
        int editsSeenBeforeSave = list.getEditCount();
        list.noteSaved();
        int editsSeenAfterSave = list.getEditCount();

        // Execute system under test.
        list.replaceItems(asList(aliceDeny), editsSeenBeforeSave);
        awaitEventDispatchThread();
        boolean keptAfterOlderFetch = list.getPrivacyItems().contains(bobDeny);
        list.replaceItems(asList(aliceDeny, bobDeny), editsSeenAfterSave);
        awaitEventDispatchThread();

        // Verify result.
        assertTrue("A saved rule should still be shown for editing after rules fetched before the save arrive.", keptAfterOlderFetch);
        assertTrue("Rules fetched after the save should be shown for editing.", list.getPrivacyItems().containsAll(asList(aliceDeny, bobDeny)));
    }
}
