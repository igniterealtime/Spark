package org.jivesoftware.sparkimpl.plugin.privacy.list;



import java.util.Collection;

import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.packet.Presence;
import org.jivesoftware.smack.packet.StanzaBuilder;
import org.jivesoftware.smackx.privacy.packet.PrivacyItem;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.ui.ContactGroup;
import org.jivesoftware.spark.ui.ContactItem;
import org.jivesoftware.sparkimpl.plugin.privacy.PrivacyManager;
import org.jxmpp.jid.Jid;
import org.jxmpp.jid.impl.JidCreate;
import org.jxmpp.stringprep.XmppStringprepException;


/**
 * @author Bergunde Holger
 */

public class PrivacyPresenceHandler implements SparkPrivacyItemListener {
    /**
     * Send Unavailable (offline status) to jid .
     * 
     * @param jid the JID to send offline status
     * @throws SmackException.NotConnectedException if Spark is not connected
     */
    public void sendUnavailableTo(Jid jid) throws SmackException.NotConnectedException
    {
        Presence pack = StanzaBuilder.buildPresence()
            .ofType(Presence.Type.unavailable)
            .to(jid)
            .build();
        try {
            SparkManager.getConnection().sendStanza(pack);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        }
    }

    /**
     * Send my presence for user
     * 
     * @param jid the JID to send presence
     * @throws SmackException.NotConnectedException if Spark is not connected
     */
    public void sendRealPresenceTo(Jid jid) throws SmackException.NotConnectedException
    {
        Presence presence = SparkManager.getWorkspace().getStatusBar().getPresence(); 
        Presence pack = StanzaBuilder.buildPresenceFrom(presence, (String) null)
            .setPriority(1)
            .to(jid)
            .build();
        try {
            SparkManager.getConnection().sendStanza(pack);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        }
    }

    public void setIconsForList(SparkPrivacyList list) throws SmackException.NotConnectedException
    {
        for (PrivacyItem pItem : list.getPrivacyItems()) {
            setIconsForItem(pItem);
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
        }
        SparkManager.getContactList().updateUI();
    }

    private void setIconsForItem(PrivacyItem item) throws SmackException.NotConnectedException {
        if (item.getType().equals(PrivacyItem.Type.jid)) {
            Jid jid = JidCreate.fromOrThrowUnchecked(item.getValue());
            setBlockedIconToContact(jid);
            if (item.isFilterPresenceOut()) {
                sendUnavailableTo(jid);
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
            }
        }

        if (item.getType().equals(PrivacyItem.Type.group)) {
            ContactGroup group = SparkManager.getWorkspace().getContactList().getContactGroup(item.getValue());
            for (ContactItem contact : group.getContactItems()) {
                setBlockedIconToContact(contact.getJid());
                if (item.isFilterPresenceOut()) {
                    sendUnavailableTo(contact.getJid());
                    if (Thread.currentThread().isInterrupted()) {
                        return;
                    }
                }
            }
        }
    }

    private void setBlockedIconToContact(Jid jid) {
        Collection<ContactItem> items = SparkManager.getWorkspace().getContactList().getContactItemsByJID(jid);
        for (ContactItem contactItem : items) {
            if (contactItem != null) {
                contactItem.setSpecialIcon(SparkRes.getImageIcon(SparkRes.Icon.PRIVACY_ICON_SMALL));
            }
        }
    }

    public void removeIconsForList(SparkPrivacyList list) throws SmackException.NotConnectedException
    {
        for (PrivacyItem pItem : list.getPrivacyItems()) {
            removeIconsForItem(pItem);
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
        }
        SparkManager.getContactList().updateUI();
    }

    private void removeIconsForItem(PrivacyItem item) throws SmackException.NotConnectedException {
        if (item.getType().equals(PrivacyItem.Type.jid)) {
            Jid jid = JidCreate.fromOrThrowUnchecked(item.getValue());
            removeBlockedIconFromContact(jid);
            if (item.isFilterPresenceOut()) {
                sendRealPresenceTo(jid);
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
            }
        }

        if (item.getType().equals(PrivacyItem.Type.group)) {
            ContactGroup group = SparkManager.getWorkspace().getContactList().getContactGroup(item.getValue());
            for (ContactItem contact : group.getContactItems()) {
                removeBlockedIconFromContact(contact.getJid());
                if (item.isFilterPresenceOut()) {
                    sendRealPresenceTo(contact.getJid());
                    if (Thread.currentThread().isInterrupted()) {
                        return;
                    }
                }
            }
        }
    }

    private void removeBlockedIconFromContact(Jid jid) {
        Collection<ContactItem> items = SparkManager.getWorkspace().getContactList().getContactItemsByJID(jid); 
        for (ContactItem item : items) {
            if (item != null) {
                item.setSpecialIcon(null);
            }
        }
    }

    @Override
    public void itemAdded(PrivacyItem item, String listName) throws SmackException.NotConnectedException
    {
        if (PrivacyManager.getInstance().getPrivacyList(listName).isActive()) {
            setIconsForItem(item);
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            SparkManager.getContactList().updateUI();
        }
    }

    @Override
    public void itemRemoved(PrivacyItem item, String listName) throws SmackException.NotConnectedException
    {
        if (PrivacyManager.getInstance().getPrivacyList(listName).isActive()) {
            removeIconsForItem(item);
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            SparkManager.getContactList().updateUI();
        }
    }
}
