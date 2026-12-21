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
package org.jivesoftware.spark;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.jivesoftware.MainWindow;
import org.jivesoftware.MainWindowListener;
import org.jivesoftware.Spark;
import org.jivesoftware.resource.Default;
import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.StanzaListener;
import org.jivesoftware.smack.filter.StanzaFilter;
import org.jivesoftware.smack.filter.StanzaTypeFilter;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.Presence;
import org.jivesoftware.smack.packet.Stanza;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.jivesoftware.smack.roster.Roster;
import org.jivesoftware.smackx.debugger.EnhancedDebuggerWindow;
import org.jivesoftware.smackx.delay.packet.DelayInformation;
import org.jivesoftware.smackx.jiveproperties.packet.JivePropertiesExtension;
import org.jivesoftware.smackx.muc.packet.GroupChatInvitation;
import org.jivesoftware.smackx.vcardtemp.packet.VCard;
import org.jivesoftware.smackx.xevent.MessageEventManager;
import org.jivesoftware.spark.component.tabbedPane.SparkTabbedPane;
import org.jivesoftware.spark.filetransfer.SparkTransferManager;
import org.jivesoftware.spark.search.SearchManager;
import org.jivesoftware.spark.ui.ChatContainer;
import org.jivesoftware.spark.ui.ChatFrame;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.ChatRoomNotFoundException;
import org.jivesoftware.spark.ui.CommandPanel;
import org.jivesoftware.spark.ui.ContactItem;
import org.jivesoftware.spark.ui.ContactList;
import org.jivesoftware.spark.ui.conferences.ConferenceServices;
import org.jivesoftware.spark.ui.rooms.ChatRoomImpl;
import org.jivesoftware.spark.ui.status.StatusBar;
import org.jivesoftware.spark.util.ModelUtil;
import org.jivesoftware.spark.util.UIComponentRegistry;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.plugin.alerts.BroadcastPlugin;
import org.jivesoftware.sparkimpl.plugin.bookmarks.BookmarkPlugin;
import org.jivesoftware.sparkimpl.plugin.gateways.GatewayPlugin;
import org.jivesoftware.sparkimpl.plugin.privacy.PrivacyManager;
import org.jivesoftware.sparkimpl.plugin.transcripts.ChatTranscriptPlugin;
import org.jxmpp.jid.BareJid;
import org.jxmpp.jid.DomainBareJid;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.parts.Localpart;

import static java.awt.event.KeyEvent.VK_F12;

/**
 * The inner Container for Spark.
 * The Workspace is the container for all plugins into the Spark installation.
 * Plugins would use this for the following:
 * <p/>
 * <ul>
 * <li>Add own tab to the main tabbed pane. e.g.
 * <pre>
 * Workspace workspace = SparkManager.getWorkspace();
 * JButton button = new JButton("HELLO SPARK USERS");
 * workspace.getWorkspacePane().addTab("MyPlugin", button);
 * </pre>
 * <li>Retrieve the ContactList.
 */
public class Workspace extends JPanel implements StanzaListener {
	private final SparkTabbedPane workspacePane;
    private final StatusBar statusBox;

    private ContactList contactList;
    private ConferenceServices conferences;
    private GatewayPlugin gatewayPlugin;
    private BookmarkPlugin bookmarkPlugin;
    private ChatTranscriptPlugin transcriptPlugin;
    private BroadcastPlugin broadcastPlugin;

    private static Workspace singleton;
    private static final Object LOCK = new Object();

    private final JPanel cardPanel;
    private final CardLayout cardLayout;

    public static final String WORKSPACE_PANE = "WORKSPACE_PANE";


    /**
     * Returns the singleton instance of <CODE>Workspace</CODE>, creating it if necessary.
     */
    public static Workspace getInstance() {
        // Synchronize on LOCK to ensure that we don't end up creating two singletons.
        synchronized (LOCK) {
            if (null == singleton) {
                Workspace controller = new Workspace();
                singleton = controller;
                return controller;
            }
        }
        return singleton;
    }


