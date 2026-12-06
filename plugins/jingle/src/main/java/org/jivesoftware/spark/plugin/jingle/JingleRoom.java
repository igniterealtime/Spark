/**
 * Copyright (C) 2004-2011 Jive Software, 2026 Ignite Realtime Foundation. All rights reserved.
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
package org.jivesoftware.spark.plugin.jingle;

import org.jivesoftware.smackx.jingleold.JingleSession;
import org.jivesoftware.smackx.jingleold.media.JingleMediaManager;
import org.jivesoftware.spark.ChatManager;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.component.RolloverButton;
import org.jivesoftware.spark.component.tabbedPane.SparkTab;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.util.log.Log;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.Date;

import static java.awt.GridBagConstraints.*;
import static org.jivesoftware.spark.plugin.jingle.JingleRes.*;

/**
 * The UI for calls with Roster members.
 *
 * @author Derek DeMoro
 */
public class JingleRoom extends JPanel {
    private static final String CONNECTED = "Connected";
    protected final Color greenColor = new Color(91, 175, 41);
    protected final Color orangeColor = new Color(229, 139, 11);
    protected final Color blueColor = new Color(64, 103, 162);
    protected final Color redColor = new Color(211, 0, 0);
    private JLabel connectedLabel;
    private String phoneNumber;
    private final PreviousConversationPanel historyPanel;
    private boolean transmitting;
    private CallPanelButton muteButton;
    private RolloverButton hangUpButton;
    private boolean callWasTransferred;

    private final ChatRoom chatRoom;

    private final JingleSession session;

    private final JavaMixer mixer = new JavaMixer();

