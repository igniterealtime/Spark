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
package org.jivesoftware.sparkimpl.profile;

import org.jivesoftware.resource.Default;
import org.jivesoftware.resource.Res;
import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smack.ConnectionListener;
import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.StanzaListener;
import org.jivesoftware.smack.XMPPConnection;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smack.XMPPException.XMPPErrorException;
import org.jivesoftware.smack.filter.AndFilter;
import org.jivesoftware.smack.filter.StanzaFilter;
import org.jivesoftware.smack.filter.StanzaTypeFilter;
import org.jivesoftware.smack.packet.IQ;
import org.jivesoftware.smack.packet.StanzaError;
import org.jivesoftware.smack.parsing.SmackParsingException;
import org.jivesoftware.smack.provider.ProviderManager;
import org.jivesoftware.smack.xml.SmackXmlParser;
import org.jivesoftware.smack.xml.XmlPullParser;
import org.jivesoftware.smack.xml.XmlPullParserException;
import org.jivesoftware.smackx.vcardtemp.packet.VCard;
import org.jivesoftware.smackx.vcardtemp.provider.VCardProvider;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.ui.ContactItem;
import org.jivesoftware.spark.ui.ContactList;
import org.jivesoftware.spark.util.*;
import org.jivesoftware.spark.util.SwingWorker;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.manager.Enterprise;
import org.jivesoftware.sparkimpl.profile.ext.VCardUpdateExtension;
import org.jivesoftware.sparkimpl.settings.Sizes;
import org.jxmpp.jid.BareJid;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.impl.JidCreate;
import org.jxmpp.stringprep.XmppStringprepException;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.jivesoftware.smack.packet.StanzaError.Condition.resource_constraint;
import static org.jivesoftware.spark.util.JidUtils.escapeToEntityBareJid;
import static org.jivesoftware.spark.util.TelephoneUtils.getNumbersFromPhone;

/**
 * VCardManager handles all VCard loading/caching within Spark.
 *
 * @author Derek DeMoro
 */