    /**
     * Creates the instance of the SupportChatWorkspace.
     */
    private Workspace() {
        final MainWindow mainWindow = SparkManager.getMainWindow();
	        // Add MainWindow listener
	        mainWindow.addMainWindowListener(new MainWindowListener() {
	            @Override
				public void shutdown() {
	                final ChatContainer container = SparkManager.getChatManager().getChatContainer();
	                // Close all Chats.
	                for (ChatRoom chatRoom : container.getChatRooms()) {
	                    // Leave the ChatRoom
	                    container.leaveChatRoom(chatRoom);
	                }
                    if (conferences != null) conferences.shutdown();
                    if (gatewayPlugin != null) gatewayPlugin.shutdown();
                    if (bookmarkPlugin != null) bookmarkPlugin.shutdown();
                    if (broadcastPlugin != null) broadcastPlugin.shutdown();
	            }
	        }
        );

        // Initialize the workspace pane, defaulting the tabs to the bottom.
	    boolean top = Default.getBoolean(Default.TABS_PLACEMENT_TOP);
        workspacePane = UIComponentRegistry.createWorkspaceTabPanel(top ? JTabbedPane.TOP : JTabbedPane.BOTTOM);
        workspacePane.setBorder(BorderFactory.createEmptyBorder());
        // Add Panels.
        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);
        cardPanel.setOpaque(false);
        cardPanel.add(WORKSPACE_PANE, this);

        statusBox = UIComponentRegistry.createStatusBar();

        // Build default workspace
        this.setLayout(new GridBagLayout());
        add(workspacePane, new GridBagConstraints(0, 9, 1, 1, 1.0, 1.0, GridBagConstraints.WEST, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
        add(statusBox, new GridBagConstraints(0, 0, 1, 1, 1.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));


        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(VK_F12, 0), "showDebugger");
        getActionMap().put("showDebugger", new AbstractAction("showDebugger") {
			@Override
			public void actionPerformed(ActionEvent evt) {
                EnhancedDebuggerWindow window = EnhancedDebuggerWindow.getInstance();
                window.setVisible(true);
            }
        });

        // Set background
        setBackground(new Color(235, 239, 254));
    }

    /**
     * Builds the Workspace layout.
     */
    public void buildLayout() {
    	// Moved this to LoginDialog class
    	// new Enterprise();
        // Initialize Contact List
        contactList = UIComponentRegistry.createContactList();
        conferences = UIComponentRegistry.createConferenceServices();
        // Init contact list.
        contactList.initialize();
        // Load VCard information for status box
        statusBox.loadVCard();
        // Initialise TransferManager
        SparkTransferManager.getInstance();
    }

    /**
     * Starts the Loading of all Spark Plugins.
     */
    public void loadPlugins() {
        Log.debug("Start loading plugins");
        // Before the presence is sent, which makes the server deliver messages that were sent while the user was offline.
        DeliveryReceiptSender.install(SparkManager.getConnection());
        // Send Available status
        SparkManager.getSessionManager().changePresence(statusBox.getPresence());
        // Add presence and message listeners.
        addStanzaListeners();
        // The privacy lists decide what Spark may reveal to contacts, so they are loaded whether or not the privacy plugin is active.
        PrivacyManager.startLoading();

        // Until we have better plugin management, will init after presence updates.
        Log.debug("Manual init of gateway plugin");
        gatewayPlugin = new GatewayPlugin();
        gatewayPlugin.initialize();

        // Load all non-presence related items.
        Log.debug("Manual init of conference bookmarks");
        conferences.loadConferenceBookmarks();
        SearchManager.getInstance();
        Log.debug("Manual init of ChatTranscriptPlugin");
        transcriptPlugin = new ChatTranscriptPlugin();

        // Load Broadcast Plugin
        Log.debug("Manual init of BroadcastPlugin");
        broadcastPlugin = new BroadcastPlugin();
        broadcastPlugin.initialize();

        // Load BookmarkPlugin
        Log.debug("Manual init of BookmarkPlugin");
        bookmarkPlugin = new BookmarkPlugin();
        bookmarkPlugin.initialize();

        Log.debug("Done with manual plugin inits");

                Log.debug("Initializing plugin manager");
                final PluginManager pluginManager = PluginManager.getInstance();
                SparkManager.getMainWindow().addMainWindowListener(pluginManager);
                Log.debug("Initializing plugins");
                pluginManager.initializePlugins();
                Log.debug("Set roster subscriptions mode to be always manual");
                Roster roster = SparkManager.getRoster();
                roster.setSubscriptionMode(Roster.SubscriptionMode.manual);

        // Check URI Mappings
        String uri = Spark.getArgumentValue("uri");
        if (uri != null) {
            SparkManager.getUriManager().handleURIMapping(uri, true);
        }
    }

