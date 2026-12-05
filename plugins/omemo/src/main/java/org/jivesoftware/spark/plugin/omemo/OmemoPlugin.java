package org.jivesoftware.spark.plugin.omemo;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.jivesoftware.smack.packet.MessageBuilder;
import org.jivesoftware.smackx.eme.ExplicitMessageEncryptionManager;
import org.jivesoftware.spark.ChatManager;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.plugin.Plugin;
import org.jivesoftware.spark.plugin.omemo.pref.OmemoPreference;
import org.jivesoftware.spark.preference.Preference;
import org.jivesoftware.spark.preference.PreferenceManager;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.ChatRoomListener;
import org.jivesoftware.spark.ui.MessageFilter;
import org.jivesoftware.spark.ui.transctipt.TranscriptWindow;
import org.jivesoftware.spark.ui.transctipt.TranscriptWindowInterceptor;
import org.jivesoftware.spark.ui.rooms.ChatRoomImpl;
import org.jivesoftware.smack.AbstractXMPPConnection;
import org.jivesoftware.smack.provider.ProviderManager;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smack.filter.StanzaTypeFilter;
import org.jivesoftware.smackx.omemo.provider.OmemoBundleVAxolotlProvider;
import org.jivesoftware.smackx.omemo.provider.OmemoDeviceListVAxolotlProvider;
import org.jivesoftware.smackx.omemo.provider.OmemoVAxolotlProvider;
import org.jivesoftware.smackx.omemo.element.OmemoElement_VAxolotl;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.impl.JidCreate;

import static org.jivesoftware.smackx.omemo.util.OmemoConstants.OMEMO_NAMESPACE_V_AXOLOTL;

