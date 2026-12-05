/**
 * Copyright (C) 2004-2011 Jive Software. All rights reserved.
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
package org.jivesoftware.spark.ui.conferences;

import org.jivesoftware.resource.Res;
import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager;
import org.jivesoftware.smackx.muc.MultiUserChatManager;
import org.jivesoftware.smackx.muc.RoomInfo;
import org.jivesoftware.smackx.disco.packet.DiscoverItems;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.component.JiveTreeCellRenderer;
import org.jivesoftware.spark.component.JiveTreeNode;
import org.jivesoftware.spark.component.TitlePanel;
import org.jivesoftware.spark.component.Tree;
import org.jivesoftware.spark.util.SwingWorker;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.Jid;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.beans.PropertyChangeListener;

/**
 * View room information dialog
 */
public class RoomBrowser extends JPanel {
    private final JLabel descriptionValue = new JLabel();
    private final JLabel subjectValue = new JLabel();
    private final JLabel occupantsValue = new JLabel();
    private final JLabel roomNameValue = new JLabel();

    private final JiveTreeNode rootNode;
    private final Tree tree;

    public RoomBrowser() {
        JLabel descriptionLabel = new JLabel();
        descriptionLabel.setText(Res.getString("description") + ":");
        JLabel subjectLabel = new JLabel();
        subjectLabel.setText(Res.getString("subject") + ":");
        JLabel occupantsLabel = new JLabel();
        occupantsLabel.setText(Res.getString("participants") + ":");
        JLabel roomNameLabel = new JLabel();
        roomNameLabel.setText(Res.getString("room.name") + ":");

        // Add labels to UI
        setLayout(new GridBagLayout());
        add(descriptionLabel, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 5, 5, 5), 0, 0));
        add(descriptionValue, new GridBagConstraints(1, 0, 1, 1, 1.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(5, 5, 5, 5), 0, 0));

        add(subjectLabel, new GridBagConstraints(0, 1, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 5, 5, 5), 0, 0));
        add(subjectValue, new GridBagConstraints(1, 1, 1, 1, 1.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(5, 5, 5, 5), 0, 0));

        add(occupantsLabel, new GridBagConstraints(0, 2, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 5, 5, 5), 0, 0));
        add(occupantsValue, new GridBagConstraints(1, 2, 1, 1, 1.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(5, 5, 5, 5), 0, 0));

        add(roomNameLabel, new GridBagConstraints(0, 3, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 5, 5, 5), 0, 0));
        add(roomNameValue, new GridBagConstraints(1, 3, 1, 1, 1.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(5, 5, 5, 5), 0, 0));

        rootNode = new JiveTreeNode(Res.getString("tree.users.in.room"), true);
        tree = new Tree(rootNode);

        add(tree, new GridBagConstraints(0, 4, 2, 1, 1.0, 1.0, GridBagConstraints.WEST, GridBagConstraints.BOTH, new Insets(5, 5, 5, 5), 0, 0));
        setBackground(Color.white);
        tree.setCellRenderer(new JiveTreeCellRenderer());
    }

    public void displayRoomInformation(final EntityBareJid roomJID) {
        SwingWorker worker = new SwingWorker() {
            RoomInfo roomInfo = null;
            DiscoverItems items = null;

            @Override
            public Object construct() {
                try {
                    MultiUserChatManager mucManager = SparkManager.getMucManager();
                    roomInfo = mucManager.getRoomInfo(roomJID);
                    ServiceDiscoveryManager discoManager = SparkManager.getDiscoManager();
                    items = discoManager.discoverItems(roomJID);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                } catch (XMPPException | SmackException e) {
                    Log.error(e);
                }
                return "ok";
            }

            @Override
            public void finished() {
                if (getValue() == null) {
                    return;
                }
                setupRoomInformationUI(roomJID, roomInfo, items);
            }
        };

        worker.start();
    }

    private void setupRoomInformationUI(EntityBareJid roomJID, final RoomInfo roomInfo, final DiscoverItems items) {
        descriptionValue.setText(Res.getString("message.no.description.available"));
        subjectValue.setText(Res.getString("message.no.subject.available"));
        occupantsValue.setText("");
        roomNameValue.setText("");
        try {
            descriptionValue.setText(roomInfo.getDescription());
            subjectValue.setText(roomInfo.getSubject());

            if (roomInfo.getOccupantsCount() == -1) {
                occupantsValue.setText("");
            } else {
                occupantsValue.setText(Integer.toString(roomInfo.getOccupantsCount()));
            }
            roomNameValue.setText(roomInfo.getRoom().toString());

            for (DiscoverItems.Item item : items.getItems()) {
                Jid jid = item.getEntityID();
                rootNode.add(new JiveTreeNode(jid.toString(), false, SparkRes.getImageIcon(SparkRes.Icon.SMALL_USER1_INFORMATION)));
            }
            tree.expandRow(0);
        } catch (Exception e) {
            Log.error(e);
        }

        // Create the title panel for this dialog
        TitlePanel titlePanel = new TitlePanel(Res.getString("title.view.room.information"), Res.getString("message.room.information.for", roomJID), SparkRes.getImageIcon(SparkRes.Icon.BLANK_IMAGE));

        // Construct main panel w/ layout.
        final JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BorderLayout());
        mainPanel.add(titlePanel, BorderLayout.NORTH);

        // The user should only be able to close this dialog.
        Object[] options = {Res.getString("close")};
        final JOptionPane pane = new JOptionPane(this, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null, options, options[0]);
        mainPanel.add(pane, BorderLayout.CENTER);
        final JOptionPane p = new JOptionPane();
        final JDialog dlg = p.createDialog(SparkManager.getMainWindow(), Res.getString("title.view.room.information"));
        dlg.setModal(false);

        dlg.pack();
        dlg.setSize(450, 400);
        dlg.setResizable(true);
        dlg.setContentPane(mainPanel);
        dlg.setLocationRelativeTo(SparkManager.getMainWindow());

        PropertyChangeListener changeListener = e -> {
            String value = (String) pane.getValue();
            if (Res.getString("close").equals(value)) {
                pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
                dlg.dispose();
            }
        };

        pane.addPropertyChangeListener(changeListener);

        dlg.setVisible(true);
        dlg.toFront();
        dlg.requestFocus();
    }

}