    private void addStanzaListeners() {
        // We listen for these to force to open a 1-1 peer chat window from other operators if one isn't already open
        StanzaFilter workspaceMessageFilter = new StanzaTypeFilter(Message.class);
        // Add the packetListener to this instance
        SparkManager.getSessionManager().getConnection().addAsyncStanzaListener(this, workspaceMessageFilter);
        // Make presence available to anonymous requests, if from anonymous user in the system.
        StanzaListener workspacePresenceListener = stanza -> {
            Presence presence = (Presence)stanza;
            JivePropertiesExtension extension = presence.getExtension(JivePropertiesExtension.class);
            if (extension != null && extension.getProperty("anonymous") != null) {
                boolean isAvailable = statusBox.getPresence().getMode() == Presence.Mode.available;
                Presence reply = StanzaBuilder.buildPresence()
                    .ofType(isAvailable ? Presence.Type.available : Presence.Type.unavailable)
                    .to(presence.getFrom())
                    .build();
                try
                {
                    SparkManager.getSessionManager().getConnection().sendStanza(reply);
                }
                catch ( SmackException.NotConnectedException e )
                {
                    Log.warning( "Unable to send presence reply to " + reply.getTo(), e );
                }
            }
        };

        SparkManager.getSessionManager().getConnection().addAsyncStanzaListener(workspacePresenceListener, new StanzaTypeFilter(Presence.class));
    }


    /**
     * Returns the status box for the User.
     */
    public StatusBar getStatusBar() {
        return statusBox;
    }

    /**
     * This is to handle agent-to-agent conversations.
     *
     * @param stanza the smack packet to process.
     */
    @Override
    public void processStanza(final Stanza stanza) {
        SwingUtilities.invokeLater( () -> {
            try
            {
                handleIncomingPacket(stanza);
            }
            catch ( Throwable e )
            {
                Log.warning( "Unable to handle incoming stanza: " + stanza , e );
            }
        } );
    }


    private void handleIncomingPacket(Stanza stanza) throws SmackException.NotConnectedException, InterruptedException
    {
        // We only handle message packets here.
        if (!(stanza instanceof Message)) {
            return;
        }
        final Message message = (Message)stanza;
        boolean isGroupChat = message.getType() == Message.Type.groupchat;
        // Check if Conference invite. If so, do not handle here.
        if (message.hasExtension(GroupChatInvitation.class)) {
            return;
        }

        final String body = message.getBody();
        final JivePropertiesExtension extension = message.getExtension( JivePropertiesExtension.class );
        final boolean broadcast = extension != null && extension.getProperty( "broadcast" ) != null;

        // Handle offline message.
        DelayInformation offlineInformation = message.getExtension(DelayInformation.class);
        if (offlineInformation != null && (Message.Type.chat == message.getType() ||
            Message.Type.normal == message.getType())) {
            handleOfflineMessage(message);
        }

        if (body == null ||
            isGroupChat ||
            broadcast ||
            message.getType() == Message.Type.normal ||
            message.getType() == Message.Type.headline ||
            message.getType() == Message.Type.error) {
            return;
        }
        // Create a new chat room for Agent Invite.
        final Jid from = stanza.getFrom();
        final DomainBareJid host = SparkManager.getSessionManager().getServerAddress();
        // Don't allow workgroup notifications to come through here.
        final BareJid bareJID = from.asBareJid();
        if (host.equals(from)) {
            return;
        }

        ChatRoom room = null;
        try {
            room = SparkManager.getChatManager().getChatContainer().getChatRoom(bareJID);
        }
        catch (ChatRoomNotFoundException ignored) {
        }
        // Check for non-existent rooms.
        if (room == null) {
            EntityBareJid entityBareJid = bareJID.asEntityBareJidIfPossible();
            if (entityBareJid != null) {
                createOneToOneRoom(entityBareJid, message);
            }
        }
    }

