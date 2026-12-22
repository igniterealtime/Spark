/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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

import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smackx.privacy.PrivacyList;
import org.jivesoftware.smackx.privacy.PrivacyListManager;
import org.jivesoftware.smackx.privacy.packet.PrivacyItem;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.BareJid;
import org.jivesoftware.sparkimpl.plugin.privacy.PrivacyManager;

import javax.swing.SwingUtilities;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * @author Zolotarev Konstantin, Bergunde Holger
 */
public class SparkPrivacyList {

    /**
     * List name will be used to identify PrivacyList
     */
    private final String _listName;
    private boolean _isActive;
    private boolean _isDefault;
    private final List<PrivacyItem> _privacyItems = new CopyOnWriteArrayList<>();
    /**
     * The items as the server applies them: those it last sent or accepted, including the items without a type, which
     * are not shown for editing. Edits count only once the server accepted them. Replaced as a whole, never changed.
     */
    private volatile List<PrivacyItem> policy;
    /**
     * Counts the changes that the user made to the rules here, so that rules fetched from the server before one of
     * them do not undo it. Changed on the event dispatch thread, where the rules are edited and saved.
     */
    private volatile int edits;
    private final PrivacyList _myPrivacyList;
    private final CopyOnWriteArrayList<SparkPrivacyItemListener> _listeners = new CopyOnWriteArrayList<>();

    public SparkPrivacyList(PrivacyList list) {
        _listName = list.getName();
        _myPrivacyList = list;
        _isActive = _myPrivacyList.isActiveList();
        _isDefault = _myPrivacyList.isDefaultList();
        loadItems();
    }

    private void loadItems() {
       List<PrivacyItem> itemList = _myPrivacyList.getItems();
       policy = toPolicy(itemList);
       for (PrivacyItem item: itemList)
       {
           if (item.getType() == null)
               continue;
           else if (item.getValue() == null)
               removeItem(item);
           else
           _privacyItems.add(item);
       }   
    }

    /**
     * Get maximal Order value from PrivacyItemList
     */
    private long getMaxItemOrder() {
        if(getLastItem() != null) {
            return getLastItem().getOrder().longValue();
        }
        return 1;
    }
 
    /**
     * Checks is jid already blocked
     * @param jid user to check
     */
    public boolean isBlockedItem(String jid) {
        return searchPrivacyItem(jid) != null;
    }

    /**
     * Get last PrivacyItem from list ordered by PrivacyItem.order
     */
    public PrivacyItem getLastItem() {
        long order = 0;
        PrivacyItem item = null;
        for (PrivacyItem privacyItem : _privacyItems) {
            final long itemsOrder = privacyItem.getOrder().longValue();
            if (order < itemsOrder) {
                order = itemsOrder;
                item = privacyItem;
            }
        }
        return item;
    }

    /**
     * Return order id for new PrivacyItem
     */
    public long getNewItemOrder() {
        return (getMaxItemOrder()+1);
    }

    /**
     * Search privancyItem using Type & value
     * 
     * @param value value of item
     * @return privacyItem or null if Item not found
     */
    private PrivacyItem searchPrivacyItem(String value) {
        for (PrivacyItem privacyItem : getPrivacyItems()) {
            if ( privacyItem.getValue().equalsIgnoreCase(value)) {
                return privacyItem;
            }
        }
        return null; //error
    }

    /**
     * Search privancyItem using Type & value
     *
     * @param type type of privacy item
     * @param value value of item
     * @return privacyItem or null if Item not found
     */
    //TODO REMOVE
    @SuppressWarnings("unused")
    private PrivacyItem searchPrivacyItem(PrivacyItem.Type type, String value) {
        for (PrivacyItem privacyItem : getPrivacyItems()) {
            if ( privacyItem.getValue().equalsIgnoreCase(value) && privacyItem.getType() == type ) {
                return privacyItem;
            }
        }
        return null; //error
    }

