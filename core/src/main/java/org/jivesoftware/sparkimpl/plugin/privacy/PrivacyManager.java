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
package org.jivesoftware.sparkimpl.plugin.privacy;

import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.XMPPConnection;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smack.roster.RosterEntry;
import org.jivesoftware.smack.roster.RosterGroup;
import org.jivesoftware.smack.roster.packet.RosterPacket;
import org.jivesoftware.smack.packet.StanzaError;
import org.jivesoftware.smackx.privacy.PrivacyList;
import org.jivesoftware.smackx.privacy.PrivacyListListener;
import org.jivesoftware.smackx.privacy.PrivacyListManager;
import org.jivesoftware.smackx.privacy.packet.PrivacyItem;
import org.jivesoftware.spark.PresenceManager;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.util.TaskEngine;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.privacy.list.PrivacyPresenceHandler;
import org.jivesoftware.sparkimpl.plugin.privacy.list.SparkPrivacyList;
import org.jivesoftware.sparkimpl.plugin.privacy.list.SparkPrivacyListListener;
import org.jxmpp.jid.BareJid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author Zolotarev Konstantin, Bergunde Holger
 */
public class PrivacyManager {
    /**
     * The instance, set only once it has loaded the privacy lists, so that {@link #findLoaded()} can read it without
     * waiting for the loading to finish.
     */
    private static volatile PrivacyManager singleton;
    /**
     * Tasks to run whenever the privacy lists become known; see {@link #addKnownListener(Runnable)}.
     */
    private static final List<Runnable> KNOWN_LISTENERS = new CopyOnWriteArrayList<>();
    private static final Object LOCK = new Object();

