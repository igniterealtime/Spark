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
package org.jivesoftware.spark.ui;

import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smackx.vcardtemp.packet.VCard;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.util.GraphicUtils;
import org.jivesoftware.spark.util.ModelUtil;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.profile.ContactVCardListener;
import org.jivesoftware.sparkimpl.profile.VCardManager;
import org.jivesoftware.sparkimpl.settings.Sizes;
import org.jxmpp.jid.EntityBareJid;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;

import static org.jivesoftware.spark.util.XEP0392Utils.colorOfContact;
import static org.jivesoftware.spark.util.GraphicUtils.DEFAULT_CURSOR;
import static org.jivesoftware.spark.util.GraphicUtils.HAND_CURSOR;

/**
 * UI to display VCard Information in Wizards, Dialogs, Chat Rooms and any other container.
 *
 * Shows the vCard that Spark has cached for the contact, and redraws itself while it is displayed when a newer vCard
 * of that contact is loaded, so that a panel created before the vCard was known does not keep showing a placeholder.
 *
 * @author Derek DeMoro
 */
public class VCardPanel extends JPanel {
    private static final Color LINK_COLOR = new Color(49, 89, 151);

    private final JWindow avatarHoverWindow = new JWindow();
    private final JLabel avatarHoverLabel = new JLabel();
    private final EntityBareJid jid;
    private final JLabel avatarImage = new JLabel();
    private final JLabel nameLabel = new JLabel();
    private final JLabel titleLabel = new JLabel();
    private final JLabel emailLabel = new JLabel();
    private final ContactVCardListener vcardListener = this::vcardLoaded;

    private VCard vcard;
    private String emailAddress = "";

    /**
     * Generate a VCard Panel using the specified jid.
     */
    public VCardPanel(final EntityBareJid jid) {
        this.jid = jid;
        setLayout(new GridBagLayout());
        setOpaque(false);
        buildUI();
        show(SparkManager.getVCardManager().getVCard(jid));
    }

    /**
     * Starts listening for vCard updates, and shows the cached vCard, which may have been loaded while the panel was
     * not displayed.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        VCardManager vcardManager = SparkManager.getVCardManager();
        vcardManager.addContactVCardListener(vcardListener);
        show(vcardManager.getVCard(jid));
    }

    /**
     * Stops listening for vCard updates while the panel is not displayed.
     */
    @Override
    public void removeNotify() {
        SparkManager.getVCardManager().removeContactVCardListener(vcardListener);
        avatarHoverWindow.setVisible(false);
        super.removeNotify();
    }

    /**
     * Redraws the panel when the vCard of the contact shown here was loaded.
     */
    private void vcardLoaded(EntityBareJid loadedJid, VCard loaded) {
        if (jid.equals(loadedJid)) {
            show(loaded);
        }
    }