    /**
     * Search privancyItem using Type & value
     *
     * @param type type of privacy item
     * @param value value of item
     * @return privacyItem id of item into PrivacyItems or -1 on Item not found
     */
    public ArrayList<PrivacyItem> searchPrivacyItems(PrivacyItem.Type type, String value) {
        ArrayList<PrivacyItem> items = new ArrayList<>();
        for (PrivacyItem privacyItem : getPrivacyItems()) {
            if ( privacyItem.getValue().equalsIgnoreCase(value) && privacyItem.getType() == type ) {
                items.add(privacyItem);
            }
        }
        return items; //error
    }

    public void addItem (PrivacyItem item) {
        edits++;
        _privacyItems.add(item);
        fireItemAdded(item);
    }

    public void removeItem(PrivacyItem item) {
        edits++;
        _privacyItems.remove(item);
        fireItemRemoved(item);
    }
    
    public void removeItem(String name) {
        edits++;
        List<PrivacyItem> tempList = new ArrayList<>( _privacyItems );
        for (PrivacyItem item: tempList)
        {
            if (item.getValue().equals(name))
            {
                _privacyItems.remove(item);
                fireItemRemoved(item);
            }
        }
    }

    /**
     * Get the number of changes that the user made to the rules here, and of saves the server accepted; see
     * {@link #replaceItems(List, int)}.
     */
    public int getEditCount() {
        return edits;
    }

    /**
     * Counts a save that the server accepted as a change, so that rules fetched before it are not used for editing:
     * they may lack what was saved, and a later save would then send the list without it. Rules fetched after it are.
     */
    void noteSaved() {
        edits++;
    }
    
    /**
     * Returns Privasy List name
     */
    public String getListName() {
        return _listName;
    }

    /**
     * Answer the privacy list items with the allowed and blocked permissions.
     */
    public ArrayList<PrivacyItem> getPrivacyItems() {
        return new ArrayList<>( _privacyItems );
    }

    /**
     * Replaces the items of this list with those that the server now has, after the list was changed elsewhere, such as
     * by another client of the user.
     */
    public void replaceItems(List<PrivacyItem> items) {
        replaceItems(items, edits);
    }

    /**
     * Replaces the items of this list with those that the server had when they were fetched, which was when the user
     * had made {@code editsSeen} changes here (see {@link #getEditCount()}). The policy that the check uses takes them
     * at once. The rules shown for editing take them on the event dispatch thread, where they are edited and saved, so
     * that a save never sends a list that is being replaced; and only if the user changed nothing since they were
     * fetched, as the server did not have that change yet, and the save of it fetches the rules again.
     */
    public void replaceItems(List<PrivacyItem> items, int editsSeen) {
        List<PrivacyItem> shown = new ArrayList<>();
        for (PrivacyItem item : items) {
            if (item.getType() != null && item.getValue() != null) {
                shown.add(item);
            }
        }
        policy = toPolicy(items);
        Runnable replace = () -> {
            if (edits != editsSeen) {
                Log.debug("Not replacing the rules of privacy list '" + _listName + "' for editing, as they were changed here since they were fetched.");
                return;
            }
            _privacyItems.clear();
            _privacyItems.addAll(shown);
        };
        if (SwingUtilities.isEventDispatchThread()) {
            replace.run();
        } else {
            SwingUtilities.invokeLater(replace);
        }
    }

    /**
     * Get all items of this list as the server applies them, including those that apply to everyone else: what the
     * server last sent or accepted. Edits that were not saved, or that the server refused, do not count.
     */
    public List<PrivacyItem> getPolicyItems() {
        return policy;
    }

    /**
     * Get an unchangeable copy of the items that can apply to a contact: those without a type, and those with a type and
     * a value.
     */
    private static List<PrivacyItem> toPolicy(List<PrivacyItem> items) {
        List<PrivacyItem> policy = new ArrayList<>(items.size());
        for (PrivacyItem item : items) {
            if (item.getType() == null || item.getValue() != null) {
                policy.add(item);
            }
        }
        return Collections.unmodifiableList(policy);
    }

