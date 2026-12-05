package org.jivesoftware.spark.plugin.omemo;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import org.jivesoftware.smack.packet.MessageBuilder;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.ui.ChatInputEditor;
import org.jivesoftware.spark.ui.MessageEventListener;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.smackx.carbons.packet.CarbonExtension;
import org.jivesoftware.smackx.omemo.element.OmemoElement;
import org.jivesoftware.smackx.omemo.element.OmemoElement_VAxolotl;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.rooms.ChatRoomImpl;

import static java.awt.event.KeyEvent.VK_ENTER;
import static org.jivesoftware.spark.plugin.omemo.OmemoPlugin.containsLegacyOmemo;

/**
 * Integrates OMEMO directly into a private Spark conversation.
 * The button and the Enter key are intercepted only when the OMEMO padlock is active.
 * When disabled, Spark retains its native behavior.
 */
public final class IntegratedChatController implements MessageEventListener {
    private static final String ENTER_ACTION = "omemo-send-enter";

    private final ChatRoomImpl room;
    private final OmemoPlugin plugin;
    private final ChatInputEditor editor;
    private final JButton sendButton;
    private final JToggleButton lockButton;

    private final ActionListener[] originalSendListeners;
    private final Object originalEnterActionKey;
    private final Action originalEnterAction;

    private volatile boolean enabled;
    private volatile boolean operationInProgress;

    public IntegratedChatController(ChatRoomImpl room, OmemoPlugin plugin) {
        this.room = room;
        this.plugin = plugin;
        editor = room.getChatInputEditor();
        sendButton = room.getSendButton();

        originalSendListeners = sendButton.getActionListeners();

        InputMap inputMap = editor.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = editor.getActionMap();
        KeyStroke enter = KeyStroke.getKeyStroke(VK_ENTER, 0);

        originalEnterActionKey = inputMap.get(enter);
        originalEnterAction = originalEnterActionKey == null ? null : actionMap.get(originalEnterActionKey);

        lockButton = createLockButton();

        installSendInterception();
        installEnterInterception();
        room.addMessageEventListener(this);

        // addEditorComponent places the component in the bottom input bar,
        // at the same level as the other Spark tools.
        room.addEditorComponent(lockButton);
        updateVisualState();
    }

    private JToggleButton createLockButton() {
        final JToggleButton button = new JToggleButton("🔓 OMEMO");
        button.setToolTipText("Activer le chiffrement OMEMO pour cette conversation");
        button.setToolTipText("Enable OMEMO encryption for this conversation");
        button.setFocusable(false);
        button.addActionListener(event -> {
            if (button.isSelected()) {
                enableOmemo();
            } else {
                enabled = false;
                updateVisualState();
            }
        });
        return button;
    }

    private void installSendInterception() {
        for (ActionListener listener : originalSendListeners) {
            sendButton.removeActionListener(listener);
        }

        sendButton.addActionListener(event -> {
            if (enabled) {
                sendEncryptedFromEditor();
            } else {
                invokeOriginalSend(event);
            }
        });
    }

