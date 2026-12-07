package org.jivesoftware.spark.plugin.omemo;

import org.jivesoftware.smack.AbstractXMPPConnection;
import org.jivesoftware.smack.filter.StanzaTypeFilter;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.packet.MessageBuilder;
import org.jivesoftware.smack.provider.ProviderManager;
import org.jivesoftware.smackx.eme.ExplicitMessageEncryptionManager;
import org.jivesoftware.smackx.omemo.element.OmemoElement_VAxolotl;
import org.jivesoftware.smackx.omemo.provider.OmemoBundleVAxolotlProvider;
import org.jivesoftware.smackx.omemo.provider.OmemoDeviceListVAxolotlProvider;
import org.jivesoftware.smackx.omemo.provider.OmemoVAxolotlProvider;
import org.jivesoftware.spark.ChatManager;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.plugin.Plugin;
import org.jivesoftware.spark.plugin.omemo.pref.OmemoPreference;
import org.jivesoftware.spark.preference.Preference;
import org.jivesoftware.spark.preference.PreferenceManager;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.ChatRoomListener;
import org.jivesoftware.spark.ui.MessageFilter;
import org.jivesoftware.spark.ui.rooms.ChatRoomImpl;
import org.jivesoftware.spark.ui.transctipt.TranscriptWindow;
import org.jivesoftware.spark.ui.transctipt.TranscriptWindowInterceptor;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.impl.JidCreate;

import javax.swing.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static org.jivesoftware.smackx.omemo.util.OmemoConstants.OMEMO_NAMESPACE_V_AXOLOTL;