public final class OmemoPlugin
    implements Plugin, MessageFilter, ChatRoomListener, OmemoRuntime.Listener, OmemoFallbackSuppressor.Listener, TranscriptWindowInterceptor {

    private final Map<ChatRoom, IntegratedChatController> controllers = new HashMap<>();

    private JMenu omemoMenu;
    private OmemoRuntime runtime;
    private OmemoDiagnosticService diagnostic;
    private OmemoFallbackSuppressor fallbackSuppressor;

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
        installMenu();
        showInstallationNoticeOnce();
        warmUpRuntimeAsync();
    }

    private static void registerOmemoProviders() {
        // TODO maybe this manual registration is not needed
        final String legacyNamespace = OMEMO_NAMESPACE_V_AXOLOTL;
        ProviderManager.addExtensionProvider(OmemoElement_VAxolotl.NAME_ENCRYPTED, legacyNamespace, new OmemoVAxolotlProvider());
        ProviderManager.addExtensionProvider("list", legacyNamespace, new OmemoDeviceListVAxolotlProvider());
        ProviderManager.addExtensionProvider("bundle", legacyNamespace, new OmemoBundleVAxolotlProvider());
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
                        startWireDiagnosticSilently();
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
                    reportError("Préinitialisation OMEMO impossible", error);
                    return;
                }
            }
        },
            "OMEMO-Warmup");

        worker.setDaemon(true);
        worker.start();
    }

    private void installMenu() {
        SwingUtilities.invokeLater(() -> {
            omemoMenu = new JMenu("OMEMO");
            JMenuItem diagnostic = new JMenuItem("Diagnostic OMEMO");
            diagnostic.addActionListener(event -> showDiagnostics());

            JMenuItem purge = new JMenuItem("Republier mes appareils OMEMO");
            purge.addActionListener(event -> purgeOwnDevices());
            JMenuItem startDiagnostic = new JMenuItem("Démarrer diagnostic filaire \"Start wired diagnostic\"");

            startDiagnostic.addActionListener(event -> startWireDiagnostic());

            JMenuItem stopDiagnostic = new JMenuItem("Arrêter diagnostic filaire");
            stopDiagnostic.addActionListener(event -> stopWireDiagnostic());

            JMenuItem openDiagnostic = new JMenuItem("Ouvrir journal filaire \"Open wired log\"");
            openDiagnostic.addActionListener(event -> openWireDiagnostic());

            JMenuItem clearDiagnostic = new JMenuItem("Effacer journal filaire \"Clear wired log\"");
            clearDiagnostic.addActionListener(event -> clearWireDiagnostic());

            omemoMenu.add(diagnostic);
            omemoMenu.add(purge);
            omemoMenu.addSeparator();
            omemoMenu.add(startDiagnostic);
            omemoMenu.add(stopDiagnostic);
            omemoMenu.add(openDiagnostic);
            omemoMenu.add(clearDiagnostic);

            SparkManager.getMainWindow().getJMenuBar().add(omemoMenu);
            SparkManager.getMainWindow().getJMenuBar().revalidate();
            SparkManager.getMainWindow().getJMenuBar().repaint();
        });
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
        Log.debug("Fallback OMEMO supprimé : from=" + from + ", stanzaId=" + stanzaId);
        if (diagnostic != null) {
            diagnostic.logRuntimeEvent(
                "FALLBACK SUPPRESSED",
                "from=" + from + "\n"
                    + "stanzaId=" + stanzaId + "\n"
                    + "body=" + originalBody);
        }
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
        File base = new File(
            System.getenv("APPDATA") != null
                ? System.getenv("APPDATA")
                : System.getProperty("user.home"));

        File store = new File(new File(base, "Spark"), "omemo");

        runtime = new OmemoRuntime(connection, store);
        runtime.addListener(this);
        runtime.initialize();
    }

    public synchronized OmemoRuntime getRuntime() {
        return runtime;
    }


    static boolean containsLegacyOmemo(MessageBuilder message) {
        return message != null && message.hasExtension(OmemoElement_VAxolotl.NAMESPACE);
    }

    static boolean containsLegacyOmemo(Message message) {
        return message != null && message.hasExtension(OmemoElement_VAxolotl.NAMESPACE);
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
            if (diagnostic != null) {
                diagnostic.logRuntimeEvent(
                    "TRANSCRIPT FALLBACK BLOCKED",
                    "userid=" + userid + "\n"
                        + "stanzaId=" + message.getStanzaId() + "\n"
                        + "body=" + body);
            }
            return true;
        }
        return false;
    }

    @Override
    public void onSecureMessage(final String from, final String body) {
        if (diagnostic != null) {
            diagnostic.logRuntimeEvent("DECRYPTED MESSAGE", "from=" + from + "\n" + "body=" + body);
        }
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
                    reportError("Aucun contrôleur Spark trouvé pour " + jid,
                        new IllegalStateException("controllers=" + controllers.size()));
                }
            } catch (Throwable error) {
                reportError("Affichage du message OMEMO impossible", error);
            }
        });
    }

    @Override
    public void onStatus(String status) {
        Log.debug(status);
        if (diagnostic != null) {
            diagnostic.logRuntimeEvent("STATUS", status);
        }
    }

    public boolean isItemNotFound(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String text = String.valueOf(current.getMessage()).toLowerCase();
            if (text.contains("item-not-found") || text.contains("item_not_found")) {
                return true;
            }
            current = current.getCause();
        }

        return false;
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

    public String safeMessage(Throwable error) {
        if (error == null) {
            return "(erreur inconnue)";
        }
        String message = error.getMessage();
        return message == null || message.isBlank()
            ? error.getClass().getName()
            : message;
    }

    public void reportError(String context, Throwable ex) {
        Log.error(context, ex);
        if (diagnostic != null) {
            diagnostic.logRuntimeError(context, ex);
        }

        File target = diagnosticFile();
        PrintWriter writer = null;
        try {
            writer = new PrintWriter(new FileWriter(target, true));
            writer.println("==================================================");
            writer.println(context);
            writer.println("Java: " + System.getProperty("java.version"));
            writer.println("JVM: " + System.getProperty("java.vm.name"));
            writer.println("Error: " + ex.getClass().getName());
            writer.println("Message: " + safeMessage(ex));

            ex.printStackTrace(writer);
            writer.flush();
        } catch (Exception logError) {
            Log.error("Impossible d'écrire le diagnostic OMEMO", logError);
        } finally {
            if (writer != null) {
                writer.close();
            }
        }
    }


    private File wireDiagnosticFile() {
        File base = new File(System.getenv("APPDATA") != null
            ? System.getenv("APPDATA")
            : System.getProperty("user.home"));

        File directory = new File(new File(base, "Spark"), "logs");

        return new File(directory, "omemo-wire.log");
    }

    private synchronized void startWireDiagnosticSilently() {
        try {
            if (diagnostic != null && diagnostic.isRunning()) {
                return;
            }
            AbstractXMPPConnection connection = SparkManager.getConnection();
            if (connection == null || !connection.isAuthenticated()) {
                return;
            }
            diagnostic = new OmemoDiagnosticService(connection, wireDiagnosticFile());
            diagnostic.start();
            diagnostic.logRuntimeEvent("PLUGIN", "AVHIRAL Secure OMEMO 0.14.2 chargé.");
        } catch (Throwable error) {
            reportError("Démarrage diagnostic filaire impossible", error);
        }
    }

    private void startWireDiagnostic() {
        startWireDiagnosticSilently();

        JOptionPane.showMessageDialog(
            SparkManager.getMainWindow(),
            diagnostic != null && diagnostic.isRunning()
                ? "Capture filaire active.\n\n"
                  + wireDiagnosticFile().getAbsolutePath()
                : "Capture non démarrée : Spark n'est peut-être "
                  + "pas encore authentifié.",
            "Diagnostic OMEMO",
            JOptionPane.INFORMATION_MESSAGE);
    }

    private synchronized void stopWireDiagnostic() {
        if (diagnostic != null) {
            diagnostic.stop();
        }

        JOptionPane.showMessageDialog(
            SparkManager.getMainWindow(),
            "Capture filaire arrêtée.",
            "Diagnostic OMEMO",
            JOptionPane.INFORMATION_MESSAGE);
    }

    private void openWireDiagnostic() {
        try {
            if (diagnostic == null) {
                diagnostic = new OmemoDiagnosticService(
                    SparkManager.getConnection(),
                    wireDiagnosticFile());
            }

            diagnostic.openLog();
        } catch (Throwable ex) {
            reportError("Ouverture du journal filaire impossible", ex);

            JOptionPane.showMessageDialog(SparkManager.getMainWindow(),
                safeMessage(ex)
                    + "\nJournal :\n"
                    + wireDiagnosticFile().getAbsolutePath(),
                "Diagnostic OMEMO",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearWireDiagnostic() {
        try {
            if (diagnostic == null) {
                diagnostic = new OmemoDiagnosticService(
                    SparkManager.getConnection(),
                    wireDiagnosticFile());
            }

            diagnostic.clear();

            JOptionPane.showMessageDialog(
                SparkManager.getMainWindow(),
                "Journal filaire effacé.",
                "Diagnostic OMEMO",
                JOptionPane.INFORMATION_MESSAGE);
        } catch (Throwable ex) {
            reportError("Effacement du journal filaire impossible", ex);

            JOptionPane.showMessageDialog(
                SparkManager.getMainWindow(),
                safeMessage(ex),
                "Diagnostic OMEMO",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showDiagnostics() {
        String text = "Version : 0.14.2\n" +
            "Java : " + System.getProperty("java.version") + '\n' +
            "Spark connecté : " + (SparkManager.getConnection() != null && SparkManager.getConnection().isAuthenticated()) + '\n' +
            "Runtime OMEMO prêt : " + (runtime != null && runtime.isReady()) + '\n' +
            "Conversations intégrées : " + controllers.size() + '\n' +
            "Suppresseur fallback actif : " + (fallbackSuppressor != null) + '\n' +
            "Capture filaire active : " + (diagnostic != null && diagnostic.isRunning()) + '\n' +
            "Journal filaire : " + wireDiagnosticFile().getAbsolutePath() + '\n' +
            "Rapport : " + diagnosticFile().getAbsolutePath();
        JOptionPane.showMessageDialog(SparkManager.getMainWindow(),
            text,
            "Diagnostic OMEMO",
            JOptionPane.INFORMATION_MESSAGE);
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
            reportError("Republication des appareils impossible", ex);

            JOptionPane.showMessageDialog(SparkManager.getMainWindow(),
                safeMessage(ex),
                "OMEMO",
                JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showInstallationNoticeOnce() {
        final File marker = installationNoticeMarker();
        if (marker.isFile()) {
            return;
        }

        File parent = marker.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try {
            FileWriter writer = new FileWriter(marker);
            try {
                writer.write("OMEMO 0.14.2 installed");
                writer.flush();
            } finally {
                writer.close();
            }
        } catch (Exception error) {
            Log.warning("Impossible d'enregistrer l'avis d'installation.", error);
        }

        SwingUtilities.invokeLater(() ->
            JOptionPane.showMessageDialog(SparkManager.getMainWindow(),
//                "OMEMO 0.14.2 installé.\n"
//                    + "Le cadenas apparaît dans les conversations privées.",
                "OMEMO 0.14.2 installed.\n"
                    + "The padlock appears in private conversations.",
                "OMEMO",
                JOptionPane.INFORMATION_MESSAGE)
        );
    }

    private static File installationNoticeMarker() {
        File base = new File(
            System.getenv("APPDATA") != null
                ? System.getenv("APPDATA")
                : System.getProperty("user.home"));

        File directory = new File(new File(base, "Spark"), "omemo");

        return new File(
            directory,
            "installation-notice-0.14.2.flag");
    }

    private static File diagnosticFile() {
        File base = new File(
            System.getenv("APPDATA") != null
                ? System.getenv("APPDATA")
                : System.getProperty("user.home"));

        File directory = new File(new File(base, "Spark"), "logs");
        if (!directory.exists()) {
            directory.mkdirs();
        }

        return new File(directory, "omemo-error.log");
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

        if (diagnostic != null) {
            diagnostic.close();
            diagnostic = null;
        }

        if (omemoMenu != null) {
            SparkManager.getMainWindow().getJMenuBar().remove(omemoMenu);
            SparkManager.getMainWindow().getJMenuBar().revalidate();
            SparkManager.getMainWindow().getJMenuBar().repaint();
            omemoMenu = null;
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
            if (diagnostic != null) {
                diagnostic.logRuntimeEvent(
                    "SPARK MESSAGE FILTER",
                    "room=" + room.getBareJid() + "\n"
                        + "stanzaId=" + messageBuilder.getStanzaId() + "\n"
                        + "removedBody=" + body);
            }
        }
    }
}