    private void installEnterInterception() {
        final InputMap inputMap = editor.getInputMap(JComponent.WHEN_FOCUSED);
        final ActionMap actionMap = editor.getActionMap();
        final KeyStroke enter = KeyStroke.getKeyStroke(VK_ENTER, 0);

        inputMap.put(enter, ENTER_ACTION);

        actionMap.put(ENTER_ACTION, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (enabled) {
                    sendEncryptedFromEditor();
                } else if (originalEnterAction != null) {
                    originalEnterAction.actionPerformed(event);
                } else {
                    invokeOriginalSend(event);
                }
            }
        });
    }

    private void enableOmemo() {
        operationInProgress = true;
        updateVisualState();
        new SwingWorker<Void, Void>() {
            private Throwable failure;
            private boolean interrupted;

            @Override
            protected Void doInBackground() {
                try {
                    /*
                     * Do not call requestDeviceListUpdateFor() here.
                     *
                     * In Openfire, some PEP nodes may be returned
                     * as a SimplePayload. Smack 4.4.6 then attempts to
                     * convert them directly into an OmemoDeviceListElement,
                     * which causes the observed ClassCastException.
                     *
                     * OmemoManager.encrypt() handles device resolution
                     * itself when needed. Therefore, enabling the lock
                     * should only initialize the local runtime.
                     */
                    plugin.ensureRuntime();
                    enabled = true;
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    interrupted = true;
                    enabled = false;
                } catch (Throwable error) {
                    failure = error;
                    enabled = false;
                }
                return null;
            }

            @Override
            protected void done() {
                operationInProgress = false;
                updateVisualState();
                if (interrupted) {
                    return;
                }
                if (failure != null) {
                    plugin.reportError("Activation OMEMO impossible", failure);
                    JOptionPane.showMessageDialog(room,
                        "Activation OMEMO impossible.\n"
                            + plugin.safeMessage(failure)
                            + "\nAucun message en clair ne sera envoyé.",
                        "OMEMO",
                        JOptionPane.ERROR_MESSAGE);
                } else {
                    lockButton.setToolTipText(
                        "OMEMO actif. La liste des appareils sera résolue automatiquement lors de l'envoi.");
                }
            }
        }.execute();
    }

    private void sendEncryptedFromEditor() {
        if (operationInProgress) {
            return;
        }
        final String body = editor.getText();
        if (body == null || body.trim().isEmpty()) {
            return;
        }
        operationInProgress = true;
        setInputEnabled(false);
        updateVisualState();

        new SwingWorker<Void, Void>() {
            private Throwable failure;
            private boolean interrupted;

            @Override
            protected Void doInBackground() {
                try {
                    plugin.ensureRuntime();
                    plugin.getRuntime().sendEncrypted(room.getBareJid(), body);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    interrupted = true;
                } catch (Throwable error) {
                    failure = error;
                }
                return null;
            }

            @Override
            protected void done() {
                operationInProgress = false;
                setInputEnabled(true);
                if (interrupted) {
                    updateVisualState();
                    return;
                }
                if (failure == null) {
                    editor.setText("");
//FIXME                    room.addToTranscript("Moi 🔒", body, "#167D2D", new Date());
                    room.scrollToBottom();
                    lockButton.setToolTipText("Message envoyé avec chiffrement OMEMO.");
                } else {
                    plugin.reportError("Envoi OMEMO impossible", failure);
                    String details = plugin.safeMessage(failure);
                    if (plugin.isSimplePayloadCast(failure)) {
                        details =
                            "Le service PEP a renvoyé une ancienne charge "
                                + "OMEMO non typée. Réessaie dans quelques "
                                + "secondes ou demande au correspondant de "
                                + "republier ses appareils OMEMO.";
                        details =
                            "The PEP service returned an old, untyped "
                                + "OMEMO payload. Please retry in a few "
                                + "seconds or ask the contact to "
                                + "republish their OMEMO devices.";
                    }

                    JOptionPane.showMessageDialog(
                        room,
                        "Unable to send via OMEMO.\n"  +
                            details + "\n" +
                            "The message was not sent in clear text.",
                        "OMEMO",
                        JOptionPane.ERROR_MESSAGE);
                }

                updateVisualState();
                editor.requestFocusInWindow();
            }
        }.execute();
    }

    private void invokeOriginalSend(ActionEvent event) {
        for (ActionListener listener : originalSendListeners) {
            listener.actionPerformed(event);
        }
    }

    private void setInputEnabled(boolean state) {
        editor.setEnabled(state);
        sendButton.setEnabled(state);
    }

    private void updateVisualState() {
        SwingUtilities.invokeLater(() -> {
            if (operationInProgress) {
                lockButton.setText("⌛ OMEMO");
                lockButton.setForeground(new Color(185, 115, 0));
                return;
            }
            if (enabled) {
                lockButton.setSelected(true);
                lockButton.setText("🔒 OMEMO");
                lockButton.setForeground(new Color(20, 125, 45));
                lockButton.setToolTipText("OMEMO actif — aucun repli en clair.");
            } else {
                lockButton.setSelected(false);
                lockButton.setText("🔓 OMEMO");
                lockButton.setForeground(Color.DARK_GRAY);
                lockButton.setToolTipText("Clique pour activer OMEMO.");
                lockButton.setToolTipText("Click to enable OMEMO.");
            }
        });
    }

    /**
     * Spark normally displays the OMEMO fallback body sent by Monal
     * (for example, "This message is OMEMO encrypted").
     * The Spark listener is invoked before the message is inserted into the transcript; we neutralize
     * this fallback body only when the stanza actually contains an OMEMO extension.
     * The decrypted text is subsequently inserted by OmemoRuntime.Listener.
     */
    @Override
    public void receivingMessage(MessageBuilder message) {
        if (message == null) {
            return;
        }

        if (containsOmemoPayload(message)) {
            enabled = true;
            updateVisualState();
        }

//        CarbonExtension carbon = CarbonExtension.from(message);
//        if (carbon != null) {
//            if (carbon.getForwarded() != null && carbon.getForwarded().getForwardedStanza() instanceof Message) {
//                Message forwarded = carbon.getForwarded().getForwardedStanza();
//                if (containsOmemoPayload(forwarded)) {
//                    enabled = true;
//                    updateVisualState();
//                }
//            }
//        }
    }

    @Override
    public void sendingMessage(MessageBuilder message) {
        // Les envois OMEMO sont effectués directement par OmemoRuntime.
    }

    private boolean containsOmemoPayload(MessageBuilder message) {
        //TODO Use OmemoManager.getInstanceFor(SparkManager.getConnection()).isOmemoMessage(stanza)
        if (message == null) {
            return false;
        }
        if (containsLegacyOmemo(message)) {
            return true;
        }

        /*
         * Smack 4.4.6 is capable of decrypting the legacy Axolotl namespace.
         * Do not hide any potential OMEMO 2 fallback body as long as no
         * OMEMO 2 engine is present: this prevents the loss of a message.
         */
        return false;
    }

    public void markSecureInbound() {
        enabled = true;
        updateVisualState();
    }

    public ChatRoom getRoom() {
        return room;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void displayIncomingSecureMessage(final String body) {
        SwingUtilities.invokeLater(() -> {
            Message decrypted = MessageBuilder.buildMessage()
                .from(room.getBareJid())
                .to(SparkManager.getSessionManager().getUserBareAddress())
                .ofType(Message.Type.chat)
                .addBody(null, body)
                .build();


            /*
             * addToTranscript(String,...) does not render anything on screen in
             * Spark 3.0.2: this method merely populates the persisted list.
             * Actual display must be handled via TranscriptWindow.insertMessage().
             */
            room.getTranscriptWindow().insertMessage(
                room.getRoomTitle() + " 🔒",
                decrypted,
                new Color(20, 125, 45));

            room.addToTranscript(decrypted, true);

            room.getTranscriptWindow().validate();
            room.getTranscriptWindow().repaint();
            room.scrollToBottom();
        });
    }

    public void dispose() {
        room.removeMessageEventListener(this);
        sendButton.removeActionListener(sendButton.getActionListeners()[sendButton.getActionListeners().length - 1]);

        for (ActionListener listener : originalSendListeners) {
            sendButton.addActionListener(listener);
        }

        InputMap inputMap = editor.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = editor.getActionMap();
        KeyStroke enter = KeyStroke.getKeyStroke(VK_ENTER, 0);

        if (originalEnterActionKey != null) {
            inputMap.put(enter, originalEnterActionKey);
            if (originalEnterAction != null) {
                actionMap.put(originalEnterActionKey, originalEnterAction);
            }
        } else {
            inputMap.remove(enter);
        }
        room.removeEditorComponent(lockButton);
    }
}