public final class OmemoPlugin
    implements Plugin, MessageFilter, ChatRoomListener, OmemoRuntime.Listener, OmemoFallbackSuppressor.Listener, TranscriptWindowInterceptor {

    private final Map<ChatRoom, IntegratedChatController> controllers = new HashMap<>();
    private OmemoRuntime runtime;
    private OmemoFallbackSuppressor fallbackSuppressor;

    private static void registerOmemoProviders() {
        // TODO maybe this manual registration is not needed
        final String legacyNamespace = OMEMO_NAMESPACE_V_AXOLOTL;
        ProviderManager.addExtensionProvider(OmemoElement_VAxolotl.NAME_ENCRYPTED, legacyNamespace, new OmemoVAxolotlProvider());
        ProviderManager.addExtensionProvider("list", legacyNamespace, new OmemoDeviceListVAxolotlProvider());
        ProviderManager.addExtensionProvider("bundle", legacyNamespace, new OmemoBundleVAxolotlProvider());
    }

    static boolean containsLegacyOmemo(MessageBuilder message) {
        return message != null && message.hasExtension(OmemoElement_VAxolotl.NAMESPACE);
    }

    static boolean containsLegacyOmemo(Message message) {
        return message != null && message.hasExtension(OmemoElement_VAxolotl.NAMESPACE);
    }

    @Override
    public void initialize() {
        ExplicitMessageEncryptionManager.getInstanceFor(SparkManager.getConnection());
        // The following will add an Entry into the Spark Preferences Window
        Preference omemoPreference = new OmemoPreference();
        SparkManager.getPreferenceManager().addPreference(omemoPreference);
        PreferenceManager prefManager = SparkManager.getPreferenceManager();
        Properties props = (Properties) prefManager.getPreferenceData(OmemoPreference.NAMESPACE);
        boolean omemoEnabled = Boolean.parseBoolean(props.getProperty("omemoEnabled"));
        if (!omemoEnabled) {
            return;
        }

        // XEP-0380
        SparkManager.addFeature("eu.siacs.conversations.axolotl");
        SparkManager.addFeature("urn:xmpp:omemo:1");
        SparkManager.addFeature("urn:xmpp:omemo:2");

        /*
         * Spark does not automatically load the configuration file
         * for the `smack-omemo` module contained within a Spark plugin.
         *
         * Without these providers, OMEMO and PEP payloads are decoded as `SimplePayload`.
         * Consequences:
         * - `ClassCastException` when accessing the device list;
         * - `OmemoMessageListener` is never called;
         * - The fallback body is displayed:
         *   "[This message is OMEMO encrypted]".
         *
         * Registration must take place before any incoming stanza is processed.
         */
        registerOmemoProviders();

        ChatManager.getInstance().addChatRoomListener(this);
        ChatManager.getInstance().addMessageFilter(this);
        ChatManager.getInstance().addTranscriptWindowInterceptor(this);
        warmUpRuntimeAsync();
    }

    /**
     * Initialize OMEMO silently as soon as Spark is authenticated.
     * This eliminates the need to manually open the diagnostics screen before
     * using the padlock icon in a conversation.
     */
    private void warmUpRuntimeAsync() {
        Thread worker = new Thread(() -> {
            for (int attempt = 0; attempt < 30; attempt++) {
                try {
                    AbstractXMPPConnection connection = SparkManager.getConnection();
                    if (connection != null && connection.isAuthenticated()) {
                        installFallbackSuppressor(connection);
                        ensureRuntime();
                        Log.debug("Runtime OMEMO préinitialisé.");
                        return;
                    }

                    Thread.sleep(1000L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Throwable error) {
                    /*
                     * Preheating must never block Spark
                     * or display a window. The error remains
                     * available in the log, and clicking
                     * the padlock will allow for a retry.
                     */
                    Log.error("Préinitialisation OMEMO impossible", error);
                    return;
                }
            }
        },
            "OMEMO-Warmup");

        worker.setDaemon(true);
        worker.start();
    }

    @Override
    public void chatRoomOpened(ChatRoom room) {
        attachRoom(room);
    }

    @Override
    public void chatRoomActivated(ChatRoom room) {
        attachRoom(room);
    }

    private synchronized void attachRoom(ChatRoom room) {
        if (!(room instanceof ChatRoomImpl)) {
            return;
        }
        if (controllers.containsKey(room)) {
            return;
        }
        IntegratedChatController controller = new IntegratedChatController((ChatRoomImpl) room, this);
        controllers.put(room, controller);
    }

    @Override
    public void chatRoomClosed(ChatRoom room) {
        detachRoom(room);
    }

    @Override
    public void chatRoomLeft(ChatRoom room) {
        detachRoom(room);
    }

    private synchronized void detachRoom(ChatRoom room) {
        IntegratedChatController controller = controllers.remove(room);
        if (controller != null) {
            controller.dispose();
        }
    }

    private synchronized void installFallbackSuppressor(AbstractXMPPConnection connection) {
        if (fallbackSuppressor != null) {
            return;
        }
        fallbackSuppressor = new OmemoFallbackSuppressor(this);
        /*
         * The synchronous listener intervenes before Spark’s asynchronous chain,
         * which adds the message body to the transcript.
         */
        connection.addSyncStanzaListener(fallbackSuppressor, StanzaTypeFilter.MESSAGE);
        Log.debug("Suppresseur synchrone du fallback OMEMO installé.");
    }

    private synchronized void removeFallbackSuppressor() {
        AbstractXMPPConnection connection = SparkManager.getConnection();
        if (connection != null && fallbackSuppressor != null) {
            connection.removeSyncStanzaListener(fallbackSuppressor);
        }
        fallbackSuppressor = null;
    }

    @Override
    public void onFallbackSuppressed(String from, String stanzaId, String originalBody) {
        Log.debug("Fallback OMEMO supprimé : from=" + from + ", stanzaId=" + stanzaId + " body=" + originalBody);
    }

    public synchronized void ensureRuntime() throws Exception {
        if (runtime != null && runtime.isReady()) {
            return;
        }
        AbstractXMPPConnection connection = SparkManager.getConnection();
        if (connection == null || !connection.isAuthenticated()) {
            throw new IllegalStateException("Spark n'est pas authentifié.");
        }

        installFallbackSuppressor(connection);

        runtime = new OmemoRuntime(connection);
        runtime.addListener(this);
        runtime.initialize();
    }

    public synchronized OmemoRuntime getRuntime() {
        return runtime;
    }

    /**
     * Final checkpoint just before graphical display by TranscriptWindow.insertMessage().
     */
    @Override
    public boolean isMessageIntercepted(TranscriptWindow window, String userid, Message message) {
        if (!containsLegacyOmemo(message)) {
            return false;
        }
        String body = message.getBody();
        if (body == null || "[This message is OMEMO encrypted]".equals(body.trim())) {
            Log.error("TRANSCRIPT FALLBACK BLOCKED userid=" + userid + " " + "stanzaId=" + message.getStanzaId() + " " + "body=" + body);
            return true;
        }
        return false;
    }

    @Override
    public void onSecureMessage(final String from, final String body) {
        SwingUtilities.invokeLater(() -> {
            try {
                EntityBareJid jid = JidCreate.entityBareFrom(from);
                ChatRoom existing = null;
                for (ChatRoom room : controllers.keySet()) {
                    if (room.getBareJid().equals(jid)) {
                        existing = room;
                        break;
                    }
                }
                if (existing == null) {
                    existing = ChatManager.getInstance().getChatRoom(jid);
                }

                attachRoom(existing);
                IntegratedChatController controller = controllers.get(existing);
                if (controller == null) {
                    for (Map.Entry<ChatRoom, IntegratedChatController> entry : controllers.entrySet()) {
                        ChatRoom room = entry.getKey();
                        if (room.getBareJid().equals(jid)) {
                            controller = entry.getValue();
                            break;
                        }
                    }
                }
                if (controller != null) {
                    controller.markSecureInbound();
                    controller.displayIncomingSecureMessage(body);
                } else {
                    Log.error("Aucun contrôleur Spark trouvé pour " + jid);
                }
            } catch (Throwable error) {
                Log.error("Affichage du message OMEMO impossible", error);
            }
        });
    }

    @Override
    public void onStatus(String status) {
        Log.debug(status);
    }

    public boolean isSimplePayloadCast(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String className = current.getClass().getName();
            String message = String.valueOf(current.getMessage());
            if ("java.lang.ClassCastException".equals(className)
                && message.contains("SimplePayload")
                && message.contains("OmemoDeviceListElement")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void purgeOwnDevices() {
        try {
            ensureRuntime();
            runtime.purgeOwnDeviceList();
            JOptionPane.showMessageDialog(
                SparkManager.getMainWindow(),
                "La liste des appareils OMEMO a été republiée.",
                "OMEMO",
                JOptionPane.INFORMATION_MESSAGE);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Throwable ex) {
            Log.error("Unable to purge own devices", ex);
        }
    }

    @Override
    public void shutdown() {
        removeFallbackSuppressor();

        ChatManager.getInstance().removeMessageFilter(this);
        ChatManager.getInstance().removeTranscriptWindowInterceptor(this);
        ChatManager.getInstance().removeChatRoomListener(this);

        for (IntegratedChatController controller : controllers.values()) {
            controller.dispose();
        }

        controllers.clear();

        if (runtime != null) {
            runtime.removeListener(this);
            runtime.close();
            runtime = null;
        }
    }

    @Override
    public boolean canShutDown() {
        return true;
    }

    @Override
    public void uninstall() {
    }

    @Override
    public void filterOutgoing(ChatRoom room, MessageBuilder messageBuilder) {
        // OMEMO messages are handled by OmemoRuntime.
    }

    /**
     * Native Spark filter. It is executed within ChatRoom.insertMessage() before
     * being added to the conversation history.
     */
    @Override
    public void filterIncoming(ChatRoom room, MessageBuilder messageBuilder) {
        if (!containsLegacyOmemo(messageBuilder)) {
            return;
        }
        String body = messageBuilder.getBody();
        if (body != null) {
            messageBuilder.removeExtension(Message.Body.ELEMENT, Message.Body.NAMESPACE);
        }
    }
}