    /**
     * Lays out the labels and adds the mouse handling, once. {@link #show(VCard)} fills them.
     */
    private void buildUI() {
        avatarImage.setBorder(BorderFactory.createLineBorder(Color.lightGray, 1, true));
        add(avatarImage, new GridBagConstraints(0, 0, 1, 3, 0.0, 1.0, GridBagConstraints.NORTHWEST, GridBagConstraints.NONE, new Insets(5, 0, 5, 0), 0, 0));
        Timer hoverTimer = new Timer(500, e -> showAvatarBig(true));
        hoverTimer.setRepeats(false);
        avatarImage.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    SparkManager.getVCardManager().viewProfile(jid, avatarImage);
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                hoverTimer.start();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverTimer.stop();
            }
        });
        avatarHoverWindow.add(avatarHoverLabel);
        avatarHoverWindow.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                showAvatarBig(false);
            }
        });

        nameLabel.setHorizontalTextPosition(JLabel.LEFT);
        nameLabel.setFont(new Font("Dialog", Font.BOLD, 15));
        nameLabel.setForeground(colorOfContact(jid));
        nameLabel.setToolTipText("xmpp:" + jid);
        add(nameLabel, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0, GridBagConstraints.NORTHWEST, GridBagConstraints.HORIZONTAL, new Insets(5, 5, 0, 0), 0, 0));

        titleLabel.setFont(new Font("Dialog", Font.PLAIN, 11));
        add(titleLabel, new GridBagConstraints(1, 1, 1, 1, 0.0, 0.0, GridBagConstraints.NORTHWEST, GridBagConstraints.HORIZONTAL, new Insets(0, 7, 0, 0), 0, 0));

        emailLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                startEmailClient(emailAddress);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                emailLabel.setText(emailHtml("red"));
                setCursor(HAND_CURSOR);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                emailLabel.setText(emailHtml(GraphicUtils.toHTMLColor(LINK_COLOR)));
                setCursor(DEFAULT_CURSOR);
            }
        });
        add(emailLabel, new GridBagConstraints(1, 2, 1, 1, 1.0, 0.0, GridBagConstraints.NORTHWEST, GridBagConstraints.HORIZONTAL, new Insets(0, 7, 5, 0), 0, 0));
    }

    /**
     * Fills the panel with the information of the given vCard.
     */
    private void show(VCard vcard) {
        this.vcard = vcard;
        ImageIcon avatar = loadAvatar(Sizes.Avatar.VCARD);
        Log.debug("Showing the vCard of " + jid + " in a vCard panel, with " + (avatar != null ? "an avatar" : "the default avatar"));
        avatarImage.setIcon(avatar != null ? avatar : SparkRes.getImageIcon(SparkRes.Icon.DEFAULT_AVATAR_64x64_IMAGE));

        String fullName = vcard.getField("FN");
        nameLabel.setText(ModelUtil.hasLength(fullName) ? fullName : SparkManager.getUserManager().getDisplayName(jid));
        Icon icon = SparkManager.getChatManager().getIconForContactHandler(jid);
        if (icon != null) {
            nameLabel.setIcon(icon);
        }

        String title = vcard.getField("TITLE");
        titleLabel.setText(title);
        titleLabel.setVisible(ModelUtil.hasLength(title));

        emailAddress = ModelUtil.hasLength(vcard.getEmailHome()) ? vcard.getEmailHome() : "";
        emailLabel.setText(emailHtml(GraphicUtils.toHTMLColor(LINK_COLOR)));
        revalidate();
        repaint();
    }

    /**
     * Returns the avatar of the contact, no larger than the given height, or null when the contact has none.
     *
     * The photo in the vCard is preferred. Without it, falls back to the avatar file that the contact list keeps for
     * the contact, so that this panel shows the same picture as the contact list.
     */
    private ImageIcon loadAvatar(int maxHeight) {
        ImageIcon icon = null;
        byte[] bytes = vcard.getAvatar();
        if (bytes != null && bytes.length > 0) {
            icon = new ImageIcon(bytes);
        } else {
            ContactItem item = SparkManager.getWorkspace().getContactList().getContactItemByJID(jid);
            URL url = item != null ? item.getAvatarURL() : null;
            if (url != null) {
                icon = new ImageIcon(url);
            }
        }
        if (icon == null || icon.getIconWidth() <= 0) {
            return null;
        }
        if (icon.getIconHeight() <= maxHeight && icon.getIconWidth() <= maxHeight) {
            return icon;
        }
        return new ImageIcon(icon.getImage().getScaledInstance(-1, maxHeight, Image.SCALE_SMOOTH));
    }

    /**
     * Shows or hides a larger version of the avatar over the small one.
     */
    private void showAvatarBig(boolean show) {
        if (!show || avatarHoverWindow.isVisible() || !avatarImage.isShowing()) {
            avatarHoverWindow.setVisible(false);
            return;
        }
        ImageIcon avatar = loadAvatar(Sizes.Avatar.HOVER_BIG);
        avatarHoverLabel.setIcon(avatar != null ? avatar : SparkRes.getImageIcon(SparkRes.Icon.DEFAULT_AVATAR_64x64_IMAGE));
        avatarHoverWindow.pack();
        avatarHoverWindow.setLocation(avatarImage.getLocationOnScreen().x + 2, avatarImage.getLocationOnScreen().y + 2);
        avatarHoverWindow.setVisible(true);
    }

    /**
     * Returns the e-mail address as underlined HTML text in the given colour.
     */
    private String emailHtml(String color) {
        return "<html><body><font color=" + color + "><u>" + emailAddress + "</u></font></body></html>";
    }

    private void startEmailClient(String emailAddress) {
        try {
            Desktop.getDesktop().mail(new URI("mailto:" + emailAddress));
        } catch (IOException e) {
            Log.error("Can't open Mailer", e);
        } catch (URISyntaxException e) {
            Log.error("URI Wrong", e);
        }
    }
}
