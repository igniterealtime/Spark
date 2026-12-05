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
import org.jivesoftware.smackx.bookmarks.BookmarkedConference;
import org.jivesoftware.spark.ChatManager;
import org.jivesoftware.spark.ChatNotFoundException;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.component.TitlePanel;
import org.jivesoftware.spark.ui.ChatRoom;
import org.jivesoftware.spark.ui.RosterPickList;
import org.jivesoftware.spark.ui.rooms.GroupChatRoom;
import org.jivesoftware.spark.util.ResourceUtils;
import org.jivesoftware.spark.util.SwingWorker;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.settings.local.LocalPreferences;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;
import org.jxmpp.jid.BareJid;
import org.jxmpp.jid.EntityBareJid;
import org.jxmpp.jid.Jid;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.Collection;
import java.util.List;

import static java.awt.GridBagConstraints.*;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.jivesoftware.spark.ChatManager.NOTIFICATION_COLOR;
import static org.jivesoftware.spark.util.JidUtils.escapeToEntityBareJid;
import static org.jxmpp.jid.util.JidUtil.entityBareJidSetFrom;

/**
 * Invite To conference dialog
 */
final class InvitationDialog extends JPanel {
    private final JTextField jidField = new JTextField();
    private JTextField textRoomsField;
    private JComboBox<ConferenceItem> comboRoomsField;
    private final JTextField messageField = new JTextField();
    private final JLabel roomsLabel = new JLabel();
    private final JLabel messageLabel = new JLabel();
    private final JLabel jidLabel = new JLabel();
    private final JLabel inviteLabel = new JLabel();
    private final JButton browseButton = new JButton();
    private final JButton addJIDButton = new JButton();
    private final DefaultListModel<String> invitedUsers = new DefaultListModel<>();
    private final JList<String> invitedUserList = new JList<>(invitedUsers);
    private final LocalPreferences pref = SettingsManager.getLocalPreferences();

    private JDialog dlg;

    public InvitationDialog(boolean adhoc) {
        JComponent roomsField;
        if (adhoc) {
            roomsField = new JTextField();
            textRoomsField = (JTextField) roomsField;
        } else {
            roomsField = new JComboBox<>();
            comboRoomsField = (JComboBox<ConferenceItem>) roomsField;
            comboRoomsField.setEditable(true);
            comboRoomsField.addActionListener(this::onComboRoomsFieldClick);
        }

        ResourceUtils.resLabel(jidLabel, jidField, Res.getString("label.add.jid"));

        ResourceUtils.resButton(addJIDButton, Res.getString("button.add"));
        addJIDButton.addActionListener(this::onAddJidButtonClick);

        browseButton.setIcon(SparkRes.getImageIcon(SparkRes.Icon.ADD_CONTACT_IMAGE));
        ResourceUtils.resButton(browseButton, Res.getString("button.roster"));
        browseButton.addActionListener(this::onBrowseButtonClick);


        ResourceUtils.resLabel(roomsLabel, roomsField, Res.getString("label.room") + ":");
        inviteLabel.setText(Res.getString("label.invited.users"));

        ResourceUtils.resLabel(messageLabel, messageField, Res.getString("label.message") + ":");
        messageField.setText(Res.getString("message.please.join.in.conference"));

        // Add Listener to list
        invitedUserList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent mouseEvent) {
                if (!mouseEvent.isPopupTrigger()) {
                    return;
                }
                showPopup(mouseEvent);
            }