    /**
     * Creates a new room if necessary and inserts an offline message.
     *
     * @param message The Offline message.
     */
    private void handleOfflineMessage(Message message) throws SmackException.NotConnectedException, InterruptedException
    {
        if(!ModelUtil.hasLength(message.getBody())){
            return;
        }

        EntityBareJid bareJID = message.getFrom().asEntityBareJidIfPossible();
        if (bareJID == null) {
            return;
        }

        String nickname = null;
        ContactItem contact = contactList.getContactItemByJID(bareJID);
        if (contact != null) {
            nickname = contact.getDisplayName();
        } else {
            Localpart localpart = bareJID.getLocalpartOrNull();
            if (localpart != null) {
                nickname = localpart.toString();
            }
        }
        // Create the room if it does not exist.;
        ChatManager chatManager = SparkManager.getChatManager();
        ChatRoom room = chatManager.createChatRoom(bareJID, nickname, nickname);
        ChatFrame chatFrame = chatManager.getChatContainer().getChatFrame();
        if (!chatFrame.isVisible()) {
            chatFrame.setVisible(true);
        }
        // Insert offline message
        room.getTranscriptWindow().insertMessage(nickname, message, ChatManager.FROM_COLOR);
        room.addToTranscript(message, true);
        if (room instanceof ChatRoomImpl) {
            ((ChatRoomImpl) room).markDisplayedWhenSeen(message);
        }
        // Save the message to history immediately.
        SparkManager.getWorkspace().getTranscriptPlugin().persistChatRoom(room);
        // Send display and notified message back, but only to a contact who may see that the user is active. While the
        // privacy lists are still loading, as at login, they are not sent at all.
        if (!PresenceManager.isActivityVisibleTo(message.getFrom())) {
            Log.debug("Not sending delivered and displayed notifications for an offline message to " + message.getFrom() + ", as they may not see that the user is active.");
            return;
        }
        MessageEventManager messageEventManager = SparkManager.getMessageEventManager();
        messageEventManager.sendDeliveredNotification(message.getFrom(), message.getStanzaId());
        messageEventManager.sendDisplayedNotification(message.getFrom(), message.getStanzaId());
    }

    /**
     * Creates a new room based on an anonymous user.
     *
     * @param bareJID the bare JID of the anonymous user.
     * @param message the message from the anonymous user.
     */
    private void createOneToOneRoom(EntityBareJid bareJID, Message message) {
        String nickname = null;
        ContactItem contact = contactList.getContactItemByJID(bareJID);
        if (contact != null) {
            nickname = contact.getDisplayName();
        } else {
            // Attempt to load VCard from users who we are not subscribed to.
            VCard vCard = SparkManager.getVCardManager().getVCard(bareJID);
            nickname = SparkManager.getUserManager().getBestDisplayName(bareJID, vCard);
        }

        SparkManager.getChatManager().createChatRoom(bareJID, nickname, nickname);
        try {
            insertMessage(bareJID, message);
        }
        catch (ChatRoomNotFoundException e) {
            Log.error("Could not find chat room.", e);
        }
    }


    private void insertMessage(final BareJid bareJID, final Message message) throws ChatRoomNotFoundException {
        ChatRoom chatRoom = SparkManager.getChatManager().getChatContainer().getChatRoom(bareJID);
        chatRoom.insertMessage(message);
        int chatLength = chatRoom.getTranscriptWindow().getDocument().getLength();
        chatRoom.getTranscriptWindow().setCaretPosition(chatLength);
        chatRoom.getChatInputEditor().requestFocusInWindow();
    }


    /**
     * Returns the Workspace TabbedPane. If you wish to add your
     * component, simply use addTab(name, icon, component) call.
     */
    public SparkTabbedPane getWorkspacePane() {
        return workspacePane;
    }

    /**
     * Returns the <code>ContactList</code> associated with this workspace.
     */
    public ContactList getContactList() {
        return contactList;
    }

    public void changeCardLayout(String layout) {
        cardLayout.show(cardPanel, layout);
    }

    public JPanel getCardPanel() {
        return cardPanel;
    }

    /**
     * Returns the <code>CommandPanel</code> of this Workspace.
     */
    public CommandPanel getCommandPanel() {
        return statusBox.getCommandPanel();
    }

    public ChatTranscriptPlugin getTranscriptPlugin() {
        return transcriptPlugin;
    }
}