public class VCardManager {
    private VCard personalVCard;
    private final Map<EntityBareJid, VCard> vcards = Collections.synchronizedMap( new HashMap<>());
    private final Set<BareJid> delayedContacts = Collections.synchronizedSet( new HashSet<>());
    private final VCardEditor editor;
    private final File vcardStorageDirectory = SparkManager.getVCardsDir();
    /**
     * The contacts whose vCard is to be loaded. Loads that something asks for now, such as for an avatar that a contact
     * announced, go to the front; those for the avatars of contacts that are not online go to the back.
     */
    private final LinkedBlockingDeque<EntityBareJid> queue = new LinkedBlockingDeque<>();
    /**
     * The least time between two vCard requests from the queue, so that loading many vCards, such as those of all
     * contacts after a reconnect, does not flood the server.
     */
    private static final long QUEUE_INTERVAL_MILLIS = 500;
    /**
     * How long the queue waits after a reconnect before it sends requests again, plus up to as much again at random,
     * so that the server can recover first, and so that clients that reconnect at the same time, such as after the
     * server restarted, do not all send their requests at once.
     */
    private static final long RECONNECT_SETTLE_MILLIS = 30_000;
    /**
     * The time (as in {@link System#currentTimeMillis()}) from which the queue may send requests: far in the future
     * while disconnected, and shortly after a reconnect.
     */
    private volatile long queueResumesAt = 0;
    /**
     * Contacts whose vCard the avatar lookup asked to load in this session, so that it is not asked for again
     * while it loads, nor after the server answered that there is none. A contact is removed after a failure that may
     * be temporary, such as a timeout, so that a later lookup for the contact, such as when the contact list is rebuilt
     * after a reconnect, may ask again. Nothing retries it on its own.
     */
    private final Set<BareJid> avatarLoadsRequested = ConcurrentHashMap.newKeySet();
    /**
     * The avatar hash, possibly empty, of each contact whose cached vCard the avatar lookup read, so that it need
     * not read the file again while that avatar's image is cached. Kept up to date with every vCard loaded from the
     * server, and every avatar that a contact announces.
     */
    private final Map<BareJid, String> cachedAvatarHashes = new ConcurrentHashMap<>();
    /**
     * The contacts that announced an avatar in this session.
     */
    private final Set<BareJid> avatarsAnnounced = ConcurrentHashMap.newKeySet();
    /**
     * Avatar images scaled for the contact list, by avatar hash and size, so that an entry that is created again, as
     * happens each time a contact comes online or goes offline, shows its avatar without reading the image again. It
     * holds one image per avatar seen in this session.
     */
    private final Map<String, ImageIcon> scaledAvatars = new ConcurrentHashMap<>();
    /**
     * An announced avatar hash, as hex SHA-1 digest, or empty for no avatar. Anything else is not used, as it names
     * the image file.
     */
    private static final Pattern AVATAR_HASH = Pattern.compile("[0-9a-fA-F]{40}|");
    /**
     * Looks up cached avatars one at a time, away from the event dispatch thread, as that reads files.
     */
    private final ExecutorService avatarLookups = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Avatar lookups");
        thread.setDaemon(true);
        return thread;
    });
    private final CopyOnWriteArrayList<VCardListener> listeners = new CopyOnWriteArrayList<>();
	private final List<BareJid> writingQueue = Collections.synchronizedList( new ArrayList<>());

    public VCardManager() {
        // Register providers
        ProviderManager.addExtensionProvider( VCardUpdateExtension.ELEMENT, VCardUpdateExtension.NAMESPACE, new VCardUpdateExtension.Provider() );
        initializeUI();
        editor = new VCardEditor();
        // Start Listener
        startQueueListener();
    }

    /**
     * Listens for new VCards to lookup in a queue.
     */
    private void startQueueListener() {
    	final Runnable queueListener = () -> {
            while (true) {
                try {
                   EntityBareJid jid = queue.take();
                   awaitQueueResumes();
                   VCard vcard = reloadVCard(jid);
                   if (vcard != null && vcard.getError() != null && !SparkManager.getConnection().isAuthenticated()) {
                       // The connection went down during the request: kept for when it is back, as if it had waited.
                       Log.debug("Keeping the vCard request for " + jid + " in the queue, as the connection went down.");
                       addToQueue(jid);
                   }
                   Thread.sleep(QUEUE_INTERVAL_MILLIS);
                   if (Thread.currentThread().isInterrupted()) {
                       return;
                   }
                }
                catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        };

        TaskEngine.getInstance().submit(queueListener);

        SparkManager.getConnection().addConnectionListener(new ConnectionListener() {
            @Override
            public void authenticated(XMPPConnection connection, boolean resumed) {
                if (resumed) {
                    // The server kept the session, so there is no burst of presences and vCard requests to spread.
                    queueResumesAt = 0;
                    return;
                }
                long delay = RECONNECT_SETTLE_MILLIS + ThreadLocalRandom.current().nextLong(RECONNECT_SETTLE_MILLIS + 1);
                queueResumesAt = System.currentTimeMillis() + delay;
                Log.debug("Reconnected; the vCard queue, holding " + queue.size() + " contact(s), resumes in " + delay + " ms.");
            }

            @Override
            public void connectionClosed() {
                queueResumesAt = Long.MAX_VALUE;
            }

            @Override
            public void connectionClosedOnError(Exception e) {
                queueResumesAt = Long.MAX_VALUE;
            }
        });

        StanzaFilter filter = new AndFilter(stanza -> {
            Jid from = stanza.getFrom();
            return from != null;
        }, new StanzaTypeFilter(VCard.class));

        StanzaListener myListener = stanza -> {
            if (stanza instanceof VCard)
            {
                VCard VCardpacket = (VCard)stanza;
                EntityBareJid jid = VCardpacket.getFrom().asEntityBareJidIfPossible();
                if (VCardpacket.getType() == IQ.Type.result && delayedContacts.contains(jid))
                {
                    delayedContacts.remove(jid);
                    addVCard(jid, VCardpacket);
                    persistVCard(jid, VCardpacket);
                    noteLoadedAvatar(jid, VCardpacket);
                    updateContactItems(jid, VCardpacket);
                }
            }
        };
        	
		SparkManager.getConnection().addAsyncStanzaListener(myListener, filter);
    }

    /**
     * Waits until the queue may send requests: while the connection is down, and for a while after a reconnect. A
     * request is kept waiting instead of failing, so that it is not dropped or retried at once.
     */
    private void awaitQueueResumes() throws InterruptedException {
        while (true) {
            long wait = queueResumesAt - System.currentTimeMillis();
            if (wait <= 0 && SparkManager.getConnection().isAuthenticated()) {
                return;
            }
            // Checked again regularly, as the connection may come back in the meantime.
            Thread.sleep(wait > 0 ? Math.min(wait, 5_000) : 1_000);
        }
    }

    /**
     * Adds a jid to lookup vCard.
     */
    public void addToQueue(EntityBareJid jid) {
        if (jid == null) {
            return;
        }
        // Moved ahead if it was waiting at the back for the avatar of a contact who is not online. Both steps at once,
        // so that the contact is queued once.
        synchronized (queue) {
            queue.remove(jid);
            queue.offerFirst(jid);
        }
    }

    /**
     * Adds a jid to lookup vCard after all others, for loads that are not needed now.
     */
    private void addToQueueEnd(EntityBareJid jid) {
        synchronized (queue) {
            if (!queue.contains(jid)) {
                queue.offerLast(jid);
            }
        }
    }

    /**
     * Adds VCard capabilities to menus and other components in Spark.
     */
    private void initializeUI() {
        // See if we should disable the "Edit my profile" option under "File"
        if (Default.getBoolean(Default.DISABLE_EDIT_PROFILE) || !Enterprise.containsFeature(Enterprise.VCARD_FEATURE)) return;
        // Add Actions Menu
        final JMenu contactsMenu = SparkManager.getMainWindow().getMenuByName(Res.getString("menuitem.contacts"));
        final JMenu communicatorMenu = SparkManager.getMainWindow().getJMenuBar().getMenu(0);

        JMenuItem editProfileMenu = new JMenuItem(SparkRes.getImageIcon(SparkRes.Icon.SMALL_BUSINESS_MAN_VIEW));
        ResourceUtils.resButton(editProfileMenu, Res.getString("menuitem.edit.my.profile"));

        int size = contactsMenu.getMenuComponentCount();

        communicatorMenu.insert(editProfileMenu, 1);

        editProfileMenu.addActionListener( e -> {
            SwingWorker vcardLoaderWorker = new SwingWorker() {
                @Override
				public Object construct() {
                    reloadPersonalVCard();
                    return true;
                }

                @Override
				public void finished() {
                    editor.editProfile(personalVCard, SparkManager.getWorkspace());
                }
            };
            vcardLoaderWorker.start();
        } );

        JMenuItem viewProfileMenu = new JMenuItem("", SparkRes.getImageIcon(SparkRes.Icon.FIND_TEXT_IMAGE));
        ResourceUtils.resButton(viewProfileMenu, Res.getString("menuitem.lookup.profile"));
        contactsMenu.insert(viewProfileMenu, size > 0 ? size - 3 : 0);
        viewProfileMenu.addActionListener( e -> {
            String jidToView = JOptionPane.showInputDialog(SparkManager.getMainWindow(), Res.getString("message.enter.jabber.id") + ":", Res.getString("title.lookup.profile"), JOptionPane.QUESTION_MESSAGE);
            if (isBlank(jidToView)) {
                return;
            }
            BareJid bareJid = escapeToEntityBareJid(jidToView);
            if (bareJid == null) {
                JOptionPane.showMessageDialog(SparkManager.getMainWindow(), Res.getString("message.invalid.jabber.id"), Res.getString("title.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            viewProfile(bareJid, SparkManager.getWorkspace());
        } );
    }

    /**
     * Displays <code>VCardViewer</code> for a particular JID.
     *
     * @param jid    the jid of the user to display.
     * @param parent the parent component to use for displaying dialog.
     */
    public void viewProfile(final BareJid jid, final JComponent parent) {
        final SwingWorker vcardThread = new SwingWorker() {
            VCard vcard;

            @Override
			public Object construct() {
                vcard = getVCard(jid);
                return vcard;
            }

            @Override
			public void finished() {
                if (vcard == null) {
                    // Show vcard not found
                    JOptionPane.showMessageDialog(parent, Res.getString("message.unable.to.load.profile", jid), Res.getString("title.profile.not.found"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
                editor.displayProfile(jid, vcard, parent);
            }
        };

        vcardThread.start();
    }

    /**
     * Returns the VCard for this Spark user. This information will be cached after loading.
     */
    public VCard getVCard() {
        if (personalVCard == null) {
        	reloadPersonalVCard();
        }
        return personalVCard;
    }
    
    /**
     * Loads the vcard for this Spark user     
     */
    public void reloadPersonalVCard() {
        try {
            personalVCard = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(SparkManager.getConnection()).loadVCard();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception e) {
            Log.error("Error loading my vCard information.", e);
            StanzaError.Builder errorBuilder = StanzaError.getBuilder(StanzaError.Condition.conflict);
            personalVCard.setError(errorBuilder.build());
            Log.error(e);
        }
    }

    /**
     * Returns the Avatar in the form of an <code>ImageIcon</code>.
     *
     * @param vcard the vCard containing the avatar.
     * @return the ImageIcon or null if no avatar was present.
     */
    public static ImageIcon getAvatarIcon(VCard vcard) {
        // Set avatar
        byte[] bytes = vcard.getAvatar();
        if (bytes != null && bytes.length > 0) {
            ImageIcon icon = new ImageIcon(bytes);
            return GraphicUtils.scaleImageIcon(icon, Sizes.Avatar.SMALL, Sizes.Avatar.SMALL);
        }
        ImageIcon icon = SparkRes.getImageIcon(SparkRes.Icon.BLANK_24x24);
        return icon;
    }

	/**
	 * Returns the VCard. Will first look in VCard cache. You will receive a
	 * dummy vcard, if there is no vCard for specified jid in cache. Same as
	 * getVCard(jid, true)
	 */
    public VCard getVCard(BareJid jid) {
        EntityBareJid entityBareJid = jid.asEntityBareJidIfPossible();
        if (entityBareJid == null) {
            return emptyVcard(jid);
        }
        return getVCard(entityBareJid, true);
    }

    private static VCard emptyVcard(BareJid jid) {
        VCard vCard = new VCard();
        vCard.setJabberId(jid);
        return vCard;
    }

    /**
	 * Loads the vCard from memory. If no vCard is found in memory, will add it
	 * to a loading queue for future loading. Users of this method should only
	 * use it if the correct vCard is not important the first time around. You
	 * will get a dummy vCard if there is currently no vCard in memory.
	 * 
	 * @return the users VCard or an empty VCard.
	 */
    private VCard getVCardFromMemory(EntityBareJid jid) {
        // Check in memory first.
        VCard currentVcard = vcards.get(jid);
        if (currentVcard != null) {
            return currentVcard;
        }
        // if not in memory
        VCard vcard = loadFromFileSystem(jid);
        if (vcard == null) {
            addToQueue(jid);
            // Create temp vcard.
            return emptyVcard(jid);
        }
        addVCard(jid, vcard);
        // Check to see if the file is older 60 minutes. If so, reload.
        final String timestamp = vcard.getField("timestamp");
        if (timestamp != null) {
            final Duration duration = Duration.between(Instant.ofEpochMilli(Long.parseLong(timestamp)), Instant.now());
            if (duration.toMinutes() >= 60) {
                addToQueue(jid);
            }
        } else {
            // No timestamp? That's suspicious, let'd reload
            addToQueue(jid);
        }
        return vcard;
    }

	/**
	 * Returns the VCard. You should always use useCachedVCards. VCardManager
	 * will keep the VCards up to date. If you want to force a network reload
	 * of the VCard you can set useCachedVCards to false. That means that you
	 * have to wait for the vcard response. The method will block until the
	 * result is available or a timeout occurs (like reloadVCard(String jid)).
	 * If there is no response from server this method a dummy vcard with an
	 * error. Use getVCard(String jid) to get a dummy VCard if there is
	 * currently no VCard. If you get a vCard with an error you may wait some
	 * seconds. Sometimes vCards could not be loaded within smack timeout but we
	 * are still listening for vCards that are too late. Be patient for some
	 * seconds and try again, maybe we will get it.
	 * 
	 * @param useCachedVCards
	 *            true to check in cache and hdd, otherwise false will do a new
	 *            network vcard operation.
	 * @return the VCard.
	 */
    private VCard getVCard(EntityBareJid jid, boolean useCachedVCards) {
        if (useCachedVCards)
        {
        	return getVCardFromMemory(jid);
        } else {
        	return reloadVCard(jid);
        }
    }

	/**
	 * Forces a reload of a <code>VCard</code>. To load a VCard you should use
	 * getVCard(String jid) instead. This method will perform a network lookup
	 * which could take some time. If you're having problems with request
	 * timeout you should also use getVCard(String jid). Use addToQueue(String
	 * jid) if you want VCardManager to update the VCard by the given jid. The
	 * method will block until the result is available or a timeout occurs.
	 * 
	 * @return the new network vCard or a vCard with an error
	 */
    public VCard reloadVCard(EntityBareJid jid) {
        try {
            VCard vcard = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(SparkManager.getConnection()).loadVCard(jid);
            addVCard(jid, vcard);
            // After the image is written, so that a lookup in between does not take it for missing.
            persistVCard(jid, vcard);
            noteLoadedAvatar(jid, vcard);
            updateContactItems(jid, vcard);
            return vcard;
        }
        catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return null;
        }
        catch (XMPPException | SmackException e) {
            StanzaError.Condition condition = e instanceof XMPPErrorException ? ((XMPPErrorException) e).getStanzaError().getCondition() : resource_constraint;
            StanzaError stanzaError = StanzaError.getBuilder(condition).build();
            VCard vcard = emptyVcard(jid);
            vcard.setError(stanzaError);
            switch (condition) {
                case remote_server_not_found:
                    Log.warning("Unable to reload vCard for " + jid + ": Such a server doesn't exists");
                    break;
                case item_not_found:
                    Log.warning("Unable to reload vCard for " + jid + ": Such a contact doesn't exists on the server");
                    break;
                default:
                    Log.warning("Unable to reload vCard for " + jid + ": " + e);
                    delayedContacts.add(jid);
                    // May work later, so the avatar lookup may ask for it again.
                    avatarLoadsRequested.remove(jid);
                    break;
            }
            return vcard;
        }
    }
    
    /**
     * Adds a new vCard to the cache.
     *
     * @param jid   the jid of the user.
     * @param vcard the users vcard to cache.
     */
    public void addVCard(EntityBareJid jid, VCard vcard) {
        if (vcard == null)
        	return; 
        vcard.setJabberId(jid.toString());
        VCard currentVcard = vcards.get(jid);
        // if the new vCard has an error then keep old
        if (currentVcard != null && currentVcard.getError() == null && vcard.getError()!= null)
        {
        	return;
        }
        vcards.put(jid, vcard);
    }

    /**
     * Updates every contact list entry of a contact after their vCard was loaded from the server.
     */
    private void updateContactItems(EntityBareJid jid, VCard vcard) {
        SwingUtilities.invokeLater(() -> {
            // A contact can be listed more than once: in each of its groups, and in the offline group. Looked up here,
            // so that items created while the vCard was loading are included.
            ContactList contactList = SparkManager.getWorkspace().getContactList();
            Collection<ContactItem> items = contactList.getContactItemsByJID(jid);
            Log.debug("Loaded the vCard of " + jid + ", updating " + items.size() + " contact list item(s).");
            for (ContactItem item : items) {
                item.setNickname(vcard.getNickName());
                item.updateAvatarInSideIcon();
            }
            // An item is drawn by the list that holds it, which does not notice a change of the item itself.
            contactList.repaint();
        });
    }

    /**
     * Notes the avatar of a vCard that was loaded from the server as the contact's avatar. Not for a vCard read from
     * disk, which may be older than the avatar the contact announced since.
     */
    private void noteLoadedAvatar(EntityBareJid jid, VCard vcard) {
        String loaded = vcard.getAvatarHash() != null ? vcard.getAvatarHash() : "";
        cachedAvatarHashes.put(jid, loaded);
    }

    /**
     * Checks if a hash, as announced in a presence, can name an avatar: a hex SHA-1 digest, or empty for no avatar.
     */
    public static boolean isAvatarHash(String hash) {
        return hash != null && AVATAR_HASH.matcher(hash).matches();
    }

    /**
     * Notes the avatar that a contact announced in their presence as their avatar, so that it is shown, also after they
     * went offline, although their cached vCard may name an older one: Spark does not load the vCard when it already
     * has the announced avatar's image. A hash that cannot name an avatar is ignored.
     */
    public void noteAnnouncedAvatar(BareJid jid, String hash) {
        if (!isAvatarHash(hash)) {
            Log.debug("Ignoring an avatar announced by " + jid + ", as it is not a hash.");
            return;
        }
        avatarsAnnounced.add(jid);
        // Images are saved under the lower case hash.
        cachedAvatarHashes.put(jid, hash.toLowerCase(Locale.ROOT));
    }

    /**
     * Looks up, in the background, the avatar that Spark has locally for a contact, scaled to the given size, and
     * passes it to the given consumer on that background thread, or null if there is none. This uses the avatar that
     * the contact announced, or else the one in their cached vCard, however old: a newer one replaces it once it is
     * loaded. When the avatar image is not cached, this queues loading the contact's vCard, once per session unless
     * loading it failed in a way that may be temporary, and passes the avatar of the cached vCard, if any, meanwhile.
     * For a contact who is online, a cached vCard that is old is loaded again, as Spark did before.
     */
    public void findAvatarIcon(BareJid jid, boolean online, int size, Consumer<ImageIcon> consumer) {
        avatarLookups.execute(() -> {
            ImageIcon icon;
            try {
                String hash = findAvatarHash(jid, online);
                icon = hash == null ? null : findScaledAvatar(hash, size);
            } catch (RuntimeException e) {
                // The entry keeps the avatar it shows.
                Log.warning("Unable to look up the avatar of " + jid, e);
                return;
            }
            consumer.accept(icon);
        });
    }

    /**
     * Get a cached avatar image scaled to a size, or null if it cannot be read.
     */
    private ImageIcon findScaledAvatar(String hash, int size) {
        String key = hash + "@" + size;
        ImageIcon icon = scaledAvatars.get(key);
        if (icon != null) {
            return icon;
        }
        File file = new File(SparkManager.getContactsDir(), hash);
        try {
            // Read directly, as an image read through its URL would be kept by the toolkit as it was, also if the
            // file was incomplete.
            BufferedImage image = ImageIO.read(file);
            if (image == null) {
                Log.debug("Unable to read the avatar image " + hash + ".");
                return null;
            }
            icon = GraphicUtils.scale(new ImageIcon(image), size, size);
        } catch (IOException e) {
            Log.debug("Unable to read the avatar image " + hash + ": " + e);
            return null;
        }
        scaledAvatars.put(key, icon);
        return icon;
    }

    /**
     * Get the hash of the avatar to show for a contact, of which the image is cached, or null if there is none. See
     * {@link #findAvatarIcon(BareJid, boolean, int, Consumer)}.
     */
    private String findAvatarHash(BareJid bareJid, boolean online) {
        EntityBareJid jid = bareJid.asEntityBareJidIfPossible();
        if (jid == null) {
            return null;
        }
        String known = cachedAvatarHashes.get(jid);
        boolean announcedCached = avatarsAnnounced.contains(jid) && known != null && !known.isEmpty() && avatarImageExists(known);
        if (online && !announcedCached) {
            // Keeps the vCard in memory, and loads it again when old or missing, as Spark did for online contacts that
            // did not announce an avatar of which it has the image.
            getVCard(jid, true);
        }
        if (known != null && !known.isEmpty() && avatarImageExists(known)) {
            Log.debug("Avatar of " + jid + ": the one last announced or loaded.");
            return known;
        }
        // An empty announcement is not taken as having no avatar: the cached vCard's one is shown, as Spark did before.
        VCard vcard = vcards.get(jid);
        if (vcard == null) {
            vcard = loadFromFileSystem(jid);
        }
        String cached = vcard != null && vcard.getAvatarHash() != null ? vcard.getAvatarHash() : "";
        if (known == null && vcard != null) {
            // A vCard loaded, or an avatar announced, while the file was read is newer: that one is kept.
            known = cachedAvatarHashes.putIfAbsent(jid, cached);
            if (known == null) {
                known = cached;
            }
        }
        if (known == null) {
            requestAvatarLoad(jid, "no vCard is cached");
        } else if (!known.isEmpty() && !avatarImageExists(known)) {
            requestAvatarLoad(jid, "its avatar image is not cached");
        }
        if (!cached.isEmpty() && avatarImageExists(cached)) {
            Log.debug("Avatar of " + jid + ": the one in the cached vCard" + (cached.equals(known) ? "" : ", until the newer one is loaded") + ".");
            return cached;
        }
        Log.debug("Avatar of " + jid + ": none cached.");
        return null;
    }

    /**
     * Checks if the image of an avatar is cached.
     */
    private static boolean avatarImageExists(String hash) {
        return new File(SparkManager.getContactsDir(), hash).exists();
    }

    /**
     * Queues loading the vCard of a contact for its avatar, unless the avatar lookup asked for it already.
     */
    private void requestAvatarLoad(EntityBareJid jid, String reason) {
        if (!avatarLoadsRequested.add(jid)) {
            return;
        }
        Log.debug("Loading the vCard of " + jid + " for its avatar, as " + reason + ".");
        addToQueueEnd(jid);
    }

    /**
     * Scales an image to the preferred avatar size.
     *
     * @param icon the icon to scale.
     * @return the scaled version of the image.
     */
    public static ImageIcon scale(ImageIcon icon) {
        Image avatarImage = icon.getImage();
        if (icon.getIconHeight() > Sizes.Avatar.VCARD_VIEW || icon.getIconWidth() > Sizes.Avatar.VCARD_VIEW) {
            avatarImage = avatarImage.getScaledInstance(-1, Sizes.Avatar.VCARD_VIEW, Image.SCALE_SMOOTH);
        }
        return new ImageIcon(avatarImage);
    }

    /**
     * Returns the URL of the avatar image associated with the users JID.
     *
     * @param jid the jid of the user.
     * @return the URL of the image. If not image is found, a default avatar is returned.
     */
    public URL getAvatar(BareJid jid) {
        ContactItem item = SparkManager.getWorkspace().getContactList().getContactItemByJID(jid);
        URL avatarURL = null;
        if (item != null) {
            avatarURL = item.getAvatarURL();
        }
        if (avatarURL == null) {
            return SparkRes.getURL(SparkRes.DUMMY_CONTACT_IMAGE);
        }
        return avatarURL;
    }

    /**
     * Searches all vCards for a specified phone number.
     *
     * @param phoneNumber the phoneNumber.
     * @return the vCard which contains the phone number.
     */
    public VCard searchPhoneNumber(String phoneNumber) {
        for (VCard vcard : vcards.values()) {
            String homePhone = getNumbersFromPhone(vcard.getPhoneHome("VOICE"));
            String workPhone = getNumbersFromPhone(vcard.getPhoneWork("VOICE"));
            String cellPhone = getNumbersFromPhone(vcard.getPhoneWork("CELL"));

            String query = getNumbersFromPhone(phoneNumber);
            if ((homePhone != null && homePhone.endsWith(query)) ||
                (workPhone != null && workPhone.endsWith(query)) ||
                (cellPhone != null && cellPhone.endsWith(query))) {
                return vcard;
            }
        }

        return null;
    }

    /**
     * Sets the personal vcard of the user.
     */
    public void setPersonalVCard(VCard vcard) {
        this.personalVCard = vcard;
    }

    public URL getAvatarURL(BareJid jid) {
        VCard vcard = getVCard(jid);
        if (vcard != null) {
            String hash = vcard.getAvatarHash();
            if (isBlank(hash)) {
                return null;
            }
            final File avatarFile = new File(SparkManager.getContactsDir(), hash);
            try {
                return avatarFile.toURI().toURL();
            }
            catch (MalformedURLException e) {
                Log.error(e);
            }
        }
        return null;
    }
    
	/**
	 * Get URL for avatar from vcard. If there is no vcard available we will try
	 * to get it from the server and return null.
	 */
	public URL getAvatarURLIfAvailable(BareJid bareJid) {
        EntityBareJid jid = bareJid.asEntityBareJidIfPossible();
        if (jid == null) {
            return null;
        }
		if (getVCard(jid) != null) {
			return getAvatarURL(jid);
		} else {
			addToQueue(jid);
			return null;
		}
	}

    /**
     * Persist vCard information out for caching.
     *
     * @param jid   the users jid.
     * @param vcard the users vcard.
     */
    private void persistVCard(BareJid jid, VCard vcard) {
        if (jid == null || vcard == null) {
        	return;
        }
        byte[] bytes = vcard.getAvatar();
        if (bytes != null && bytes.length > 0) {
            try {
                String hash = vcard.getAvatarHash();
                final File avatarFile = new File(SparkManager.getContactsDir(), hash);
                ImageIcon icon = new ImageIcon(bytes);
                icon = VCardManager.scale(icon);
                if (icon.getIconWidth() != -1) {
                    BufferedImage image = GraphicUtils.convert(icon.getImage());
                    if (writingQueue.contains(jid)) {
                        writeAvatarSync(image, avatarFile);
                    } else {
                        writingQueue.add(jid);
                        ImageIO.write(image, "PNG", avatarFile);
                        writingQueue.remove(jid);
                    }
                }
            }
            catch (Exception e) {
                Log.error("Unable to update avatar in Contact Item.", e);
            }
        }

        // Set timestamp
        vcard.setField("timestamp", Long.toString(System.currentTimeMillis()));
        String fileName = Base64.getEncoder().encodeToString(jid.toString().getBytes());
        File vcardFile = new File(vcardStorageDirectory, fileName);
        // write xml to file
        try {
            Files.writeString(vcardFile.toPath(), vcard.toXML());
        }
        catch (IOException e) {
            Log.error(e);
        }
    }

    private synchronized void writeAvatarSync(BufferedImage image, File avatarFile) throws IOException {
    	ImageIO.write(image, "PNG", avatarFile);
	}

	/**
     * Attempts to load
     *
     * @param jid the jid of the user.
     * @return the VCard if found, otherwise null.
     */
    private VCard loadFromFileSystem(EntityBareJid jid) {
    	if (jid == null) {
    		return null;
    	}
        // Unescape JID
        String fileName = Base64.getEncoder().encodeToString(jid.toString().getBytes());
        final File vcardFile = new File(vcardStorageDirectory, fileName);
        if (!vcardFile.exists()) {
            return null;
        }

        final VCard vcard;
        try ( final BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(vcardFile), StandardCharsets.UTF_8)) )
        {
            // Otherwise load from file system.
            XmlPullParser parser = SmackXmlParser.newXmlParser(in);
            // Skip forward until we're at <vCard xmlns='vcard-temp'>
            while ( !( parser.getEventType() == XmlPullParser.Event.START_ELEMENT && VCard.ELEMENT.equals( parser.getName() ) && VCard.NAMESPACE.equals( parser.getNamespace() ) ) )
            {
                parser.next();
            }
            VCardProvider provider = new VCardProvider();
            vcard = provider.parse( parser, null );
            return vcard;
        } catch (IOException e) {
            Log.error("Unable to load vCard for " + jid, e);
            return null;
        } catch (XmlPullParserException | SmackParsingException e) {
            Log.error("Unable to load vCard for " + jid + ": unparsable", e);
            //noinspection ResultOfMethodCallIgnored
            vcardFile.delete();
            return null;
        }
    }

    public void addVCardListener(VCardListener listener) {
        listeners.addIfAbsent(listener);
    }

    public void removeVCardListener(VCardListener listener) {
        listeners.remove(listener);
    }

    protected void notifyVCardListeners() {
        for (VCardListener listener : listeners) {
            listener.vcardChanged(personalVCard);
        }
    }

}