    // XEP-0126. To help ensure cross-client compatibility, 
    // it is RECOMMENDED to use the privacy list names "visible" and "invisible" 
    // for simple global visibility and invisibility respectively. 
    // It is also RECOMMENDED to use list names of the form "visible-to-GroupName" 
    // and "invisible-to-JID" for simple lists that implement visibility or invisibility 
    // with regard to roster groups and JIDs. Obviously list names could become rather complex, 
    // such as "visible-to-Group1 Group2 Group3".
    private static final String INVISIBLE_LIST_NAME = "invisible";
    private final List<SparkPrivacyList> _privacyLists = new CopyOnWriteArrayList<>();
    private final PrivacyListManager privacyManager;
    private final PrivacyPresenceHandler _presenceHandler = new PrivacyPresenceHandler();
    private final CopyOnWriteArrayList<SparkPrivacyListListener> _listListeners = new CopyOnWriteArrayList<>();
    /**
     * Whether the server supports privacy lists. False also while that is not known; see {@link #loaded}.
     */
    private volatile boolean _active;
    /**
     * How long to wait before each new attempt, after asking the server whether it supports privacy lists, or loading
     * the lists, failed. Once they are used up, Spark stops trying until something else makes it load the lists.
     */
    private static final long[] RETRY_SECONDS = {30, 120, 600};
    /**
     * Whether an attempt to load all lists again, after loading or updating them failed, is waiting to run.
     */
    private volatile boolean retryScheduled;
    /**
     * Loads and updates the lists from the server one at a time, in the order requested, so that an older answer from
     * the server never replaces a newer one, and an update never overlaps the loading at login.
     */
    /**
     * Counts the changes of the default list made from this client, so that a fetch that started before such a change
     * does not undo it. Changed, and compared, while holding {@link #defaultLock}.
     */
    private volatile int defaultChanges;
    /**
     * Set when activating a list did not complete, so that which list is active for this session is unknown, until a
     * fetch of all lists tells.
     */
    private volatile boolean activeListUnknown;
    /**
     * Guards the default list flags against a change made here and a fetch applying them at the same time.
     */
    private final Object defaultLock = new Object();
    private final ScheduledExecutorService updates = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "Privacy list updates");
        thread.setDaemon(true);
        return thread;
    });
    /**
     * Whether the lists are known: loaded, or not supported by the server. False when asking the server failed, until
     * all lists have been updated successfully.
     */
    private volatile boolean loaded;
    /**
     * Whether this session made the server apply the list that hides the user's presence from everyone. Spark does not
     * keep that list with the others, so the check for hidden presence uses this instead.
     */
    private volatile boolean invisibleListActive;
    /**
     * Whether the list that hides the user's presence from everyone is the default list, which the server applies when
     * no list is active. Spark does not keep that list with the others, so the check for hidden presence uses this.
     */
    private volatile boolean invisibleListDefault;
    /**
     * The number of updates from the server, after changes made elsewhere, that are still running. While any is, the
     * lists are not known.
     */
    private final AtomicInteger pendingUpdates = new AtomicInteger();
    /**
     * Whether an update from the server failed, which leaves the lists unknown until all of them have been updated.
     */
    private volatile boolean updateFailed;
    private SparkPrivacyList previousActiveList;

    private PrivacyManager() {
        XMPPConnection conn = SparkManager.getConnection();
        if (conn == null) {
            Log.error("Privacy plugin: Connection not initialized.");
        }
        privacyManager = PrivacyListManager.getInstanceFor(conn);

        Boolean supported = checkIfPrivacyIsSupported();
        if (supported == null) {
            scheduleSupportRetry(0);
        } else if (supported) {
            startUsing();
            loadInOrder();
        } else {
            loaded = true;
        }
        Log.debug("Privacy lists: supported by the server: " + supported + ", known: " + loaded + ".");
    }

    /**
     * Starts using privacy lists, once the server confirmed that it supports them.
     */
    private void startUsing() {
        _active = true;
        // Registered before loading, so that no change made elsewhere in the meantime is missed.
        privacyManager.addListener(new PushListener());
    }

    /**
     * Asks the server again, after a delay, whether it supports privacy lists, as asking failed before. A server that
     * answered is not asked again.
     */
    private void scheduleSupportRetry(int attempt) {
        if (attempt >= RETRY_SECONDS.length) {
            Log.debug("Could not find out whether the server supports privacy lists after " + attempt + " retries. Activity stays hidden from contacts for this session.");
            return;
        }
        updates.schedule(() -> {
            Boolean supported = checkIfPrivacyIsSupported();
            Log.debug("Retry " + (attempt + 1) + " of the privacy list support check: supported by the server: " + supported + ".");
            if (supported == null) {
                scheduleSupportRetry(attempt + 1);
            } else if (supported) {
                startUsing();
                loadLists();
            } else {
                loaded = true;
            }
            fireIfKnown();
        }, RETRY_SECONDS[attempt], TimeUnit.SECONDS);
    }

    /**
     * Loads the lists, on the update thread. The lists count as known only if this succeeds.
     */
    private void loadLists() {
        if (initializePrivacyLists()) {
            loaded = true;
        } else {
            scheduleRetry(0);
        }
    }

    /**
     * Loads all lists again after a delay, as loading or updating them failed, unless an attempt is already waiting.
     * Stops after a few attempts; until one succeeds, the lists are not known.
     */
    private void scheduleRetry(int attempt) {
        if (retryScheduled) {
            return;
        }
        if (attempt >= RETRY_SECONDS.length) {
            Log.debug("Could not load the privacy lists after " + attempt + " retries. Activity stays hidden from contacts until they load.");
            return;
        }
        retryScheduled = true;
        updates.schedule(() -> {
            retryScheduled = false;
            pendingUpdates.incrementAndGet();
            Log.debug("Retry " + (attempt + 1) + " of loading the privacy lists.");
            runUpdate(null, attempt + 1);
        }, RETRY_SECONDS[attempt], TimeUnit.SECONDS);
    }

    /**
     * Loads the lists on the update thread, so that updates for changes made elsewhere during loading run after it, and
     * waits for that. The lists count as known only if this succeeds.
     */
    private void loadInOrder() {
        Future<?> loading = updates.submit(this::loadLists);
        try {
            loading.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            Log.error("Could not load the privacy lists.", e.getCause());
        }
    }

    /**
     * Starts loading the privacy lists in the background, if that has not started yet. Spark does this when the user
     * logs in, whether or not the privacy plugin is active, as the lists also decide what Spark may reveal to others.
     */
    public static void startLoading() {
        TaskEngine.getInstance().submit(() -> {
            PrivacyManager manager = getInstance();
            Log.debug("Privacy lists loaded: supported by the server: " + manager.isPrivacyActive() + ", active list: " + manager.getActiveList() + ".");
            fireIfKnown();
        });
    }

    /**
     * Runs a task whenever the privacy lists become known: after they were loaded at login, and after they were updated
     * because they were changed elsewhere. It runs on a background thread. Use it to send what was held while
     * {@link #findLoaded()} returned null.
     */
    public static void addKnownListener(Runnable listener) {
        KNOWN_LISTENERS.add(listener);
    }

    /**
     * Runs the tasks added with {@link #addKnownListener(Runnable)}, if the privacy lists are known.
     */
    private static void fireIfKnown() {
        if (findLoaded() == null) {
            return;
        }
        for (Runnable listener : KNOWN_LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                Log.error("A task waiting for the privacy lists failed.", e);
            }
        }
    }

    /**
     * Get the instance if the privacy lists are known: loaded, or not supported by the server. Returns null while they
     * are loading, and when loading them failed, as what the server applies is unknown then. Unlike
     * {@link #getInstance()}, this never waits, nor contacts the server, so it is safe to use on the event dispatch
     * thread.
     */
    public static PrivacyManager findLoaded() {
        PrivacyManager manager = singleton;
        if (manager == null || !manager.loaded || manager.pendingUpdates.get() > 0 || manager.updateFailed) {
            return null;
        }
        return manager;
    }

    /**
     * Updates the lists from the server in the background, after a change made elsewhere: the rules of one list, or
     * when the name is null, all lists and which one is the default. After a failed update, all lists are updated. The
     * lists count as unknown until that is done. Updates run one at a time, in the order they were requested.
     */
    private void scheduleUpdate(String listName) {
        pendingUpdates.incrementAndGet();
        updates.submit(() -> runUpdate(listName, 0));
    }

    /**
     * Updates the lists, on the update thread, for an update that was already counted in {@link #pendingUpdates}. After
     * a failure, schedules a retry; {@code retries} is the number of retries that ran before this one.
     */
    private void runUpdate(String listName, int retries) {
        try {
            if (listName == null || updateFailed || !loaded) {
                updateAllLists();
                updateFailed = false;
                // Also recovers from a failure to load the lists at login.
                loaded = true;
            } else {
                updateList(listName);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            updateFailed = true;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not update privacy list " + (listName == null ? "names" : "'" + listName + "'") + " from the server. Activity is hidden from contacts until an update succeeds.", e);
            updateFailed = true;
            scheduleRetry(retries);
        } finally {
            pendingUpdates.decrementAndGet();
        }
        fireIfKnown();
    }

    /**
     * Makes the lists count as unknown while the user saves a list, or changes which list is active or the default, from
     * this client: the server may apply the change before it answers, and before this client notes it. Call
     * {@link #endSave(String)} afterwards, whatever the outcome, or, within this class, {@code endChange()} for a change
     * that needs no fetch afterwards.
     */
    public void beginSave() {
        pendingUpdates.incrementAndGet();
    }

    /**
     * Ends what {@link #beginSave()} started: fetches the saved list from the server again, or all lists when the name
     * is null, so that the server's version is what counts, whether the change succeeded or not, and whatever else
     * changed in the meantime. The lists count as unknown until that fetch is done: it takes over the count of
     * {@link #beginSave()}, so that the end of the fetch is what makes them known again.
     */
    public void endSave(String listName) {
        updates.submit(() -> runUpdate(listName, 0));
    }

    /**
     * Ends what {@link #beginSave()} started, for a change that this client noted itself, and that a fetch would not
     * show more accurately.
     */
    private void endChange() {
        pendingUpdates.decrementAndGet();
        // The waiting tasks run on a background thread, as they send stanzas; this may be the event dispatch thread.
        updates.submit(PrivacyManager::fireIfKnown);
    }

    /**
     * Fetches one list from the server and replaces its rules, adds it if it is new, or drops it if it was removed.
     */
    private void updateList(String listName) throws XMPPException, SmackException, InterruptedException {
        // Taken before fetching, so that a change made here meanwhile is not undone by the fetched rules.
        SparkPrivacyList before = findPrivacyList(listName);
        int editsSeen = before != null ? before.getEditCount() : -1;
        PrivacyList list;
        try {
            list = privacyManager.getPrivacyList(listName);
        } catch (XMPPException.XMPPErrorException e) {
            if (e.getStanzaError().getCondition() != StanzaError.Condition.item_not_found) {
                throw e;
            }
            _privacyLists.remove(findPrivacyList(listName));
            Log.debug("Privacy list '" + listName + "' was removed elsewhere.");
            return;
        }
        addOrReplace(list, editsSeen);
        Log.debug("Privacy list '" + listName + "' was changed elsewhere, and has been updated.");
    }

    /**
     * Notes which list is active for this session as fetched, after activating a list did not complete.
     */
    private void takeActiveList(List<PrivacyList> lists) {
        boolean invisible = false;
        String active = null;
        for (PrivacyList list : lists) {
            if (!list.isActiveList()) {
                continue;
            }
            active = list.getName();
            invisible = INVISIBLE_LIST_NAME.equalsIgnoreCase(active);
        }
        invisibleListActive = invisible;
        for (SparkPrivacyList known : _privacyLists) {
            known.setListAsActive(known.getListName().equals(active));
        }
        activeListUnknown = false;
        Log.debug("Took the active privacy list from the server: " + active + ".");
    }

    /**
     * Fetches all lists from the server, replacing the rules of each and which one is the default, and dropping lists
     * that no longer exist.
     */
    private void updateAllLists() throws XMPPException, SmackException, InterruptedException {
        // Taken before fetching, so that a change made here meanwhile is not undone by the fetched rules.
        Map<String, Integer> editsSeen = new HashMap<>();
        for (SparkPrivacyList known : _privacyLists) {
            editsSeen.put(known.getListName(), known.getEditCount());
        }
        int defaultChangesSeen = defaultChanges;
        boolean takeActive = activeListUnknown;
        List<PrivacyList> lists = privacyManager.getPrivacyLists();
        if (takeActive) {
            takeActiveList(lists);
        }
        List<String> names = new ArrayList<>();
        for (PrivacyList list : lists) {
            names.add(list.getName());
            addOrReplace(list, editsSeen.getOrDefault(list.getName(), -1));
        }
        synchronized (defaultLock) {
            // The default changed here since the fetch started, so the fetched one may be the one before that change.
            if (defaultChanges != defaultChangesSeen) {
                Log.debug("Not taking the default privacy list from the server, as it was changed here since it was fetched.");
            } else {
                noteInvisibleDefault(lists);
                for (PrivacyList list : lists) {
                    SparkPrivacyList known = findPrivacyList(list.getName());
                    if (known != null) {
                        known.setListIsDefault(list.isDefaultList());
                    }
                }
            }
        }
        for (SparkPrivacyList known : _privacyLists) {
            if (!names.contains(known.getListName())) {
                _privacyLists.remove(known);
            }
        }
        Log.debug("Privacy lists updated from the server; default list: " + getDefaultList() + ".");
    }

    /**
     * Records whether the list that hides the user's presence from everyone is the default list, from all lists as the
     * server reported them.
     */
    private void noteInvisibleDefault(List<PrivacyList> lists) {
        boolean isDefault = false;
        for (PrivacyList list : lists) {
            if (INVISIBLE_LIST_NAME.equalsIgnoreCase(list.getName()) && list.isDefaultList()) {
                isDefault = true;
            }
        }
        if (isDefault != invisibleListDefault) {
            Log.debug("The list \"" + INVISIBLE_LIST_NAME + "\" is " + (isDefault ? "now" : "no longer") + " the default list.");
        }
        invisibleListDefault = isDefault;
    }

    /**
     * Makes the lists count as unknown, and loads them again, after a reconnection that started a new session on the
     * server. An active list applies only to the session that activated it, so in the new session the server applies
     * the default list.
     */
    public static void sessionRestarted() {
        PrivacyManager manager = singleton;
        if (manager == null || !manager._active) {
            return;
        }
        Log.debug("A new session started: no privacy list is active in it, so the lists are loaded again.");
        // Unknown first, so that no check uses the flags while they change.
        manager.pendingUpdates.incrementAndGet();
        manager.invisibleListActive = false;
        for (SparkPrivacyList list : manager._privacyLists) {
            list.setListAsActive(false);
        }
        manager.updates.submit(() -> manager.runUpdate(null, 0));
    }

    /**
     * Replaces the rules of the known list with the given name, or adds it when it is new. Returns the list, or null
     * for a list that Spark keeps hidden.
     */
    private SparkPrivacyList addOrReplace(PrivacyList list) {
        return addOrReplace(list, null);
    }

    /**
     * Replaces the rules of the known list with the given name, or adds it when it is new, as
     * {@link #addOrReplace(PrivacyList)} does. For a list that was fetched from the server, {@code editsSeen} is the
     * number of changes that the user had made to it here when it was fetched; see
     * {@link SparkPrivacyList#replaceItems(List, int)}.
     */
    private SparkPrivacyList addOrReplace(PrivacyList list, Integer editsSeen) {
        if (INVISIBLE_LIST_NAME.equalsIgnoreCase(list.getName())) {
            return null;
        }
        synchronized (_privacyLists) {
            SparkPrivacyList known = findPrivacyList(list.getName());
            if (known != null) {
                if (editsSeen == null) {
                    known.replaceItems(list.getItems());
                } else {
                    known.replaceItems(list.getItems(), editsSeen);
                }
                return known;
            }
            SparkPrivacyList added = new SparkPrivacyList(list);
            added.addSparkPrivacyListener(_presenceHandler);
            _privacyLists.add(added);
            return added;
        }
    }

    /**
     * Updates the lists when the server reports that another client of the user changed one (XEP-0016 privacy list
     * push), so that Spark decides from the rules that the server applies.
     */
    private final class PushListener implements PrivacyListListener {
        /**
         * Not used: Smack reports lists that this client fetched itself, which are already up to date.
         */
        @Override
        public void setPrivacyList(String listName, List<PrivacyItem> listItem) {
        }

        @Override
        public void updatedPrivacyList(String listName) {
            scheduleUpdate(listName);
        }
    }

    public static PrivacyManager getInstance() {
        synchronized (LOCK) {
            if (singleton == null) {
                singleton = new PrivacyManager();
            }
        }
        return singleton;
    }

    /**
     * Asks the server whether it supports privacy lists. Returns null if that could not be determined.
     */
    private Boolean checkIfPrivacyIsSupported() {
        try {
            return privacyManager.isSupported();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            Log.error(e);
            return null;
        }
    }
    
    /**
     * Loads the privacy lists of the user from the server, without changing which one is active. Returns false if they
     * could not be loaded.
     */
    private boolean initializePrivacyLists()
    {
        try {
            List<PrivacyList> lists = privacyManager.getPrivacyLists();
            noteInvisibleDefault(lists);
            for (PrivacyList list: lists)
            {
                // A change made elsewhere during login may have added the list already.
                addOrReplace(list);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        } catch (XMPPException | SmackException e) {
            Log.error("Could not load PrivacyLists", e);
            return false;
        }
        return true;
    }

    /**
     * Makes the default list the active one for this session, if there is a default list and no list is active yet.
     */
    public void activateDefaultList() {
        if (hasDefaultList() && !hasActiveList()) {
            setListAsActive(getDefaultList().getListName());
        }
    }

    public void removePrivacyList(String listName) {
        try {
            privacyManager.deletePrivacyList(listName);
            _privacyLists.remove(findPrivacyList(listName));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not remove PrivacyList " + listName, e);
        }
    }

    /**
     * Check for active list existence
     */
    public boolean hasActiveList() {
        for (SparkPrivacyList list: _privacyLists)
        {
            if (list.isActive())
                return true;
        }
        return false;
    }

    /**
     * Returns the active PrivacyList
     * 
     * @return the list if there is one, else null
     */
    public SparkPrivacyList getActiveList() {
        for (SparkPrivacyList list: _privacyLists)
        {
            if (list.isActive())
                return list;
        }
        return null;
    }

    /**
     * Returns the sparkprivacylist that the manager keeps local, to get updated
     * version try to forcereloadlists
     * 
     * @param s
     *            the name of the list
     */
    public SparkPrivacyList getPrivacyList(String s) {
        SparkPrivacyList list = findPrivacyList(s);
        return list != null ? list : createPrivacyList(s);
    }

    /**
     * Get the list with the given name, as this client keeps it, or null if it keeps no such list. Unlike
     * {@link #getPrivacyList(String)}, this never creates a list on the server.
     */
    public SparkPrivacyList findPrivacyList(String name) {
        for (SparkPrivacyList list : _privacyLists) {
            if (list.getListName().equals(name)) {
                return list;
            }
        }
        return null;
    }

    /**
     * Check if active list exist
     */
    public boolean hasDefaultList() {
        for (SparkPrivacyList list: _privacyLists)
        {
            if (list.isDefault())
                return true;
        }
        return false;
    }

    public SparkPrivacyList getDefaultList()
    {
        for (SparkPrivacyList list: _privacyLists)
        {
            if (list.isDefault())
                return list;
        }
        return null;
    }

    /**
     * Get <code>org.jivesoftware.smackx.privacy.PrivacyListManager</code> instance
     */
    public PrivacyListManager getPrivacyListManager() {
        return privacyManager;
    }

    public SparkPrivacyList createPrivacyList(String listName) {
        PrivacyItem item = new PrivacyItem(true,999999);
        ArrayList<PrivacyItem> items = new ArrayList<>();
        items.add(item);
        SparkPrivacyList sparklist = null;
        try {
            privacyManager.createPrivacyList(listName, items);
            privacyManager.getPrivacyList(listName).getItems().remove(item);
            // The server reports the new list to this client too, which may already have added it.
            sparklist = addOrReplace(privacyManager.getPrivacyList(listName));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return null;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not create PrivacyList "+listName, e);
        }
        return sparklist;
    }

    /**
     * The server can store different privacylists. This method will return the
     * names of the lists, currently available on the server
     * 
     * @return All Listnames
     */
    public List<SparkPrivacyList> getPrivacyLists() {
        return new ArrayList<>( _privacyLists );
    }

    public void setListAsActive(String listname)
    {
        beginSave();
        boolean done = false;
        try {
            privacyManager.setActiveListName(listname);
            invisibleListActive = false;
            fireListActivated(listname);
            if (hasActiveList())
            {
                _presenceHandler.removeIconsForList(getActiveList());
            }
            getPrivacyList(listname).setListAsActive(true);
            for (SparkPrivacyList plist : _privacyLists) {
                if (!plist.getListName().equals(listname))
                    plist.setListAsActive(false);
            }
            _presenceHandler.setIconsForList(getActiveList());
            done = true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not activate PrivacyList " + listname, e);
        } finally {
            if (done) {
                endChange();
            } else {
                // The server may have applied it nonetheless, such as when its answer timed out: a fetch tells.
                Log.debug("Taking the active privacy list from the server, as activating '" + listname + "' did not complete.");
                activeListUnknown = true;
                endSave(null);
            }
        }
    }
    
    public void setListAsDefault(String listname) {
        beginSave();
        boolean done = false;
        try {
            privacyManager.setDefaultListName(listname);
            synchronized (defaultLock) {
                defaultChanges++;
                invisibleListDefault = false;
                getPrivacyList(listname).setListIsDefault(true);
                for (SparkPrivacyList plist : _privacyLists) {
                    if (!plist.getListName().equals(listname))
                        plist.setListIsDefault(false);
                }
            }
            fireListSetAsDefault(listname);
            done = true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not set PrivacyList " + listname+" as default", e);
        } finally {
            // When it did not complete, the server may have applied it nonetheless: a fetch tells.
            if (done) {
                endChange();
            } else {
                endSave(null);
            }
        }
    }
    
    public void declineActiveList()
    {
        beginSave();
        try {
            if(hasActiveList())
            {
                privacyManager.declineActiveList();
                invisibleListActive = false;
                fireListDeActivated(getActiveList().getListName());
                _presenceHandler.removeIconsForList(getActiveList());
            }
            for (SparkPrivacyList plist : _privacyLists) {
                plist.setListAsActive(false);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not decline active privacy list", e);
        } finally {
            // Also as the server now applies the default list, which another client may have changed meanwhile.
            endSave(null);
        }    
    }
    
    public void declineDefaultList()
    {
        beginSave();
        boolean done = false;
        try {
            if (hasDefaultList())
            {
                privacyManager.declineDefaultList();
                String declined = getDefaultList().getListName();
                synchronized (defaultLock) {
                    defaultChanges++;
                    invisibleListDefault = false;
                    for (SparkPrivacyList plist : _privacyLists) {
                        plist.setListIsDefault(false);
                    }
                }
                fireListRemovedAsDefault(declined);
            }
            done = true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (XMPPException | SmackException e) {
            Log.warning("Could not decline default privacy list", e);
        } finally {
            // When it did not complete, the server may have applied it nonetheless: a fetch tells.
            if (done) {
                endChange();
            } else {
                endSave(null);
            }
        }    
    }
    
    /**
     * Checks if the privacy list that the server applies stops the user's presence from reaching a contact: the active
     * list, or the default list when none is active (XEP-0016). Uses the lists as this client loaded them, without
     * asking the server.
     */
    public boolean isPresenceHiddenFrom(BareJid contact) {
        if (invisibleListActive) {
            return true;
        }
        SparkPrivacyList list = getActiveList();
        if (list == null && invisibleListDefault) {
            return true;
        }
        if (list == null) {
            list = getDefaultList();
        }
        if (list == null) {
            return false;
        }
        RosterEntry entry = SparkManager.getRoster().getEntry(contact);
        List<String> groups = new ArrayList<>();
        String subscription = PrivacyItem.SUBSCRIPTION_NONE;
        if (entry != null) {
            for (RosterGroup group : entry.getGroups()) {
                groups.add(group.getName());
            }
            if (entry.getType() != RosterPacket.ItemType.remove) {
                subscription = entry.getType().name();
            }
        }
        return SparkPrivacyList.hidesPresenceFrom(list.getPolicyItems(), contact, groups, subscription);
    }

    public boolean isPrivacyActive()
    {
        return _active ;
    }
    
    public void addListListener (SparkPrivacyListListener listener)
    {
        _listListeners.addIfAbsent(listener);
    }
    
    public void deleteListListener (SparkPrivacyListListener listener)
    {
        _listListeners.remove(listener);
    }

    private void fireListActivated( String listName )
    {
        for ( final SparkPrivacyListListener listener : _listListeners )
        {
            try
            {
                listener.listActivated( listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyListListener (" + listener + ") threw an exception while processing a 'listActivated' event for: " + listName, e );
            }
        }
    }

    private void fireListDeActivated( String listName )
    {
        for ( final SparkPrivacyListListener listener : _listListeners )
        {
            try
            {
                listener.listDeActivated( listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyListListener (" + listener + ") threw an exception while processing a 'listDeActivated' event for: " + listName, e );
            }
        }
    }

    private void fireListSetAsDefault( String listName )
    {
        for ( final SparkPrivacyListListener listener : _listListeners )
        {
            try
            {
                listener.listSetAsDefault( listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyListListener (" + listener + ") threw an exception while processing a 'listSetAsDefault' event for: " + listName, e );
            }
        }
    }

    private void fireListRemovedAsDefault( String listName )
    {
        for ( final SparkPrivacyListListener listener : _listListeners )
        {
            try
            {
                listener.listRemovedAsDefault( listName );
            }
            catch ( Exception e )
            {
                Log.error( "A SparkPrivacyListListener (" + listener + ") threw an exception while processing a 'listRemovedAsDefault' event for: " + listName, e );
            }
        }
    }
    
    public void goToInvisible() {
        if (!_active) {
            return;
        }
        ensureGloballyInvisibleListExists();
        if (Thread.currentThread().isInterrupted()) {
            return;
        }
        activateGloballyInvisibleList();
    }
    
    public void goToVisible() 
    {
    	if (!_active)
    		return;
        try {
            if (!isGloballyInvisibleListActive()) 
                return;
            
            privacyManager.declineActiveList();
            invisibleListActive = false;
            SparkManager.getConnection().sendStanza(PresenceManager.getAvailablePresence());
            Log.debug("List \"" + INVISIBLE_LIST_NAME + "\" has been disabled ");
            if (previousActiveList == null) {
                // The server now applies the default list, which another client may have changed in the meantime.
                scheduleUpdate(null);
            } else {
                setListAsActive(previousActiveList.getListName());
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                Log.debug("List \"" + previousActiveList.getListName() + "\" has been activated instead. ");
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception e) {
        	Log.error("PrivacyManager#goToVisible: ", e);
        }
    }
    
    public void activateGloballyInvisibleList() {
    	if (!_active)
    		return;
    	
        if (!SparkManager.getConnection().isConnected() || isGloballyInvisibleListActive() || Thread.currentThread().isInterrupted())
            return;
        
        try {
            previousActiveList = getActiveList();
            // Set first, as the server may apply the list before it answers. Cleared only when it surely does not.
            invisibleListActive = true;
            try {
                privacyManager.setActiveListName(INVISIBLE_LIST_NAME);
            } catch (XMPPException.XMPPErrorException | SmackException.NotConnectedException e) {
                invisibleListActive = false;
                throw e;
            }
            SparkManager.getConnection().sendStanza(PresenceManager.getAvailablePresence());
            Log.debug("List \"" + INVISIBLE_LIST_NAME + "\" has been activated ");
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception e) {
        	Log.error("PrivacyManager#activateGloballyInvisibleList: ", e);
        }
    }
   
    /**
     * Checks if a list name is reserved for the list that makes the user invisible, which Spark manages itself.
     */
    public static boolean isReservedListName(String name) {
        return INVISIBLE_LIST_NAME.equalsIgnoreCase(name);
    }

    public static boolean isListHidden(SparkPrivacyList list) {
        return list != null && INVISIBLE_LIST_NAME.equalsIgnoreCase(list.getListName());
    }
    
    public boolean isGloballyInvisibleListActive() {
        if (!_active) {
            return false;
        }
        try {
            String listName = privacyManager.getActiveListName();
            return INVISIBLE_LIST_NAME.equalsIgnoreCase(listName);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            Log.error("PrivacyManager#isGloballyInvisibleListActive: ", e);
            return false;
        }
    }
    
    private PrivacyList ensureGloballyInvisibleListExists() {
    	if (!_active)
    		return null; 
        PrivacyList list = null;
        try 
        {
            list = privacyManager.getPrivacyList(INVISIBLE_LIST_NAME);
                return list;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return null;
        } catch (XMPPException | SmackException e1) {
            Log.debug("PrivacyManager#ensureGloballyInvisibleListExists: Could not find globally invisible list. We need to create one");
        }

        try {
            PrivacyItem item = new PrivacyItem(false, 1);
            item.setFilterPresenceOut(true);

            List<PrivacyItem> items = Collections.singletonList(item);
            privacyManager.createPrivacyList(INVISIBLE_LIST_NAME, items);
            list = privacyManager.getPrivacyList(INVISIBLE_LIST_NAME);
            Log.debug("List \"" + INVISIBLE_LIST_NAME + "\" has been created ");
        } 
        catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return null;
        } catch (XMPPException | SmackException e) {
            Log.warning("PrivacyManager#ensureGloballyInvisibleListExists: Could not create PrivacyList " + INVISIBLE_LIST_NAME, e);
        }
        return list;
    }
}