    /**
     * Checks if privacy list items stop the user's presence from reaching a contact (XEP-0016). The first item, in
     * order, that matches the contact and covers outgoing presence decides; when no item does, presence is sent.
     *
     * @param items the items of a privacy list, in any order.
     * @param contact the bare address of the contact.
     * @param groups the names of the roster groups that the contact is in.
     * @param subscription the subscription of the contact in the roster: both, to, from or none.
     */
    public static boolean hidesPresenceFrom(Collection<PrivacyItem> items, BareJid contact, Collection<String> groups, String subscription) {
        List<PrivacyItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingLong(item -> item.getOrder().longValue()));
        for (PrivacyItem item : sorted) {
            if ((item.isFilterPresenceOut() || item.isFilterEverything()) && matches(item, contact, groups, subscription)) {
                return !item.isAllow();
            }
        }
        return false;
    }

    /**
     * Checks if a privacy list item applies to a contact. An item for an address matches the contact's bare address
     * or domain; an item without a type matches everyone.
     */
    private static boolean matches(PrivacyItem item, BareJid contact, Collection<String> groups, String subscription) {
        if (item.getType() == null) {
            return true;
        }
        String value = item.getValue();
        switch (item.getType()) {
            case jid:
                return value.equalsIgnoreCase(contact.toString()) || value.equalsIgnoreCase(contact.getDomain().toString());
            case group:
                return groups.contains(value);
            case subscription:
                return value.equals(subscription);
            default:
                return false;
        }
    }

    /**
     * Is PrivacyList Active
     */
    public boolean isActive() {
        return _isActive;
    }

    /**
     * Is PrivacyList set as default
     */
    public boolean isDefault() {
       return _isDefault;
    }

    /**
     * Set PrivacyList as active on server
     */
    public void setListAsActive(boolean active)
    {
       _isActive = active;
//       if (active)
//       {
//           fireListActivated();
//       }
    }

    /**
     * Store PrivacyList on server
     */
    public void save() {
        PrivacyItem item = new PrivacyItem(true, 999999);
        // The list on the server ends with this item, in place of what it ended with before.
        List<PrivacyItem> sent = new ArrayList<>(_privacyItems);
        sent.add(item);
        PrivacyManager privacy = PrivacyManager.getInstance();
        privacy.beginSave();
        try {
            PrivacyListManager manager = privacy.getPrivacyListManager();
            manager.updatePrivacyList(getListName(), sent);
            noteSaved();
            policy = toPolicy(sent);
            manager.getPrivacyList(_listName).getItems().remove(item);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (XMPPException | SmackException e) {
            // The server keeps the items it had, and so does the policy that the check uses.
            Log.error("Could not save PrivacyList " + _listName, e);
        } finally {
            privacy.endSave(_listName);
        }
    }

    /**
     * @return listName
     */
    @Override
    public String toString() {
        return getListName();
    }

    /**
     * @param item user was added into blockList
     */
    private void fireItemAdded( PrivacyItem item ) {
        for ( final SparkPrivacyItemListener listener : _listeners )
        {
            try
            {
                listener.itemAdded( item, _listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyItemListener (" + listener + ") threw an exception while processing a 'itemAdded' event for: " + item + " on list: " + _listName, e );
            }
        }
    }

    /**
     * @param item user removed from blackList
     */
    private void fireItemRemoved( PrivacyItem item ) {
        for ( final SparkPrivacyItemListener listener : _listeners )
        {
            try
            {
                listener.itemRemoved( item, _listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyItemListener (" + listener + ") threw an exception while processing a 'itemRemoved' event for: " + item + " on list: " + _listName, e );
            }
        }
    }

    public void addSparkPrivacyListener(SparkPrivacyItemListener listener)
    {
        _listeners.addIfAbsent(listener);
    }
    
    public void removeSparkPrivacyListener(SparkPrivacyItemListener listener)
    {
        _listeners.remove(listener);
    }

    public void setListIsDefault(boolean b) {
       _isDefault = b;   
    }

}