    public JingleRoom(JingleSession session, ChatRoom chatRoom) {
        this.session = session;
        this.chatRoom = chatRoom;
        // Build Top Layer
        final JPanel topPanel = buildTopPanel();
        // Build Control Panel
        final JPanel controlPanel = buildControlPanel();
        // Add Previous Conversation
        historyPanel = new PreviousConversationPanel();
        historyPanel.addPreviousConversations("");
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createLineBorder(Color.lightGray));
        Insets insets = new Insets(2, 2, 2, 2);
        add(topPanel, new GridBagConstraints(1, 5, 1, 1, 0, 0, WEST, HORIZONTAL, insets, 0, 0));
        add(controlPanel, new GridBagConstraints(1, 6, 1, 1, 1, 1, CENTER, BOTH, insets, 0, 0));
        //  add(historyPanel, new GridBagConstraints(1, 8, 1, 1, 0, 1, SOUTH, BOTH, insets, 0, 100));
        // Setup default settings
        setupDefaults();
    }

    /**
     * Builds the information block.
     */
    private JPanel buildTopPanel() {
        final JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        // Add phone label
        JLabel phoneLabel = new JLabel();
        phoneLabel.setFont(new Font("Arial", Font.BOLD, 13));
        phoneLabel.setForeground(new Color(64, 103, 162));
        panel.add(phoneLabel, new GridBagConstraints(0, 0, 1, 1, 0, 0, NORTHWEST, NONE, new Insets(0, 2, 2, 2), 0, 0));
        // Add Connected Label
        connectedLabel = new JLabel(CONNECTED);
        connectedLabel.setFont(new Font("Arial", Font.BOLD, 13));
        connectedLabel.setHorizontalTextPosition(JLabel.CENTER);
        connectedLabel.setHorizontalAlignment(JLabel.CENTER);
        panel.add(connectedLabel, new GridBagConstraints(0, 1, 2, 1, 1, 0, CENTER, HORIZONTAL, new Insets(2, 2, 2, 2), 0, 0));
        return panel;
    }

    private JPanel buildControlPanel() {
        // Add Control Panel
        final JPanel mainPanel = new JPanel(new GridBagLayout());
        mainPanel.setOpaque(false);
        // Add Volume Control
        Insets insets = new Insets(2, 2, 2, 2);
        try {
            final ControlPanel inputPanel = new ControlPanel(new GridBagLayout());
            Component inputComp = mixer.getPrefferedInputVolume();
            if (inputComp != null) {
                final JLabel inputIcon = new JLabel(MICROPHONE_IMAGE);
                inputPanel.add(inputComp, new GridBagConstraints(0, 0, 1, 1, 0, 1, CENTER, VERTICAL, insets, 0, 0));
                inputPanel.add(inputIcon, new GridBagConstraints(0, 1, 1, 1, 0, 0, CENTER, NONE, insets, 0, 0));
                mainPanel.add(inputPanel, new GridBagConstraints(0, 0, 1, 1, 0, 0.2, NORTHWEST, VERTICAL, new Insets(2, 1, 2, 1), 0, 50));
            }
        } catch (Exception e) {
            Log.error(e);
        }

        // Add master volume control.
        try {
            final ControlPanel outputPanel = new ControlPanel(new GridBagLayout());
            Component outputControl = mixer.getPreferredMasterVolume();
            if (outputControl != null) {
                final JLabel outputIcon = new JLabel(SPEAKER_IMAGE);
                outputPanel.add(outputControl, new GridBagConstraints(0, 0, 1, 1, 0, 1, CENTER, VERTICAL, insets, 0, 0));
                outputPanel.add(outputIcon, new GridBagConstraints(0, 1, 1, 1, 0, 0, CENTER, NONE, insets, 0, 0));
                mainPanel.add(outputPanel, new GridBagConstraints(1, 0, 1, 1, 0, 0.2, NORTHWEST, VERTICAL, new Insets(2, 1, 2, 1), 0, 50));
            }
        } catch (Exception e) {
            Log.error(e);
        }

        // Build ControlPanel List
        muteButton = new CallPanelButton(MUTE_IMAGE.getImage(), "Mute");
        muteButton.setToolTipText(JingleRes.getString("label.mute.call"));

        // Add Components to Main Panel
        mainPanel.add(muteButton, new GridBagConstraints(2, 0, 1, 1, 0, 0, CENTER, HORIZONTAL, new Insets(2, 1, 2, 1), 0, 0));

        // Add End Call button
        hangUpButton = new RolloverButton("     End Call", HANG_UP_PHONE_77x24_IMAGE);
        hangUpButton.setHorizontalTextPosition(JLabel.CENTER);
        hangUpButton.setFont(new Font("Dialog", Font.BOLD, 11));
        hangUpButton.setForeground(new Color(153, 32, 10));
        hangUpButton.setMargin(new Insets(0, 0, 0, 0));
        mainPanel.add(hangUpButton, new GridBagConstraints(0, 1, 3, 1, 0, 0.8, SOUTH, NONE, insets, 0, 0));

        return mainPanel;
    }

    public void setupDefaults() {
        muteButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent mouseEvent) {
                toggleMute();
            }
        });
        hangUpButton.addActionListener(actionEvent -> {
            hangUpButton.setEnabled(false);
            try {
                session.terminate();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                hangUpButton.setEnabled(true);
            } catch (Exception e) {
                Log.error(e);
            }
        });
    }

    /**
     * Called when a new call is established.
     */
    //TODO REMOVE
    @SuppressWarnings("unused")
    private void callStarted() {
        // Show History
        historyPanel.removeAll();
        historyPanel.addPreviousConversations(phoneNumber);

        hangUpButton.setEnabled(true);
        muteButton.setEnabled(true);
        setStatus(CONNECTED, false);

        // Add a notification to ChatRoom if one exists.
        if (chatRoom != null) {
            final SimpleDateFormat formatter = new SimpleDateFormat("h:mm a");
            String time = formatter.format(new Date());
            chatRoom.getTranscriptWindow().insertNotificationMessage("Call started at " + time, ChatManager.NOTIFICATION_COLOR);
        }
    }

    /**
     * Called when the call is ended. This does basic container cleanup.
     */
    public void callEnded() {
        if (!callWasTransferred) {
            historyPanel.callEnded();
            setStatus("Call Ended", redColor);
        }

        hangUpButton.setEnabled(false);
        hangUpButton.setOpaque(false);

        muteButton.setEnabled(false);
        muteButton.setOpaque(false);

        setStatus("Call Ended", redColor);

        // Add a notification to ChatRoom if one exists.
        if (chatRoom != null) {
            final SimpleDateFormat formatter = new SimpleDateFormat("h:mm a");
            String time = formatter.format(new Date());

            chatRoom.getTranscriptWindow().insertNotificationMessage("Call ended at " + time, ChatManager.NOTIFICATION_COLOR);
        }
    }

    private void setStatus(String status, boolean alert) {
        connectedLabel.setForeground(alert ? orangeColor : greenColor);
        connectedLabel.setText(status);
    }

    private void setStatus(String status, Color color) {
        connectedLabel.setForeground(color);
        connectedLabel.setText(status);
    }

    private void toggleMute() {
        if (transmitting) {
            transmitting = false;
            muteButton.setToolTipText(JingleRes.getString("label.mute"));
            muteButton.setButtonSelected(false);
            setStatus(CONNECTED, false);
            // Change state
            JingleStateManager.getInstance().addJingleSession(chatRoom, JingleStateManager.JingleRoomState.inJingleCall);
        } else {
            transmitting = true;
            muteButton.setToolTipText(JingleRes.getString("label.unmute"));
            muteButton.setButtonSelected(true);
            setStatus("Muted", true);
            // Change state
            JingleStateManager.getInstance().addJingleSession(chatRoom, JingleStateManager.JingleRoomState.muted);
        }

        for (JingleMediaManager mediaManager : session.getMediaManagers()) {
            session.getMediaSession(mediaManager.getName()).setTransmit(!transmitting);
        }

        muteButton.invalidate();
        muteButton.validate();
        muteButton.repaint();

        // Notify state change
        SparkManager.getChatManager().notifySparkTabHandlers(chatRoom);
    }

    @Override
    public void paintComponent(Graphics g) {
        BufferedImage cache = new BufferedImage(2, getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = cache.createGraphics();
        GradientPaint paint = new GradientPaint(0, 0, new Color(241, 245, 250), 0, getHeight(), new Color(244, 250, 255), true);
        g2d.setPaint(paint);
        g2d.fillRect(0, 0, getWidth(), getHeight());
        g2d.dispose();
        g.drawImage(cache, 0, 0, getWidth(), getHeight(), null);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension dim = super.getPreferredSize();
        dim.width = 200;
        return dim;
    }

    public SparkTab getSparkTab() {
        int index = SparkManager.getChatManager().getChatContainer().indexOfComponent(chatRoom);
        return SparkManager.getChatManager().getChatContainer().getTabAt(index);
    }
}
