package org.jivesoftware.spark.util;

import org.jivesoftware.smack.SmackException;
import org.jivesoftware.smack.XMPPException;
import org.jivesoftware.smack.roster.Roster;
import org.jivesoftware.smack.roster.RosterEntry;
import org.jivesoftware.smack.roster.RosterGroup;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.util.log.Log;
import org.jxmpp.jid.BareJid;

public class RosterUtils {

    /**
     * Adds a new entry to the users Roster.
     * The contact is added asynchronously, the roaster will be updated accordingly.
     * If the account doesn't exist on a server we'll not see an error.
     *
     * @return true if the new contact added or updated RosterEntry.
     */
    public static boolean addContactToRoster(BareJid jid, String displayName, String group) {
        Roster roster = SparkManager.getRoster();
        RosterEntry userEntry = roster.getEntry(jid);
        boolean isNewContact = userEntry == null || userEntry.getGroups().isEmpty();
        if (isNewContact) {
            try {
                String[] groups = new String[]{group};
                if (roster.isSubscriptionPreApprovalSupported()) {
                    try {
                        roster.preApproveAndCreateEntry(jid, displayName, groups);
                    } catch (SmackException.FeatureNotSupportedException ignored) {
                        // never happens because we checked isSubscriptionPreApprovalSupported
                    }
                } else {
                    roster.createItemAndRequestSubscription(jid, displayName, groups);
                }
                return true;
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return false;
            } catch (XMPPException | SmackException e) {
                Log.error("Unable to add contact to contact list " + jid, e);
                return false;
            }
        }
        // Already known contact, ensure that it has the specified displayName and added to the group
        try {
            userEntry.setName(displayName);
            RosterGroup rosterGroup = roster.createGroup(group);
            rosterGroup.addEntry(userEntry);
            return true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        } catch (XMPPException | SmackException ex) {
            Log.error("Unable to update contact displayName and group " + jid, ex);
            return false;
        }
    }

}
