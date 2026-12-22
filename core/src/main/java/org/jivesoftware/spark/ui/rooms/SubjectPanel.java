package org.jivesoftware.spark.ui.rooms;

import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smackx.vcardtemp.packet.VCard;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.util.XEP0392Utils;
import org.jivesoftware.spark.util.log.Log;
import org.jivesoftware.sparkimpl.profile.ContactVCardListener;
import org.jivesoftware.sparkimpl.profile.VCardManager;
import org.jivesoftware.sparkimpl.settings.Sizes;
import org.jivesoftware.sparkimpl.settings.local.SettingsManager;
import org.jxmpp.jid.EntityBareJid;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;

/**
 * UI for display the conference room header with subject, avatar and controls.
 *
 * The avatar comes from the room's vCard. While the panel is displayed, it is redrawn when that vCard is loaded, so
 * that a room opened before its vCard was known does not keep showing a placeholder.
 */
public class SubjectPanel extends JPanel {
    private final EntityBareJid roomJid;
    private final JLabel avatarImage;
    private final JLabel roomJIDLabel;
    private final JLabel subjectLabel;
    private final ContactVCardListener vcardListener = this::vcardLoaded;

    public SubjectPanel(EntityBareJid roomJid, String roomName, String subject, byte[] avatarBytes) {
        this.roomJid = roomJid;
        setLayout(new GridBagLayout());
        setOpaque(false);
        avatarImage = new JLabel();
        avatarImage.setBorder(BorderFactory.createLineBorder(Color.lightGray, 1, true));
        add(avatarImage, new GridBagConstraints(0, 0, 1, 3, 0.0, 1.0, GridBagConstraints.NORTHWEST, GridBagConstraints.NONE, new Insets(5, 0, 5, 0), 0, 0));
        setAvatar(avatarBytes);

        roomJIDLabel = new JLabel(roomName);
        roomJIDLabel.setFont(roomJIDLabel.getFont().deriveFont(Font.BOLD));
        if (SettingsManager.getLocalPreferences().isMucRandomColors()) {
            roomJIDLabel.setForeground(XEP0392Utils.colorOfMuc(roomJid));
        }
        roomJIDLabel.setToolTipText("xmpp:" + roomJid + "?join");
        subjectLabel = new JLabel(subject);
        add(roomJIDLabel, new GridBagConstraints(1, 0, 1, 1, 1.0, 0.0, GridBagConstraints.NORTHWEST, GridBagConstraints.HORIZONTAL, new Insets(2, 2, 0, 2), 0, 0));
        add(subjectLabel, new GridBagConstraints(1, 1, 1, 1, 1.0, 0.0, GridBagConstraints.NORTHWEST, GridBagConstraints.HORIZONTAL, new Insets(0, 2, 0, 2), 0, 0));
    }

    /**
     * Starts listening for vCard updates, and shows the avatar of the cached room vCard, which may have been loaded
     * while the panel was not displayed. A cached vCard without an avatar leaves the current avatar in place, as that
     * may have been given to the constructor.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        VCardManager vcardManager = SparkManager.getVCardManager();
        vcardManager.addContactVCardListener(vcardListener);
        byte[] cached = vcardManager.getVCard(roomJid).getAvatar();
        if (cached != null && cached.length > 0) {
            setAvatar(cached);
        }
    }

    /**
     * Stops listening for vCard updates while the panel is not displayed.
     */
    @Override
    public void removeNotify() {
        SparkManager.getVCardManager().removeContactVCardListener(vcardListener);
        super.removeNotify();
    }

    /**
     * Shows the avatar of the room's vCard when that vCard was loaded.
     */
    private void vcardLoaded(EntityBareJid jid, VCard vcard) {
        if (!roomJid.equals(jid)) {
            return;
        }
        Log.debug("Loaded the vCard of room " + roomJid + "; it has an avatar: " + (vcard.getAvatar() != null));
        setAvatar(vcard.getAvatar());
    }

    /**
     * Shows the given image as the room avatar, scaled down when needed, or the default avatar when there is none.
     */
    public void setAvatar(byte[] avatarBytes) {
        ImageIcon icon = null;
        if (avatarBytes != null && avatarBytes.length > 0) {
            icon = new ImageIcon(avatarBytes);
            if (icon.getIconHeight() > Sizes.Avatar.VCARD || icon.getIconWidth() > Sizes.Avatar.VCARD) {
                icon = new ImageIcon(icon.getImage().getScaledInstance(-1, Sizes.Avatar.VCARD, Image.SCALE_SMOOTH));
            }
        }
        if (icon == null || icon.getIconWidth() <= 0) {
            icon = SparkRes.getImageIcon(SparkRes.Icon.DEFAULT_AVATAR_64x64_IMAGE);
        }
        avatarImage.setIcon(icon);
        revalidate();
        repaint();
    }

    public void setSubject( String subject )
    {
        subjectLabel.setText( subject );
        this.setToolTipText( subject );
    }

}