            @Override
            public void mousePressed(MouseEvent mouseEvent) {
                if (!mouseEvent.isPopupTrigger()) {
                    return;
                }
                showPopup(mouseEvent);
            }
        });

        Insets insets = new Insets(5, 5, 5, 5);
        GridBagLayout gridBagLayout1 = new GridBagLayout();
        setLayout(gridBagLayout1);
        int row = 0;
        add(roomsLabel, new GridBagConstraints(0, row, 1, 1, 0, 0, WEST, NONE, insets, 0, 0));
        add(roomsField, new GridBagConstraints(1, row, 3, 1, 1, 0, WEST, HORIZONTAL, insets, 0, 0));
        row++;
        add(messageLabel, new GridBagConstraints(0, row, 1, 1, 0, 0, WEST, NONE, insets, 0, 0));
        add(messageField, new GridBagConstraints(1, row, 3, 1, 1, 0, WEST, HORIZONTAL, insets, 0, 0));
        row++;
        add(jidLabel, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, HORIZONTAL, insets, 0, 0));
        add(jidField, new GridBagConstraints(1, row, 1, 1, 1, 0, WEST, HORIZONTAL, insets, 0, 0));
        add(addJIDButton, new GridBagConstraints(2, row, 1, 1, 0, 0, WEST, NONE, insets, 0, 0));
        add(browseButton, new GridBagConstraints(3, row, 1, 1, 1, 0, WEST, NONE, insets, 0, 0));
        row++;
        add(inviteLabel, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, HORIZONTAL, insets, 0, 0));
        row++;
        add(new JScrollPane(invitedUserList), new GridBagConstraints(0, row, 5, 1, 1, 1, WEST, BOTH, insets, 0, 0));
    }

    private void onBrowseButtonClick(ActionEvent actionEvent) {
        RosterPickList browser = new RosterPickList();
        addToInvitees(browser.showRoster(dlg));
    }

    private void addToInvitees(BareJid contactJid) {
        String jid = contactJid.asUnescapedString();
        if (!invitedUsers.contains(jid)) {
            invitedUsers.addElement(jid);
        }
    }

    private void addToInvitees(Collection<EntityBareJid> contactJids) {
        if (contactJids == null) {
            return;
        }
        for (var contactJid : contactJids) {
            addToInvitees(contactJid);
        }
    }

    private void onAddJidButtonClick(ActionEvent actionEvent) {
        String jidStr = jidField.getText();
        if (isBlank(jidStr)) {
            jidField.setText("");
            jidField.requestFocus();
            return;
        }
        EntityBareJid contactJid = escapeToEntityBareJid(jidStr);
        if (contactJid == null) {
            JOptionPane.showMessageDialog(dlg, Res.getString("message.enter.valid.jid"), Res.getString("title.error"), JOptionPane.ERROR_MESSAGE);
            jidField.requestFocus();
            return;
        }
        addToInvitees(contactJid);
        jidField.setText("");
        jidField.requestFocus();
    }

    private void onComboRoomsFieldClick(ActionEvent actionEvent) {
        // get selected bookmark and persist it:
        ConferenceItem bookmarkedConfItem = (ConferenceItem) comboRoomsField.getSelectedItem();
        if (bookmarkedConfItem != null) {
            BookmarkedConference bookmarkedConf = bookmarkedConfItem.getBookmarkedConf();
            pref.setDefaultBookmarkedConf(bookmarkedConf.getJid());
        }
    }

    private void showPopup(MouseEvent e) {
        int index = invitedUserList.locationToIndex(e.getPoint());
        if (index == -1) {
            return;
        }
        final JPopupMenu popup = new JPopupMenu();

        Action removeAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                invitedUsers.remove(index);
            }
        };

        removeAction.putValue(Action.NAME, Res.getString("menuitem.remove"));
        removeAction.putValue(Action.SMALL_ICON, SparkRes.getImageIcon(SparkRes.Icon.SMALL_DELETE));

        popup.add(removeAction);
        popup.show(invitedUserList, e.getX(), e.getY());
    }

    private void fillRoomsUI(List<BookmarkedConference> rooms, EntityBareJid adHocRoomName) {
        if (textRoomsField != null) {
            textRoomsField.setText(adHocRoomName.toString());
        }
        if (comboRoomsField != null) {
            // comboRoomsField.setSelectedIndex(-1);
            ConferenceItem bookmarkedConf = null;
            final EntityBareJid bookmarkedConfJid = pref.getDefaultBookmarkedConf();

            // Add conference rooms to the combobox
            for (BookmarkedConference room : rooms) {
                final ConferenceItem ci = new ConferenceItem(room);
                if (bookmarkedConfJid != null && bookmarkedConfJid.equals(ci.getBookmarkedConf().getJid())) {
                    bookmarkedConf = ci;
                }
                comboRoomsField.addItem(ci);
            }
            if (bookmarkedConf != null) {
                comboRoomsField.setSelectedItem(bookmarkedConf);
            }
        }
    }

    /**
     * Return selected room name from text or combo box
     */
    private String getSelectedRoomName() {
        String roomTitle = null;
        if (textRoomsField != null) {
            roomTitle = textRoomsField.getText();
        }
        if (comboRoomsField != null) {
            roomTitle = comboRoomsField.getSelectedItem().toString();
        }
        return roomTitle;
    }

    private BookmarkedConference getSelectedBookmarkedConference() {
        if (comboRoomsField != null) {
            ConferenceItem bookmarkedConfItem = (ConferenceItem) comboRoomsField.getSelectedItem();
            if (bookmarkedConfItem != null) {
                return bookmarkedConfItem.getBookmarkedConf();
            }
        }
        return null;
    }

    public void inviteUsersToRoom(List<BookmarkedConference> rooms, EntityBareJid adHocRoomName, Collection<EntityBareJid> jids) {
        fillRoomsUI(rooms, adHocRoomName);
        JFrame parent = SparkManager.getChatManager().getChatContainer().getChatFrame();
        if (parent == null || !parent.isVisible()) {
            parent = SparkManager.getMainWindow();
        }
        addToInvitees(jids);

        // Create the title panel for this dialog
        TitlePanel titlePanel = new TitlePanel(Res.getString("title.invite.to.conference"), Res.getString("message.invite.users.to.conference"), SparkRes.getImageIcon(SparkRes.Icon.BLANK_IMAGE));

        // Construct main panel w/ layout.
        final JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BorderLayout());
        mainPanel.add(titlePanel, BorderLayout.NORTH);

        // The user should only be able to close this dialog.
        Object[] options = {Res.getString("invite"), Res.getString("cancel")};
        final JOptionPane pane = new JOptionPane(this, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null, options, options[0]);
        mainPanel.add(pane, BorderLayout.CENTER);

        final JOptionPane p = new JOptionPane();
        dlg = p.createDialog(parent, Res.getString("title.invite.to.conference"));
        dlg.setModal(false);

        dlg.pack();
        dlg.setSize(600, 450);
        dlg.setResizable(true);
        dlg.setContentPane(mainPanel);
        dlg.setLocationRelativeTo(parent);

        PropertyChangeListener changeListener = e -> {
            String value = (String) pane.getValue();
            if (Res.getString("cancel").equals(value)) {
                pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
                dlg.dispose();
            } else if (Res.getString("invite").equals(value)) {
                sendInvite(adHocRoomName, pane);
            }
        };
        pane.addPropertyChangeListener(changeListener);

        dlg.setVisible(true);
        dlg.toFront();
        dlg.requestFocus();
    }

    private void sendInvite(EntityBareJid adHocRoomName, JOptionPane pane) {
        String roomTitle = getSelectedRoomName();
        BookmarkedConference selectedBookmarkedConf = getSelectedBookmarkedConference();
        int size = invitedUserList.getModel().getSize();
        if (size == 0) {
            JOptionPane.showMessageDialog(dlg, Res.getString("message.specify.users.to.join.conference"), Res.getString("title.error"), JOptionPane.ERROR_MESSAGE);
            pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
            return;
        }
        if (isBlank(roomTitle)) {
            JOptionPane.showMessageDialog(dlg, Res.getString("message.no.room.to.join.error"), Res.getString("title.error"), JOptionPane.ERROR_MESSAGE);
            pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
            return;
        }
        EntityBareJid roomName = null;

        // Add all rooms the user is in to list.
        ChatManager chatManager = SparkManager.getChatManager();
        for (ChatRoom chatRoom : chatManager.getChatContainer().getChatRooms()) {
            if (chatRoom instanceof GroupChatRoom) {
                GroupChatRoom groupRoom = (GroupChatRoom) chatRoom;
                if (groupRoom.getBareJid().equals(roomTitle)) {
                    roomName = groupRoom.getMultiUserChat().getRoom();
                    break;
                }
            }
        }
        String message = messageField.getText();
        if (invitedUsers.getSize() > 0) {
            invitedUserList.setSelectionInterval(0, invitedUsers.getSize() - 1);
        }
        var invitedJids = entityBareJidSetFrom(invitedUserList.getSelectedValuesList());

        GroupChatRoom chatRoom;
        try {
            chatRoom = SparkManager.getChatManager().getGroupChat(roomName);
        } catch (ChatNotFoundException e1) {
            dlg.setVisible(false);

            SwingWorker worker = new SwingWorker() {
                @Override
                public Object construct() {
                    try {
                        Thread.sleep(15);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return null;
                    }
                    return "ok";
                }

                @Override
                public void finished() {
                    if (getValue() == null) {
                        return;
                    }
                    try {
                        if (selectedBookmarkedConf == null) {
                            ConferenceUtils.createPrivateConference(adHocRoomName.asDomainBareJid(), message, roomTitle, invitedJids);
                        } else {
                            ConferenceUtils.joinConferenceOnSeparateThread(
                                selectedBookmarkedConf.getName(), selectedBookmarkedConf.getJid(),
                                selectedBookmarkedConf.getNickname(), selectedBookmarkedConf.getPassword(),
                                message, invitedJids);
                        }
                    } catch (SmackException ex) {
                        JOptionPane.showMessageDialog(pane, "An error occurred.", Res.getString("title.error"), JOptionPane.ERROR_MESSAGE);
                    }
                }
            };

            worker.start();
            pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
            return;
        }

        pane.setValue(JOptionPane.UNINITIALIZED_VALUE);
        dlg.dispose();

        for (var jid : invitedJids) {
            try {
                chatRoom.getMultiUserChat().invite(jid, message);
                String nickname = SparkManager.getUserManager().getUserNicknameFromJID(jid);
                chatRoom.getTranscriptWindow().insertNotificationMessage(Res.getString("message.invited", nickname), NOTIFICATION_COLOR);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            } catch (SmackException.NotConnectedException ex) {
                Log.warning("Unable to send stanza to " + jid, ex);
            }
        }
    }

}
